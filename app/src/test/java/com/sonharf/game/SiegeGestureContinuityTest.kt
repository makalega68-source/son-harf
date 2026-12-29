package com.sonharf.game

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.*
import org.junit.Test

class SiegeGestureContinuityTest {
    @Test fun cameraNeverOverridesPanPinchOrTileDrag() {
        val close=WordSiegeBoardViewportMode.CLOSE
        assertTrue(siegeCanFollowMove(close,false,null,null))
        assertFalse(siegeCanFollowMove(WordSiegeBoardViewportMode.FIT,false,null,null))
        assertFalse(siegeCanFollowMove(close,true,null,null))
        assertFalse(siegeCanFollowMove(close,false,0,null))
        assertFalse(siegeCanFollowMove(close,false,2,224))
    }

    @Test fun fractionalDensityKeepsLastPixelAndAllTileCentersInside() {
        for ((raw,pitch) in listOf(136.5f to 137f,126.75f to 127f,143f to 143f,139.1f to 139f)) {
            val cell=siegeCellPixels(raw)
            assertEquals(pitch,cell,0f)
            for (scale in listOf(.36f,.81f,1.35f)) {
                val side=pitch*15*scale
                val origin=Offset(-43f,-127f)
                val t=WordSiegeBoardTransform(scale,origin,side,side)
                for(i in 0..224) {
                    val center=wordSiegeCellCenterInViewport(i,t,cell)
                    assertEquals(i,wordSiegeBoardIndexAt(center,t,cell))
                }
                assertEquals(224,wordSiegeBoardIndexAt(origin+Offset(side-.5f,side-.5f),t,cell))
                assertNull(wordSiegeBoardIndexAt(origin+Offset(side+.5f,side-.5f),t,cell))
            }
        }
    }
}
