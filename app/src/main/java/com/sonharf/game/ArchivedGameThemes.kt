package com.sonharf.game

import androidx.compose.ui.graphics.Color

/** The archived products were never revoked from inventory. Their restored palettes are cosmetic
 * only. Midnight is the historical name of the Black Theme, not a fourth distinct dark palette. */
internal val BlackGameThemeIds = setOf("theme_black", "theme_dark_arena", "theme_midnight")
internal val SupportedOwnedGameThemeIds = BlackGameThemeIds + setOf(
    WALNUT_IVORY_THEME_ID, "theme_aurora", "theme_neon", "theme_monster_blue",
)

internal data class ArchivedGamePalette(
    val dark: Boolean,
    val ground: Color,
    val surface: Color,
    val raised: Color,
    val elevated: Color,
    val ink: Color,
    val muted: Color,
    val edge: Color,
    val accent: Color,
) {
    fun keyboard() = WordKeyboardPalette(
        background = ground, key = surface, keyAlt = raised, text = ink,
        action = Color(0xFF236F37), actionText = Color.White,
        border = edge, secondaryBorder = accent,
    )
}

private val Aurora = ArchivedGamePalette(true,
    Color(0xFF101D2A), Color(0xFF183447), Color(0xFF234659), Color(0xFF2E5060),
    Color(0xFFF0FAF8), Color(0xFFC1DBD9), Color(0xFF56868C), Color(0xFF92D9C8))
private val Neon = ArchivedGamePalette(true,
    Color(0xFF171226), Color(0xFF29203D), Color(0xFF372C50), Color(0xFF41365B),
    Color(0xFFF9F2FF), Color(0xFFD5C6E9), Color(0xFF79639D), Color(0xFFE9B8FA))
private val BlueWhite = ArchivedGamePalette(false,
    Color(0xFFE4EFF9), Color(0xFFF9FCFF), Color(0xFFD8E8F5), Color(0xFFC9DEEF),
    Color(0xFF17354D), Color(0xFF405E76), Color(0xFF8DAFC8), Color(0xFF225F9B))

internal fun archivedGamePalette(id: String?): ArchivedGamePalette? = when (id) {
    "theme_aurora" -> Aurora
    "theme_neon" -> Neon
    "theme_monster_blue" -> BlueWhite
    else -> null
}
