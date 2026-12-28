package com.sonharf.game

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class LobbyStageThemeTest {
    @Test fun sevenThemesHaveDistinctHighContrastBrandStages() {
        val palettes=listOf(
            lobbyStageColors(null,false),
            lobbyStageColors(null,true),
            lobbyStageColors("theme_black",false),
            lobbyStageColors(WALNUT_IVORY_THEME_ID,false),
            lobbyStageColors("theme_neon",false),
            lobbyStageColors("theme_aurora",false),
            lobbyStageColors("theme_monster_blue",false),
        )
        assertEquals(7,palettes.map { it.sky }.toSet().size)
        assertEquals(7,palettes.map { it.nav }.toSet().size)
        for (p in palettes) {
            for (surface in listOf(p.sky,p.band,p.nav,p.chip)) {
                val ratio=(Color.White.luminance()+0.05f)/(surface.luminance()+0.05f)
                assertTrue("White text ratio $ratio on $surface", ratio>=4.5f)
            }
        }
        assertEquals(lobbyStageColors("theme_black",false),lobbyStageColors("theme_midnight",false))
    }
}
