package com.sonharf.game

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InGameMascotLayoutTest {
    private fun src(name: String) = File("src/main/java/com/sonharf/game/$name").readText()

    /** Son Harf target sizes as PremierArena picks them (veryCompact, compact, normal, tall). */
    private val targets = listOf(86f, 100f, 116f, 128f)

    @Test fun sonHarfMascotIsSmallAndNeverReachesTheTargetLetter() {
        // Phone widths from small to large (dp), minus the arena's 48 dp of horizontal padding.
        for (screenWidth in listOf(280f, 320f, 360f, 393f, 412f, 480f, 600f, 840f)) {
            for (height in listOf(540f, 640f, 740f, 900f)) {
                for (target in targets) {
                    val row = screenWidth - 48f
                    val size = InGameMascotLayout.sonHarfSizeDp(row, height, target)
                    assertTrue("too big at $screenWidth x $height", size <= 58f)
                    if (size == 0f) continue
                    assertTrue(size >= InGameMascotLayout.MIN_SIZE_DP)
                    // Slot edge (gap from the row edge) must stay a gap away from the letter tile.
                    val slotInner = InGameMascotLayout.GAP_DP + size
                    val letterEdge = (row - target) / 2f
                    assertTrue("overlaps letter at $screenWidth/$target", slotInner + InGameMascotLayout.GAP_DP <= letterEdge + 0.001f)
                }
            }
        }
    }

    @Test fun sonHarfMascotShrinksOnShortScreensAndHidesWhenThereIsNoRoom() {
        assertEquals(44f, InGameMascotLayout.sonHarfSizeDp(312f, 560f, 86f))
        assertEquals(52f, InGameMascotLayout.sonHarfSizeDp(364f, 760f, 116f))
        // Old fixed sizes were 64-94 dp; the new default is always smaller.
        assertTrue(InGameMascotLayout.sonHarfSizeDp(800f, 1000f, 128f) < 64f)
        // A very narrow row cannot fit even the smallest mascot: it stays hidden instead of overlapping.
        assertEquals(0f, InGameMascotLayout.sonHarfSizeDp(150f, 700f, 100f))
    }

    @Test fun dragPicksASideOnlyAfterAClearMove() {
        val t = 60f
        assertEquals(InGameMascotSide.RIGHT, InGameMascotLayout.sideAfterDrag(InGameMascotSide.RIGHT, -30f, t))
        assertEquals(InGameMascotSide.LEFT, InGameMascotLayout.sideAfterDrag(InGameMascotSide.RIGHT, -61f, t))
        assertEquals(InGameMascotSide.RIGHT, InGameMascotLayout.sideAfterDrag(InGameMascotSide.LEFT, 90f, t))
        assertEquals(InGameMascotSide.LEFT, InGameMascotLayout.sideAfterDrag(InGameMascotSide.LEFT, 10f, t))
    }

    @Test fun boardDropsSnapToTheNearestCornerAndHomeComesFirst() {
        assertEquals(InGameMascotCorner.TOP_LEFT, InGameMascotLayout.nearestCorner(.2f, .3f))
        assertEquals(InGameMascotCorner.TOP_RIGHT, InGameMascotLayout.nearestCorner(.9f, .1f))
        assertEquals(InGameMascotCorner.BOTTOM_RIGHT, InGameMascotLayout.nearestCorner(.6f, .7f))
        assertEquals(InGameMascotCorner.BOTTOM_LEFT, InGameMascotLayout.nearestCorner(.1f, .95f))
        for (home in InGameMascotCorner.entries) {
            val perches = InGameMascotLayout.cornerPerches(home)
            assertEquals(home, perches.first())
            assertEquals(4, perches.toSet().size)
        }
    }

    @Test fun everyMatchScreenHonoursTheSettings() {
        for (screen in listOf("PremierWordDuelScreen.kt", "WordSiegePanMatch.kt", "WordSiegePracticeBoard.kt", "KelimeAtolyesiScreen.kt")) {
            val source = src(screen)
            assertTrue(screen, source.contains("InGameMascotSettings.hidden("))
            assertTrue(screen, source.contains("InGameMascotSettings.version"))
        }
        for (screen in listOf("WordSiegePanMatch.kt", "WordSiegePracticeBoard.kt")) {
            val source = src(screen)
            assertTrue(screen, source.contains("if (!mascotHidden) WordSiegeMascotCompanion("))
            assertTrue(screen, source.contains("mascotSize = WordSiegeInGameMascotSize"))
            assertTrue(screen, source.contains("takeIf { it.kind == WordSiegeMascotVisitKind.ANSWER }"))
            assertTrue(screen, source.contains("InGameMascotSettings.setCorner("))
            assertFalse(screen, source.contains("mascotSize = 76.dp"))
        }
        assertTrue(src("PremierWordDuelScreen.kt").contains("InGameMascotSettings.setSide("))
    }

    @Test fun settingsCanHideAndBringBackTheMascot() {
        val settings = src("MainSettingsVipScreen.kt")
        assertTrue(settings.contains("OYUN İÇİ MASKOT"))
        assertTrue(settings.contains("Oyunda maskotu göster"))
        assertTrue(settings.contains("InGameMascotSettings.setHidden(context, !it)"))
        assertTrue(settings.contains("InGameMascotSettings.setSide(context, it)"))
        // Touch targets for the side choice stay at least 48 dp tall.
        assertTrue(settings.contains("heightIn(min = 48.dp)"))
    }

    @Test fun safeSpotModeKeepsTheMascotHome() {
        val companion = src("WordSiegeMascotCompanion.kt")
        assertTrue(companion.contains("onDropSpot: ((dropped: Offset, dragDelta: Offset) -> Unit)? = null"))
        assertTrue(companion.contains("if (currentAnchors.size > 1 && !safeSpots)"))
        assertTrue(companion.contains("delay(SAFE_SPOT_RETURN_MILLIS)"))
    }
}
