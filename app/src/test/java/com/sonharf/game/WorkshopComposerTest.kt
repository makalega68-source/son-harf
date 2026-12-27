package com.sonharf.game
import org.junit.Assert.*
import org.junit.Test
class WorkshopComposerTest {
 @Test fun paceHandlesHiddenInvalidAndExtremeCounts() {
  assertEquals(.5f, workshopPaceShare(7, null), .001f)
  assertEquals(.5f, workshopPaceShare(7, -1), .001f)
  assertEquals(.5f, workshopPaceShare(0, 0), .001f)
  assertEquals(.75f, workshopPaceShare(3, 1), .001f)
  assertEquals(0f, workshopPaceShare(-2, 1), .001f)
  assertEquals(.5f, workshopPaceShare(Int.MAX_VALUE, Int.MAX_VALUE), .001f)
 }
 @Test fun repeatedLettersConsumeSeparateCopiesAndReturnOneOnRemoval() {
  assertEquals(setOf(0, 2), workshopUsedSlots("elemkir", "EE", "tr"))
  assertEquals("E", workshopRemoveLetter("EE", 0))
  assertEquals(setOf(0), workshopUsedSlots("elemkir", workshopRemoveLetter("EE", 0), "tr"))
 }
 @Test fun exactDuplicateSlotSurvivesSelectionAndShuffle() {
  val rack="elemkir"
  assertEquals(listOf(2), workshopSelectionFor(rack,"E",listOf(2),"tr"))
  assertEquals(listOf(2,0), workshopSelectionFor(rack,"EE",listOf(2,0),"tr"))
  assertEquals("EE",workshopSelectionWord(rack,listOf(2,0),"tr"))
  assertEquals("E",workshopSelectionWord(rack,listOf(0),"tr"))
  assertEquals(listOf(0),workshopSelectionFor(rack,"E",listOf(0),"tr"))
  assertEquals(emptyList<Int>(),workshopSelectionFor(rack,"",listOf(2,0),"tr"))
  assertEquals("İI", workshopSelectionWord("iıabcdef",listOf(0,1),"tr"))
 }
 @Test fun anySelectedPositionCanBeRemovedWithoutReorderingOthers() {
  assertEquals("KLEM", workshopRemoveLetter("KALEM", 1))
  assertEquals("KALEM", workshopRemoveLetter("KALEM", -1))
 }
 @Test fun canonicalSpellingIsSharedAndMalformedDuelWordsStayLocal() {
  assertEquals("kar", CircuitRules.normalize("KÂR", "tr"))
  assertEquals("word_already_used", premierLocalRejection("KÂR", "K", listOf("kar"), "tr"))
  assertEquals("invalid_characters", premierLocalRejection("KA1", "K", emptyList(), "tr"))
  assertEquals("invalid_length", premierLocalRejection("A".repeat(31), "A", emptyList(), "tr"))
 }
}
