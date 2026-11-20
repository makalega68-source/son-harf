package com.sonharf.game

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Which side of the Son Harf target letter the in-game mascot sits on. */
internal enum class InGameMascotSide { RIGHT, LEFT }

/** Corners of a board viewport, as fractions of its width and height. */
internal enum class InGameMascotCorner(val x: Float, val y: Float) {
    TOP_LEFT(0f, 0f),
    TOP_RIGHT(1f, 0f),
    BOTTOM_RIGHT(1f, 1f),
    BOTTOM_LEFT(0f, 1f),
}

/**
 * The player's in-game mascot choices: shown or hidden during matches, and which safe spot it
 * keeps. Saved on the phone and used by every match screen; menus and the home screen are not
 * affected.
 */
internal object InGameMascotSettings {
    private const val PREFS = "in_game_mascot"
    private const val KEY_HIDDEN = "hidden"
    private const val KEY_SIDE = "side"
    private const val KEY_CORNER = "corner"

    /** Bumped on every change, so open screens read the new choice at once. */
    var version by mutableIntStateOf(0)
        private set

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hidden(context: Context): Boolean = prefs(context).getBoolean(KEY_HIDDEN, false)

    fun setHidden(context: Context, hidden: Boolean) {
        prefs(context).edit().putBoolean(KEY_HIDDEN, hidden).apply()
        version++
    }

    fun side(context: Context): InGameMascotSide =
        runCatching { InGameMascotSide.valueOf(prefs(context).getString(KEY_SIDE, null) ?: "") }.getOrDefault(InGameMascotSide.RIGHT)

    fun setSide(context: Context, side: InGameMascotSide) {
        prefs(context).edit().putString(KEY_SIDE, side.name).apply()
        version++
    }

    fun corner(context: Context): InGameMascotCorner =
        runCatching { InGameMascotCorner.valueOf(prefs(context).getString(KEY_CORNER, null) ?: "") }.getOrDefault(InGameMascotCorner.TOP_LEFT)

    fun setCorner(context: Context, corner: InGameMascotCorner) {
        prefs(context).edit().putString(KEY_CORNER, corner.name).apply()
        version++
    }
}

/** Pure sizing and spot rules for the in-game mascot, kept free of Android types for tests. */
internal object InGameMascotLayout {
    /** Smallest size at which the mascot's face still reads; below it there is no room and it hides. */
    const val MIN_SIZE_DP = 36f

    /** Space kept between the mascot, the target letter and the screen edge. */
    const val GAP_DP = 6f

    /** On a board the mascot only ever sits in a corner, at this size. */
    const val BOARD_SIZE_DP = 52f

    /** A drag shorter than this keeps the current spot. */
    const val SWITCH_DRAG_DP = 24f

    /**
     * The Son Harf mascot's size: small by default, and never wider than the free space beside
     * the target letter, so it can never overlap the letter, the word row or the keyboard.
     * Returns 0 when even the smallest mascot would not fit (the mascot then stays hidden).
     */
    fun sonHarfSizeDp(maxWidthDp: Float, maxHeightDp: Float, targetDp: Float): Float {
        val preferred = when {
            maxHeightDp < 610f -> 44f
            maxHeightDp < 700f -> 48f
            maxHeightDp > 820f -> 58f
            else -> 52f
        }
        val room = (maxWidthDp - targetDp) / 2f - 2f * GAP_DP
        val size = minOf(preferred, room)
        return if (size < MIN_SIZE_DP) 0f else size
    }

    /** A horizontal drag beyond [thresholdPx] moves the mascot to that side; a short one keeps it. */
    fun sideAfterDrag(current: InGameMascotSide, dragDxPx: Float, thresholdPx: Float): InGameMascotSide = when {
        dragDxPx <= -thresholdPx -> InGameMascotSide.LEFT
        dragDxPx >= thresholdPx -> InGameMascotSide.RIGHT
        else -> current
    }

    /** The board corner closest to where the mascot was dropped ([x], [y] as area fractions). */
    fun nearestCorner(x: Float, y: Float): InGameMascotCorner =
        InGameMascotCorner.entries.minBy { (it.x - x) * (it.x - x) + (it.y - y) * (it.y - y) }

    /** The board perches, the chosen corner first: it is the mascot's home spot. */
    fun cornerPerches(home: InGameMascotCorner): List<InGameMascotCorner> =
        listOf(home) + InGameMascotCorner.entries.filter { it != home }
}
