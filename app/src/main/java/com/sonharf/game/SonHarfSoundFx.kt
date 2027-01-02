package com.sonharf.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Playback of the remixed v76 action-specific feedback palette (18 short PCM cues).
 * The older 44.1 kHz generation scripts are not the source of the current 24 kHz files.
 * V77 restoration adds two separate workshop-daily foley cues; retained v76 sounds
 * continue to serve the duel, press and battle mechanics.
 * scripts/verify_game_audio.py checks the shipped bytes; it does not replace listening QA.
 */
object SonHarfSoundFx {
    private val gate = AudioCueGate()
    private data class LoadedPool(
        val source: SoundPool,
        val sounds: Map<Int, Int>,
        val ready: Set<Int>,
    )
    private val loader = java.util.concurrent.Executors.newSingleThreadExecutor { task ->
        Thread(task, "sonharf-effects").apply { isDaemon = true }
    }
    @Volatile private var loaded: LoadedPool? = null
    @Volatile private var generation = 0L
    private val streams = ArrayDeque<Pair<Long, Int>>()
    private var lastKeyAt = 0L
    private val lastCue = mutableMapOf<Int, Long>()
    @Volatile private var appContext: Context? = null

    /** Native audio setup cannot hold the main-thread lock while assets are loading. */
    @Synchronized fun init(context: Context) {
        val app = context.applicationContext
        val old = loaded
        loaded = null
        resetCueState()
        appContext = app
        val ticket = ++generation
        loader.execute {
            runCatching { old?.source?.release() }
            if (ticket != generation) return@execute
            var source: SoundPool? = null
            try {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                val local = SoundPool.Builder()
                    .setMaxStreams(4)
                    .setAudioAttributes(attrs).build()
                source = local
                val ready = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
                local.setOnLoadCompleteListener { _, id, status ->
                    if (status == 0) ready.add(id)
                }
                val sounds = listOf(
                    R.raw.sfx_key_click, R.raw.sfx_tile_land, R.raw.sfx_forge, R.raw.sfx_capture,
                    R.raw.sfx_ui_tap, R.raw.sfx_word_accepted, R.raw.sfx_soft_notify, R.raw.sfx_bonus,
                    R.raw.sfx_warning, R.raw.sfx_heartbeat, R.raw.sfx_victory, R.raw.sfx_defeat,
                    R.raw.sfx_countdown, R.raw.sfx_turn_start, R.raw.sfx_rival_move,
                    R.raw.sfx_round_win, R.raw.sfx_round_lost, R.raw.sfx_streak,
                    R.raw.sfx_cipher_reveal, R.raw.sfx_puzzle_solved,
                ).associateWith { resId -> local.load(app, resId, 1) }
                // Only a still-live activity's load can be published. Late callbacks to an
                // abandoned pool cannot update this generation or revive its sounds.
                synchronized(this) {
                    if (ticket == generation) {
                        loaded = LoadedPool(local, sounds, ready)
                        source = null
                    }
                }
            } catch (error: Exception) {
                android.util.Log.w("SonHarfAudio", "Effects unavailable; continue without them", error)
            } finally {
                runCatching { source?.release() }
            }
        }
    }

    @Synchronized fun release() {
        ++generation
        val old = loaded
        loaded = null
        appContext = null
        resetCueState()
        if (old != null) loader.execute { runCatching { old.source.release() } }
    }

    private fun resetCueState() {
        lastKeyAt = 0L
        streams.clear()
        lastCue.clear()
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
        loaded?.source?.let { source -> streams.forEach { (_, stream) -> runCatching { source.stop(stream) } } }
        streams.clear()
    }


