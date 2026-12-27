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
import com.chadgeist.diamondscorekeeper.domain.FinalScorePerformerRow
import com.chadgeist.diamondscorekeeper.domain.GameBallAward
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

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

    /**
     * v11.0.0: Generates a Pro Broadcast 1080x1350 Final Score + Inning Line Score + Beat-Writer Headline Graphic (.PNG)
     * paired directly with the full Sports-Page Beat-Writer Game Article in the share intent!
     */
    fun generateAndShareSportsPageBundle(context: Context, game: GameModel): Result<File> = runCatching {
        val st = ScoreEngine.deriveGameState(game)
        val story = ScoreEngine.buildBeatWriterGameRecap(game, st)
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Photographic Night Stadium Floodlights Header + Deep Emerald Canvas
        canvas.drawColor(Color.rgb(7, 22, 16))
        runCatching {
            val stadiumPhoto = BitmapFactory.decodeResource(context.resources, R.drawable.bg_stadium_hero)
            if (stadiumPhoto != null) {
                canvas.drawBitmap(stadiumPhoto, null, Rect(0, 0, W, 620), null)
                stadiumPhoto.recycle()
                val scrim = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, 620f,
                        intArrayOf(Color.argb(110, 7, 22, 16), Color.argb(248, 7, 22, 16)),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, W.toFloat(), 620f, scrim)
            }
        }

        val gold = Color.rgb(243, 190, 88)
        val emerald = Color.rgb(52, 211, 153)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 13, 36, 27) }
        val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 243, 190, 88)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 26f
            letterSpacing = 0.08f
        }
        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 40f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 226, 212)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 26f
        }
        val scoreBig = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 84f
            textAlign = Paint.Align.RIGHT
        }

        // 1. Newspaper Eyebrow + Beat-Writer Headline (2 wrapped lines)
        canvas.drawText("DIAMOND SPORTS DESK  •  ${story.dateline.take(46)}", 56f, 74f, eyePaint)
        val words = story.headline.split(" ")
        var line1 = ""
        var line2 = ""
        for (w in words) {
            if ((line1.length + w.length + 1) <= 38) {
                line1 = if (line1.isEmpty()) w else "$line1 $w"
            } else {
                line2 = if (line2.isEmpty()) w else "$line2 $w"
            }
        }
        canvas.drawText(line1, 56f, 128f, headPaint)
        if (line2.isNotBlank()) {
            canvas.drawText(line2.take(44), 56f, 176f, headPaint)
        }

        // 2. Broadcast Final Score + Inning-by-Inning R/H/E Line Score Box
        val boxRect = RectF(52f, 210f, W - 52f, 578f)
        canvas.drawRoundRect(boxRect, 40f, 40f, cardFill)
        canvas.drawRoundRect(boxRect, 40f, 40f, goldStroke)

        val clubPaint = Paint(headPaint).apply { textSize = 48f }
        canvas.drawText(st.away.name.take(19), 88f, 294f, clubPaint)
        canvas.drawText("${st.away.hits} H  •  ${st.away.errors} E", 88f, 332f, subPaint)
        canvas.drawText(st.away.runs.toString(), W - 92f, 308f, scoreBig)

        canvas.drawText(st.home.name.take(19), 88f, 404f, clubPaint)
        canvas.drawText("${st.home.hits} H  •  ${st.home.errors} E", 88f, 442f, subPaint)
        canvas.drawText(st.home.runs.toString(), W - 92f, 418f, scoreBig)

        // Mini Inning-by-Inning Line Score Strip inside Scoreboard Box
        val maxInn = kotlin.math.max(st.maxInning, st.regInnings).coerceIn(4, 9)
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        val hdrInnPaint = Paint(cellPaint).apply { color = gold; textSize = 21f }
        val startInnX = 210f
        val stepX = 64f
        canvas.drawText("CLUB", 120f, 492f, hdrInnPaint)
        canvas.drawText(st.away.shortName.take(4), 120f, 526f, cellPaint)
        canvas.drawText(st.home.shortName.take(4), 120f, 558f, cellPaint)

        for (inn in 1..maxInn) {
            val cx = startInnX + (inn - 1) * stepX
            canvas.drawText(inn.toString(), cx, 492f, hdrInnPaint)
            canvas.drawText((st.away.inningRuns[inn] ?: 0).toString(), cx, 526f, cellPaint)
            canvas.drawText((st.home.inningRuns[inn] ?: 0).toString(), cx, 558f, cellPaint)
        }
        val rheX = startInnX + maxInn * stepX + 20f
        listOf("R", "H", "E").forEachIndexed { idx, h ->
            val cx = rheX + idx * 60f
            canvas.drawText(h, cx, 492f, hdrInnPaint)
        }
        canvas.drawText("${st.away.runs}", rheX, 526f, Paint(cellPaint).apply { color = gold })
        canvas.drawText("${st.away.hits}", rheX + 60f, 526f, cellPaint)
        canvas.drawText("${st.away.errors}", rheX + 120f, 526f, cellPaint)
        canvas.drawText("${st.home.runs}", rheX, 558f, Paint(cellPaint).apply { color = gold })
        canvas.drawText("${st.home.hits}", rheX + 60f, 558f, cellPaint)
        canvas.drawText("${st.home.errors}", rheX + 120f, 558f, cellPaint)

        // 3. Turning Point & Top 3 Stars Box
        val starsRect = RectF(52f, 610f, W - 52f, H - 96f)
        canvas.drawRoundRect(starsRect, 38f, 38f, cardFill)
        canvas.drawText("★ TOP PERFORMERS & TURNING POINT", 88f, 666f, eyePaint)

        var y = 720f
        val starBold = Paint(headPaint).apply { textSize = 33f }
        story.topStars.forEach { star ->
            canvas.drawText("• ${star.take(46)}", 88f, y, starBold)
            y += 54f
        }

        y += 18f
        canvas.drawText("TURNING POINT", 88f, y, Paint(eyePaint).apply { color = emerald })
        y += 42f
        canvas.drawText(story.turningPoint.take(54), 88f, y, subPaint)
        if (story.turningPoint.length > 54) {
            y += 36f
            canvas.drawText(story.turningPoint.drop(54).take(54), 88f, y, subPaint)
        }

        y += 54f
        canvas.drawText("ON THE MOUND", 88f, y, eyePaint)
        y += 42f
        canvas.drawText(story.pitchingDecisionLine.take(56), 88f, y, subPaint)

        canvas.drawText("Diamond Scorekeeper Sports Desk  •  Ad-Free Game Recap", 56f, H - 40f, subPaint)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeAway = st.away.shortName.replace(Regex("[^A-Za-z0-9]"), "")
        val safeHome = st.home.shortName.replace(Regex("[^A-Za-z0-9]"), "")
        val outFile = File(dir, "SportsPageFinal_${game.date}_${safeAway}_${safeHome}.png")
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        outFile to story
    }.map { (pngFile, story) ->
        val fullText = buildString {
            appendLine("📰 ${story.headline}")
            appendLine(story.dateline)
            appendLine()
            story.paragraphs.forEach { p ->
                appendLine(p)
                appendLine()
            }
            if (story.topStars.isNotEmpty()) {
                appendLine("⭐ Top Performers:")
                story.topStars.forEach { s -> appendLine("• $s") }
            }
        }.trim()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, fullText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(share, "Share Sports-Page Story + Final Score Graphic")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        pngFile
    }

    /**
     * v21.0.0 Wave 4: Broadcast Post-Game "Final Score & Top Performers" Social Poster (1080x1350 .PNG).
     * Features stadium floodlights backdrop, Team Crests, Inning-by-Inning Line Score, Pitching Decision,
     * and Top 3 Real Player Stat Cards with Circular Portraits/Jersey Shields!
     */
    fun generateAndShareFinalScoreTopPerformersPoster(
        context: Context,
        game: GameModel,
        awayTeam: TeamModel? = null,
        homeTeam: TeamModel? = null,
    ): Result<File> = runCatching {
        val st = ScoreEngine.deriveGameState(game)
        val summary = ScoreEngine.buildFinalScorePosterSummary(game, st, awayTeam, homeTeam)
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // 1. Stadium Night Floodlights Backdrop + Emerald Gradient Scrim
        canvas.drawColor(Color.rgb(7, 22, 16))
        runCatching {
            val stadiumPhoto = BitmapFactory.decodeResource(context.resources, R.drawable.bg_stadium_hero)
            if (stadiumPhoto != null) {
                canvas.drawBitmap(stadiumPhoto, null, Rect(0, 0, W, 620), null)
                stadiumPhoto.recycle()
            }
        }
        val scrim = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, H.toFloat(),
                intArrayOf(Color.argb(120, 7, 22, 16), Color.argb(236, 9, 28, 20), Color.argb(252, 6, 18, 13)),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), scrim)

        val gold = Color.rgb(243, 190, 88)
        val emerald = Color.rgb(52, 211, 153)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(218, 13, 36, 27) }
        val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(155, 243, 190, 88)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 26f
            letterSpacing = 0.09f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 226, 212)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 26f
        }
        val clubNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 44f
        }
        val bigScorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 86f
            textAlign = Paint.Align.RIGHT
        }

        // Top Eyebrow & Venue Line
        canvas.drawText("DIAMOND BROADCAST  •  ${summary.statusBanner}", 58f, 78f, eyePaint)
        if (summary.dateAndVenue.isNotBlank()) {
            canvas.drawText(summary.dateAndVenue.take(54), 58f, 118f, subPaint)
        }

        // 2. Main Matchup Card with Team Crest Badges + R/H/E (y = 148..466)
        val scoreBox = RectF(52f, 148f, W - 52f, 466f)
        canvas.drawRoundRect(scoreBox, 40f, 40f, cardFill)
        canvas.drawRoundRect(scoreBox, 40f, 40f, goldStroke)

        drawPosterTeamCrest(canvas, 84f, 178f, 96f, summary.awayShort, summary.awayColorHex, gold)
        canvas.drawText(summary.awayName.take(20), 202f, 226f, clubNamePaint)
        canvas.drawText("${summary.awayHits} H  •  ${summary.awayErrors} E", 202f, 264f, subPaint)
        canvas.drawText("${summary.awayRuns}", W - 92f, 256f, bigScorePaint)

        canvas.drawLine(84f, 306f, W - 84f, 306f, Paint().apply { color = Color.argb(55, 255, 255, 255); strokeWidth = 2f })

        drawPosterTeamCrest(canvas, 84f, 334f, 96f, summary.homeShort, summary.homeColorHex, gold)
        canvas.drawText(summary.homeName.take(20), 202f, 382f, clubNamePaint)
        canvas.drawText("${summary.homeHits} H  •  ${summary.homeErrors} E", 202f, 420f, subPaint)
        canvas.drawText("${summary.homeRuns}", W - 92f, 412f, bigScorePaint)

        // 3. Official Inning-by-Inning Line Score Strip (y = 486..642)
        val lineBox = RectF(52f, 486f, W - 52f, 642f)
        canvas.drawRoundRect(lineBox, 30f, 30f, cardFill)
        val innCount = summary.inningNumbers.size.coerceAtLeast(1)
        val colStart = 186f
        val availInnW = (W - 52f - 210f - colStart).coerceAtLeast(240f)
        val stepX = (availInnW / innCount.toFloat()).coerceIn(38f, 64f)

        val cellHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        val cellVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 25f
            textAlign = Paint.Align.CENTER
        }
        val rowAbbr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 26f
        }

        canvas.drawText("TEAM", 84f, 526f, Paint(eyePaint).apply { textSize = 21f })
        canvas.drawText(summary.awayShort.take(5), 84f, 572f, rowAbbr)
        canvas.drawText(summary.homeShort.take(5), 84f, 616f, rowAbbr)

        summary.inningNumbers.forEachIndexed { idx, inn ->
            val cx = colStart + idx * stepX
            canvas.drawText("$inn", cx, 526f, cellHdr)
            canvas.drawText(summary.awayInningRuns.getOrElse(idx) { "—" }, cx, 572f, cellVal)
            canvas.drawText(summary.homeInningRuns.getOrElse(idx) { "—" }, cx, 616f, cellVal)
        }
        val rheBase = W - 228f
        listOf("R", "H", "E").forEachIndexed { i, h ->
            canvas.drawText(h, rheBase + i * 58f, 526f, cellHdr)
        }
        canvas.drawText("${summary.awayRuns}", rheBase, 572f, Paint(cellVal).apply { color = gold })
        canvas.drawText("${summary.awayHits}", rheBase + 58f, 572f, cellVal)
        canvas.drawText("${summary.awayErrors}", rheBase + 116f, 572f, cellVal)
        canvas.drawText("${summary.homeRuns}", rheBase, 616f, Paint(cellVal).apply { color = gold })
        canvas.drawText("${summary.homeHits}", rheBase + 58f, 616f, cellVal)
        canvas.drawText("${summary.homeErrors}", rheBase + 116f, 616f, cellVal)

        // 4. Pitching Decision Pill (y = 660..726)
        val decBox = RectF(52f, 660f, W - 52f, 726f)
        canvas.drawRoundRect(decBox, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 243, 190, 88) })
        canvas.drawRoundRect(decBox, 24f, 24f, Paint(goldStroke).apply { strokeWidth = 2f })
        val decText = if (summary.pitchingDecisionLine != "—") summary.pitchingDecisionLine else "PITCHING DECISIONS: —"
        canvas.drawText(decText.take(58), 84f, 702f, Paint(subPaint).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textSize = 25f })

        // 5. Top 3 Real Performers Section with Circular Portraits / Jersey Shields (y = 752..1260)
        canvas.drawText("★ TOP PERFORMERS", 58f, 782f, eyePaint)
        if (summary.topPerformers.isEmpty()) {
            val emptyBox = RectF(52f, 804f, W - 52f, 940f)
            canvas.drawRoundRect(emptyBox, 30f, 30f, cardFill)
            canvas.drawText("— No completed player stat lines recorded yet.", 84f, 882f, subPaint)
        } else {
            summary.topPerformers.forEachIndexed { idx, perf ->
                val topY = 804f + idx * 154f
                drawPerformerPosterCard(canvas, context, topY, perf, gold, emerald, cardFill, goldStroke)
            }
        }

        // Footer
        canvas.drawText("Diamond Scorekeeper  •  100% Verified Box Score & Top Performers", 58f, H - 36f, Paint(subPaint).apply { textSize = 23f })

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeAway = summary.awayShort.replace(Regex("[^A-Za-z0-9]"), "")
        val safeHome = summary.homeShort.replace(Regex("[^A-Za-z0-9]"), "")
        val outFile = File(dir, "FinalPoster_${game.date}_${safeAway}_${safeHome}.png")
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        outFile
    }.onSuccess { pngFile ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${game.away.name} vs ${game.home.name} — Final Score & Top Performers")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(share, "Share Final Score & Top Performers Poster")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun drawPosterTeamCrest(
        canvas: Canvas,
        left: Float,
        top: Float,
        size: Float,
        shortName: String,
        colorHex: String,
        gold: Int,
    ) {
        val rect = RectF(left, top, left + size, top + size)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = runCatching { Color.parseColor(colorHex) }.getOrDefault(Color.rgb(24, 56, 41))
        }
        canvas.drawRoundRect(rect, 26f, 26f, fill)
        canvas.drawRoundRect(
            rect,
            26f,
            26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                style = Paint.Style.STROKE
                strokeWidth = 3f
            },
        )
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (shortName.length >= 4) 26f else 31f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(shortName.take(4), rect.centerX(), rect.centerY() + 10f, txt)
    }

    private fun drawPerformerPosterCard(
        canvas: Canvas,
        context: Context,
        topY: Float,
        perf: FinalScorePerformerRow,
        gold: Int,
        emerald: Int,
        cardFill: Paint,
        goldStroke: Paint,
    ) {
        val box = RectF(52f, topY, W - 52f, topY + 138f)
        canvas.drawRoundRect(box, 30f, 30f, cardFill)
        canvas.drawRoundRect(box, 30f, 30f, Paint(goldStroke).apply { strokeWidth = 2f })

        val cx = 132f
        val cy = topY + 69f
        val rad = 48f
        val headBmp = loadPerformerHeadshot(context, perf.playerId, perf.photoUri)
        if (headBmp != null) {
            canvas.save()
            val clip = Path().apply { addCircle(cx, cy, rad, Path.Direction.CW) }
            canvas.clipPath(clip)
            canvas.drawBitmap(headBmp, null, RectF(cx - rad, cy - rad, cx + rad, cy + rad), null)
            canvas.restore()
            headBmp.recycle()
        } else {
            val shieldCol = runCatching { Color.parseColor(perf.colorHex) }.getOrDefault(Color.rgb(24, 56, 41))
            canvas.drawCircle(cx, cy, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = shieldCol })
            val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 32f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("#${perf.number}", cx, cy + 11f, numP)
        }
        canvas.drawCircle(
            cx,
            cy,
            rad,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                style = Paint.Style.STROKE
                strokeWidth = 3f
            },
        )

        val roleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 20f
        }
        val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 34f
        }
        val statP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 27f
        }

        canvas.drawText(perf.roleBadge, 204f, topY + 38f, roleP)
        canvas.drawText("#${perf.number} ${perf.name}".take(28), 204f, topY + 80f, nameP)
        canvas.drawText(perf.statLine.take(46), 204f, topY + 118f, statP)
    }

    private fun loadPerformerHeadshot(context: Context, playerId: String, photoUri: String): Bitmap? = runCatching {
        val model = PlayerPhotoManager.resolveHeadshotModel(playerId, photoUri) ?: return null
        when (model) {
            is File -> BitmapFactory.decodeFile(model.absolutePath)
            is String -> if (model.startsWith("http")) {
                val conn = (URL(model).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3500
                    readTimeout = 3500
                }
                try {
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                } finally {
                    conn.disconnect()
                }
            } else null
            is android.net.Uri -> context.contentResolver.openInputStream(model)?.use { BitmapFactory.decodeStream(it) }
            else -> null
        }
    }.getOrNull()
}
