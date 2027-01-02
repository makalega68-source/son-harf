package com.sonharf.game

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class HallScoreTest {
    private val rows=listOf(HallScore("A",900),HallScore("B",800),HallScore("C",680))
    @Test fun clearThirdEvenOnTie() {
        assertEquals(31L,podiumGap(rows,650))
        assertEquals(1L,podiumGap(rows,680))
    }
    @Test fun emptyAndZeroScoresAreNotWinners() {
        assertEquals(rows,rankedHallRows(rows+HallScore("Empty",0)))
        assertTrue(rankedHallRows(listOf(HallScore("No points",0),HallScore("Negative",-1))).isEmpty())
        assertEquals(rows,rankedHallRows(rows+HallScore("Fourth",10)))
    }
    @Test fun neverInventGoals() {
        assertNull(podiumGap(rows.take(2),10))
        assertNull(podiumGap(rows,720))
        assertNull(podiumGap(rows.map{it.copy(mine=it.score==680L)},680))
    }
    @Test fun clubsFirstAndUnavailablePanelStillVisible() {
        val file = listOf(File("src/main/java/com/sonharf/game/HomeLobby.kt"), File("app/src/main/java/com/sonharf/game/HomeLobby.kt")).first { it.isFile }
        val source = file.readText()
        val clubs = source.indexOf("HallRankingSection(sh(\"En iyi 3 kulüp\"")
        val people = source.indexOf("HallRankingSection(sh(\"En iyi 3 oyuncu\"")
        assertTrue(clubs >= 0 && people > clubs)
        assertTrue(source.contains("backend.getClubDirectory(3)"))
        assertTrue(source.contains("backend.getWeeklyTopV210(3)"))
        assertFalse(source.contains("if(loading || people!=null || teams!=null) WeeklyHallPanel"))
    }
}
