package com.sonharf.game

import com.sonharf.game.data.SharedDictionaryService
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

internal data class DictionaryDefinition(
    val headword: String,
    val meanings: List<String>,
    val sourceLabel: String,
    val sourceUrl: String? = null,
)

private val wikiHeading=Regex("""^(={2,6})\s*(.*?)\s*\1\s*$""")
private val wikiLink=Regex("""\[\[([^\[\]|:]+)(?:\|([^\[\]|]+))?]]""")
private val trParts=setOf("ad","isim","eylem","fiil","sıfat","zarf","zamir","ilgeç","edat","bağlaç","ünlem","sayı","sayı adı","belirteç")
private val enParts=setOf("noun","verb","adjective","adverb","pronoun","preposition","postposition","conjunction","interjection","numeral","determiner","article","particle")

/** Conservative parsing: exactly the requested language and lexical heading.
 * Skip rather than guess a template, example, quotation, inflection table or proper name.
 * Only plain text and ordinary internal link labels are returned.
 */
internal fun wikiSimpleDefinitions(wikitext:String,language:String):List<String> {
    val tr=language=="tr"
    val locale=if(tr)Locale.forLanguageTag("tr-TR")else Locale.US
    var inLanguage=false
    var inPart=false
    val result=linkedSetOf<String>()
    for(raw in wikitext.lineSequence()) {
        val line=raw.trim()
        val heading=wikiHeading.matchEntire(line)
        if(heading!=null) {
            val depth=heading.groupValues[1].length
            val label=heading.groupValues[2].trim().lowercase(locale)
            val tokens=label.removePrefix("{{").removeSuffix("}}").split('|').map(String::trim)
            if(depth==2) {
                inLanguage=(tr && (label=="türkçe" || tokens==listOf("dil","tr"))) ||
                    (!tr && label=="english")
                inPart=false
            } else if(inLanguage) {
                val part=if(tokens.size>1 && tokens[0] in listOf("söztürü","sözcük türü","sözcüktürü") && "tr" in tokens)
                    tokens.drop(1).firstOrNull { it in trParts }.orEmpty() else label
                inPart=part in (if(tr)trParts else enParts)
            }
            continue
        }
        if(!inLanguage || !inPart || !line.startsWith("# ")) continue
        val rawGloss=line.removePrefix("# ").trim()
        // Do not redistribute quotation/example blocks or opaque templates.
        if(rawGloss.contains("{{")||rawGloss.contains('<')||rawGloss.contains('>')||rawGloss.contains("http:")||rawGloss.contains("https:"))continue
        val text=wikiLink.replace(rawGloss){m->m.groupValues[2].ifBlank{m.groupValues[1]}}
            .replace("'''","").replace("''","").trim()
        if(text.length !in 2..240 || text.any { it in "[]{}|#\u0000" } || !text.any(Char::isLetter))continue
        result.add(text)
        if(result.size==6) break
    }
    return result.toList()
}

/** Word definitions never determine whether a move is valid.
 * Original offline learning notes are preferred by the dialog. The optional
 * online lookup shares only the selected word with the public Wiktionary API.
 * No player identity, match data, automatic batch lookup or persistent cache.
 */
internal object DictionaryDefinitionService {
    private val json=Json { ignoreUnknownKeys=true }
    private fun host(language: String)=if(language=="tr")"tr.wiktionary.org" else "en.wiktionary.org"
    fun pageUrl(word:String,language:String):String? {
        val lang=SharedDictionaryService.canonicalLanguage(language)
        if(!SharedDictionaryService.hasValidShape(word,lang))return null
        val normal=SharedDictionaryService.normalize(word,lang)
        return "https://${host(lang)}/wiki/${URLEncoder.encode(normal,Charsets.UTF_8.name())}"
    }
    private val cache=object:LinkedHashMap<String,DictionaryDefinition>(64,.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,DictionaryDefinition>?):Boolean=size>128
    }
    internal fun parsePayload(payload:String,normal:String,lang:String):DictionaryDefinition? {
        if(lang !in setOf("tr","en"))return null
        if(!SharedDictionaryService.hasValidShape(normal,lang))return null
        val root=json.parseToJsonElement(payload) as? JsonObject ?:return null
        val parsed=root["parse"] as? JsonObject ?:return null
        val title=(parsed["title"] as? JsonPrimitive)?.contentOrNull ?:return null
        val rev=(parsed["revid"] as? JsonPrimitive)?.longOrNull?.takeIf{it>0} ?:return null
        if(title!=normal)return null // no redirects or proper-name homonyms
        val raw=when(val text=parsed["wikitext"]) {
            is JsonPrimitive->text.contentOrNull
            is JsonObject->(text["*"] as? JsonPrimitive)?.contentOrNull
            else->null
        } ?:return null
        val definitions=wikiSimpleDefinitions(raw,lang)
        if(definitions.isEmpty())return null
        val encoded=URLEncoder.encode(normal,Charsets.UTF_8.name())
        return DictionaryDefinition(title,definitions,
            if(lang=="tr")"Vikisözlük katkıcıları · CC BY-SA 4.0 · seçili düz metin" else "Wiktionary contributors · CC BY-SA 4.0 · selected plain text",
            "https://${host(lang)}/w/index.php?title=$encoded&oldid=$rev")
    }
    suspend fun lookup(word:String,language:String):DictionaryDefinition?=withContext(Dispatchers.IO) {
        val lang=SharedDictionaryService.canonicalLanguage(language)
        if(!SharedDictionaryService.hasValidShape(word,lang))return@withContext null
        val normal=SharedDictionaryService.normalize(word,lang)
        val key="$lang:$normal"
        synchronized(cache){cache[key]}?.let{return@withContext it}
        val encoded=URLEncoder.encode(normal,Charsets.UTF_8.name())
        val connection=(URL("https://${host(lang)}/w/api.php?action=parse&prop=wikitext%7Crevid&page=$encoded&format=json&formatversion=2")
            .openConnection() as HttpURLConnection).apply {
            requestMethod="GET"
            instanceFollowRedirects=false
            connectTimeout=6_000
            readTimeout=7_000
            setRequestProperty("Accept","application/json")
            setRequestProperty("User-Agent","KelimeTahti/1.0 (https://github.com/makalega68-source/son-harf)")
        }
        try {
            if(connection.responseCode !in 200..299)return@withContext null
            // Cap the response even if a page is unusually large.
            val bytes=connection.inputStream.use { input->
                val buffer=ByteArray(8192)
                val output=java.io.ByteArrayOutputStream()
                while(true) { val n=input.read(buffer); if(n<0)break
                    if(output.size()+n>512*1024)return@withContext null
                    output.write(buffer,0,n)
                }
                output.toByteArray()
            }
            val source=parsePayload(bytes.toString(Charsets.UTF_8),normal,lang) ?:return@withContext null
            synchronized(cache){cache[key]=source}
            source
        } finally { connection.disconnect() }
    }
}
