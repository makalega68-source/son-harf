package com.sonharf.game

import android.content.Context

/** Device-local; separate practice/AI histories per language, retained after closing the screen. */
internal object WorkshopRackHistory {
    private const val PREFS = "workshop_rack_history_v1"
    private fun key(language: String, mode: String) = "$language/$mode"

    fun read(context: Context, language: String, mode: String): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(key(language, mode), "").orEmpty().split(',')
            .filter { it.length == 7 }.takeLast(WorkshopRackQuality.HISTORY_LIMIT)

    fun record(context: Context, language: String, mode: String, rack: String) {
        val history = WorkshopRackQuality.remember(read(context, language, mode), rack)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(key(language, mode), history.joinToString(",")).apply()
    }
}
