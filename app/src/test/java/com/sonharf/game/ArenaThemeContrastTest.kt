package com.sonharf.game

import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import androidx.compose.ui.graphics.toArgb
import org.junit.Test
import kotlin.math.pow

class ArenaThemeContrastTest {
    private fun luminance(rgb: Int): Double {
        fun linear(v: Int): Double {
            val n = v / 255.0
            return if (n <= .04045) n / 12.92 else ((n + .055) / 1.055).pow(2.4)
        }
        return .2126 * linear(rgb shr 16 and 255) + .7152 * linear(rgb shr 8 and 255) + .0722 * linear(rgb and 255)
    }
    private fun contrast(a: Int, b: Int): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (maxOf(x,y) + .05) / (minOf(x,y) + .05)
    }
    @Test fun defaultKeyboardFollowsDarkPetrolAndWalnutWhilePaidArtworkRemainsAvailable() {
        val black = defaultGameKeyboardPalette(black = true, petrol = false, walnut = false)
        val petrol = defaultGameKeyboardPalette(black = false, petrol = true, walnut = false)
        val walnut = defaultGameKeyboardPalette(black = false, petrol = false, walnut = true)
        val classic = defaultGameKeyboardPalette(black = false, petrol = false, walnut = false)
        assertEquals(4, listOf(black, petrol, walnut, classic).map { it.background }.distinct().size)
        assertEquals(0xFF151A21.toInt(), black.background.toArgb())
        assertEquals(0xFF0E3E4A.toInt(), petrol.background.toArgb())
        assertEquals(0xFFEADCC0.toInt(), walnut.background.toArgb())
        for (palette in listOf(black, petrol, walnut, classic)) {
            assertTrue(contrast(palette.key.toArgb(), palette.text.toArgb()) >= 4.5)
            assertTrue(contrast(palette.keyAlt.toArgb(), palette.text.toArgb()) >= 4.5)
        }
        for (palette in listOf(black, petrol, walnut, classic)) {
            assertTrue(contrast(palette.action.toArgb(), palette.actionText.toArgb()) >= 4.5)
        }
        for (id in listOf("keyboard_crystal", "keyboard_obsidian", "keyboard_midnight", "keyboard_black_gold", "keyboard_premium_white")) {
            assertTrue("Purchased skin lost its art: $id", SonHarfCosmetics.keyboardPaletteFor(id).keyImage != null)
        }
    }

    @Test fun archivedPalettesRetainHighContrastAcrossSurfacesAndKeyboards() {
        for (id in listOf("theme_aurora", "theme_neon", "theme_monster_blue")) {
            val palette = requireNotNull(archivedGamePalette(id))
            for (surface in listOf(palette.ground, palette.surface, palette.raised, palette.elevated)) {
                assertTrue("$id body", contrast(surface.toArgb(), palette.ink.toArgb()) >= 4.5)
                assertTrue("$id muted", contrast(surface.toArgb(), palette.muted.toArgb()) >= 4.5)
            }
            val keyboard = palette.keyboard()
            assertTrue(contrast(keyboard.key.toArgb(), keyboard.text.toArgb()) >= 4.5)
            assertTrue(contrast(keyboard.keyAlt.toArgb(), keyboard.text.toArgb()) >= 4.5)
            assertTrue(contrast(keyboard.action.toArgb(), keyboard.actionText.toArgb()) >= 4.5)
        }
        assertTrue("theme_midnight" in BlackGameThemeIds)
        assertEquals(7, SupportedOwnedGameThemeIds.size)
    }

    @Test fun boardInlaysAndArenaTextAreReadable() {
        val pairs = listOf(
            0x235C58 to 0xFFE9BD, 0x174644 to 0xFFE9BD,
            0x705124 to 0xFFE9BD, 0x65401F to 0xFFE9BD, 0x36475D to 0xFFE9BD,
            0x232A33 to 0xFFD98B, 0x175B6B to 0xFFD98B,
            0xF3E8D2 to 0x79531C, 0xF3F6F9 to 0x79531C,
            0x175B6B to 0xC1DCE0, 0xE6ECF2 to 0x526477,
            0xF3E8D2 to 0x16673F, 0xF3E8D2 to 0x9F302B
        )
        pairs.forEach { (surface,ink) ->
            assertTrue("Insufficient contrast: ${surface.toString(16)}/${ink.toString(16)}", contrast(surface,ink) >= 4.5)
        }
    }
}
