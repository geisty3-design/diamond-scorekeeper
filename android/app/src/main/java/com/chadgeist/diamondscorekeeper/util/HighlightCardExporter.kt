package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.domain.GameBallAward
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import java.io.File
import java.io.FileOutputStream

/**
 * Generates a high-resolution 1080x1350 Ballpark Emerald & Gold Social Scoreboard + Player-of-the-Game
 * Highlight Card (.png) ready to share straight into BAND, parent group texts, or family chats.
 */
object HighlightCardExporter {

    private const val W = 1080
    private const val H = 1350

    fun generateAndShareHighlightPng(context: Context, game: GameModel): Result<File> = runCatching {
        val st = ScoreEngine.deriveGameState(game)
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Deep stadium emerald diagonal gradient + real photographic stadium header
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, W.toFloat(), H.toFloat(),
                intArrayOf(Color.rgb(7, 25, 18), Color.rgb(20, 58, 42), Color.rgb(12, 34, 25)),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bgPaint)
        runCatching {
            val stadiumPhoto = BitmapFactory.decodeResource(context.resources, R.drawable.bg_stadium_hero)
            if (stadiumPhoto != null) {
                canvas.drawBitmap(stadiumPhoto, null, Rect(0, 0, W, 560), null)
                stadiumPhoto.recycle()
                val scrim = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, 560f,
                        intArrayOf(Color.argb(120, 7, 22, 16), Color.argb(245, 7, 22, 16)),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, W.toFloat(), 560f, scrim)
            }
        }

        val gold = Color.rgb(243, 190, 88)
        val emerald = Color.rgb(52, 211, 153)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(195, 14, 34, 26) }
        val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 243, 190, 88)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 28f
            letterSpacing = 0.08f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 54f
        }
        val bigScorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 86f
        }
        val subLight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 228, 216)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 30f
        }
        val rowBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 34f
        }

        // Top Eyebrow & Meta
        val statusLabel = if (st.isOver) st.endReason.ifBlank { "FINAL SCORE" }.uppercase()
        else "LIVE • ${if (st.half == "top") "TOP" else "BOT"} ${st.inning}"
        canvas.drawText("DIAMOND SCOREKEEPER  •  $statusLabel", 64f, 88f, eyebrowPaint)
        val meta = "${game.date}${if (game.location.isNotBlank()) "  •  ${game.location}" else ""}"
        canvas.drawText(meta, 64f, 134f, subLight)

        // Main Scoreboard Bento Card
        val scoreBox = RectF(56f, 174f, W - 56f, 488f)
        canvas.drawRoundRect(scoreBox, 44f, 44f, cardFill)
        canvas.drawRoundRect(scoreBox, 44f, 44f, goldStroke)

        // Away Row
        canvas.drawText(st.away.name.take(20), 96f, 286f, titleWhite)
        canvas.drawText("${st.away.hits} H  •  ${st.away.errors} E", 96f, 328f, subLight)
        canvas.drawText(st.away.runs.toString(), W - 180f, 300f, bigScorePaint)

        // Divider
        canvas.drawLine(96f, 356f, W - 96f, 356f, Paint().apply { color = Color.argb(55, 255, 255, 255); strokeWidth = 2f })

        // Home Row
        canvas.drawText(st.home.name.take(20), 96f, 434f, titleWhite)
        canvas.drawText("${st.home.hits} H  •  ${st.home.errors} E", 96f, 472f, subLight)
        canvas.drawText(st.home.runs.toString(), W - 180f, 446f, bigScorePaint)

        // Compute Player of the Game (MVP)
        val allBatters = (st.away.batterStats.values.map { st.away.shortName to it } +
            st.home.batterStats.values.map { st.home.shortName to it })
        val topMvpBatter = allBatters.maxByOrNull { (_, b) ->
            b.hr * 10 + b.triples * 7 + b.doubles * 5 + b.h * 4 + b.rbi * 4 + b.r * 2 + b.qab * 2 + b.sb * 2
        }

        var curY = 536f
        if (topMvpBatter != null && (topMvpBatter.second.h > 0 || topMvpBatter.second.rbi > 0 || topMvpBatter.second.qab > 0)) {
            val (tmShort, b) = topMvpBatter
            val mvpBox = RectF(56f, curY, W - 56f, curY + 190f)
            val goldFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 243, 190, 88) }
            canvas.drawRoundRect(mvpBox, 38f, 38f, goldFill)
            canvas.drawRoundRect(mvpBox, 38f, 38f, goldStroke)

            canvas.drawText("★ PLAYER OF THE GAME ($tmShort)", 92f, curY + 54f, eyebrowPaint)
            canvas.drawText("#${b.number} ${b.name}", 92f, curY + 108f, titleWhite.apply { textSize = 46f })
            val statParts = buildList {
                add("${b.h}-for-${b.ab}")
                if (b.hr > 0) add("${b.hr} HR")
                if (b.doubles > 0) add("${b.doubles} 2B")
                if (b.triples > 0) add("${b.triples} 3B")
                if (b.rbi > 0) add("${b.rbi} RBI")
                if (b.r > 0) add("${b.r} R")
                if (b.sb > 0) add("${b.sb} SB")
                if (b.qab > 0) add("${b.qab} QAB")
            }
            canvas.drawText(statParts.joinToString("  •  "), 92f, curY + 156f, Paint(subLight).apply { color = emerald; typeface = Typeface.DEFAULT_BOLD })
            curY += 226f
        }

        // Game Highlights Card (Batting + Pitching Standouts)
        val hlBox = RectF(56f, curY, W - 56f, H - 110f)
        canvas.drawRoundRect(hlBox, 40f, 40f, cardFill)
        canvas.drawText("GAME STANDOUTS & PITCHING LINES", 92f, curY + 56f, eyebrowPaint)

        var lineY = curY + 110f
        val topHitters = allBatters
            .filter { (_, b) -> b.h > 0 || b.rbi > 0 || b.qab > 0 }
            .sortedByDescending { (_, b) -> b.h * 4 + b.rbi * 3 + b.hr * 5 + b.qab }
            .take(4)

        topHitters.forEach { (tm, b) ->
            val summary = "[$tm] #${b.number} ${b.name}: ${b.h}-${b.ab}, ${b.rbi} RBI, ${b.r} R${if (b.qab > 0) ", ${b.qab} QAB" else ""}"
            canvas.drawText(summary.take(44), 92f, lineY, rowBold)
            lineY += 52f
        }

        val allPitchers = (st.away.pitcherOrder.mapNotNull { st.away.pitcherStats[it]?.let { p -> st.away.shortName to p } } +
            st.home.pitcherOrder.mapNotNull { st.home.pitcherStats[it]?.let { p -> st.home.shortName to p } })
            .filter { (_, p) -> p.outsRecorded > 0 || p.pitches > 0 }
            .take(4)

        if (allPitchers.isNotEmpty()) {
            lineY += 16f
            allPitchers.forEach { (tm, p) ->
                val veloTag = if (p.maxVelocityMph > 0) " • ${p.maxVelocityMph} MPH" else ""
                val pLine = "[$tm P] #${p.number} ${p.name}: ${ScoreEngine.formatIp(p.outsRecorded)} IP, ${p.k} K, ${p.pitches} P$veloTag"
                canvas.drawText(pLine.take(46), 92f, lineY, subLight)
                lineY += 48f
            }
        }

        // Footer
        canvas.drawText("Scored Live on Diamond Scorekeeper  •  Pixel 10 Pro XL", 64f, H - 46f, subLight)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeAway = st.away.shortName.replace(Regex("[^A-Za-z0-9]"), "")
        val safeHome = st.home.shortName.replace(Regex("[^A-Za-z0-9]"), "")
        val outFile = File(dir, "HighlightCard_${game.date}_${safeAway}_${safeHome}.png")
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        outFile
    }.onSuccess { pngFile ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${game.away.name} at ${game.home.name} — Final Scoreboard Card")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(share, "Share Stadium Highlight Card to BAND / Messages")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /**
     * Generates a Photographic Topps/Stadium-Club style Game-Ball Award Card (.png) for BAND!
     */
    fun shareGameBallAwardPng(
        context: Context,
        award: GameBallAward,
        gameDate: String,
        matchupLabel: String,
    ): Result<File> = runCatching {
        val cardW = 1000
        val cardH = 1250
        val bmp = Bitmap.createBitmap(cardW, cardH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Photographic Macro Leather Baseball Backdrop
        runCatching {
            val bg = BitmapFactory.decodeResource(context.resources, R.drawable.bg_baseball_turf)
            if (bg != null) {
                canvas.drawBitmap(bg, null, Rect(0, 0, cardW, cardH), null)
                bg.recycle()
            }
        }
        val scrim = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, cardH.toFloat(),
                intArrayOf(Color.argb(135, 7, 22, 16), Color.argb(225, 7, 22, 16), Color.argb(248, 7, 22, 16)),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, cardW.toFloat(), cardH.toFloat(), scrim)

        val gold = Color.rgb(243, 190, 88)
        val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(RectF(44f, 44f, cardW - 44f, cardH - 44f), 46f, 46f, frameStroke)

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 34f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.1f
        }
        canvas.drawText(award.awardTitle, cardW / 2f, 130f, eyePaint)

        // Circular Player Photo or Jersey Shield in Center
        val cx = cardW / 2f
        val cy = 470f
        val rad = 220f
        val localBmp = if (award.photoUri.startsWith("/") && File(award.photoUri).exists()) {
            BitmapFactory.decodeFile(award.photoUri)
        } else null

        if (localBmp != null) {
            canvas.save()
            val clipPath = Path().apply { addCircle(cx, cy, rad, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            canvas.drawBitmap(localBmp, null, RectF(cx - rad, cy - rad, cx + rad, cy + rad), null)
            canvas.restore()
            localBmp.recycle()
        } else {
            val circleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = runCatching { Color.parseColor(award.colorHex) }.getOrDefault(Color.rgb(24, 56, 41))
            }
            canvas.drawCircle(cx, cy, rad, circleFill)
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 148f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("#${award.number}", cx, cy + 52f, numPaint)
        }
        canvas.drawCircle(cx, cy, rad, frameStroke)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 64f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("#${award.number} ${award.name}", cx, 800f, namePaint)

        val clubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 224, 206)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 36f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(award.teamName.uppercase(), cx, 862f, clubPaint)

        // Gold Stat Line Pill
        val pillRect = RectF(110f, 920f, cardW - 110f, 1030f)
        canvas.drawRoundRect(pillRect, 55f, 55f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(48, 243, 190, 88) })
        canvas.drawRoundRect(pillRect, 55f, 55f, frameStroke.apply { strokeWidth = 3f })
        val statPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 42f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(award.statLine, cx, 990f, statPaint)

        clubPaint.textSize = 28f
        canvas.drawText("$matchupLabel  •  $gameDate", cx, 1138f, clubPaint)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "GameBall_${award.number}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 96, it) }
        bmp.recycle()
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${award.awardTitle}: #${award.number} ${award.name} (${award.statLine})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Game Ball Award Card"))
    }
}
