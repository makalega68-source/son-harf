package com.sonharf.game

/** All three game rooms are open. Entitlements and tournament hours are checked inside each game. */
internal object GameAvailability {
    const val wordSiege = true
    const val wordWorkshop = true
    const val dailyPuzzles = false

    fun isAvailable(mode: String): Boolean = when (mode) {
        "son_harf", "last_letter", "normal", "expert" -> true
        "siege", "series", "classic", "word_siege" -> wordSiege
        "atelier", "workshop", "word_workshop" -> wordWorkshop
        else -> false
    }
}
