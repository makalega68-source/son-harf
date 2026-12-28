package com.sonharf.game

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class WeeklyPerformanceTest {
    private val now = Instant.parse("2026-12-27T10:00:00Z")
    private fun row(id: String, at: String?, win: String? = "me", first: String = "me", second: String? = "rival") =
        WeeklyMatchRow(id, first, second, win, at)

    @Test fun windowsAreNonOverlappingAndUseExactCompletionTime() {
        val recent = row("1", "2026-12-20T10:00:00Z")
        val report = weeklyModeReport(listOf(recent, recent, row("2", "2026-12-13T10:00:00Z", "rival"),
            row("3", "2026-12-27T10:00:00Z", null), row("4", "2026-12-27T10:00:01Z"),
            row("5", "2026-12-13T09:59:59Z")), "me", now, false)
        assertEquals(WeeklyPeriod(2, 1), report.current)
        assertEquals(WeeklyPeriod(1, 0), report.previous)
        assertEquals(50, report.current.winRate ?: -1)
        assertFalse(report.incomplete)
    }
    @Test fun foreignBotAndSamePlayerRowsNeverCount() {
        val at = "2026-12-27T09:00:00Z"
        val report = weeklyModeReport(listOf(row("a", at, first="other", second="another"),
            row("b", at, second=null), row("c", at, second="me"),
            row("d", at, first="opponent", second="me")), "me", now, false)
        assertEquals(WeeklyPeriod(1, 1), report.current)
        assertNull(report.previous.winRate)
    }
    @Test fun missingTimeOrCappedResultsAreNotTreatedAsComplete() {
        assertTrue(weeklyModeReport(listOf(row("1", null)), "me", now, false).incomplete)
        assertTrue(weeklyModeReport(emptyList(), "me", now, true).incomplete)
    }
    @Test fun serverArenaReportKeepsModesAndPeriodsSeparate() {
        val json="""{"modes":[{"format":"mind","current":{"matches":3,"wins":2},"previous":{"matches":2,"wins":1}},{"format":"clubs","current":{"matches":0,"wins":0},"previous":{"matches":1,"wins":1}}]}"""
        val report=kotlinx.serialization.json.Json.decodeFromString<ArenaPersonalReport>(json)
        assertEquals(listOf("mind","clubs"),report.modes.map { it.format })
        assertEquals(66,report.modes.first().current.winRate)
        assertEquals(50,report.modes.first().previous.winRate)
        assertNull(report.modes.last().current.winRate)
        assertEquals(100,report.modes.last().previous.winRate)
    }
    @Test fun winRateChangeRequiresCompleteNonEmptyPeriods() {
        assertEquals(25,weeklyRateChange(WeeklyModeReport(WeeklyPeriod(4,3),WeeklyPeriod(2,1),false)))
        assertNull(weeklyRateChange(WeeklyModeReport(WeeklyPeriod(4,3),WeeklyPeriod(0,0),false)))
        assertNull(weeklyRateChange(WeeklyModeReport(WeeklyPeriod(4,3),WeeklyPeriod(2,1),true)))
    }
}
