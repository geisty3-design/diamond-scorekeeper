package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import com.chadgeist.diamondscorekeeper.domain.RunnerMove
import java.util.Locale

sealed class VoiceScoreAction {
    data class Pitch(
        val call: String,
        val label: String,
        val pitchType: String = "",
        val velocityMph: Int = 0,
    ) : VoiceScoreAction()
    data class Play(val code: String, val zone: String = "", val notation: String = "") : VoiceScoreAction()
    data class Runner(val action: String, val targetBase: Int = 0, val label: String) : VoiceScoreAction()
    data object Undo : VoiceScoreAction()
    data object EndHalf : VoiceScoreAction()
    data class Unrecognized(val raw: String) : VoiceScoreAction()
}

object BallparkAudioController {

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var activeRecognizer: SpeechRecognizer? = null
    private var radioUtteranceCallback: ((Boolean) -> Unit)? = null

    fun ensureTts(context: Context, onReady: (() -> Unit)? = null) {
        if (tts != null && ttsReady) {
            onReady?.invoke()
            return
        }
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    tts?.setSpeechRate(0.97f)
                    tts?.setPitch(0.95f)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            BallparkDjController.duckVolume(true)
                            if (utteranceId?.startsWith("radio_recap_") == true) {
                                radioUtteranceCallback?.invoke(true)
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            BallparkDjController.duckVolume(false)
                            if (utteranceId?.startsWith("radio_recap_") == true) {
                                radioUtteranceCallback?.invoke(false)
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            BallparkDjController.duckVolume(false)
                            if (utteranceId?.startsWith("radio_recap_") == true) {
                                radioUtteranceCallback?.invoke(false)
                            }
                        }
                    })
                    ttsReady = true
                    onReady?.invoke()
                }
            }
        }
    }

    fun announceBatter(context: Context, teamName: String, batter: LineupSlot) {
        val posSpoken = when (batter.startPos.ifBlank { batter.primaryPos }) {
            "P" -> "the pitcher"
            "C" -> "the catcher"
            "1B" -> "first baseman"
            "2B" -> "second baseman"
            "3B" -> "third baseman"
            "SS" -> "shortstop"
            "LF" -> "left fielder"
            "CF" -> "center fielder"
            "RF" -> "right fielder"
            "DH", "DP" -> "designated hitter"
            else -> ""
        }
        val phrase = buildString {
            append("Now batting for $teamName, ")
            if (posSpoken.isNotBlank()) append("$posSpoken, ")
            append("number ${batter.number}, ${batter.name}!")
        }
        speak(context, phrase)
    }

    fun speak(context: Context, text: String) {
        ensureTts(context) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ballpark_pa_${System.nanoTime()}")
        }
    }

    /**
     * v21.0.0 Wave 4: Narrates the Spoken Post-Game Radio Box-Score Recap (~45s sportscaster audio)
     * with live play/stop callback tracking.
     */
    fun speakRadioRecap(
        context: Context,
        script: String,
        onPlayingChanged: (Boolean) -> Unit,
    ) {
        radioUtteranceCallback = onPlayingChanged
        ensureTts(context) {
            onPlayingChanged(true)
            tts?.speak(script, TextToSpeech.QUEUE_FLUSH, null, "radio_recap_${System.nanoTime()}")
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        BallparkDjController.duckVolume(false)
        radioUtteranceCallback?.invoke(false)
    }

    /**
     * Launches a single hands-free spoken command capture using Pixel offline/device SpeechRecognizer.
     */
    fun listenOnce(
        context: Context,
        onListeningState: (Boolean) -> Unit,
        onResult: (String, VoiceScoreAction) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Voice recognition is not available on this device.")
            return
        }
        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        activeRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onListeningState(true)
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() = onListeningState(false)
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                onListeningState(false)
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "Didn't catch a command — try saying 'Ball', 'Strike swinging', or 'Single to left'."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is required for hands-free voice scoring."
                    else -> "Voice input stopped (code $error)."
                }
                onError(msg)
                stopListening()
            }

            override fun onResults(results: Bundle?) {
                onListeningState(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val top = matches.firstOrNull().orEmpty()
                if (top.isBlank()) {
                    onError("No voice phrase detected.")
                } else {
                    val action = parseVoiceCommand(top)
                    onResult(top, action)
                }
                stopListening()
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching {
            activeRecognizer?.destroy()
        }
        activeRecognizer = null
    }

    /**
     * Pure Kotlin parser turning natural ballpark speech into structured [VoiceScoreAction]s.
     * Supports pitches (with optional spoken pitch type & MPH), phonetic fielding chains ("six to three",
     * "four six three double play", "error on third"), and base-runner events ("runner steals second",
     * "caught stealing", "wild pitch", "passed ball").
     */
    fun parseVoiceCommand(spokenRaw: String): VoiceScoreAction {
        val rawNorm = spokenRaw.trim().lowercase(Locale.US)
        if (rawNorm.isBlank()) return VoiceScoreAction.Unrecognized(spokenRaw)

        // Normalize spoken number chains (e.g. "six to three" -> "6-3", "four six three" -> "4-6-3")
        val wordDigits = mapOf(
            "one" to "1", "two" to "2", "three" to "3", "four" to "4", "five" to "5",
            "six" to "6", "seven" to "7", "eight" to "8", "nine" to "9",
        )
        var s = rawNorm
        for ((w, d) in wordDigits) {
            s = s.replace(Regex("\\b$w\\b"), d)
        }
        s = s.replace(Regex("\\b([1-9])\\s+to\\s+([1-9])\\s+to\\s+([1-9])\\b"), "$1-$2-$3")
            .replace(Regex("\\b([1-9])\\s+to\\s+([1-9])\\b"), "$1-$2")
            .replace("4 6 3", "4-6-3")
            .replace("6 4 3", "6-4-3")
            .replace("5 4 3", "5-4-3")
            .replace("3 6 3", "3-6-3")
            .replace("6 3", "6-3")
            .replace("4 3", "4-3")
            .replace("5 3", "5-3")
            .replace("1 3", "1-3")
            .replace("3 unassisted", "3u")

        val zone = when {
            s.contains("left center") -> "LCF"
            s.contains("right center") -> "RCF"
            s.contains("left") -> "LF"
            s.contains("center") -> "CF"
            s.contains("right") -> "RF"
            s.contains("short") -> "SS"
            s.contains("third") -> "3B"
            s.contains("second") -> "2B"
            s.contains("first") -> "1B"
            s.contains("catcher") -> "C"
            s.contains("pitcher") -> "P"
            else -> ""
        }

        val targetStealBase = when {
            s.contains("home") -> 4
            s.contains("third") || s.contains("3rd") -> 3
            s.contains("second") || s.contains("2nd") -> 2
            else -> 0
        }

        val pitchType = when {
            s.contains("4 seam") || s.contains("4-seam") || s.contains("fastball") || s.contains("heater") -> "4SFB"
            s.contains("2 seam") || s.contains("2-seam") || s.contains("sinker") -> "2SFB"
            s.contains("cutter") -> "CUT"
            s.contains("sweeper") -> "SWP"
            s.contains("slider") -> "SL"
            s.contains("curve") -> "CB"
            s.contains("change") -> "CH"
            s.contains("split") -> "SPL"
            s.contains("rise") -> "RISE"
            s.contains("drop") && !s.contains("dropped third") -> "DROP"
            else -> ""
        }
        val veloMph = Regex("\\b(10[0-8]|[3-9][0-9])\\b").find(s)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        return when {
            s == "undo" || s.contains("undo last") -> VoiceScoreAction.Undo
            s.contains("end inning") || s.contains("end half") -> VoiceScoreAction.EndHalf

            // Runner events ("runner steals second", "stolen base", "caught stealing", "wild pitch", "passed ball", "balk")
            s.contains("caught stealing") ->
                VoiceScoreAction.Runner("CS", targetStealBase, "Caught Stealing")
            s.contains("pick off") || s.contains("picked off") || s.contains("pickoff") ->
                VoiceScoreAction.Runner("PO", targetStealBase, "Picked Off")
            s.contains("stolen base") || s.contains("steals ") || s.startsWith("steal ") ->
                VoiceScoreAction.Runner("SB", targetStealBase, if (targetStealBase > 0) "Steal of ${if (targetStealBase == 4) "Home" else "${targetStealBase}B"}" else "Stolen Base")
            s.contains("wild pitch") ->
                VoiceScoreAction.Runner("WP", 0, "Wild Pitch")
            s.contains("passed ball") ->
                VoiceScoreAction.Runner("PB", 0, "Passed Ball")
            s == "balk" || s.contains("balk ") ->
                VoiceScoreAction.Runner("BK", 0, "Balk")

            // Plays in play & plate outcomes
            s.contains("home run") || s.contains("homer") || s.contains("grand slam") ->
                VoiceScoreAction.Play("HR", zone.ifBlank { "CF" }, "HR")
            s.contains("triple") -> VoiceScoreAction.Play("3B", zone, "3B")
            s.contains("double play") || s.contains("6-4-3") || s.contains("4-6-3") || s.contains("5-4-3") || s.contains("3-6-3") -> {
                val dpNote = when {
                    s.contains("4-6-3") -> "4-6-3"
                    s.contains("5-4-3") -> "5-4-3"
                    s.contains("3-6-3") -> "3-6-3"
                    else -> "6-4-3"
                }
                VoiceScoreAction.Play("DP", zone, dpNote)
            }
            s.contains("double") -> VoiceScoreAction.Play("2B", zone, "2B")
            s.contains("bunt single") -> VoiceScoreAction.Play("BUNT1B", zone, "Bunt 1B")
            s.contains("single") || s.contains("base hit") -> VoiceScoreAction.Play("1B", zone, "1B")
            s.contains("intentional walk") -> VoiceScoreAction.Play("IBB", notation = "IBB")
            s.contains("hit by pitch") || s.contains("hit batter") -> VoiceScoreAction.Play("HBP", notation = "HBP")
            s == "walk" || s.contains("base on balls") || s.contains("ball four") || s.contains("ball 4") ->
                VoiceScoreAction.Play("BB", notation = "BB")
            s.contains("dropped third") -> VoiceScoreAction.Play("D3K", notation = "D3K")
            s.contains("strikeout looking") || s.contains("struck out looking") || s.contains("called strike three") || s.contains("called strike 3") ->
                VoiceScoreAction.Play("KC", notation = "ꓘ")
            s.contains("strikeout") || s.contains("struck out") -> VoiceScoreAction.Play("K", notation = "K")
            s.contains("sac fly") || s.contains("sacrifice fly") -> {
                val sfNote = when (zone) { "LF" -> "SF7"; "RF" -> "SF9"; else -> "SF8" }
                VoiceScoreAction.Play("SF", zone.ifBlank { "CF" }, sfNote)
            }
            s.contains("sac bunt") || s.contains("sacrifice bunt") -> VoiceScoreAction.Play("SAC", notation = "SAC 1-3")
            s.contains("infield fly") -> VoiceScoreAction.Play("IFF", notation = "IFF")
            Regex("\\be[1-9]\\b").containsMatchIn(s) || s.contains("error") -> {
                val explicitE = Regex("\\be([1-9])\\b").find(s)?.groupValues?.getOrNull(1)?.let { "E$it" }
                val errNote = explicitE ?: when (zone) {
                    "P" -> "E1"; "C" -> "E2"; "1B" -> "E3"; "2B" -> "E4"; "3B" -> "E5"
                    "LF" -> "E7"; "CF" -> "E8"; "RF" -> "E9"; else -> "E6"
                }
                VoiceScoreAction.Play("ROE", zone.ifBlank { "SS" }, errNote)
            }
            s.contains("fielder's choice") || s.contains("fielders choice") -> VoiceScoreAction.Play("FC", zone, "FC")
            s.contains("3u") || s.contains("unassisted") -> VoiceScoreAction.Play("GO", "1B", "3U")
            s.contains("6-3") -> VoiceScoreAction.Play("GO", "SS", "6-3")
            s.contains("4-3") -> VoiceScoreAction.Play("GO", "2B", "4-3")
            s.contains("5-3") -> VoiceScoreAction.Play("GO", "3B", "5-3")
            s.contains("1-3") -> VoiceScoreAction.Play("GO", "P", "1-3")
            s.contains("ground out") || s.contains("groundout") || s.contains("grounds out") -> {
                val goNote = when (zone) { "2B" -> "4-3"; "3B" -> "5-3"; "P" -> "1-3"; "1B" -> "3U"; else -> "6-3" }
                VoiceScoreAction.Play("GO", zone.ifBlank { "SS" }, goNote)
            }
            Regex("\\bf[789]\\b").containsMatchIn(s) || s.contains("fly out") || s.contains("flyout") || s.contains("flies out") || s.contains("fly ball") -> {
                val fDigit = Regex("\\bf([789])\\b").find(s)?.groupValues?.getOrNull(1)
                val foNote = if (fDigit != null) "F$fDigit" else when (zone) { "LF" -> "F7"; "RF" -> "F9"; else -> "F8" }
                val foZone = when (foNote) { "F7" -> "LF"; "F9" -> "RF"; else -> zone.ifBlank { "CF" } }
                VoiceScoreAction.Play("FO", foZone, foNote)
            }
            s.contains("line out") || s.contains("lineout") || s.contains("lines out") ->
                VoiceScoreAction.Play("LO", zone.ifBlank { "SS" }, "L6")
            s.contains("pop out") || s.contains("popout") || s.contains("pops out") ->
                VoiceScoreAction.Play("PO", zone.ifBlank { "C" }, "P2")

            // Pitches
            s.contains("foul bunt") -> VoiceScoreAction.Pitch("FOUL_BUNT", "Foul Bunt", pitchType, veloMph)
            s.contains("foul") -> VoiceScoreAction.Pitch("FOUL", "Foul Ball", pitchType, veloMph)
            s.contains("swing") || s.contains("whiff") ->
                VoiceScoreAction.Pitch("SWINGING_STRIKE", "Swinging Strike", pitchType, veloMph)
            s.contains("looking") || s.contains("called strike") || s == "strike" || s.contains("strike") ->
                VoiceScoreAction.Pitch("CALLED_STRIKE", "Called Strike", pitchType, veloMph)
            s == "ball" || s.startsWith("ball ") || s.endsWith(" ball") ->
                VoiceScoreAction.Pitch("BALL", "Ball", pitchType, veloMph)
            else -> VoiceScoreAction.Unrecognized(spokenRaw)
        }
    }

    /**
     * Resolves a spoken [VoiceScoreAction.Runner] against the live base-runner state [st]
     * into an exact `RUNNER_EVENT` (or `null` if no eligible runner is on base).
     */
    fun resolveRunnerVoiceEvent(
        runnerAct: VoiceScoreAction.Runner,
        st: DerivedGameState,
    ): GameEvent? {
        val occupied = listOf(3, 2, 1).filter { st.bases[it] != null }
        if (occupied.isEmpty()) return null

        return when (runnerAct.action) {
            "SB" -> {
                val fromBase = if (runnerAct.targetBase in 2..4 && st.bases[runnerAct.targetBase - 1] != null) {
                    runnerAct.targetBase - 1
                } else {
                    occupied.first()
                }
                val toBase = (fromBase + 1).coerceAtMost(4)
                GameEvent(
                    type = "RUNNER_EVENT",
                    action = "SB",
                    runnerMoves = listOf(RunnerMove(from = fromBase, to = toBase, out = false, scored = toBase == 4)),
                )
            }
            "CS" -> {
                val fromBase = if (runnerAct.targetBase in 2..4 && st.bases[runnerAct.targetBase - 1] != null) {
                    runnerAct.targetBase - 1
                } else {
                    occupied.first()
                }
                val toBase = (fromBase + 1).coerceAtMost(4)
                GameEvent(
                    type = "RUNNER_EVENT",
                    action = "CS",
                    runnerMoves = listOf(RunnerMove(from = fromBase, to = toBase, out = true, scored = false)),
                )
            }
            "PO" -> {
                val fromBase = if (runnerAct.targetBase in 1..3 && st.bases[runnerAct.targetBase] != null) {
                    runnerAct.targetBase
                } else {
                    occupied.last()
                }
                GameEvent(
                    type = "RUNNER_EVENT",
                    action = "PO",
                    runnerMoves = listOf(RunnerMove(from = fromBase, to = fromBase, out = true, scored = false)),
                )
            }
            "WP", "PB", "BK" -> {
                val moves = occupied.map { b ->
                    val next = (b + 1).coerceAtMost(4)
                    RunnerMove(from = b, to = next, out = false, scored = next == 4)
                }
                GameEvent(
                    type = "RUNNER_EVENT",
                    action = runnerAct.action,
                    runnerMoves = moves,
                )
            }
            else -> null
        }
    }
}
