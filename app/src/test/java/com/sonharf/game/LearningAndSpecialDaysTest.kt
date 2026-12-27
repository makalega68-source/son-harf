package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LearningAndSpecialDaysTest {
 @Test fun offlineCluesAreAvailableInBothLanguages() {
  for(english in listOf(true,false)) {
   val words=offlineStudyWords(english)
   assertEquals(240,words.size)
   assertEquals(240,words.map{it.word}.distinct().size)
   assertTrue(words.all{it.clue.isNotBlank()})
  }
  assertEquals("İşitme organı",offlineStudyMeaning("kulak",false))
  assertEquals("A pet that purrs",offlineStudyMeaning("cat",true))
  assertEquals("İ",studyWord("i",false))
 }
 @Test fun reviewScheduleDoesNotPenalizeAbsence() {
  var entry=LearningEntry("KALEM",due=100L)
  listOf(1L,3L,7L,14L,30L,30L).forEach { interval->
   entry=reviewEntry(entry,true,100L)
   assertEquals(100L+interval,entry.due)
  }
  assertEquals(LearningEntry("KALEM",stage=0,due=250L),reviewEntry(entry,false,250L))
 }
 @Test fun dateWindowsCrossNewYearAndUseIndependentProgress() {
  val day=LocalDate.parse("2026-12-31")
  val window=specialDayWindows(day).first()
  assertEquals("new_year",window.event.id)
  assertTrue(window.active(day))
  assertTrue(window.active(LocalDate.parse("2027-01-02")))
  assertFalse(window.active(LocalDate.parse("2027-01-03")))
  assertEquals("alice:2027-01-01:false:special:new_year",specialEventProgressKey("alice",false,window))
  assertNotEquals(specialEventProgressKey("alice",false,window),specialEventProgressKey("bob",false,window))
  assertTrue(specialDayCatalog.all { e->listOf(false,true).all{lang->e.words(lang).let { it.size==5 && it.map{w->w.word}.distinct().size==5 && it.all{w->w.clue.isNotBlank()} }} })
 }
}
