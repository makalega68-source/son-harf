package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class SiegeTileProjectionTest {
    @Test fun raisedBlockFitsInsideItsUnchangedTouchTargetAtEveryBoardAndRackSize() {
        for (side in listOf(12f, 24f, 48f, 64f, 128f, 240f)) {
            val projection = DuelProjection().apply { pose(side, SiegeTilePose.Pitch, SiegeTilePose.Yaw) }
            val points = FloatArray(8)
            for (depth in listOf(SiegeTilePose.Back, 0f, SiegeTilePose.Front)) {
                projection.plane(depth, points)
                assertTrue(points.all { it.isFinite() && it in 0f..side })
            }
        }
    }

    @Test fun frontAndBackRemainSeparatedWhenTheBoardIsZoomedOut() {
        val projection = DuelProjection().apply { pose(24f, SiegeTilePose.Pitch, SiegeTilePose.Yaw) }
        val front = FloatArray(8); val back = FloatArray(8)
        projection.plane(SiegeTilePose.Front, front)
        projection.plane(SiegeTilePose.Back, back)
        assertTrue((0..3).any { kotlin.math.abs(front[it * 2 + 1] - back[it * 2 + 1]) > 24f * .08f })
        assertTrue(front[0] < front[2] && front[1] < front[7])
    }
}
