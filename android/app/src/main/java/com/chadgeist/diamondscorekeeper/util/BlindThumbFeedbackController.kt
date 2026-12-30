package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameEvent

enum class BlindThumbCue {
    NONE,
    BALL_TICK,
    STRIKE_DOUBLE_TAP,
    HIT_TRIPLE_PULSE,
    OUT_THUD,
    HALF_INNING_FLIP,
    UNDO_REVERSE,
}

/**
 * v22.0.0 Wave 5: Customizable Haptic & Sound-Confirm Profiles for Blind-Thumb Scoring.
 * - Distinct vibration waveforms for Ball (soft tick), Strike (crisp double-tap),
 *   Base Hit (rising triple pulse), Out (firm thud), and 3rd Out / Half-Inning Flip (cadence thud)
 *   so scorekeepers feel every entry without looking away from the diamond.
 * - Profiles: "off" | "haptic" | "haptic_tone"
 */
object BlindThumbFeedbackController {

    const val PROFILE_OFF = "off"
    const val PROFILE_HAPTIC = "haptic"
    const val PROFILE_HAPTIC_TONE = "haptic_tone"

    fun normalizeProfile(raw: String?): String = when (raw?.trim()?.lowercase()) {
        PROFILE_OFF -> PROFILE_OFF
        PROFILE_HAPTIC_TONE -> PROFILE_HAPTIC_TONE
        else -> PROFILE_HAPTIC
    }

    /**
     * Pure, deterministic classifier tested by JUnit in ScoreEngineTest.
     */
    fun classifyEventCue(
        prev: DerivedGameState,
        next: DerivedGameState,
        event: GameEvent,
    ): BlindThumbCue {
        val halfFlipped = prev.inning != next.inning || prev.half != next.half || (!prev.isOver && next.isOver)
        if (halfFlipped || event.type == "END_HALF") {
            return BlindThumbCue.HALF_INNING_FLIP
        }
        val outsIncreased = next.outs > prev.outs
        if (outsIncreased) {
            return BlindThumbCue.OUT_THUD
        }
        return when (event.type) {
            "PITCH" -> when (event.call.uppercase()) {
                "BALL", "HBP" -> BlindThumbCue.BALL_TICK
                "CALLED_STRIKE", "SWINGING_STRIKE", "FOUL", "FOUL_BUNT" -> BlindThumbCue.STRIKE_DOUBLE_TAP
                else -> BlindThumbCue.NONE
            }
            "PLAY" -> when (event.code.uppercase()) {
                "1B", "2B", "3B", "HR" -> BlindThumbCue.HIT_TRIPLE_PULSE
                "BB", "IBB", "HBP" -> BlindThumbCue.BALL_TICK
                "K", "KC", "GO", "FO", "LO", "PO", "DP", "TP", "SF", "SAC", "FC" -> BlindThumbCue.OUT_THUD
                else -> BlindThumbCue.BALL_TICK
            }
            "RUNNER_EVENT" -> if (event.action.uppercase() in setOf("CS", "PO_OUT", "RUNNER_OUT")) {
                BlindThumbCue.OUT_THUD
            } else {
                BlindThumbCue.BALL_TICK
            }
            else -> BlindThumbCue.NONE
        }
    }

    fun triggerForEvent(
        context: Context,
        profile: String,
        prev: DerivedGameState,
        next: DerivedGameState,
        event: GameEvent,
    ) {
        val cue = classifyEventCue(prev, next, event)
        triggerCue(context, profile, cue)
    }

    fun triggerCue(
        context: Context,
        profile: String,
        cue: BlindThumbCue,
    ) {
        val cleanProfile = normalizeProfile(profile)
        if (cleanProfile == PROFILE_OFF || cue == BlindThumbCue.NONE) return

        vibratePattern(context, cue)
        if (cleanProfile == PROFILE_HAPTIC_TONE) {
            playSubtleConfirmTone(cue)
        }
    }

    private fun vibratePattern(context: Context, cue: BlindThumbCue) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() != true) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (cue) {
                    BlindThumbCue.BALL_TICK ->
                        VibrationEffect.createOneShot(18L, 105)
                    BlindThumbCue.STRIKE_DOUBLE_TAP ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 20L, 42L, 26L), intArrayOf(0, 175, 0, 225), -1)
                    BlindThumbCue.HIT_TRIPLE_PULSE ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 18L, 32L, 24L, 32L, 42L), intArrayOf(0, 130, 0, 185, 0, 255), -1)
                    BlindThumbCue.OUT_THUD ->
                        VibrationEffect.createOneShot(55L, 240)
                    BlindThumbCue.HALF_INNING_FLIP ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 65L, 75L, 95L), intArrayOf(0, 245, 0, 255), -1)
                    BlindThumbCue.UNDO_REVERSE ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 28L, 38L, 14L), intArrayOf(0, 190, 0, 110), -1)
                    BlindThumbCue.NONE -> return
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(30L)
            }
        }
    }

    private fun playSubtleConfirmTone(cue: BlindThumbCue) {
        runCatching {
            val (toneType, durationMs) = when (cue) {
                BlindThumbCue.BALL_TICK -> ToneGenerator.TONE_PROP_BEEP to 35
                BlindThumbCue.STRIKE_DOUBLE_TAP -> ToneGenerator.TONE_PROP_ACK to 55
                BlindThumbCue.HIT_TRIPLE_PULSE -> ToneGenerator.TONE_PROP_PROMPT to 80
                BlindThumbCue.OUT_THUD -> ToneGenerator.TONE_PROP_NACK to 65
                BlindThumbCue.HALF_INNING_FLIP -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD to 110
                BlindThumbCue.UNDO_REVERSE -> ToneGenerator.TONE_PROP_BEEP2 to 50
                BlindThumbCue.NONE -> return
            }
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 42)
            tg.startTone(toneType, durationMs)
        }
    }
}
