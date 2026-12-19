package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Base64
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.SideDerivedState
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Zero-Account Live Parent "Gameday Cast" + Assistant Coach "Dugout Second-Screen" Publisher:
 * - Generates instant scannable QR codes & shareable GitHub Pages URLs (`#cast=<id>` & `#dugout=<id>`)
 * - Streams real-time pitch-by-pitch scoreboards, Due-Up 1-2-3, Next-Inning Fair-Play Glove Rotations,
 *   Bullpen Pitch Counts, and 2-Strike Heatmaps over `ntfy.sh` SSE (`dsk-<castId>`).
 */
object GamedayCastPublisher {

    private const val WEB_BASE_URL = "https://geisty3-design.github.io/diamond-scorekeeper/"
    private const val RELAY_BASE_URL = "https://ntfy.sh/dsk-"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun buildSideDugoutJson(side: SideDerivedState, st: DerivedGameState): JSONObject {
        val dueUpArr = JSONArray()
        if (side.lineup.isNotEmpty()) {
            for (offset in 0 until minOf(3, side.lineup.size)) {
                val idx = (side.batterIdx + offset) % side.lineup.size
                val slot = side.lineup[idx]
                val bs = side.batterStats[slot.playerId]
                val line = if (bs != null) "${bs.h}-${bs.ab}" else "0-0"
                dueUpArr.put(
                    JSONObject().apply {
                        put("ord", idx + 1)
                        put("num", slot.number)
                        put("name", slot.name)
                        put("bats", slot.bats)
                        put("pos", slot.startPos)
                        put("line", line)
                    }
                )
            }
        }

        val projectedDef = if (st.rules.lineupMode == "continuous" && side.roster.size > 9) {
            ScoreEngine.buildFairPlayDefenseRotation(
                roster = side.roster,
                currentDefense = side.defense,
                fairPlayMap = side.fairPlay,
                fourOutfielders = st.rules.fourOutfielders,
                keepPitcher = true,
                keepCatcher = true,
            )
        } else {
            side.defense
        }

        val fieldOrder = if (st.rules.fourOutfielders) {
            listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "SF", "RF")
        } else {
            listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF")
        }

        val glovesArr = JSONArray()
        val assignedIds = mutableSetOf<String>()
        fieldOrder.forEach { pos ->
            val pid = projectedDef[pos]
            val p = side.findPlayer(pid)
            if (p != null) {
                assignedIds.add(p.playerId)
                glovesArr.put(
                    JSONObject().apply {
                        put("pos", pos)
                        put("player", "#${p.number} ${p.name}")
                    }
                )
            }
        }
        side.roster.filter { it.playerId !in assignedIds }.forEach { benchPlayer ->
            glovesArr.put(
                JSONObject().apply {
                    put("pos", "BN")
                    put("player", "#${benchPlayer.number} ${benchPlayer.name}")
                }
            )
        }

        val armsArr = JSONArray()
        val currentPid = side.defense["P"]
        side.roster
            .filter { it.playerId !in side.burnedPitcherIds }
            .sortedWith(
                compareByDescending<com.chadgeist.diamondscorekeeper.domain.LineupSlot> { it.playerId == currentPid }
                    .thenByDescending { side.pitcherStats[it.playerId]?.pitches ?: 0 }
                    .thenByDescending { it.primaryPos == "P" }
            )
            .take(7)
            .forEach { arm ->
                val ps = side.pitcherStats[arm.playerId]
                armsArr.put(
                    JSONObject().apply {
                        put("num", arm.number)
                        put("name", arm.name)
                        put("hand", arm.throwsHand)
                        put("p", ps?.pitches ?: 0)
                        put("ip", if (ps != null) ScoreEngine.formatIp(ps.outsRecorded) else "0.0")
                        put("active", arm.playerId == currentPid)
                    }
                )
            }

