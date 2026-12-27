package com.sonharf.game

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

internal const val LEARNING_LIMIT=500
internal fun studyToday():Long=LocalDate.now(ZoneId.of("Europe/Istanbul")).toEpochDay()
internal fun studyWord(raw:String,english:Boolean)=raw.trim().uppercase(if(english)Locale.US else Locale.forLanguageTag("tr-TR"))
@Serializable internal data class LearningEntry(val word:String,val clue:String="",val stage:Int=0,val due:Long)
private val reviewIntervals=listOf(1L,3L,7L,14L,30L)
internal fun reviewEntry(entry:LearningEntry,remembered:Boolean,today:Long):LearningEntry {
    if(!remembered) return entry.copy(stage=0,due=today)
    val current=entry.stage.coerceIn(0,reviewIntervals.lastIndex)
    return entry.copy(stage=(current+1).coerceAtMost(reviewIntervals.size),due=today+reviewIntervals[current])
}
internal fun studySuggestions(english:Boolean)=
    (offlineStudyWords(english)+specialDayCatalog.flatMap { it.words(english) }).distinctBy { it.word }
internal fun offlineStudyMeaning(word:String,english:Boolean):String?=
    studySuggestions(english).firstOrNull { it.word==studyWord(word,english) }?.clue

/** Device-local and account/language separated; no ranked reward, no third-party definition caching. */
internal class LearningJournal(context:Context,user:String,private val english:Boolean) {
    private val prefs=context.getSharedPreferences("learning_journal_v1",Context.MODE_PRIVATE)
    private val key="$user:$english"
    private val json=Json { ignoreUnknownKeys=true }
    fun entries():List<LearningEntry> = runCatching {
        json.decodeFromString<List<LearningEntry>>(prefs.getString(key,"[]") ?: "[]")
    }.getOrDefault(emptyList()).distinctBy { it.word }.take(LEARNING_LIMIT)
    fun add(raw:String,authoredClue:String=""):Boolean {
        val word=studyWord(raw,english)
        if(word.length !in 2..40 || !word.all { it.isLetter() }) return false
        val list=entries()
        if(list.any { it.word==word }) return true
        if(list.size>=LEARNING_LIMIT) return false
        val clue=authoredClue.ifBlank { offlineStudyMeaning(word,english).orEmpty() }.take(300)
        write(list+LearningEntry(word,clue,due=studyToday()))
        return true
    }
    fun review(word:String,remembered:Boolean,today:Long=studyToday()) {
        write(entries().map { if(it.word==word)reviewEntry(it,remembered,today) else it })
    }
    fun remove(word:String) { write(entries().filterNot { it.word==word }) }
    private fun write(entries:List<LearningEntry>) { prefs.edit().putString(key,json.encodeToString(entries)).apply() }
}
