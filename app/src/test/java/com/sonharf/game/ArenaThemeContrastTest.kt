package com.sonharf.game

import org.junit.Assert.assertTrue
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
