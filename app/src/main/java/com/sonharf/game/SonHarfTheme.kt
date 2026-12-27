package com.sonharf.game

import androidx.compose.ui.graphics.Color

/**
 * KELİME TAHTI Higgsfield premium palette: graphite ground, ivory text, champagne-gold detail.
 * In gameplay green only ever means the player and red only ever means the rival.
 * Older semantic names stay as aliases so every screen resolves from this one source.
 */
internal object KelimeKusatmasiPalette {
    private val archived get() = archivedGamePalette(SonHarfCosmetics.activeThemeId)
    val MonsterBlack: Color get() = archived?.ground ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF101419) else if (SonHarfCosmetics.petrolMenus) Color(0xFF0E3E4A) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEFE3CC) else Color(0xFFE6ECF2)
    val MonsterSurface: Color get() = archived?.surface ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1C222A) else if (SonHarfCosmetics.petrolMenus) Color(0xFF135463) else if (SonHarfCosmetics.walnutTheme) Color(0xFFFAF3E3) else Color(0xFFFFFFFF)
    val MonsterSurface2: Color get() = archived?.raised ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF232A33) else if (SonHarfCosmetics.petrolMenus) Color(0xFF175B6B) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF3E8D2) else Color(0xFFF3F6F9)
    val MonsterSurface3: Color get() = archived?.elevated ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF28303A) else if (SonHarfCosmetics.petrolMenus) Color(0xFF1B6273) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEADCC0) else Color(0xFFEAF0F5)
    val MonsterLime = Color(0xFF3E9F4D)
    val MonsterRed = Color(0xFFD0514A)
    val MonsterPink = Color(0xFFE0A82E)
    val MonsterOrange = Color(0xFFE0A82E)
    val MonsterText: Color get() = archived?.ink ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFEEF2F6) else if (SonHarfCosmetics.petrolMenus) Color(0xFFF2F8F9) else if (SonHarfCosmetics.walnutTheme) Color(0xFF3A2417) else Color(0xFF243142)
    val MonsterMuted: Color get() = archived?.muted ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFA3AFBD) else if (SonHarfCosmetics.petrolMenus) Color(0xFFC1DCE0) else if (SonHarfCosmetics.walnutTheme) Color(0xFF66523D) else Color(0xFF526477)
    val MonsterBorder: Color get() = archived?.edge ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF313A46) else if (SonHarfCosmetics.petrolMenus) Color(0xFF2A7486) else if (SonHarfCosmetics.walnutTheme) Color(0xFFCDB58E) else Color(0xFFD2DBE5)

    val Ivory = Color(0xFFFFFFFF)
    val Champagne = Color(0xFFE0A82E)
    val PlayerGreen = Color(0xFF3E9F4D)
    val PlayerGreenLight = Color(0xFF52B360)
    val RivalRed = Color(0xFFD0514A)
    val Muted = Color(0xFF9AA7B5)
    val Disabled = Color(0xFFB5C0CC)
    val InkOnIvory = Color(0xFF243142)

    // Compatibility aliases for screens that still reference the previous palette names.
    val RoyalBlue: Color get() = MonsterLime
    val DeepBlue: Color get() = MonsterText
    val Turquoise: Color get() = MonsterLime
    val Orange: Color get() = MonsterOrange
    val Sky: Color get() = MonsterSurface2
    val OffWhite: Color get() = MonsterBlack
    val Slate: Color get() = MonsterMuted
    val PaleMint: Color get() = MonsterSurface2
    val SoftIndigo: Color get() = MonsterPink
    val SageGreen: Color get() = MonsterLime
    val SoftBlue: Color get() = MonsterPink
    val LightBeige: Color get() = MonsterSurface2
    val Lavender: Color get() = MonsterPink
    val SlateBlue: Color get() = MonsterMuted
    val WarmAccent: Color get() = MonsterOrange
}

/**
 * Application-wide KELİME TAHTI visual system.
 *
 * Graphite foundation with ivory text and champagne-gold lines. Gameplay, navigation, backend,
 * scoring and authorization are untouched; only visible colors resolve from here. The purchased
 * Black Theme deepens the ground to near-black.
 */
internal object SonHarfTheme {
    internal val archived get() = archivedGamePalette(SonHarfCosmetics.activeThemeId)
    private val alternateDark: Boolean get() = SonHarfCosmetics.darkArenaTheme || SonHarfCosmetics.petrolMenus

    // Light board-game UI (theme D): light ground, dark text, green actions.
    val IsDark: Boolean get() = alternateDark