    fun tap() = play(R.raw.sfx_ui_tap, .18f)
    fun tileLand() = play(R.raw.sfx_tile_land, .28f)
    fun pressStrike() { buzz(19L, 76); play(R.raw.sfx_forge, .39f) }
    fun castleCapture() { buzz(32L, 115); play(R.raw.sfx_capture, .38f) }
    private val keyRates = floatArrayOf(1f, .964f, 1.035f, .989f, 1.019f, .952f)
    private var keyIndex = 0
    fun typingClick() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastKeyAt < 35L) return
        lastKeyAt = now
        val rate = keyRates[keyIndex]
        keyIndex = (keyIndex + 1) % keyRates.size
        buzz(8L, 34)
        play(R.raw.sfx_key_click, .225f, rate)
    }
    fun scoreTick() = play(R.raw.sfx_ui_tap, .16f, 1.02f)
    fun leadChange() = play(R.raw.sfx_word_accepted, .28f, 1.02f)
    fun missionComplete() = play(R.raw.sfx_bonus, .34f)
    fun rematchReady() = play(R.raw.sfx_soft_notify, .22f)
    fun softNotify() = play(R.raw.sfx_soft_notify, .20f)
    fun wordAccepted() { buzz(28L, 110); play(R.raw.sfx_word_accepted, .30f) }
    fun warning() { buzz(45L, 140); play(R.raw.sfx_warning, .20f) }
    fun bonus() { buzz(30L, 120); play(R.raw.sfx_bonus, .32f) }
    fun victory() { buzz(90L, 180); play(R.raw.sfx_victory, .265f) }
    fun defeat() { buzz(120L, 120); play(R.raw.sfx_defeat, .27f) }
    fun countdown() { /* countdown uses heartbeat/haptic only; no beep */ }

    /** Son Harf duel cues. */
    fun turnStart() { buzz(22L, 90); play(R.raw.sfx_turn_start, .30f) }
    fun rivalMove() = play(R.raw.sfx_rival_move, .30f)
    fun wrongWord() { buzz(60L, 160); play(R.raw.sfx_warning, .26f) }
    fun clockTick() = play(R.raw.sfx_countdown, .22f)
    fun streak() { buzz(35L, 130); play(R.raw.sfx_streak, .36f) }
    fun roundWon() { buzz(70L, 170); play(R.raw.sfx_round_win, .31f) }
    fun roundLost() { buzz(90L, 110); play(R.raw.sfx_round_lost, .32f) }
    fun heartbeat() { buzz(18L, 80); play(R.raw.sfx_heartbeat, .24f) }
    fun explosion() { /* intentionally disabled */ }
    fun fireworks() = play(R.raw.sfx_victory, .28f)

    /** Kelime Atölyesi uses a deliberately quieter, softer micro-feedback palette. */
    fun puzzleKey() = typingClick()
    fun puzzleTap() = play(R.raw.sfx_ui_tap, .22f)
    fun puzzleHint() = play(R.raw.sfx_soft_notify, .25f)
    fun puzzleError() { buzz(24L, 82); play(R.raw.sfx_warning, .25f) }
    fun puzzleSuccess() = pressStrike()
    /** A revealed guess row and a correct daily puzzle have different physical cues.
     * The actual press sound stays reserved for the mechanical workshop. */
    fun cipherReveal() = play(R.raw.sfx_cipher_reveal, .42f)
    fun dailyPuzzleSolved() { buzz(20L, 70); play(R.raw.sfx_puzzle_solved, .40f) }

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
        val active = loaded ?: return
        val soundPool = active.source
        val soundId = active.sounds[resId] ?: return
        if (soundId !in active.ready) return
        runCatching {
            val now = android.os.SystemClock.elapsedRealtime()
            // Do not stack identical UI callbacks from one action. Rapid typing uses its own gate.
            val gap = when (resId) {
                R.raw.sfx_key_click -> 0L
                R.raw.sfx_tile_land, R.raw.sfx_ui_tap -> 36L
                R.raw.sfx_victory, R.raw.sfx_defeat -> 670L
                R.raw.sfx_capture, R.raw.sfx_forge, R.raw.sfx_cipher_reveal, R.raw.sfx_puzzle_solved -> 150L
                else -> 82L
            }
            if (now - (lastCue[resId] ?: -1000L) < gap) return
            // A score refresh and the press may be dispatched by the same tap.
            // Leave the confirmation audible, without piling extra ticks onto it.
            val lastPrint = lastCue[R.raw.sfx_forge] ?: -1000L
            if (resId == R.raw.sfx_ui_tap && now-lastPrint < 170L) return
            val feedback = resId == R.raw.sfx_forge || resId == R.raw.sfx_word_accepted ||
                resId == R.raw.sfx_bonus || resId == R.raw.sfx_victory || resId == R.raw.sfx_defeat ||
                resId == R.raw.sfx_cipher_reveal || resId == R.raw.sfx_puzzle_solved
            val quiet = !feedback && now-lastPrint < 200L
            val gain = (if(quiet) volume*.68f else volume).coerceIn(0f,1f)
            val stream = soundPool.play(
                soundId,
                gain, gain,
                if (feedback) 2 else 1,
                0,
                rate.coerceIn(.5f, 2f),
            )
            if (stream != 0) lastCue[resId] = now
            // Every shipped cue is shorter than one second. Keep potential live streams
            // for two seconds so mute/background stops even overlapping feedback.
            while (streams.firstOrNull()?.first?.let { now - it > 2_000L } == true) streams.removeFirst()
            if (stream != 0) streams.addLast(now to stream)
        }
    }
}
