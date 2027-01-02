package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

data class NoteStep(
    val freqHz: Double,      // 0.0 = rest
    val durationMs: Int,
    val chordHz: Double = 0.0,
    val brassMode: Boolean = false,
)

/**
 * Native Ballpark DJ Engine:
 * - Synthesizes authentic Hammond ballpark organ riffs & stadium brass horns in pure Kotlin PCM (zero APK bloat!)
 * - Plays custom 10-second player walk-up MP3/audio clips from the Pixel with automatic 1.4s box-entry fade-out
 * - Automatically ducks music volume to 22% while the Stadium PA Announcer introduces the batter!
 */
object BallparkDjController {

    val WALKUP_OPTIONS: List<Pair<String, String>> = listOf(
        "" to "No Walk-Up",
        "charge" to "🎺 Stadium Charge! (Organ)",
        "lets_go_cadence" to "🎹 Let's-Go Cadence (Organ)",
        "rally_chords" to "🎹 Rising Rally Chords (Organ)",
        "walk_off_fanfare" to "🏆 Walk-Off Organ Fanfare",
        "organ_rally" to "👏 Organ Rally Clap",
        "hype_beat" to "🔥 Hype Walk-Up Riff",
        "walkup_brass" to "🎷 Heavy Brass Fanfare",
        "power_chime" to "⚡ Electric Power Chord",
        "custom" to "🎵 Phone Audio Clip (.MP3)",
    )

