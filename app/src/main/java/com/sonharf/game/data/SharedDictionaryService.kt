package com.sonharf.game.data

import android.content.Context
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.result.PostgrestResult
import java.io.File
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
internal data class DictionarySnapshotDto(
    val language: String,
    val words: List<String>,
)

// Both dictionary RPCs return one JSON object, not a PostgREST row array.
internal inline fun <reified T> PostgrestResult.decodeDictionaryRpc(): T = decodeAs()

@Serializable
data class GameWordValidationDto(
    val valid: Boolean,
    val reason: String,
    @SerialName("normalized_word") val normalizedWord: String,
    @SerialName("first_letter") val firstLetter: String,
    @SerialName("last_letter") val lastLetter: String,
    @SerialName("char_length") val charLength: Int,
)

/**
 * Single canonical dictionary gateway for every word game.
 *
 * Turkish and English both come from public.dictionary_words through the v5 snapshot/validation RPCs.
 * The Turkish corpus is populated only from official TDK headwords; English is populated from the
 * pinned SCOWL/English Speller Database source. Individual game modes must not ship or query their
 * own word lists.
 */
object SharedDictionaryService {
    private const val PREFS = "son_harf_dictionary_snapshot_v5"
    private const val WORDS_PREFIX = "words_"
    private const val MIN_WORD_LENGTH = 2
    private const val MAX_WORD_LENGTH = 30

    private val snapshots = ConcurrentHashMap<String, Set<String>>()
    private val botSnapshots = ConcurrentHashMap<String, Set<String>>()
    private val turkishLocale = Locale.forLanguageTag("tr-TR")
    private val englishLocale = Locale.ENGLISH

    // Presentation-only bot filter. These words remain valid if they exist in the master dictionary;
    // automated opponents simply avoid choosing them.
    private val turkishBotExcludedWords = setOf(
        "am",
        "penis",
        "sik",
        "sikmek",
        "sikiş",
        "sikişmek",
        "yarak",
        "yarrak",
        "göt",
        "taşak",
        "taşşak",
        "vajina",
        "vulva",
        "klitoris",
        "dildo",
        "porno",
        "pornografi",
        "orospu",
        "pezevenk",
    )

    fun canonicalLanguage(language: String): String =
        if (language.lowercase(Locale.ROOT) == "en") "en" else "tr"

    fun normalize(word: String, language: String): String {
        val lang = canonicalLanguage(language)
        val nfc = Normalizer.normalize(word, Normalizer.Form.NFC)
        val cleaned = nfc
            .replace("\uFEFF", "")
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace('\u00A0', ' ')
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace('\t', ' ')
            .trim()
        val recomposed = Normalizer.normalize(cleaned, Normalizer.Form.NFC)
        val lower = if (lang == "tr") recomposed.lowercase(turkishLocale) else recomposed.lowercase(englishLocale)
        val stripped = if (lang == "tr") {
            lower.replace('â', 'a').replace('î', 'i').replace('û', 'u')
        } else {
            lower
        }
        return Normalizer.normalize(stripped, Normalizer.Form.NFC)
    }

    private fun validCharacters(word: String, language: String): Boolean =
        when (canonicalLanguage(language)) {
            "en" -> word.all { it in 'a'..'z' }
            else -> word.all { it in "abcçdefgğhıijklmnoöprsştuüvyz" }
        }

    private fun validNormalized(word: String, language: String): Boolean =
        word.length in MIN_WORD_LENGTH..MAX_WORD_LENGTH && validCharacters(word, language)

    /** Server-parity shape check: whitespace, digits and punctuation are invalid. */
    fun hasValidShape(word: String, language: String): Boolean {
        val lang = canonicalLanguage(language)
        return validNormalized(normalize(word, lang), lang)
    }

    private fun install(language: String, words: Set<String>) {
        val lang = canonicalLanguage(language)
        snapshots[lang] = words
        botSnapshots[lang] = if (lang == "tr") {
            words.filterNotTo(hashSetOf()) { it in turkishBotExcludedWords }
        } else {
            words
        }
    }

    fun isBotAllowedWord(word: String, language: String): Boolean {
        val lang = canonicalLanguage(language)
        val normalized = normalize(word, lang)
        if (!validNormalized(normalized, lang)) return false
        return botSnapshots[lang]?.contains(normalized) == true
    }

    /** The loaded dictionary for [language], if any (read-only; used for mascot hints). */
    fun snapshot(language: String): Set<String>? = snapshots[canonicalLanguage(language)]

    fun hasSnapshot(language: String): Boolean =
        snapshots[canonicalLanguage(language)]?.isNotEmpty() == true

    fun hasBotSnapshot(language: String): Boolean =
        botSnapshots[canonicalLanguage(language)]?.isNotEmpty() == true

