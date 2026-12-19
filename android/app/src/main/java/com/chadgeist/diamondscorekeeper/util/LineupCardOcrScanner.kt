package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * 100% Offline On-Device Paper Lineup Card Scanner powered by Google ML Kit Text Recognition.
 * Turns a quick camera snap or photo of an opposing coach's handwritten/printed lineup card into
 * structured [PlayerModel] entries (jersey #, full name, and fielding position).
 */
object LineupCardOcrScanner {

    private val POS_NUMBER_MAP = mapOf(
        "1" to "P",
        "2" to "C",
        "3" to "1B",
        "4" to "2B",
        "5" to "3B",
        "6" to "SS",
        "7" to "LF",
        "8" to "CF",
        "9" to "RF",
        "10" to "SF",
    )

    private val VALID_POS_CODES = setOf(
        "P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF", "SF", "DH", "DP", "EH", "EP", "FLEX", "OF", "IF",
    )

    private val NOISE_WORDS = setOf(
        "LINEUP", "BATTING", "ORDER", "PLAYER", "NAME", "POS", "POSITION",
        "JERSEY", "TEAM", "DATE", "COACH", "SUBSTITUTES", "SUBS", "BENCH", "INNING",
    )

    suspend fun scanBitmap(bitmap: Bitmap): Result<List<PlayerModel>> = runCatching {
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val result = recognizer.process(image).await()
            val orderedLines = result.textBlocks
                .flatMap { it.lines }
                .sortedBy { it.boundingBox?.top ?: 0 }
                .map { it.text }
            parseLineupLines(orderedLines)
        } finally {
            recognizer.close()
        }
    }

    suspend fun scanUri(context: Context, uri: Uri): Result<List<PlayerModel>> = runCatching {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val result = recognizer.process(image).await()
            val orderedLines = result.textBlocks
                .flatMap { it.lines }
                .sortedBy { it.boundingBox?.top ?: 0 }
                .map { it.text }
            parseLineupLines(orderedLines)
        } finally {
            recognizer.close()
        }
    }

    fun parseLineupLines(lines: List<String>): List<PlayerModel> {
        val parsed = mutableListOf<PlayerModel>()
        val fallbackPositions = listOf("CF", "SS", "1B", "3B", "RF", "C", "2B", "LF", "P")

        lines.forEach { raw ->
            val cleaned = raw
                .replace("|", " ")
                .replace("—", " ")
                .replace("-", " ")
                .replace(",", " ")
                .trim()
            if (cleaned.length < 3) return@forEach

            val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.isEmpty()) return@forEach
            val upperAll = tokens.map { it.uppercase().trimEnd('.', ':', ')') }
            if (upperAll.all { it in NOISE_WORDS || it.all(Char::isDigit) }) return@forEach

            var idx = 0
            // 1. Strip optional leading batting order slot ("1.", "2)", "3") if followed by another number or #jersey
            val firstClean = tokens[0].trimEnd('.', ')', ':')
            if (firstClean.toIntOrNull() in 1..15 && tokens.size >= 3) {
                val secondClean = tokens[1].trimStart('#').trimEnd('.', ')')
                if (secondClean.toIntOrNull() != null || tokens[1].startsWith("#")) {
                    idx = 1
                }
            }

            var jersey = ""
            var pos = ""
            val nameParts = mutableListOf<String>()

            // 2. Check leading jersey #
            if (idx < tokens.size) {
                val cand = tokens[idx].trimStart('#').trimEnd('.', ':')
                if (cand.all(Char::isDigit) && cand.length in 1..3) {
                    jersey = cand
                    idx++
                }
            }

            // 3. Check trailing position token or jersey token
            var endIdx = tokens.lastIndex
            if (endIdx >= idx) {
                val lastUp = tokens[endIdx].uppercase().trim('.', '(', ')')
                when {
                    lastUp in VALID_POS_CODES -> {
                        pos = when (lastUp) {
                            "EH", "EP" -> "DH"
                            "OF" -> "LF"
                            "IF" -> "2B"
                            "FLEX" -> "P"
                            else -> lastUp
                        }
                        endIdx--
                    }
                    POS_NUMBER_MAP.containsKey(lastUp) && tokens.size >= 3 -> {
                        pos = POS_NUMBER_MAP[lastUp] ?: ""
                        endIdx--
                    }
                }
            }

            // Check if jersey # was written after the player's name
            if (jersey.isBlank() && endIdx >= idx) {
                val tailCand = tokens[endIdx].trimStart('#')
                if (tailCand.all(Char::isDigit) && tailCand.length in 1..2) {
                    jersey = tailCand
                    endIdx--
                }
            }

            for (k in idx..endIdx) {
                val tok = tokens[k].trim()
                val up = tok.uppercase().trim('.', ':')
                if (up in NOISE_WORDS) continue
                if (tok.startsWith("#") && tok.drop(1).all(Char::isDigit) && jersey.isBlank()) {
                    jersey = tok.drop(1)
                } else if (tok.any(Char::isLetter)) {
                    nameParts.add(tok)
                }
            }

            val fullName = nameParts.joinToString(" ").trim()
            if (fullName.length >= 2) {
                val slotNum = parsed.size
                val resolvedPos = pos.ifBlank { fallbackPositions[slotNum % fallbackPositions.size] }
                val resolvedJersey = jersey.ifBlank { "${slotNum + 1}" }
                parsed.add(
                    PlayerModel(
                        id = "ocr_pl_${System.nanoTime()}_$slotNum",
                        number = resolvedJersey,
                        name = fullName,
                        age = 12,
                        bats = "R",
                        throwsHand = "R",
                        primaryPos = resolvedPos,
                    )
                )
            }
        }
        return parsed.take(18)
    }
}
