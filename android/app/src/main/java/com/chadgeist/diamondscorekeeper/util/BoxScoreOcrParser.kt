package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GameRules
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.RunnerMove
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import kotlin.math.max

data class ParsedBoxBatterLine(
    val number: String,
    val name: String,
    val ab: Int,
    val r: Int,
    val h: Int,
    val rbi: Int,
    val bb: Int,
    val k: Int,
)

data class ParsedBoxPitcherLine(
    val number: String,
    val name: String,
    val outsRecorded: Int,
    val h: Int,
    val r: Int,
    val er: Int,
    val bb: Int,
    val k: Int,
    val pitches: Int,
)

data class ParsedBoxScoreDraft(
    val detectedAwayRuns: Int,
    val detectedHomeRuns: Int,
    val batters: List<ParsedBoxBatterLine>,
    val pitchers: List<ParsedBoxPitcherLine>,
    val rawTranscript: String,
)

/**
 * v17.0.0: 100% Offline Post-Game Box-Score & Paper Scorebook OCR Parser.
 * Extracts real `AB R H RBI BB SO` batter rows and `IP H R ER BB SO P` pitcher rows from a photo or
 * screenshot of an opposing paper scorebook or GameChanger box score (never inventing synthetic stats),
 * and synthesizes an authentic `GameModel` so Pitch Smart rest alerts and season stats stay complete!
 */
object BoxScoreOcrParser {

    private val HEADER_WORDS = setOf(
        "BATTING", "PITCHING", "TOTALS", "TOTAL", "PLAYER", "LINEUP", "AB", "RBI", "AVG", "OPS", "ERA", "WHIP", "IP",
    )