    private fun snapshotFile(context: Context, lang: String): File =
        File(context.filesDir, "dictionary_snapshot_v5_$lang.txt")

    private fun writeAtomically(target: File, content: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.bufferedWriter(Charsets.UTF_8).use { it.write(content) }
        if (!tmp.renameTo(target)) {
            target.delete()
            check(tmp.renameTo(target)) { "dictionary_snapshot_write_failed" }
        }
    }

    /** Move the legacy SharedPreferences snapshot into a plain file exactly once. */
    private fun migrateLegacyPreference(context: Context, lang: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = WORDS_PREFIX + lang
        if (!prefs.contains(key)) return
        val file = snapshotFile(context, lang)
        runCatching {
            if (!file.isFile) {
                val raw = prefs.getString(key, null).orEmpty()
                if (raw.isNotBlank()) writeAtomically(file, raw)
            }
        }
        prefs.edit().remove(key).apply()
    }

    @Volatile private var appContext: Context? = null

    /** Called once at start-up so the bundled dictionary can be read from anywhere. */
    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * The Turkish and English dictionaries ship inside the app (assets/dictionary/tr.txt and
     * en.txt, one normalized word per line), so they are read from the phone, never downloaded.
     */
    private fun restoreBundled(context: Context, lang: String): Boolean {
        val indexed = runCatching {
            context.assets.open("dictionary/$lang.txt").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.map { normalize(it, lang) }.filter { validNormalized(it, lang) }.toHashSet()
            }
        }.getOrNull().orEmpty()
        if (indexed.isEmpty()) return false
        install(lang, indexed)
        return true
    }

    /** Restore the dictionary without network access: the bundled copy first, then an old cache. */
    fun restorePersisted(context: Context, language: String): Boolean {
        val lang = canonicalLanguage(language)
        if (snapshots[lang]?.isNotEmpty() == true) return true
        attach(context)
        if (restoreBundled(context, lang)) return true
        migrateLegacyPreference(context, lang)
        val file = snapshotFile(context, lang)
        if (!file.isFile || file.length() == 0L) return false
        val indexed = runCatching {
            file.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.map { normalize(it, lang) }.filter { validNormalized(it, lang) }.toHashSet()
            }
        }.getOrNull().orEmpty()
        if (indexed.isEmpty()) return false
        install(lang, indexed)
        return true
    }

    private fun persist(context: Context, language: String, words: Set<String>) {
        val lang = canonicalLanguage(language)
        writeAtomically(snapshotFile(context, lang), words.sorted().joinToString("\n"))
    }

    // Only used when a build has no bundled dictionary: decoding and indexing tens of thousands
    // of words happens off the main thread.

    private suspend fun fetchCanonical(language: String): Set<String> = withContext(Dispatchers.Default) {
        val lang = canonicalLanguage(language)
        val payload = SupabaseProvider.client.postgrest.rpc(
            "get_dictionary_snapshot_v5",
            buildJsonObject { put("p_language", lang) },
        ).decodeDictionaryRpc<DictionarySnapshotDto>()

        require(payload.language == lang) { "canonical_dictionary_language_mismatch" }

        val indexed = payload.words.asSequence()
            .map { normalize(it, lang) }
            .filter { validNormalized(it, lang) }
            .toHashSet()

        require(indexed.isNotEmpty()) { "canonical_dictionary_empty" }
        install(lang, indexed)
        indexed
    }

    suspend fun preload(language: String): Set<String> {
        val lang = canonicalLanguage(language)
        snapshots[lang]?.let { return it }
        appContext?.let { context ->
            if (withContext(Dispatchers.IO) { restorePersisted(context, lang) }) snapshots[lang]?.let { return it }
        }
        return fetchCanonical(lang)
    }

    /**
     * The dictionary for [language], read from the copy bundled in the app. The network is only
     * used when a build has no bundled copy and nothing is cached. Online games stay
     * server-validated, so this local copy never decides a live match.
     */
    suspend fun preloadCanonical(context: Context, language: String): Set<String> {
        val lang = canonicalLanguage(language)
        withContext(Dispatchers.IO) { restorePersisted(context, lang) }
        snapshots[lang]?.takeIf { it.isNotEmpty() }?.let { return it }
        val fetched = runCatching { fetchCanonical(lang) }.getOrNull()
            ?: throw IllegalStateException("canonical_dictionary_unavailable")
        withContext(Dispatchers.IO) { runCatching { persist(context, lang, fetched) } }
        return fetched
    }

    /** Authoritative membership check for every server-backed word submission. */
    suspend fun validateAuthoritative(word: String, language: String): GameWordValidationDto {
        val lang = canonicalLanguage(language)
        val normalized = normalize(word, lang)

        if (!validNormalized(normalized, lang)) {
            return GameWordValidationDto(
                valid = false,
                reason = if (normalized.length !in MIN_WORD_LENGTH..MAX_WORD_LENGTH) {
                    "invalid_length"
                } else {
                    "invalid_characters"
                },
                normalizedWord = normalized,
                firstLetter = normalized.take(1),
                lastLetter = normalized.takeLast(1),
                charLength = normalized.length,
            )
        }

        return SupabaseProvider.client.postgrest.rpc(
            "validate_game_word_v3",
            buildJsonObject {
                put("p_word", normalized)
                put("p_language", lang)
            },
        ).decodeDictionaryRpc()
    }

    /** Snapshot validation for offline/practice surfaces. */
    suspend fun isValidWord(word: String, language: String): Boolean {
        val lang = canonicalLanguage(language)
        val normalized = normalize(word, lang)
        if (!validNormalized(normalized, lang)) return false
        isValidCachedNormalized(normalized, lang)?.let { return it }
        return normalized in preload(lang)
    }

    fun isValidWordBlocking(word: String, language: String): Boolean {
        val lang = canonicalLanguage(language)
        val normalized = normalize(word, lang)
        if (!validNormalized(normalized, lang)) return false
        return isValidCachedNormalized(normalized, lang) ?: false
    }

    fun isValidCached(word: String, language: String): Boolean? {
        val lang = canonicalLanguage(language)
        val normalized = normalize(word, lang)
        if (!validNormalized(normalized, lang)) return false
        return isValidCachedNormalized(normalized, lang)
    }

    private fun isValidCachedNormalized(normalized: String, language: String): Boolean? =
        snapshots[canonicalLanguage(language)]?.contains(normalized)

    /** Bot candidates always originate from the same master dictionary snapshot. */
    fun practiceCandidates(language: String, rack: String, limit: Int = 420): List<String> =
        practiceCandidates(language, listOf(rack), limit).first()

    // Sort the eligible words just once, even when the fallback tries fourteen board anchors.
    // All racks are short; a bit mask preserves Turkish case and duplicate letter counts.
    internal fun practiceCandidates(language:String, racks:List<String>, limit:Int): List<List<String>> {
        val lang = canonicalLanguage(language)
        val words = botSnapshots[lang] ?: return List(racks.size) { emptyList() }
        val locale = if (lang=="tr") turkishLocale else englishLocale
        val keys = racks.map { it.uppercase(locale) }
        val out = List(keys.size) { ArrayList<String>() }
        val n=limit.coerceIn(50,1000)
        val sorted = words.asSequence().filter { it.length in 2..7 }.map { it.uppercase(locale) }
            .filter { candidate -> keys.any { rack -> matchesPracticeRack(candidate,rack) } }
            .sortedWith(compareByDescending<String> { it.length }.thenBy { it })
        for (candidate in sorted) {
            var complete=true
            for (i in keys.indices) {
                if (out[i].size<n && (keys.size==1 || matchesPracticeRack(candidate,keys[i]))) out[i]+=candidate
                if (out[i].size<n) complete=false
            }
            if (complete) break
        }
        return out
    }

    internal fun matchesPracticeRack(word:String,rack:String):Boolean {
        if (word.length>rack.length+1) return false
        var used=0
        var missing=false
        for (ch in word) {
            val slot = rack.indices.firstOrNull { rack[it]==ch && (used and (1 shl it))==0 }
            if (slot==null) {
                if(missing) return false
                missing=true
            } else used=used or (1 shl slot)
        }
        return true
    }

    /**
     * Compatibility helper for existing tests. In v5 the canonical Turkish snapshot is already TDK-only,
     * so this simply returns the exact intersection and applies the presentation-only bot exclusion.
     */
    internal fun buildTurkishBotSnapshot(
        canonicalWords: Set<String>,
        tdkHeadwords: Iterable<String>,
    ): Set<String> {
        val canonical = canonicalWords.asSequence()
            .map { normalize(it, "tr") }
            .filter { validNormalized(it, "tr") }
            .toHashSet()

        return tdkHeadwords.asSequence()
            .map { normalize(it, "tr") }
            .filter { it in canonical }
            .filterNot { it in turkishBotExcludedWords }
            .toHashSet()
    }

    internal fun installSnapshotForTests(
        language: String,
        words: Collection<String>,
        botWords: Collection<String>? = null,
    ) {
        val lang = canonicalLanguage(language)
        val canonical = words.asSequence()
            .map { normalize(it, lang) }
            .filter { validNormalized(it, lang) }
            .toHashSet()
        snapshots[lang] = canonical

        val requestedBotWords = botWords ?: words
        botSnapshots[lang] = requestedBotWords.asSequence()
            .map { normalize(it, lang) }
            .filter { it in canonical }
            .filterNot { lang == "tr" && it in turkishBotExcludedWords }
            .toHashSet()
    }

    internal fun clearForTests() {
        snapshots.clear()
        botSnapshots.clear()
    }
}
