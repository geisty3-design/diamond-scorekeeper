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
 * Zero-Account Live Parent & Fan "Gameday Cast" Publisher + Backstop QR Poster Generator:
 * - Generates an instant scannable QR Code & shareable GitHub Pages URL (`#cast=<id>&s=<snapshot>`)
 * - Streams real-time pitch-by-pitch updates over `ntfy.sh` SSE (`dsk-<castId>`) with zero sign-up or paywall!
 */
object GamedayCastPublisher {

    private const val WEB_BASE_URL = "https://geisty3-design.github.io/diamond-scorekeeper/"
    private const val RELAY_BASE_URL = "https://ntfy.sh/dsk-"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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

        return JSONObject().apply {
            put("id", st.liveCastId)
            put("ts", System.currentTimeMillis())
            put("dt", game.date)
            put("loc", game.location)
            put("tag", game.rules.seasonTag)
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
        }
    }

    /**
     * Compact URL-embedded fallback snapshot so scanning the QR code immediately renders the scoreboard
     * in 0ms even before the live SSE stream connects!
     */
    fun buildShareableCastUrl(game: GameModel, st: DerivedGameState): String {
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
        val b64 = Base64.encodeToString(
            mini.toString().toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
        return "${WEB_BASE_URL}#cast=${st.liveCastId}&s=$b64"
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
     * Generates and shares a printable / shareable Backstop QR Gameday Cast Poster PNG for BAND or bleachers!
     */
    fun shareBackstopQrPoster(context: Context, game: GameModel, st: DerivedGameState): Result<Unit> = runCatching {
        val url = buildShareableCastUrl(game, st)
        val qr = generateQrBitmap(url, 640)
        val w = 960
        val h = 1160
        val poster = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(poster)

        // Deep Ballpark Turf Background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(9, 30, 21) }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Gold Header Ribbon
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(243, 190, 88)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 34f
        }
        canvas.drawText("LIVE GAMEDAY SCOREBOARD CAST", w / 2f, 88f, goldPaint)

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

        // White Rounded Card holding QR Code
        val cardRect = RectF(130f, 255f, 830f, 955f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)
        canvas.drawBitmap(qr, 160f, 285f, null)

        canvas.drawText("Scan with iPhone or Android Camera for Live Pitch-by-Pitch Scoreboard", w / 2f, 1028f, subPaint)
        goldPaint.textSize = 26f
        canvas.drawText("Channel Code: ${st.liveCastId.uppercase()} • Zero App or Login Needed", w / 2f, 1082f, goldPaint)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "GamedayCast_QR_${st.away.shortName}_${st.home.shortName}.png")
        FileOutputStream(file).use { out -> poster.compress(Bitmap.CompressFormat.PNG, 100, out) }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Watch ${st.away.name} at ${st.home.name} LIVE pitch-by-pitch: $url")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Backstop QR & Live Gameday Link"))
    }
}