    val STADIUM_SOUNDBOARD: List<Triple<String, String, String>> = listOf(
        Triple("charge", "🎺 CHARGE!", "Classic 6-note ballpark organ triad rally"),
        Triple("lets_go_cadence", "🎹 Let's Go!", "Da-Da, Da-Da-Da! 5-beat ballpark organ clap cadence"),
        Triple("rally_chords", "🎹 Rally Chords", "Rising 4-bar Hammond drawbar rally chord progression"),
        Triple("walk_off_fanfare", "🏆 Walk-Off!", "Triumphant stadium organ & brass walk-off celebration"),
        Triple("organ_rally", "👏 Rally Clap", "Fast clapping ballpark organ groove"),
        Triple("hr_horn", "🚨 HR Foghorn", "Deep stadium home-run celebration horn"),
        Triple("strikeout_whistle", "🔔 Strikeout K", "Corner-paint strikeout stadium chime"),
        Triple("seventh_stretch", "⚾ 7th Stretch", "Take Me Out to the Ball Game organ intro"),
        Triple("hype_beat", "🔥 Hype Drop", "High-energy walk-up synth riff"),
        Triple("spirit_clap_pulse", "🥁 Clap Pulse", "Clean team-spirit dugout clap cadence (auto-cuts on pitch)"),
        Triple("drumline_two_out", "🥁 2-Out Drums", "Fastpitch dugout 2-out drumline rhythm (auto-cuts on pitch)"),
        Triple("showcase_rally_stomp", "⚡ Stomp-Clap", "Stomp-stomp-clap dugout energy beat (auto-cuts on pitch)"),
        Triple("inning_break_mix", "🎵 Inning Mix", "Between-innings organ groove (auto-fades on 1st pitch)"),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var playbackJob: Job? = null
    private var activePlayer: MediaPlayer? = null
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var isDuckedForPa: Boolean = false
    @Volatile
    private var masterGain: Float = 1.0f
    @Volatile
    private var inningBreakPlaying: Boolean = false
    @Volatile
    private var walkupAutoFadeEligible: Boolean = false

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _nowPlaying = MutableStateFlow("")
    val nowPlaying: StateFlow<String> = _nowPlaying.asStateFlow()

    fun labelForWalkup(theme: String): String =
        WALKUP_OPTIONS.find { it.first == theme }?.second ?: "No Walk-Up"

    fun takePersistableReadPermission(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    fun playBatterWalkup(context: Context, batter: LineupSlot) {
        val theme = batter.walkupTheme
        if (theme.isBlank()) return
        if (theme == "custom" && batter.walkupUri.isNotBlank()) {
            playCustomUriClip(
                context = context,
                uriStr = batter.walkupUri,
                label = "Walk-Up: #${batter.number} ${batter.name}",
                startSec = batter.walkupStartSec,
                maxSeconds = batter.walkupDurationSec.coerceIn(6, 25),
                isWalkup = true,
            )
        } else {
            val cleanKey = if (theme == "custom") "hype_beat" else theme
            playStinger(context, cleanKey, customLabel = "Walk-Up: #${batter.number} ${batter.name}")
            walkupAutoFadeEligible = true
        }
    }

    /**
     * Full BallparkDJ Bluetooth Dugout Experience:
     * Plays the custom .MP3/.M4A clip from `walkupStartSec` and either ducks smoothly under
     * the PA voice intro or fades directly into the PA voice intro (`fadeThenPa = true`).
     */
    fun playFullWalkupWithPaIntro(
        context: Context,
        teamName: String,
        batter: LineupSlot,
        fadeThenPa: Boolean = false,
    ) {
        if (batter.walkupTheme.isNotBlank()) {
            if (fadeThenPa) {
                playBatterWalkup(context, batter)
                val waitMs = ((batter.walkupDurationSec.coerceIn(6, 20) - 2) * 1000L).coerceAtLeast(3500L)
                scope.launch {
                    delay(waitMs)
                    if (_isPlaying.value) {
                        fadeOutAndStopInternal()
                    }
                    BallparkAudioController.announceBatter(context, teamName, batter)
                }
            } else {
                playBatterWalkup(context, batter)
                scope.launch {
                    delay(1450L)
                    BallparkAudioController.announceBatter(context, teamName, batter)
                }
            }
        } else {
            BallparkAudioController.announceBatter(context, teamName, batter)
        }
    }

    fun playCustomUriClip(
        context: Context,
        uriStr: String,
        label: String = "Custom Walk-Up Clip",
        startSec: Int = 0,
        maxSeconds: Int = 12,
        isWalkup: Boolean = true,
    ) {
        stopImmediate()
        walkupAutoFadeEligible = isWalkup
        playbackJob = scope.launch {
            runCatching {
                val uri = Uri.parse(uriStr)
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(context.applicationContext, uri)
                    prepare()
                }
                val durationMs = mp.duration.coerceAtLeast(0)
                val startMs = (startSec.coerceAtLeast(0) * 1000).let { req ->
                    if (durationMs > 3000 && req >= durationMs - 2000) 0 else req
                }
                if (startMs > 0) {
                    runCatching { mp.seekTo(startMs) }
                }
                activePlayer = mp
                masterGain = 1.0f
                applyCurrentVolume()
                val stamp = "%d:%02d".format(startMs / 60000, (startMs / 1000) % 60)
                _nowPlaying.value = if (startMs > 0) "$label (@$stamp)" else label
                _isPlaying.value = true
                mp.start()

                val fadeReserveMs = 2200L
                val holdMs = (maxSeconds.coerceIn(6, 25) * 1000L - fadeReserveMs).coerceAtLeast(1800L)
                var elapsed = 0L
                while (elapsed < holdMs && mp.isPlaying) {
                    delay(120L)
                    elapsed += 120L
                    applyCurrentVolume()
                }
                fadeOutAndStopInternal()
            }.onFailure {
                // Fallback to built-in hype walkup if URI permission expired
                playStinger(context, "hype_beat", customLabel = label)
            }
        }
    }

    fun playStinger(context: Context, stingerKey: String, customLabel: String? = null) {
        stopImmediate()
        val notes = melodyForKey(stingerKey)
        val title = customLabel
            ?: STADIUM_SOUNDBOARD.find { it.first == stingerKey }?.second
            ?: WALKUP_OPTIONS.find { it.first == stingerKey }?.second
            ?: "Ballpark Organ"

        playbackJob = scope.launch {
            runCatching {
                val sampleRate = 22050
                val pcm = synthesizeSequence(notes, sampleRate)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                activeTrack = track
                masterGain = 1.0f
                if (stingerKey in setOf("spirit_clap_pulse", "drumline_two_out", "showcase_rally_stomp")) {
                    inningBreakPlaying = true
                }
                applyCurrentVolume()
                _nowPlaying.value = title
                _isPlaying.value = true
                track.play()

                val totalMs = notes.sumOf { it.durationMs }.toLong() + 180L
                var waited = 0L
                while (waited < totalMs && activeTrack === track) {
                    delay(100L)
                    waited += 100L
                    applyCurrentVolume()
                }
            }
            if (activeTrack != null) {
                stopImmediate()
            }
        }
    }

    fun playInningBreakMix(context: Context) {
        playStinger(
            context = context,
            stingerKey = "inning_break_mix",
            customLabel = "🎵 Inning-Break Warmup (Auto-Fades on 1st Pitch)",
        )
        inningBreakPlaying = true
    }

    fun autoFadeIfInningBreak() {
        if ((inningBreakPlaying || walkupAutoFadeEligible) && _isPlaying.value) {
            inningBreakPlaying = false
            walkupAutoFadeEligible = false
            fadeOutAndStop()
        }
    }

    fun fadeOutAndStop() {
        scope.launch {
            fadeOutAndStopInternal()
        }
    }

    fun duckVolume(ducked: Boolean) {
        isDuckedForPa = ducked
        applyCurrentVolume()
    }

    private suspend fun fadeOutAndStopInternal() {
        val steps = 20
        for (i in steps downTo 1) {
            val ratio = i / steps.toFloat()
            masterGain = ratio * ratio // Smooth perceptual audio curve
            applyCurrentVolume()
            delay(110L)
        }
        stopImmediate()
    }

    fun stopImmediate() {
        playbackJob?.cancel()
        playbackJob = null
        runCatching {
            activePlayer?.stop()
            activePlayer?.release()
        }
        activePlayer = null
        runCatching {
            activeTrack?.pause()
            activeTrack?.flush()
            activeTrack?.release()
        }
        activeTrack = null
        masterGain = 1.0f
        inningBreakPlaying = false
        walkupAutoFadeEligible = false
        _isPlaying.value = false
        _nowPlaying.value = ""
    }

    private fun applyCurrentVolume() {
        val eff = (masterGain * if (isDuckedForPa) 0.22f else 0.92f).coerceIn(0f, 1f)
        runCatching { activePlayer?.setVolume(eff, eff) }
        runCatching { activeTrack?.setVolume(eff) }
    }

    private fun melodyForKey(key: String): List<NoteStep> = when (key) {
        // Classic G4 - C5 - E5 - G5 (short) - E5 - G5 (held!)
        "charge" -> listOf(
            NoteStep(392.00, 130, 196.00),
            NoteStep(523.25, 130, 261.63),
            NoteStep(659.25, 130, 329.63),
            NoteStep(783.99, 250, 392.00),
            NoteStep(0.0, 55),
            NoteStep(659.25, 120, 329.63),
            NoteStep(783.99, 620, 523.25),
        )
        // v27.4.0 Wave 4: Authentic "LET'S GO!" 5-Beat Stadium Organ Cadence (C-C ... C-C-C / F-F ... G-G-C!)
        "lets_go_cadence" -> listOf(
            NoteStep(523.25, 180, 261.63),
            NoteStep(523.25, 220, 329.63),
            NoteStep(0.0, 130),
            NoteStep(523.25, 130, 261.63),
            NoteStep(523.25, 130, 329.63),
            NoteStep(523.25, 260, 392.00),
            NoteStep(0.0, 150),
            NoteStep(698.46, 180, 349.23),
            NoteStep(698.46, 220, 440.00),
            NoteStep(0.0, 120),
            NoteStep(783.99, 135, 392.00),
            NoteStep(783.99, 135, 493.88),
            NoteStep(1046.50, 520, 523.25),
        )
        // v27.4.0 Wave 4: Rising 4-Step Hammond Drawbar Rally Chords (C -> Dm -> Em -> F -> G7 -> C!)
        "rally_chords" -> listOf(
            NoteStep(523.25, 230, 329.63),
            NoteStep(0.0, 40),
            NoteStep(587.33, 230, 349.23),
            NoteStep(0.0, 40),
            NoteStep(659.25, 230, 392.00),
            NoteStep(0.0, 40),
            NoteStep(698.46, 250, 440.00),
            NoteStep(0.0, 45),
            NoteStep(783.99, 280, 493.88),
            NoteStep(0.0, 55),
            NoteStep(783.99, 140, 493.88),
            NoteStep(1046.50, 680, 659.25),
        )
        // v27.4.0 Wave 4: Triumphant Walk-Off Victory Fanfare (Organ + Stadium Brass Finale!)
        "walk_off_fanfare" -> listOf(
            NoteStep(523.25, 150, 261.63, brassMode = true),
            NoteStep(659.25, 150, 329.63, brassMode = true),
            NoteStep(783.99, 150, 392.00, brassMode = true),
            NoteStep(1046.50, 340, 523.25, brassMode = true),
            NoteStep(0.0, 60),
            NoteStep(880.00, 180, 440.00),
            NoteStep(987.77, 180, 493.88),
            NoteStep(1046.50, 260, 523.25),
            NoteStep(0.0, 50),
            NoteStep(783.99, 140, 392.00, brassMode = true),
            NoteStep(1046.50, 820, 659.25, brassMode = true),
        )
        // Classic stadium organ clap-clap-clap-clap-clap riff
        "organ_rally" -> listOf(
            NoteStep(523.25, 150, 392.00),
            NoteStep(0.0, 55),
            NoteStep(523.25, 150, 392.00),
            NoteStep(0.0, 55),
            NoteStep(587.33, 140, 440.00),
            NoteStep(659.25, 140, 493.88),
            NoteStep(698.46, 140, 523.25),
            NoteStep(659.25, 150, 493.88),
            NoteStep(587.33, 150, 440.00),
            NoteStep(523.25, 420, 392.00),
        )
        // Deep stadium home-run foghorn + major triad celebration blast!
        "hr_horn" -> listOf(
            NoteStep(130.81, 850, 196.00, brassMode = true),
            NoteStep(0.0, 90),
            NoteStep(130.81, 1150, 261.63, brassMode = true),
            NoteStep(0.0, 70),
            NoteStep(523.25, 180, 659.25),
            NoteStep(659.25, 180, 783.99),
            NoteStep(783.99, 520, 1046.50),
        )
        // Strikeout K stadium whistle chime (high B5 -> E6 -> G#6)
        "strikeout_whistle" -> listOf(
            NoteStep(987.77, 150, 493.88),
            NoteStep(1318.51, 170, 659.25),
            NoteStep(1661.22, 460, 830.61),
        )
        // "Take Me Out to the Ball Game" opening organ phrase (C4 -> C5 -> A4 -> G4 -> E4 -> G4 -> D4)
        "seventh_stretch" -> listOf(
            NoteStep(261.63, 340, 196.00),
            NoteStep(523.25, 190, 329.63),
            NoteStep(440.00, 190, 261.63),
            NoteStep(392.00, 190, 261.63),
            NoteStep(329.63, 190, 261.63),
            NoteStep(392.00, 520, 246.94),
            NoteStep(293.66, 520, 196.00),
        )
        "walkup_brass" -> listOf(
            NoteStep(220.00, 220, 440.00, brassMode = true),
            NoteStep(0.0, 45),
            NoteStep(220.00, 140, 440.00, brassMode = true),
            NoteStep(261.63, 220, 523.25, brassMode = true),
            NoteStep(293.66, 220, 587.33, brassMode = true),
            NoteStep(329.63, 580, 659.25, brassMode = true),
        )
        "power_chime" -> listOf(
            NoteStep(329.63, 160, 493.88),
            NoteStep(392.00, 160, 587.33),
            NoteStep(440.00, 200, 659.25),
            NoteStep(0.0, 50),
            NoteStep(440.00, 160, 659.25),
            NoteStep(523.25, 580, 783.99),
        )
        // v29.4.0 Wave 14.5: Clean Team-Spirit Percussion & Rhythm Stingers (auto-cut on pitch!)
        "spirit_clap_pulse" -> listOf(
            NoteStep(110.00, 110, 220.00, brassMode = true),
            NoteStep(0.0, 90),
            NoteStep(110.00, 110, 220.00, brassMode = true),
            NoteStep(0.0, 90),
            NoteStep(196.00, 95, 392.00, brassMode = true),
            NoteStep(196.00, 95, 392.00, brassMode = true),
            NoteStep(220.00, 180, 440.00, brassMode = true),
            NoteStep(0.0, 110),
            NoteStep(146.83, 105, 293.66, brassMode = true),
            NoteStep(164.81, 105, 329.63, brassMode = true),
            NoteStep(220.00, 240, 440.00, brassMode = true),
        )
        "drumline_two_out" -> listOf(
            NoteStep(98.00, 85, 196.00, brassMode = true),
            NoteStep(98.00, 85, 196.00, brassMode = true),
            NoteStep(0.0, 50),
            NoteStep(146.83, 110, 293.66, brassMode = true),
            NoteStep(0.0, 50),
            NoteStep(98.00, 85, 196.00, brassMode = true),
            NoteStep(130.81, 85, 261.63, brassMode = true),
            NoteStep(196.00, 220, 392.00, brassMode = true),
        )
        "showcase_rally_stomp" -> buildList {
            val stompClap = listOf(
                NoteStep(82.41, 145, 164.81, brassMode = true),
                NoteStep(0.0, 45),
                NoteStep(82.41, 145, 164.81, brassMode = true),
                NoteStep(0.0, 55),
                NoteStep(329.63, 190, 659.25, brassMode = true),
                NoteStep(0.0, 140),
            )
            repeat(3) { addAll(stompClap) }
        }
        // v17.0.0: Multi-bar upbeat ballpark organ warmup groove between half-innings (~22s, auto-fades on 1st pitch!)
        "inning_break_mix" -> buildList {
            val bar = listOf(
                NoteStep(261.63, 280, 392.00),
                NoteStep(329.63, 280, 493.88),
                NoteStep(392.00, 280, 523.25),
                NoteStep(440.00, 280, 587.33),
                NoteStep(392.00, 280, 523.25),
                NoteStep(329.63, 280, 493.88),
                NoteStep(293.66, 360, 440.00),
                NoteStep(0.0, 120),
                NoteStep(392.00, 240, 587.33),
                NoteStep(440.00, 240, 659.25),
                NoteStep(523.25, 480, 783.99),
                NoteStep(0.0, 160),
            )
            repeat(6) { addAll(bar) }
        }
        // High-energy walk-up hype riff
        else -> listOf(
            NoteStep(293.66, 170, 440.00, brassMode = true),
            NoteStep(293.66, 150, 440.00, brassMode = true),
            NoteStep(349.23, 190, 523.25, brassMode = true),
            NoteStep(392.00, 210, 587.33, brassMode = true),
            NoteStep(0.0, 45),
            NoteStep(440.00, 240, 659.25, brassMode = true),
            NoteStep(587.33, 560, 880.00, brassMode = true),
        )
    }

    private fun synthesizeSequence(steps: List<NoteStep>, sampleRate: Int): ShortArray {
        val totalSamples = steps.sumOf { (it.durationMs * sampleRate) / 1000 }
        val out = ShortArray(totalSamples.coerceAtLeast(1))
        var cursor = 0

        for (step in steps) {
            val count = (step.durationMs * sampleRate) / 1000
            if (step.freqHz <= 1.0) {
                cursor += count
                continue
            }
            val attackSamples = min(count / 5, (sampleRate * 0.015).toInt()).coerceAtLeast(1)
            val releaseSamples = min(count / 3, (sampleRate * 0.035).toInt()).coerceAtLeast(1)

            for (i in 0 until count) {
                if (cursor + i >= out.size) break
                val t = i.toDouble() / sampleRate
                // Smooth envelope so there are zero clicks between organ notes
                val env = when {
                    i < attackSamples -> i.toDouble() / attackSamples
                    i > count - releaseSamples -> (count - i).toDouble() / releaseSamples
                    else -> 1.0
                }
                val w1 = 2.0 * PI * step.freqHz * t
                var sample = if (step.brassMode) {
                    // Rich stadium brass horn harmonic stack
                    0.50 * sin(w1) + 0.34 * sin(2.0 * w1) + 0.22 * sin(3.0 * w1) + 0.14 * sin(4.0 * w1)
                } else {
                    // Classic Hammond ballpark drawbar organ harmonic stack + subtle vibrato
                    val vib = 1.0 + 0.003 * sin(2.0 * PI * 6.0 * t)
                    val wv = w1 * vib
                    0.52 * sin(wv) + 0.32 * sin(2.0 * wv) + 0.20 * sin(3.0 * wv) + 0.10 * sin(4.0 * wv)
                }

                if (step.chordHz > 1.0) {
                    val wc = 2.0 * PI * step.chordHz * t
                    sample = 0.65 * sample + 0.35 * (0.55 * sin(wc) + 0.28 * sin(2.0 * wc))
                }

                val scaled = (sample * env * 19500.0).toInt().coerceIn(-32000, 32000)
                out[cursor + i] = scaled.toShort()
            }
            cursor += count
        }
        return out
    }

    /**
     * Pure offline PCM waveform generator exposed for deterministic JUnit audio verification.
     */
    fun synthesizeRiffPcmSamples(stingerKey: String, sampleRate: Int = 22050): ShortArray =
        synthesizeSequence(melodyForKey(stingerKey), sampleRate)
}
