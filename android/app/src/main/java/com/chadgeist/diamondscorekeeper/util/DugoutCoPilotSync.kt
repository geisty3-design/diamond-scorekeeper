package com.chadgeist.diamondscorekeeper.util

import com.chadgeist.diamondscorekeeper.data.GameEntity
import com.chadgeist.diamondscorekeeper.data.TeamEntity
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import kotlin.math.abs

/**
 * v16.0.0: Live Dugout Co-Pilot Mode (6-Digit Room Code Native Phone-to-Phone Sync).
 * Lets the primary scorekeeper host a 6-digit Dugout Room Code while an assistant coach on a
 * second Android phone taps "Join Dugout Co-Pilot", enters the 6 digits, and receives live
 * native `GameModel` + `TeamModel` updates automatically inside the app (spray charts, pitch counts,
 * Catcher scorecard, and Pitch Smart rest alerts included!).
 */
object DugoutCoPilotSync {

    private const val RELAY_BASE = "https://ntfy.sh"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rng = SecureRandom()
    private var debounceJob: Job? = null

    fun normalizeCode(raw: String): String =
        raw.filter { it.isDigit() }.take(6)

    fun generateSixDigitCode(gameId: String = ""): String {
        if (gameId.isNotBlank()) {
            val hashed = (abs(gameId.hashCode()) % 900_000) + 100_000
            return hashed.toString()
        }
        return (100_000 + rng.nextInt(900_000)).toString()
    }

    private fun topicUrl(code: String): String =
        "$RELAY_BASE/dskcopilot-${normalizeCode(code)}"

    fun publishRoomPacketAsync(
        roomCode: String,
        game: GameModel,
        awayTeam: TeamModel?,
        homeTeam: TeamModel?,
    ) {
        val clean = normalizeCode(roomCode)
        if (clean.length != 6) return
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(420L)
            publishNow(clean, game, awayTeam, homeTeam)
        }
    }

    suspend fun publishNow(
        roomCode: String,
        game: GameModel,
        awayTeam: TeamModel?,
        homeTeam: TeamModel?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeCode(roomCode)
            require(clean.length == 6) { "Enter a 6-digit Dugout Co-Pilot code." }
            // Single-line compact JSON so ntfy line-delimited JSON poll parses cleanly
            val compactJson = GameHandoffManager.buildHandoffJson(
                game = game,
                awayTeam = awayTeam,
                homeTeam = homeTeam,
                prettyPrint = false,
            )
            val bytes = compactJson.toByteArray(Charsets.UTF_8)
            val conn = (URL(topicUrl(clean)).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7000
                readTimeout = 7000
                doOutput = true
                setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                setRequestProperty("Title", "Diamond Co-Pilot $clean (${game.away.shortName} @ ${game.home.shortName})")
                setRequestProperty("Priority", "2")
            }
            try {
                conn.outputStream.use { it.write(bytes) }
                val rc = conn.responseCode
                require(rc in 200..299) { "Relay HTTP $rc" }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun fetchLatestRoomPacket(
        roomCode: String,
    ): Result<Pair<GameEntity, List<TeamEntity>>?> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeCode(roomCode)
            require(clean.length == 6) { "Enter a 6-digit Dugout Co-Pilot code." }
            val pollUrl = "${topicUrl(clean)}/json?poll=1&since=8h"
            val conn = (URL(pollUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7500
                readTimeout = 7500
                setRequestProperty("Accept", "application/x-ndjson, application/json")
            }
            try {
                val rc = conn.responseCode
                require(rc in 200..299) { "Relay HTTP $rc" }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                var latestMessageJson: String? = null
                body.lineSequence().forEach { line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("{")) {
                        val env = runCatching { JSONObject(trimmed) }.getOrNull()
                        if (env != null && env.optString("event") == "message") {
                            val msg = env.optString("message", "").trim()
                            if (msg.startsWith("{") && msg.contains("diamond_game_handoff")) {
                                latestMessageJson = msg
                            }
                        }
                    }
                }
                latestMessageJson?.let { GameHandoffManager.parseHandoffJson(it) }
            } finally {
                conn.disconnect()
            }
        }
    }
}
