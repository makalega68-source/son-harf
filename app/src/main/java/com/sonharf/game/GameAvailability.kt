package com.sonharf.game

/** One switch per launch surface. Unknown room and notification keys stay closed. */
internal object GameAvailability {
    const val wordSiege = true
    const val wordWorkshop = true
    const val wordHunt = true
    const val dailyPuzzles = true

    fun isAvailable(mode: String): Boolean = when (mode) {
        "son_harf", "last_letter", "normal", "expert" -> true
        "siege", "series", "classic", "word_siege" -> wordSiege
        "atelier", "workshop", "word_workshop" -> wordWorkshop
        "daily_cipher", "word_hunt", "hunt" -> wordHunt
        else -> false
    }
}
