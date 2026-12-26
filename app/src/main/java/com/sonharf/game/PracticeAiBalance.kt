package com.sonharf.game

import android.content.Context

/** A small practice difficulty adjustment. Never affects the match result or ranked play. */
internal object PracticeAiBalance {
    private const val PREFS = "practice_ai_balance"
    private const val KEY = "ai_won_last"

    /** null until the first finished match. */
    @Volatile
    var aiWonLast: Boolean? = null
        private set

    fun restore(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        aiWonLast = if (prefs.contains(KEY)) prefs.getBoolean(KEY, false) else null
    }

    /** A draw keeps the previous adjustment. */
    fun record(context: Context, winnerOwner: Int?) {
        val aiWon = when (winnerOwner) {
            2 -> true
            1 -> false
            else -> return
        }
        aiWonLast = aiWon
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, aiWon).apply()
    }
}
