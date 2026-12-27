package com.sonharf.game

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordSiegePracticeBoardContractTest {
    @Test fun `practice board uses exact cell taps with pannable close and fit modes`() {
        val board = projectFile("app/src/main/java/com/sonharf/game/WordSiegePracticeBoard.kt").readText()
        val screen = projectFile("app/src/main/java/com/sonharf/game/WordSiegePracticeScreen.kt").readText()

        assertTrue(board.contains("PracticeSiegeCellSize = 52.dp"))
        assertTrue(board.contains("WordSiegeBoardSpec.Size"))
        assertTrue(board.contains("detectWordSiegeBoardGestures"))
        assertTrue(board.contains("combinedClickable"))
        assertFalse(board.contains("WordSiegeBoardTapAction.TOGGLE_VIEWPORT"))
        assertFalse(board.contains("boardIndexAt"))
        assertFalse(board.contains("Çift dokun:"))
        assertTrue(board.contains("WordSiegeBoardTransform("))
        assertTrue(board.contains("clampWordSiegeSkinnedPan"))
        assertTrue(board.contains("clipToBounds"))
        assertTrue(board.contains("onGloballyPositioned"))
        assertTrue(board.contains("WordSiegeBoardAccessibility.BoardLetterPoint"))
        assertTrue(board.contains("WordSiegeBoardSpec.displayBonusLabel(activeZone, !SonHarfUiState.isEnglish)"))
        assertTrue(board.contains("PracticeZoneCrown"))
        assertTrue(board.contains("PracticeZoneReward"))
        assertTrue(board.contains("WordSiegeBoardAccessibility.RackPoint"))
        assertTrue(screen.contains("WordSiegePracticeBoard("))
        assertTrue(screen.contains("WordSiegePracticeRackTile("))
        assertFalse(screen.contains("transfer\""))
    }

    @Test fun `practice pending controls preserve rack indices`() {
        val screen = projectFile("app/src/main/java/com/sonharf/game/WordSiegePracticeScreen.kt").readText()
        assertTrue(screen.contains("val rackOrder = remember(state.playerRack, shuffleSeed)"))
        assertTrue(screen.contains("wordSiegeShuffledRackIndices"))
        assertTrue(screen.contains("wordSiegeUndoPendingPlacement"))
        assertTrue(screen.contains("placements.entries.firstOrNull { it.value == rackIndex }?.key"))
        assertTrue(screen.contains("wordSiegeValidationFeedback"))
        assertTrue(screen.contains("GERİ AL"))
        assertTrue(screen.contains("KARIŞTIR"))
    }

    @Test fun `new practice games deal from the canonical shuffled bag instead of fixed racks`() {
        val engine = projectFile("app/src/main/java/com/sonharf/game/WordSiegePracticeEngine.kt").readText()
        val spec = projectFile("app/src/main/java/com/sonharf/game/WordSiegeBoardSpec.kt").readText()
        assertTrue(engine.contains("WordSiegeBoardSpec.openingDeal(lang, random)"))
        assertTrue(spec.contains("val shuffled = shuffledBag(language, random)"))
        assertTrue(engine.contains("playerRack = shuffled.take(WordSiegeBoardSpec.RackSize)"))
        assertTrue(engine.contains("botRack = shuffled.drop(WordSiegeBoardSpec.RackSize).take(WordSiegeBoardSpec.RackSize)"))
        assertTrue(spec.contains("canonicalBag"))
        assertTrue(spec.contains("const val RackSize = 7"))
        assertTrue(spec.contains("shuffle(random)"))
        assertFalse(engine.contains("playerRack = if (english) \"PLANETS\" else \"KALEMTR\""))
    }

    private fun projectFile(path: String): File {
        val candidates = listOf(File(path), File("../$path"))
        val file = candidates.firstOrNull(File::exists)
        assertNotNull("Project path missing: $path", file)
        return requireNotNull(file)
    }
}
