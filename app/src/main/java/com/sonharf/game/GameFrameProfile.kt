package com.sonharf.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

/** Window render times in whole milliseconds, capped at 1s. Does not count idle time as dropped frames. */
internal class FrameWindow {
    private val bins = IntArray(1001)
    private var skipped = 0L
    var size = 0
        private set
    fun add(nanos: Long, missedReports: Int) {
        if (nanos <= 0) return
        val ms = ((nanos.coerceAtMost(1_000_000_000L)+999_999L)/1_000_000L).toInt()
        bins[ms]++
        size++
        skipped += missedReports.coerceAtLeast(0)
    }
    fun summary(): String? {
        if (size < 30) return null
        fun percentile(p: Int): Int {
            var remaining = ((size.toLong() * p + 99L) / 100L).toInt()
            for (i in bins.indices) {
                remaining -= bins[i]
                if (remaining <= 0) return i
            }
            return bins.lastIndex
        }
        return "$size  ·  p50 ${percentile(50)} ms  ·  p95 ${percentile(95)} ms  ·  >100 ms ${bins.drop(101).sum()}  ·  Δ $skipped"
    }
}

private tailrec fun Context.profileWindow(): Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> if (baseContext === this) null else baseContext.profileWindow()
    else -> null
}

/** Optional, local, per-game measurement. One batched preference write when leaving the screen. */
@Composable internal fun GameFrameProfile(stage: String, active: Boolean) {
    val context = LocalContext.current
    DisposableEffect(context, stage, active) {
        val prefs = context.getSharedPreferences("arena_visuals",0)
        val window = if (active && prefs.getBoolean("measure", false)) context.profileWindow() else null
        if (window == null) return@DisposableEffect onDispose {}
        val thread = HandlerThread("KelimeFrames").apply { start() }
        val handler = Handler(thread.looper)
        val profile = FrameWindow()
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 0L) {
                profile.add(metrics.getMetric(FrameMetrics.TOTAL_DURATION), dropped)
            }
        }
        val installed = runCatching { window.addOnFrameMetricsAvailableListener(listener, handler) }.isSuccess
        onDispose {
            if (installed) runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
            handler.post {
                val stats = profile.summary()
                if (stats != null && prefs.getBoolean("measure",false))
                    prefs.edit().putString("frames_$stage",stats).apply()
                thread.quitSafely()
            }
        }
    }
}
