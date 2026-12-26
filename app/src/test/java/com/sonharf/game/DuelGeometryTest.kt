package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class DuelGeometryTest {
    @Test fun projectedPlanesUseTheComputedTransform() {
        // Check the compiled calls, including Kotlin implicit receivers, without a running emulator.
        val bytecode = checkNotNull(javaClass.getResourceAsStream("/com/sonharf/game/DiePainter.class"))
            .use { it.readBytes().toString(Charsets.ISO_8859_1) }
        assertTrue(bytecode.contains("setPolyToPoly"))
        assertTrue(bytecode.contains("concat"))
        assertFalse(bytecode.contains("getMatrix"))
    }

    @Test fun tiltedTileHasDepthAndConsistentWinding() {
        val cube = DuelProjection()
        val front = FloatArray(8)
        val back = FloatArray(8)
        for (side in listOf(12f, 90f, 315f)) {
            for (pitch in listOf(11f, 17f, 25f, 42f)) for (yaw in listOf(-17f, -8f, 8f, 29f)) {
                cube.pose(side, pitch, yaw)
                cube.plane(.15f, front)
                cube.plane(-.165f, back)
                assertTrue(front.indices.any { kotlin.math.abs(front[it] - back[it]) > .012f * side })
                for (plane in listOf(front, back)) {
                    assertTrue(plane.all { it.isFinite() && it in (-.10f * side)..(1.10f * side) })
                    for (i in 0..3) {
                        val a = i * 2
                        val b = ((i + 1) % 4) * 2
                        val c = ((i + 2) % 4) * 2
                        assertTrue((plane[b] - plane[a]) * (plane[c+1] - plane[a+1]) >
                            (plane[c] - plane[a]) * (plane[b+1] - plane[a+1]))
                    }
                }
            }
        }
    }

    @Test fun allLettersFitIncludingTheLastLink() {
        for (n in 1..30) for (width in listOf(155f, 213f, 260f, 300f, 350f, 700f)) {
            for (height in listOf(36f, 39f, 46f, 52f)) {
                val rack = duelRackLayout(n, width, height, 38f)
                assertTrue(rack.columns * rack.rows >= n)
                assertTrue(rack.rows in 1..2)
                assertTrue(rack.columns * rack.edge + (rack.columns-1) * rack.gap <= width + .01f)
                assertTrue(rack.rows * rack.edge + (rack.rows-1) * rack.gap <= height + .01f)
                assertTrue(rack.edge > 0f)
            }
        }
        assertEquals(2, duelRackLayout(30, 260f, 36f, 35f).rows)
        assertEquals(1, duelRackLayout(8, 260f, 36f, 35f).rows)
    }

    @Test fun noGhostPointsOnRestoreRetriesOrOutOfOrderResponses() {
        val gain = confirmedDuelGain(2, 3, 17, 0)
        assertEquals(17, gain.pointsFor(3, 3, true))
        assertEquals(0, gain.pointsFor(3, 2, true))
        assertEquals(0, gain.pointsFor(3, 3, false))
        assertEquals(0, gain.pointsFor(4, 4, true))
        assertEquals(0, confirmedDuelGain(2, 2, 10, 0).pointsFor(2, 2, true))
        assertEquals(13, confirmedDuelGain(7, 8, 0, 13).pointsFor(8, 8, false))
        assertNull(confirmedDuelGain(1, 3, 7, 12))
        assertNull(confirmedDuelGain(1, 2, -1, 0))
        assertNull(confirmedDuelGain(1, 2, 1, 7))
    }
}
