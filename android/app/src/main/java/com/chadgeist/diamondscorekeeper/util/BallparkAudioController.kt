package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import java.util.Locale

sealed class VoiceScoreAction {
    data class Pitch(val call: String, val label: String) : VoiceScoreAction()
    data class Play(val code: String, val zone: String = "", val notation: String = "") : VoiceScoreAction()
    data object Undo : VoiceScoreAction()
    data object EndHalf : VoiceScoreAction()
    data class Unrecognized(val raw: String) : VoiceScoreAction()
}

object BallparkAudioController {

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var activeRecognizer: SpeechRecognizer? = null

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
                        }

                        override fun onDone(utteranceId: String?) {
                            BallparkDjController.duckVolume(false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            BallparkDjController.duckVolume(false)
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
     */
    fun parseVoiceCommand(spokenRaw: String): VoiceScoreAction {
        val s = spokenRaw.trim().lowercase(Locale.US)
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
            else -> ""
        }

        return when {
            s == "undo" || s.contains("undo last") -> VoiceScoreAction.Undo
            s.contains("end inning") || s.contains("end half") -> VoiceScoreAction.EndHalf
            s.contains("home run") || s.contains("homer") || s.contains("grand slam") ->
                VoiceScoreAction.Play("HR", zone.ifBlank { "CF" }, "HR")
            s.contains("triple") -> VoiceScoreAction.Play("3B", zone, "3B")
            s.contains("double play") || s.contains("6-4-3") || s.contains("4-6-3") ->
                VoiceScoreAction.Play("DP", zone, if (s.contains("4-6-3")) "4-6-3 DP" else "6-4-3 DP")
            s.contains("double") -> VoiceScoreAction.Play("2B", zone, "2B")
            s.contains("bunt single") -> VoiceScoreAction.Play("BUNT1B", zone, "Bunt 1B")
            s.contains("single") || s.contains("base hit") -> VoiceScoreAction.Play("1B", zone, "1B")
            s.contains("intentional walk") -> VoiceScoreAction.Play("IBB", notation = "IBB")
            s.contains("hit by pitch") || s.contains("hit batter") -> VoiceScoreAction.Play("HBP", notation = "HBP")
            s == "walk" || s.contains("base on balls") -> VoiceScoreAction.Play("BB", notation = "BB")
            s.contains("dropped third") -> VoiceScoreAction.Play("D3K", notation = "D3K")
            s.contains("strikeout looking") || s.contains("struck out looking") -> VoiceScoreAction.Play("KC", notation = "ꓘ")
            s.contains("strikeout") || s.contains("struck out") -> VoiceScoreAction.Play("K", notation = "K")
            s.contains("sac fly") || s.contains("sacrifice fly") -> VoiceScoreAction.Play("SF", zone.ifBlank { "CF" }, "SF8")
            s.contains("sac bunt") || s.contains("sacrifice bunt") -> VoiceScoreAction.Play("SAC", notation = "SAC 1-3")
            s.contains("infield fly") -> VoiceScoreAction.Play("IFF", notation = "IFF")
            s.contains("error") -> VoiceScoreAction.Play("ROE", zone, "E6")
            s.contains("fielder's choice") || s.contains("fielders choice") -> VoiceScoreAction.Play("FC", zone, "FC")
            s.contains("6-3") || s.contains("6 to 3") -> VoiceScoreAction.Play("GO", "SS", "6-3")
            s.contains("4-3") || s.contains("4 to 3") -> VoiceScoreAction.Play("GO", "2B", "4-3")
            s.contains("5-3") || s.contains("5 to 3") -> VoiceScoreAction.Play("GO", "3B", "5-3")
            s.contains("ground out") || s.contains("groundout") || s.contains("grounds out") ->
                VoiceScoreAction.Play("GO", zone, "6-3")
            s.contains("fly out") || s.contains("flyout") || s.contains("flies out") ->
                VoiceScoreAction.Play("FO", zone, "F8")
            s.contains("line out") || s.contains("lineout") || s.contains("lines out") ->
                VoiceScoreAction.Play("LO", zone, "L6")
            s.contains("pop out") || s.contains("popout") || s.contains("pops out") ->
                VoiceScoreAction.Play("PO", zone, "P2")
            s.contains("foul") -> VoiceScoreAction.Pitch("FOUL", "Foul Ball")
            s.contains("swing") -> VoiceScoreAction.Pitch("SWINGING_STRIKE", "Swinging Strike")
            s.contains("looking") || s.contains("called strike") || s == "strike" ->
                VoiceScoreAction.Pitch("CALLED_STRIKE", "Called Strike")
            s == "ball" || s.startsWith("ball ") -> VoiceScoreAction.Pitch("BALL", "Ball")
            else -> VoiceScoreAction.Unrecognized(spokenRaw)
        }
    }
}