    // Foundation layers.
    val Background: Color get() = KelimeKusatmasiPalette.MonsterBlack
    val Surface: Color get() = KelimeKusatmasiPalette.MonsterSurface
    val SurfaceSecondary: Color get() = KelimeKusatmasiPalette.MonsterSurface2
    val SurfaceElevated: Color get() = KelimeKusatmasiPalette.MonsterSurface3
    val NavigationSurface: Color get() = archived?.surface ?: if (SonHarfCosmetics.petrolMenus) Color(0xFF135463) else if (alternateDark) Color(0xFF1C222A) else if (SonHarfCosmetics.walnutTheme) Color(0xFFFAF3E3) else Color(0xFFFFFFFF)
    val ModalSurface: Color get() = archived?.surface ?: if (SonHarfCosmetics.petrolMenus) Color(0xFF135463) else if (alternateDark) Color(0xFF1C222A) else if (SonHarfCosmetics.walnutTheme) Color(0xFFFAF3E3) else Color(0xFFFFFFFF)

    // Gameplay layers: graphite field, ivory letter tiles.
    val GameSurface: Color get() = archived?.ground ?: if (SonHarfCosmetics.petrolMenus) Color(0xFF0E3E4A) else if (alternateDark) Color(0xFF101419) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEFE3CC) else Color(0xFFE6ECF2)
    val GameTile: Color get() = Color(0xFFF7E3A6)
    val GameTileBorder: Color get() = Color(0xFFC9A560)

    // Accent family: player green for actions, champagne gold for detail and prestige.
    val Primary: Color get() = KelimeKusatmasiPalette.MonsterLime
    val PrimarySoft: Color get() = if (SonHarfCosmetics.petrolMenus) Color(0xFF1D5345) else if (alternateDark) Color(0xFF213D2C) else Color(0xFFE1F2E3)
    val SoftBlue: Color get() = KelimeKusatmasiPalette.Champagne
    val Turquoise: Color get() = KelimeKusatmasiPalette.PlayerGreenLight
    val ActionOrange: Color get() = KelimeKusatmasiPalette.MonsterOrange
    val Lavender: Color get() = KelimeKusatmasiPalette.MonsterPink
    val Sand: Color get() = Color(0xFFF7E3A6)

    // Text and dividers.
    val TextPrimary: Color get() = KelimeKusatmasiPalette.MonsterText
    val TextSecondary: Color get() = KelimeKusatmasiPalette.MonsterMuted
    val Border: Color get() = KelimeKusatmasiPalette.MonsterBorder

    // Semantic states.
    val Success: Color get() = KelimeKusatmasiPalette.PlayerGreen
    val SuccessSoft: Color get() = PrimarySoft
    val Error: Color get() = KelimeKusatmasiPalette.RivalRed
    val Warning: Color get() = KelimeKusatmasiPalette.Champagne
    val DisabledBackground: Color get() = archived?.elevated ?: if (SonHarfCosmetics.petrolMenus) Color(0xFF1B6273) else if (alternateDark) Color(0xFF28303A) else Color(0xFFE3E9EF)
    val DisabledContent: Color get() = archived?.muted ?: if (SonHarfCosmetics.petrolMenus) Color(0xFF8DB0B8) else if (alternateDark) Color(0xFF87939F) else Color(0xFF657483)

    val OnPrimary: Color get() = KelimeKusatmasiPalette.Ivory
    val OnSecondary: Color get() = KelimeKusatmasiPalette.Ivory
    val OnTertiary: Color get() = KelimeKusatmasiPalette.Ivory
    val OnGold: Color get() = KelimeKusatmasiPalette.InkOnIvory

    // Graphite hero with a faint emerald cast; ivory text sits on it.
    val HeroStart: Color get() = archived?.raised ?: if (SonHarfCosmetics.petrolMenus) Color(0xFF175B6B) else if (alternateDark) Color(0xFF222932) else if (SonHarfCosmetics.walnutTheme) Color(0xFFFAF3E3) else Color(0xFFFFFFFF)
    val HeroMiddle: Color get() = archived?.surface ?: if (SonHarfCosmetics.petrolMenus) Color(0xFF135463) else if (alternateDark) Color(0xFF1C222A) else Color(0xFFF5F8FB)
    val HeroEnd: Color get() = archived?.ground ?: if (SonHarfCosmetics.petrolMenus) Color(0xFF10434F) else if (alternateDark) Color(0xFF161B21) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEADCC0) else Color(0xFFEAF0F5)

    // Compatibility naming used by existing hero/game cards.
    val Forest: Color get() = KelimeKusatmasiPalette.PlayerGreen
    val ForestDeep: Color get() = Color(0xFF2C3E55)

    // Premium prestige is champagne gold.
    val PremiumGold: Color get() = KelimeKusatmasiPalette.Champagne
    val PremiumGoldLight: Color get() = Color(0xFFF2C14E)

    val PrimaryBlue: Color get() = Primary
    val PrimaryBlueSoft: Color get() = PrimarySoft
    val SecondaryAccent: Color get() = Turquoise
    val Purple: Color get() = Lavender
}