        return JSONObject().apply {
            put("short", side.shortName)
            put("name", side.name)
            put("dueUp", dueUpArr)
            put("gloves", glovesArr)
            put("arms", armsArr)
        }
    }

    fun buildFullCastJson(game: GameModel, st: DerivedGameState): JSONObject {
        val pitcher = st.currentPitcher
        val pStats = st.currentPitcherStats
        val batter = st.currentBatter
        val bStats = batter?.let { st.offense.batterStats[it.playerId] }

        val r1 = st.bases[1]?.let { st.offense.findPlayer(it.playerId)?.let { p -> "#${p.number} ${p.name}" } } ?: ""
        val r2 = st.bases[2]?.let { st.offense.findPlayer(it.playerId)?.let { p -> "#${p.number} ${p.name}" } } ?: ""
        val r3 = st.bases[3]?.let { st.offense.findPlayer(it.playerId)?.let { p -> "#${p.number} ${p.name}" } } ?: ""

        val recentPlays = JSONArray().apply {
            st.playLog.takeLast(8).asReversed().forEach { entry ->
                put("${if (entry.half == "top") "▲" else "▼"}${entry.inning} • ${entry.summary}")
            }
        }

        val recentFieldPlays = JSONArray().apply {
            st.playLog.filter { it.playCode.isNotBlank() }.takeLast(10).asReversed().forEach { entry ->
                put(
                    JSONObject().apply {
                        put("idx", entry.evIndex)
                        put("code", entry.playCode)
                        put("not", entry.notation)
                        put("bTo", entry.batterTo)
                        put("sx", (entry.sprayX ?: 0.5f).toDouble())
                        put("sy", (entry.sprayY ?: 0.42f).toDouble())
                        put("sum", "${if (entry.half == "top") "▲" else "▼"}${entry.inning} • ${entry.summary}")
                    }
                )
            }
        }

        val wxLine = buildString {
            if (game.rules.weatherSummary.isNotBlank()) append(game.rules.weatherSummary)
            if (game.rules.windMph > 0) {
                if (isNotEmpty()) append(" • ")
                append("Wind ${game.rules.windMph} mph ${game.rules.windDirLabel}".trim())
            }
        }

        val scoutJson = st.pitcherScouting?.let { sc ->
            val zonesObj = JSONObject()
            for (z in 1..13) {
                val cnt = sc.twoStrikeZoneCounts[z] ?: 0
                if (cnt > 0) zonesObj.put(z.toString(), cnt)
            }
            JSONObject().apply {
                put("name", sc.pitcherName)
                put("p", sc.totalPitches)
                put("sPct", sc.overallStrikePct)
                put("l15", sc.last15StrikePct)
                put("fps", sc.firstPitchStrikePct)
                put("tiring", sc.isFatiguing)
                put("headline", sc.fatigueHeadline)
                put("outPitch", sc.topPutAwayPitch)
                put("zones", zonesObj)
            }
        }

        return JSONObject().apply {
            put("id", st.liveCastId)
            put("ts", System.currentTimeMillis())
            put("dt", game.date)
            put("loc", game.location)
            put("tag", game.rules.seasonTag)
            put("wx", wxLine)
            put("dly", st.lightningDelayEpochMs)
            put("over", st.isOver)
            put("rsn", st.endReason)
            put("inn", st.inning)
            put("hlf", st.half)
            put("b", st.balls)
            put("s", st.strikes)
            put("o", st.outs)
            put("aS", st.away.shortName)
            put("aN", st.away.name)
            put("aC", st.away.colorHex)
            put("aR", st.away.runs)
            put("aH", st.away.hits)
            put("aE", st.away.errors)
            put("hS", st.home.shortName)
            put("hN", st.home.name)
            put("hC", st.home.colorHex)
            put("hR", st.home.runs)
            put("hH", st.home.hits)
            put("hE", st.home.errors)
            put("b1", r1)
            put("b2", r2)
            put("b3", r3)
            put(
                "bat",
                if (batter != null) {
                    "#${batter.number} ${batter.name} (${bStats?.h ?: 0}-${bStats?.ab ?: 0})"
                } else "—"
            )
            put(
                "pit",
                if (pitcher != null) {
                    "#${pitcher.number} ${pitcher.name} (${pStats?.pitches ?: 0}P • ${pStats?.k ?: 0}K)"
                } else "—"
            )
            put("awp", st.awayWinProbPct)
            put("hwp", st.homeWinProbPct)
            put("log", recentPlays)
            put("fplays", recentFieldPlays)
            put("awayDugout", buildSideDugoutJson(st.away, st))
            put("homeDugout", buildSideDugoutJson(st.home, st))
            if (scoutJson != null) put("scout", scoutJson)
        }
    }

    private fun buildCompactSnapshotB64(game: GameModel, st: DerivedGameState): String {
        val mini = JSONObject().apply {
            put("aS", st.away.shortName)
            put("aN", st.away.name)
            put("aC", st.away.colorHex)
            put("aR", st.away.runs)
            put("aH", st.away.hits)
            put("aE", st.away.errors)
            put("hS", st.home.shortName)
            put("hN", st.home.name)
            put("hC", st.home.colorHex)
            put("hR", st.home.runs)
            put("hH", st.home.hits)
            put("hE", st.home.errors)
            put("inn", st.inning)
            put("hlf", st.half)
            put("b", st.balls)
            put("s", st.strikes)
            put("o", st.outs)
            put("b1", if (st.bases[1] != null) "1" else "")
            put("b2", if (st.bases[2] != null) "1" else "")
            put("b3", if (st.bases[3] != null) "1" else "")
            put("over", st.isOver)
            put("loc", game.location.take(24))
        }
        return Base64.encodeToString(
            mini.toString().toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
    }

    /**
     * Compact URL-embedded fallback snapshot so scanning the QR code immediately renders the scoreboard
     * in 0ms even before the live SSE stream connects!
     */
    fun buildShareableCastUrl(game: GameModel, st: DerivedGameState): String {
        val b64 = buildCompactSnapshotB64(game, st)
        return "${WEB_BASE_URL}#cast=${st.liveCastId}&s=$b64"
    }

    /**
     * Read-only Dugout Coach Second-Screen URL for assistant coaches on an iPad or phone in the dugout.
     */
    fun buildDugoutCoachUrl(game: GameModel, st: DerivedGameState): String {
        val b64 = buildCompactSnapshotB64(game, st)
        return "${WEB_BASE_URL}#dugout=${st.liveCastId}&s=$b64"
    }

    /**
     * Two-Phone Backstop Fence Cam Crew URL — turns any spare phone on the backstop fence into a
     * 1080p live scorebug video recorder controlled in real time by the dugout scorekeeper!
     */
    fun buildFenceCamUrl(game: GameModel, st: DerivedGameState): String {
        val b64 = buildCompactSnapshotB64(game, st)
        return "${WEB_BASE_URL}#fencecam=${st.liveCastId}&s=$b64"
    }

    /**
     * Silently pushes the latest pitch-by-pitch snapshot to the live relay channel on a background thread.
     */
    fun publishSnapshotAsync(game: GameModel, st: DerivedGameState) {
        val payload = buildFullCastJson(game, st).toString()
        val channelId = st.liveCastId
        scope.launch {
            runCatching {
                val conn = (URL("$RELAY_BASE_URL$channelId").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 4000
                    readTimeout = 4000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Title", "${st.away.shortName} ${st.away.runs} - ${st.home.shortName} ${st.home.runs}")
                }
                conn.outputStream.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
                conn.responseCode
                conn.disconnect()
            }
        }
    }

    fun generateQrBitmap(url: String, sizePx: Int = 620): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        val darkTurf = Color.rgb(7, 22, 16)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) darkTurf else Color.WHITE
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    /**
     * Generates and shares a printable / shareable Backstop or Dugout Coach QR Poster PNG!
     */
    fun shareBackstopQrPoster(
        context: Context,
        game: GameModel,
        st: DerivedGameState,
        isDugoutMode: Boolean = false,
        modeOverride: String = "",
    ): Result<Unit> = runCatching {
        val mode = modeOverride.ifBlank { if (isDugoutMode) "dugout" else "cast" }
        val url = when (mode) {
            "dugout" -> buildDugoutCoachUrl(game, st)
            "fencecam" -> buildFenceCamUrl(game, st)
            else -> buildShareableCastUrl(game, st)
        }
        val qr = generateQrBitmap(url, 640)
        val w = 960
        val h = 1160
        val poster = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(poster)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(9, 30, 21) }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(243, 190, 88)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 34f
        }
        canvas.drawText(
            when (mode) {
                "dugout" -> "DUGOUT COACH SECOND-SCREEN BOARD"
                "fencecam" -> "BACKSTOP FENCE CAM CREW RECORDER"
                else -> "LIVE GAMEDAY SCOREBOARD CAST"
            },
            w / 2f,
            88f,
            goldPaint,
        )

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 52f
        }
        canvas.drawText("${st.away.shortName} vs ${st.home.shortName}", w / 2f, 158f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(174, 212, 193)
            textAlign = Paint.Align.CENTER
            textSize = 28f
        }
        val meta = listOf(game.date, game.location, game.rules.seasonTag).filter { it.isNotBlank() }.joinToString(" • ")
        canvas.drawText(meta, w / 2f, 206f, subPaint)

        val cardRect = RectF(130f, 255f, 830f, 955f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)
        canvas.drawBitmap(qr, 160f, 285f, null)

        canvas.drawText(
            if (isDugoutMode) "Due Up 1-2-3 • Next-Inning Gloves • Bullpen Pitch Counts • 2-Strike Scout"
            else "Scan with iPhone or Android Camera for Live Pitch-by-Pitch Scoreboard",
            w / 2f,
            1028f,
            subPaint,
        )
        goldPaint.textSize = 26f
        canvas.drawText("Channel Code: ${st.liveCastId.uppercase()} • Read-Only Live Sync", w / 2f, 1082f, goldPaint)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val prefix = if (isDugoutMode) "DugoutCoach_QR" else "GamedayCast_QR"
        val file = File(dir, "${prefix}_${st.away.shortName}_${st.home.shortName}.png")
        FileOutputStream(file).use { out -> poster.compress(Bitmap.CompressFormat.PNG, 100, out) }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                if (isDugoutMode) "Dugout Coach Live Ops Board (${st.away.shortName} at ${st.home.shortName}): $url"
                else "Watch ${st.away.name} at ${st.home.name} LIVE pitch-by-pitch: $url",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Live QR & Link"))
    }
}
