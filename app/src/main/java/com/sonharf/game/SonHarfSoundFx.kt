package com.sonharf.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Soft word-game palette rendered offline by scripts/generate_word_game_sfx.py: wooden tile taps,
 * bubble pops for accepted words and bonuses, warm rounded tones for wins, soft low bonks for
 * mistakes. All synthesised from scratch; SoundPool playback only.
 */
object SonHarfSoundFx {
    private val gate = AudioCueGate()
    @Volatile private var pool: SoundPool? = null
    private val streams = ArrayDeque<Pair<Long, Int>>()
    private val sounds = java.util.concurrent.ConcurrentHashMap<Int, Int>()
    private val ready = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private var lastKeyAt = 0L
    private var appContext: Context? = null

    @Synchronized fun init(context: Context) {
        release()
        appContext = context.applicationContext
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
        pool!!.setOnLoadCompleteListener { source, id, status ->
            if (source === pool && status == 0) ready.add(id)
        }
        listOf(
            R.raw.sfx_key_click,
            R.raw.sfx_tile_land,
            R.raw.sfx_forge,
            R.raw.sfx_capture,
            R.raw.sfx_ui_tap,
            R.raw.sfx_word_accepted,
            R.raw.sfx_soft_notify,
            R.raw.sfx_bonus,
            R.raw.sfx_warning,
            R.raw.sfx_heartbeat,
            R.raw.sfx_victory,
            R.raw.sfx_defeat,
            R.raw.sfx_countdown,
            R.raw.sfx_turn_start,
            R.raw.sfx_rival_move,
            R.raw.sfx_round_win,
            R.raw.sfx_round_lost,
            R.raw.sfx_streak,
        ).forEach { resId ->
            sounds[resId] = pool!!.load(context.applicationContext, resId, 1)
        }
    }

    @Synchronized fun release() {
        runCatching { pool?.release() }
        pool = null
        appContext = null
        sounds.clear()
        ready.clear()
        lastKeyAt = 0L
        streams.clear()
    }

    @Synchronized fun setEnabled(value: Boolean) {
        gate.soundEnabled = value
        if (!value) stopPlaying()
    }

    @Synchronized fun setForeground(value: Boolean) {
        gate.foreground = value
        if (!value) stopPlaying()
    }

    private fun stopPlaying() {
        pool?.let { source -> streams.forEach { (_, stream) -> runCatching { source.stop(stream) } } }
        streams.clear()
    }


    fun tap() = play(R.raw.sfx_ui_tap, .18f)
    fun tileLand() = play(R.raw.sfx_tile_land, .32f)
    fun pressStrike() { buzz(23L, 90); play(R.raw.sfx_forge, .46f) }
    fun castleCapture() { buzz(32L, 115); play(R.raw.sfx_capture, .45f) }
    private var alternateKey = false
    fun typingClick() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastKeyAt < 35L) return
        lastKeyAt = now
        alternateKey = !alternateKey
        buzz(10L, 40); play(R.raw.sfx_key_click, .28f, if (alternateKey) 1.025f else .98f)
    }
    fun scoreTick() = play(R.raw.sfx_ui_tap, .16f, 1.02f)
    fun leadChange() = play(R.raw.sfx_word_accepted, .28f, 1.02f)
    fun missionComplete() = play(R.raw.sfx_bonus, .34f)
    fun rematchReady() = play(R.raw.sfx_soft_notify, .22f)
    fun softNotify() = play(R.raw.sfx_soft_notify, .20f)
    fun wordAccepted() { buzz(28L, 110); play(R.raw.sfx_word_accepted, .30f) }
    fun warning() { buzz(45L, 140); play(R.raw.sfx_warning, .20f) }
    fun bonus() { buzz(30L, 120); play(R.raw.sfx_bonus, .32f) }
    fun victory() { buzz(90L, 180); play(R.raw.sfx_victory, .42f) }
    fun defeat() { buzz(120L, 120); play(R.raw.sfx_defeat, .34f) }
    fun countdown() { /* countdown uses heartbeat/haptic only; no beep */ }

    /** Son Harf duel cues. */
    fun turnStart() { buzz(22L, 90); play(R.raw.sfx_turn_start, .30f) }
    fun rivalMove() = play(R.raw.sfx_rival_move, .30f)
    fun wrongWord() { buzz(60L, 160); play(R.raw.sfx_warning, .26f) }
    fun clockTick() = play(R.raw.sfx_countdown, .22f)
    fun streak() { buzz(35L, 130); play(R.raw.sfx_streak, .36f) }
    fun roundWon() { buzz(70L, 170); play(R.raw.sfx_round_win, .40f) }
    fun roundLost() { buzz(90L, 110); play(R.raw.sfx_round_lost, .32f) }
    fun heartbeat() { buzz(18L, 80); play(R.raw.sfx_heartbeat, .24f) }
    fun explosion() { /* intentionally disabled */ }
    fun fireworks() = play(R.raw.sfx_victory, .28f)

    /** Kelime Atölyesi uses a deliberately quieter, softer micro-feedback palette. */
    fun puzzleKey() = typingClick()
    fun puzzleTap() = play(R.raw.sfx_ui_tap, .22f)
    fun puzzleHint() = play(R.raw.sfx_soft_notify, .25f)
    fun puzzleError() { buzz(50L, 140); play(R.raw.sfx_warning, .24f) }
    fun puzzleSuccess() = pressStrike()

    /** A short vibration for a game cue; follows the Settings switch, independent of sound. */
    private fun buzz(ms: Long, amplitude: Int) {
        val context = appContext ?: return
        if (!gate.allowsHaptic(SonHarfPreferences.vibrationEnabled(context))) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
            }
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION") vibrator.vibrate(ms)
            }
        }
    }

    @Synchronized private fun play(resId: Int, volume: Float, rate: Float = 1f) {
        if (!gate.allowsSound()) return
        val soundPool = pool ?: return
        val soundId = sounds[resId] ?: return
        if (soundId !in ready) return
        runCatching {
            val stream = soundPool.play(
                soundId,
                volume.coerceIn(0f, 1f),
                volume.coerceIn(0f, 1f),
                1,
                0,
                rate.coerceIn(.5f, 2f),
            )
            // Every shipped cue is under half a second. Keep potential live streams
            // for two seconds so mute/background stops even overlapping feedback.
            val now = android.os.SystemClock.elapsedRealtime()
            while (streams.firstOrNull()?.first?.let { now - it > 2_000L } == true) streams.removeFirst()
            if (stream != 0) streams.addLast(now to stream)
        }
    }
}