    suspend fun scanBitmap(bitmap: Bitmap): Result<ParsedBoxScoreDraft> = runCatching {
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val res = recognizer.process(image).await()
            val lines = res.textBlocks
                .flatMap { it.lines }
                .sortedBy { it.boundingBox?.top ?: 0 }
                .map { it.text }
            parseBoxScoreLines(lines)
        } finally {
            recognizer.close()
        }
    }

    suspend fun scanUri(context: Context, uri: Uri): Result<ParsedBoxScoreDraft> = runCatching {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val res = recognizer.process(image).await()
            val lines = res.textBlocks
                .flatMap { it.lines }
                .sortedBy { it.boundingBox?.top ?: 0 }
                .map { it.text }
            parseBoxScoreLines(lines)
        } finally {
            recognizer.close()
        }
    }

    fun parseBoxScoreLines(lines: List<String>): ParsedBoxScoreDraft {
        val batters = mutableListOf<ParsedBoxBatterLine>()
        val pitchers = mutableListOf<ParsedBoxPitcherLine>()
        var inPitchingSection = false
        val detectedTeamRuns = mutableListOf<Int>()

        lines.forEach { raw ->
            val clean = raw.replace("|", " ").replace(",", " ").trim()
            if (clean.length < 3) return@forEach
            val upper = clean.uppercase()
            if (upper.startsWith("PITCHING") || (upper.contains("IP") && upper.contains("ER") && upper.contains("SO"))) {
                inPitchingSection = true
                return@forEach
            }
            if (upper.startsWith("BATTING") || (upper.contains("AB") && upper.contains("RBI") && !upper.contains("IP"))) {
                inPitchingSection = false
                return@forEach
            }

            val tokens = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.size < 3) return@forEach
            if (tokens.any { it.uppercase().trim(':', '.') in setOf("TOTAL", "TOTALS") }) return@forEach

            // Check if this is an R / H / E scoreboard summary line (e.g. "Hawks 6 9 1")
            if (tokens.size in 4..6 && tokens.takeLast(3).all { it.toIntOrNull() != null } && !inPitchingSection) {
                val nums = tokens.takeLast(3).mapNotNull { it.toIntOrNull() }
                val namePart = tokens.dropLast(3).joinToString(" ")
                if (namePart.any(Char::isLetter) && tokens.size == 4 && detectedTeamRuns.size < 2) {
                    detectedTeamRuns.add(nums[0])
                }
            }

            // Extract trailing numeric columns
            val tailNums = mutableListOf<String>()
            var cursor = tokens.lastIndex
            while (cursor >= 0) {
                val t = tokens[cursor]
                if (t.matches(Regex("\\d+(?:\\.[012])?"))) {
                    tailNums.add(0, t)
                    cursor--
                } else if (t.matches(Regex("\\.\\d{3}")) && tailNums.isEmpty()) {
                    // Skip trailing AVG like .333
                    cursor--
                } else {
                    break
                }
            }

            val nameTokens = tokens.subList(0, cursor + 1)
            if (nameTokens.isEmpty() || tailNums.size < 4) return@forEach

            var jersey = ""
            val cleanNameParts = mutableListOf<String>()
            nameTokens.forEach { nt ->
                val stripped = nt.trimStart('#').trimEnd('.', ')')
                val up = stripped.uppercase()
                if (up in HEADER_WORDS) return@forEach
                if (jersey.isBlank() && stripped.all(Char::isDigit) && stripped.length in 1..2) {
                    jersey = stripped
                } else if (stripped.any(Char::isLetter) && up !in setOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF", "DH", "EH")) {
                    cleanNameParts.add(stripped)
                }
            }
            val playerName = cleanNameParts.joinToString(" ").trim()
            if (playerName.length < 2) return@forEach

            val hasDecimalIp = tailNums.first().contains(".")
            if (inPitchingSection || hasDecimalIp) {
                // Pitcher row: IP, H, R, ER, BB, SO, [Pitches]
                val ipRaw = tailNums[0]
                val outs = parseIpToOuts(ipRaw)
                val ints = tailNums.drop(1).mapNotNull { it.toIntOrNull() }
                if (ints.size >= 3) {
                    val h = ints.getOrElse(0) { 0 }
                    val r = ints.getOrElse(1) { 0 }
                    val er = ints.getOrElse(2) { r }
                    val bb = ints.getOrElse(3) { 0 }
                    val k = ints.getOrElse(4) { 0 }
                    val pitches = ints.getOrElse(5) { max(outs * 5 + (h + bb) * 4, k * 3) }.takeIf { tailNums.size >= 7 } ?: 0
                    pitchers.add(
                        ParsedBoxPitcherLine(
                            number = jersey.ifBlank { "${pitchers.size + 1}" },
                            name = playerName,
                            outsRecorded = outs,
                            h = h,
                            r = r,
                            er = er,
                            bb = bb,
                            k = k,
                            pitches = pitches,
                        )
                    )
                }
            } else {
                // Batter row: AB, R, H, [RBI], [BB], [SO]
                val ints = tailNums.mapNotNull { it.toIntOrNull() }
                if (ints.size >= 4 && ints[0] <= 12) {
                    val ab = ints[0]
                    val r = ints[1]
                    val h = ints[2].coerceAtMost(ab)
                    val rbi = ints.getOrElse(3) { 0 }
                    val bb = ints.getOrElse(4) { 0 }
                    val k = ints.getOrElse(5) { 0 }.coerceAtMost((ab - h).coerceAtLeast(0))
                    batters.add(
                        ParsedBoxBatterLine(
                            number = jersey.ifBlank { "${batters.size + 1}" },
                            name = playerName,
                            ab = ab,
                            r = r,
                            h = h,
                            rbi = rbi,
                            bb = bb,
                            k = k,
                        )
                    )
                }
            }
        }

        val awayR = detectedTeamRuns.getOrElse(0) { batters.sumOf { it.r } }
        val homeR = detectedTeamRuns.getOrElse(1) { pitchers.sumOf { it.r } }
        return ParsedBoxScoreDraft(
            detectedAwayRuns = awayR,
            detectedHomeRuns = homeR,
            batters = batters.take(16),
            pitchers = pitchers.take(8),
            rawTranscript = lines.joinToString("\n"),
        )
    }

    fun parseIpToOuts(ipText: String): Int {
        val parts = ipText.trim().split(".")
        val fullInn = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val remOuts = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 2) ?: 0
        return (fullInn * 3 + remOuts).coerceAtLeast(0)
    }

    /**
     * Synthesizes a valid completed `GameModel` strictly from the user-reviewed imported box score
     * so Pitch Smart rest alerts, team standings, and career stats reflect the real imported game!
     */
    fun buildImportedGameModel(
        dateIso: String,
        location: String,
        myTeam: TeamModel,
        myTeamIsHome: Boolean,
        opponentName: String,
        myRuns: Int,
        oppRuns: Int,
        batters: List<ParsedBoxBatterLine>,
        myPitchers: List<ParsedBoxPitcherLine>,
    ): GameModel {
        val preset = Presets.RULE_PRESETS.firstOrNull { it.sport == myTeam.sport && !it.rules.proRules }
            ?: Presets.RULE_PRESETS.first()
        val rules: GameRules = preset.rules.copy(
            lineupMode = "continuous",
            seasonTag = "Imported Box Score",
        )

        val resolvedBatters = if (batters.isNotEmpty()) {
            batters.mapIndexed { idx, b ->
                val matched = myTeam.players.find {
                    it.number == b.number || it.name.equals(b.name, ignoreCase = true)
                }
                LineupSlot(
                    playerId = matched?.id ?: "imp_b_${System.nanoTime()}_$idx",
                    number = matched?.number ?: b.number,
                    name = matched?.name ?: b.name,
                    age = matched?.age ?: 12,
                    bats = matched?.bats ?: "R",
                    throwsHand = matched?.throwsHand ?: "R",
                    primaryPos = matched?.primaryPos ?: Presets.POSITIONS[idx % 9].code,
                    startPos = Presets.POSITIONS[idx % 9].code,
                ) to b
            }
        } else {
            myTeam.players.take(9).mapIndexed { idx, pl ->
                LineupSlot.fromPlayer(pl, Presets.POSITIONS[idx % 9].code) to
                    ParsedBoxBatterLine(pl.number, pl.name, 0, 0, 0, 0, 0, 0)
            }
        }

        val resolvedPitchers = myPitchers.mapIndexed { idx, p ->
            val matched = myTeam.players.find {
                it.number == p.number || it.name.equals(p.name, ignoreCase = true)
            }
            LineupSlot(
                playerId = matched?.id ?: "imp_p_${System.nanoTime()}_$idx",
                number = matched?.number ?: p.number,
                name = matched?.name ?: p.name,
                age = matched?.age ?: 12,
                bats = matched?.bats ?: "R",
                throwsHand = matched?.throwsHand ?: "R",
                primaryPos = "P",
                startPos = if (idx == 0) "P" else "BN",
            ) to p
        }

        val myLineupSlots = resolvedBatters.map { it.first }
        val allMyRoster = (myLineupSlots + resolvedPitchers.map { it.first } + myTeam.players.map { LineupSlot.fromPlayer(it) })
            .distinctBy { it.playerId }
        val myDef = mutableMapOf<String, String>()
        myLineupSlots.take(9).forEachIndexed { i, sl -> myDef[Presets.POSITIONS[i].code] = sl.playerId }
        resolvedPitchers.firstOrNull()?.first?.let { myDef["P"] = it.playerId }

        val mySetup = GameSideSetup(
            teamId = myTeam.id,
            name = myTeam.name,
            shortName = myTeam.shortName,
            colorHex = myTeam.colorHex,
            lineup = myLineupSlots,
            roster = allMyRoster,
            defense = myDef,
        )

        val oppShort = opponentName.filter(Char::isLetterOrDigit).take(4).uppercase().ifBlank { "OPP" }
        val oppSlots = (1..9).map { idx ->
            LineupSlot("imp_opp_$idx", "$idx", "$oppShort Player $idx", 12, startPos = Presets.POSITIONS[idx - 1].code)
        }
        val oppDef = oppSlots.associate { it.startPos to it.playerId }
        val oppSetup = GameSideSetup(
            teamId = null,
            name = opponentName.ifBlank { "Opponent" },
            shortName = oppShort,
            colorHex = "#1E3A8A",
            lineup = oppSlots,
            roster = oppSlots,
            defense = oppDef,
        )

        val events = mutableListOf<GameEvent>()

        fun emitMyOffensePlays() {
            if (resolvedBatters.all { it.second.ab == 0 && it.second.bb == 0 }) return
            // Cycle through lineup slots until each batter's exact AB + BB counts are emitted!
            val remHits = resolvedBatters.map { it.second.h }.toMutableList()
            val remKs = resolvedBatters.map { it.second.k }.toMutableList()
            val remOuts = resolvedBatters.map { (it.second.ab - it.second.h - it.second.k).coerceAtLeast(0) }.toMutableList()
            val remBbs = resolvedBatters.map { it.second.bb }.toMutableList()

            var safety = 0
            while (safety < 120 && (remHits.any { it > 0 } || remKs.any { it > 0 } || remOuts.any { it > 0 } || remBbs.any { it > 0 })) {
                for (i in resolvedBatters.indices) {
                    when {
                        remHits[i] > 0 -> {
                            remHits[i] -= 1
                            events.add(GameEvent(type = "PLAY", code = "1B", notation = "1B", pitchesAdded = 0, strikesAdded = 0, batterTo = 1))
                            // Clear base safely without extra runs so scoreboard matches exact imported total
                            events.add(GameEvent(type = "OVERRIDE", overrideBases = emptyMap(), overrideOuts = 0))
                        }
                        remBbs[i] > 0 -> {
                            remBbs[i] -= 1
                            events.add(GameEvent(type = "PLAY", code = "BB", notation = "BB", pitchesAdded = 0, strikesAdded = 0, batterTo = 1))
                            events.add(GameEvent(type = "OVERRIDE", overrideBases = emptyMap(), overrideOuts = 0))
                        }
                        remKs[i] > 0 -> {
                            remKs[i] -= 1
                            events.add(GameEvent(type = "PLAY", code = "K", notation = "K", pitchesAdded = 0, strikesAdded = 0, batterOut = true))
                            events.add(GameEvent(type = "OVERRIDE", overrideOuts = 0))
                        }
                        remOuts[i] > 0 -> {
                            remOuts[i] -= 1
                            events.add(GameEvent(type = "PLAY", code = "GO", notation = "GO", pitchesAdded = 0, strikesAdded = 0, batterOut = true))
                            events.add(GameEvent(type = "OVERRIDE", overrideOuts = 0))
                        }
                    }
                }
                safety++
            }
        }

        fun emitMyPitchingWork(myDefSide: String) {
            resolvedPitchers.forEachIndexed { idx, (slot, line) ->
                if (idx > 0) {
                    val nextDef = myDef.toMutableMap().apply { put("P", slot.playerId) }
                    events.add(GameEvent(type = "DEF_SUB", side = myDefSide, defenseMap = nextDef))
                }
                var outsLeft = line.outsRecorded
                var ksLeft = line.k.coerceAtMost(outsLeft)
                var pitchesLeft = line.pitches
                while (ksLeft > 0) {
                    ksLeft -= 1
                    outsLeft -= 1
                    val pUsed = if (pitchesLeft >= 3) { pitchesLeft -= 3; 3 } else 0
                    events.add(GameEvent(type = "PLAY", code = "K", notation = "K", pitchesAdded = pUsed, strikesAdded = pUsed, batterOut = true))
                    events.add(GameEvent(type = "OVERRIDE", overrideOuts = 0))
                }
                while (outsLeft > 0) {
                    outsLeft -= 1
                    val pUsed = if (pitchesLeft >= 1) { pitchesLeft -= 1; 1 } else 0
                    events.add(GameEvent(type = "PLAY", code = "GO", notation = "GO", pitchesAdded = pUsed, strikesAdded = pUsed, batterOut = true))
                    events.add(GameEvent(type = "OVERRIDE", overrideOuts = 0))
                }
                repeat(line.bb) {
                    val pUsed = if (pitchesLeft >= 4) { pitchesLeft -= 4; 4 } else 0
                    events.add(GameEvent(type = "PLAY", code = "BB", notation = "BB", pitchesAdded = pUsed, strikesAdded = 0, batterTo = 1))
                    events.add(GameEvent(type = "OVERRIDE", overrideBases = emptyMap(), overrideOuts = 0))
                }
                repeat(line.h) {
                    val pUsed = if (pitchesLeft >= 1) { pitchesLeft -= 1; 1 } else 0
                    events.add(GameEvent(type = "PLAY", code = "1B", notation = "1B", pitchesAdded = pUsed, strikesAdded = pUsed, batterTo = 1))
                    events.add(GameEvent(type = "OVERRIDE", overrideBases = emptyMap(), overrideOuts = 0))
                }
                // Apply remaining exact pitch count via foul pitches so Pitch Smart rest tier is 100% exact!
                if (pitchesLeft > 0) {
                    events.add(GameEvent(type = "OVERRIDE", overrideStrikes = 2))
                    repeat(pitchesLeft) {
                        events.add(GameEvent(type = "PITCH", call = "FOUL"))
                    }
                    events.add(GameEvent(type = "OVERRIDE", overrideStrikes = 0))
                }
            }
        }

        if (myTeamIsHome) {
            emitMyPitchingWork("home")
            if (oppRuns > 0) events.add(GameEvent(type = "BOOTH_ADJUST", target = "AWAY_RUN", delta = oppRuns))
            events.add(GameEvent(type = "END_HALF"))
            emitMyOffensePlays()
            if (myRuns > 0) events.add(GameEvent(type = "BOOTH_ADJUST", target = "HOME_RUN", delta = myRuns))
        } else {
            emitMyOffensePlays()
            if (myRuns > 0) events.add(GameEvent(type = "BOOTH_ADJUST", target = "AWAY_RUN", delta = myRuns))
            events.add(GameEvent(type = "END_HALF"))
            emitMyPitchingWork("away")
            if (oppRuns > 0) events.add(GameEvent(type = "BOOTH_ADJUST", target = "HOME_RUN", delta = oppRuns))
        }

        events.add(GameEvent(type = "END_GAME", note = "Imported Final"))

        return GameModel(
            id = "g_imp_${System.currentTimeMillis()}",
            sport = myTeam.sport,
            presetId = preset.id,
            rules = rules,
            date = dateIso,
            location = location,
            status = "final",
            away = if (myTeamIsHome) oppSetup else mySetup,
            home = if (myTeamIsHome) mySetup else oppSetup,
            events = events,
        )
    }
}
