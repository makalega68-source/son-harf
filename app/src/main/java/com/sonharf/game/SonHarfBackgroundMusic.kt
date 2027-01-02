package com.sonharf.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.HandlerThread
import android.util.Log

/**
 * Keep native media preparation and release away from the UI thread. A slow or unavailable
 * audio service must not block the first frame, a cold restart, or navigation.
 * Music still loops through the original shipped source and obeys its independent preference.
 */
internal object SonHarfBackgroundMusic {
    private val gate = AudioCueGate().apply { foreground = false }
    private val handler by lazy {
        val thread = HandlerThread("sonharf-music").apply { start() }
        Handler(thread.looper)
    }
    // The player, preparation callbacks and transitions are confined to the music thread.
    private var player: MediaPlayer? = null
    private var prepared = false

    fun start(context: Context) {
        gate.soundEnabled = SonHarfPreferences.musicEnabled(context)
        gate.foreground = true
        enqueue(context)
    }

    fun pause() {
        gate.foreground = false
        handler.post { pauseIfReady() }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        gate.soundEnabled = enabled
        enqueue(context)
    }

    private fun enqueue(context: Context) {
        val app = context.applicationContext
        handler.post { reconcile(app) }
    }

    private fun reconcile(context: Context) {
        if (!gate.allowsSound()) {
            pauseIfReady()
            return
        }
        val active = player
        if (active != null) {
            if (prepared) runCatching { if (!active.isPlaying) active.start() }
                .onFailure { failed(active, it) }
            return
        }
        val created = runCatching { MediaPlayer() }.getOrElse {
            Log.w("SonHarfAudio", "Music player unavailable", it)
            return
        }
        player = created
        prepared = false
        runCatching {
            created.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            context.resources.openRawResourceFd(R.raw.warm_beginnings).use { fd ->
                created.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            created.isLooping = true
            created.setVolume(0.24f, 0.24f)
            created.setOnPreparedListener { source ->
                if (player === source) {
                    prepared = true
                    reconcile(context)
                }
            }
            created.setOnErrorListener { source, what, extra ->
                if (player === source) {
                    Log.w("SonHarfAudio", "Music decode error: $what/$extra")
                    releasePlayer()
                }
                true
            }
            created.prepareAsync()
        }.onFailure { failed(created, it) }
    }

    private fun failed(source: MediaPlayer, error: Throwable) {
        Log.w("SonHarfAudio", "Music unavailable; continue without it", error)
        if (player === source) releasePlayer()
    }

    private fun pauseIfReady() {
        val active = player ?: return
        if (prepared && !gate.allowsSound()) {
            runCatching { if (active.isPlaying) active.pause() }
                .onFailure { failed(active, it) }
        }
    }

    fun release() {
        gate.foreground = false
        handler.post { releasePlayer() }
    }

    private fun releasePlayer() {
        val old = player
        player = null
        prepared = false
        runCatching { old?.release() }
    }
}
