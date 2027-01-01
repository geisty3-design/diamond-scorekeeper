package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.CageHittingSessionLog
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * v27.2.0 Phase II Wave 2: Encouraging 1-Page Individual Player Mid-Season Coaching Card (.PDF).
 * Built 100% from real scored games and real 9-zone cage logs ("—" wherever 0 sample size),
 * grounded in positive, Scout-Law-aligned youth development cues and open-day practice goals.
 */
object HitterCoachingCardExporter {

    private const val PAGE_W = 612 // US Letter Portrait 8.5" x 11" (72 dpi)
    private const val PAGE_H = 792

    fun generateAndSharePlayerCoachingCardPdf(
        context: Context,
        player: PlayerModel,
        team: TeamModel,
        allGames: List<GameModel>,
        cageLogs: List<CageHittingSessionLog> = emptyList(),
        customCoachNote: String = "",
    ): Result<File> = runCatching {
        val career = ScoreEngine.buildPlayerCareerCard(player, team, allGames)
        val report = ScoreEngine.buildHitterApproachLabReport(player, team, allGames, cageLogs)
        val qab = report.qab
        val traj = report.trajectory
        val openPracticeDate = ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val clubColor = runCatching { Color.parseColor(team.colorHex) }.getOrDefault(Color.rgb(15, 48, 34))
        val emerald = Color.rgb(11, 38, 27)
        val gold = Color.rgb(217, 158, 43)
        val slate900 = Color.rgb(15, 23, 42)
        val slate600 = Color.rgb(71, 85, 105)
        val cardFill = Color.rgb(248, 250, 252)
        val cardBorder = Color.rgb(203, 213, 225)

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
        }
        val hdrTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 18.5f
        }
        val hdrMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 9.8f
        }
        val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 11f
        }
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 8.4f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10.5f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 9.3f
        }

        fun drawCardBox(l: Float, t: Float, r: Float, b: Float) {
            val rect = RectF(l, t, r, b)
            c.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardFill })
            c.drawRoundRect(
                rect,
                10f,
                10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cardBorder
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                },
            )
        }

        // 1. Header Banner with Jersey Number Badge
        c.drawRoundRect(
            RectF(24f, 18f, PAGE_W - 24f, 92f),
            12f,
            12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clubColor },
        )
        c.drawRoundRect(
            RectF(34f, 28f, 84f, 82f),
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 255, 255) },
        )
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = 18f
        }
        c.drawText("#${player.number}", 59f, 61f, numPaint)

        c.drawText("MID-SEASON HITTER APPROACH & PLAYER DEVELOPMENT CARD", 96f, 37f, eyePaint)
        c.drawText("${player.name}  •  ${team.name}", 96f, 59f, hdrTitlePaint)
        val posStr = listOf(player.primaryPos, player.secondaryPos).filter { it.isNotBlank() }.joinToString("/")
            .ifBlank { "ATH" }
        c.drawText(
            "Pos: $posStr  •  Bats/Throws: ${player.bats}/${player.throwsHand}  •  Age ${player.age}  •  Verified ${ScoreEngine.todayIso()}",
            96f,
            77f,
            hdrMetaPaint,
        )

        // 2. Real Season Slash, Discipline & Speed Strip (y = 102..164)
        drawCardBox(24f, 102f, PAGE_W - 24f, 164f)
        c.drawText("1. VERIFIED SEASON SLASH, PLATE DISCIPLINE & SPEED SPLITS", 34f, 118f, secTitlePaint)
        val h1bStr = if (player.bestHomeToFirstSec > 0.0) String.format(Locale.US, "%.2fs", player.bestHomeToFirstSec) else "—"
        val f3bStr = if (player.bestFirstToThirdSec > 0.0) String.format(Locale.US, "%.2fs", player.bestFirstToThirdSec) else "—"
        val slashCols = listOf(
            "GP / PA" to "${career.gp} / ${qab.totalPa}",
            "AVG" to if (qab.totalPa > 0) career.avg else "—",
            "OBP" to if (qab.totalPa > 0) career.obp else "—",
            "SLG" to if (qab.totalPa > 0) career.slg else "—",
            "OPS" to if (qab.totalPa > 0) career.ops else "—",
            "QAB %" to qab.qabPctText,
            "Z-SWING %" to report.inZoneSwingPctText,
            "CHASE %" to report.chasePctText,
            "H→1B / 1B→3B" to "$h1bStr / $f3bStr",
        )
        val colW = (PAGE_W - 68f) / slashCols.size
        slashCols.forEachIndexed { idx, (k, v) ->
            val x = 34f + idx * colW
            c.drawText(k, x, 136f, lblPaint)
            c.drawText(v, x, 152f, valPaint)
        }

        // 3. Granular Quality At-Bat (QAB) Wins Breakdown (y = 174..252)
        drawCardBox(24f, 174f, PAGE_W - 24f, 252f)
        c.drawText(
            "2. QUALITY AT-BAT (QAB) TEAM-FIRST WINS  •  ${qab.totalQab} QAB in ${qab.totalPa} PA (${qab.qabPctText})",
            34f,
            190f,
            secTitlePaint,
        )
        val qabMetrics = listOf(
            "Hard Contact" to "${qab.hardContactCount}",
            "6+ Pitch Battles" to "${qab.sixPlusPitchBattles}",
            "Runner Advanced" to "${qab.runnerAdvancedOuts}",
            "Walks & HBP" to "${qab.walksAndHbp}",
            "2-Out RBI Plays" to "${qab.twoOutRbiPlays}",
            "SAC Bunts / SF" to "${qab.sacBuntsAndFlies}",
        )
        val qColW = (PAGE_W - 68f) / qabMetrics.size
        qabMetrics.forEachIndexed { idx, (k, v) ->
            val x = 34f + idx * qColW
            c.drawText(k, x, 208f, lblPaint)
            c.drawText(v, x, 224f, valPaint)
        }
        c.drawText(qab.encouragingSummaryNote.take(108), 34f, 242f, bodyPaint)

        // 4. Count-Leverage Batting Splits Table (y = 262..392)
        drawCardBox(24f, 262f, PAGE_W - 24f, 392f)
        c.drawText("3. COUNT-LEVERAGE BATTING SPLITS (FINISHING COUNT AT PA END)", 34f, 278f, secTitlePaint)
        val tblX = floatArrayOf(34f, 194f, 232f, 270f, 308f, 346f, 384f, 430f, 478f, 526f)
        val tblHeaders = listOf("COUNT LEVERAGE BUCKET", "PA", "AB", "H", "XBH", "BB", "K", "AVG", "OBP", "SLG")
        tblHeaders.forEachIndexed { i, h -> c.drawText(h, tblX[i], 295f, lblPaint) }
        c.drawLine(34f, 300f, PAGE_W - 34f, 300f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBorder })

        var rowY = 315f
        report.countSplits.forEach { sp ->
            c.drawText(sp.bucketLabel, tblX[0], rowY, bodyPaint)
            c.drawText("${sp.pa}", tblX[1], rowY, bodyPaint)
            c.drawText("${sp.ab}", tblX[2], rowY, bodyPaint)
            c.drawText("${sp.hits}", tblX[3], rowY, bodyPaint)
            c.drawText("${sp.xbh}", tblX[4], rowY, bodyPaint)
            c.drawText("${sp.bb}", tblX[5], rowY, bodyPaint)
            c.drawText("${sp.k}", tblX[6], rowY, bodyPaint)
            c.drawText(sp.avgText, tblX[7], rowY, valPaint)
            c.drawText(sp.obpText, tblX[8], rowY, bodyPaint)
            c.drawText(sp.slgText, tblX[9], rowY, valPaint)
            rowY += 16.5f
        }

        // 5. Left Card: Batted-Ball Trajectory & Spray Profile (x = 24..314, y = 402..594)
        drawCardBox(24f, 402f, 314f, 594f)
        c.drawText("4. TRAJECTORY & SPRAY PROFILE (${traj.ballsInPlay} BIP)", 34f, 418f, secTitlePaint)
        val trajItems = listOf(
            "Line Drive %" to "${traj.ldPctText} (${traj.lineDrives})",
            "Ground Ball %" to "${traj.gbPctText} (${traj.groundBalls})",
            "Fly Ball %" to "${traj.fbPctText} (${traj.flyBalls})",
            "Pop-Up %" to "${traj.popUpPctText} (${traj.popUps})",
            "GB / FB Ratio" to traj.gbFbRatioText,
            "Pull / Ctr / Oppo" to "${traj.pullPctText} / ${traj.centerPctText} / ${traj.oppoPctText}",
        )
        var ty = 438f
        trajItems.forEach { (k, v) ->
            c.drawText(k, 34f, ty, lblPaint)
            c.drawText(v, 148f, ty, valPaint)
            ty += 19f
        }
        c.drawText(traj.tendencyHeadline.take(54), 34f, 562f, bodyPaint)
        if (traj.tendencyHeadline.length > 54) {
            c.drawText(traj.tendencyHeadline.drop(54).take(56), 34f, 576f, bodyPaint)
        }

        // 6. Right Card: 9-Zone + Chase Scorebook Damage Grid (x = 324..588, y = 402..594)
        drawCardBox(324f, 402f, PAGE_W - 24f, 594f)
        val activeGrid = if (report.damageZoneGrid.coreZones.any { it.valueLabel != "—" }) {
            report.damageZoneGrid
        } else {
            report.cageZoneGrid
        }
        c.drawText("5. 9-ZONE ${activeGrid.metricLabel} GRID", 334f, 418f, secTitlePaint)
        c.drawText(activeGrid.subtitle.take(44), 334f, 431f, lblPaint)

        val gridL = 382f
        val gridT = 442f
        val cellW = 48f
        val cellH = 36f
        val cMap = activeGrid.coreZones.associateBy { it.zone }
        val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10f
        }
        val zIdxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 255, 255, 255)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 7.5f
        }
        for (z in 1..9) {
            val col = (z - 1) % 3
            val row = (z - 1) / 3
            val l = gridL + col * cellW
            val t = gridT + row * cellH
            val cell = cMap[z]
            val fillCol = when {
                cell == null || cell.valueLabel == "—" -> Color.rgb(100, 116, 139)
                cell.heat >= 0.72f -> Color.rgb(190, 38, 51)
                cell.heat >= 0.50f -> Color.rgb(217, 119, 6)
                else -> Color.rgb(37, 99, 235)
            }
            c.drawRect(l, t, l + cellW, t + cellH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillCol })
            c.drawRect(
                l,
                t,
                l + cellW,
                t + cellH,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f
                },
            )
            c.drawText("$z", l + 4f, t + 10f, zIdxPaint)
            c.drawText(cell?.valueLabel ?: "—", l + cellW / 2f, t + 23f, cellTextPaint)
        }
        // Home Plate Pentagon beneath 3x3 strike zone
        val plateCx = gridL + (cellW * 1.5f)
        val plateTop = gridT + cellH * 3f + 8f
        val platePath = Path().apply {
            moveTo(plateCx - 22f, plateTop)
            lineTo(plateCx + 22f, plateTop)
            lineTo(plateCx + 22f, plateTop + 10f)
            lineTo(plateCx, plateTop + 22f)
            lineTo(plateCx - 22f, plateTop + 10f)
            close()
        }
        c.drawPath(platePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) })
        c.drawPath(
            platePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slate600
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            },
        )

        // 7. Encouraging Scout-Law-Aligned Open-Day Practice Focus Cues & Coach Note (y = 604..734)
        drawCardBox(24f, 604f, PAGE_W - 24f, 734f)
        c.drawText(
            "6. ENCOURAGING NEXT-PRACTICE FOCUS GOALS (NEXT OPEN PRACTICE DAY: $openPracticeDate • MON/TUE/SAT)",
            34f,
            620f,
            secTitlePaint,
        )
        var cueY = 639f
        report.encouragingFocusCues.take(2).forEachIndexed { idx, cue ->
            val clean = "${idx + 1}. $cue"
            c.drawText(clean.take(102), 34f, cueY, bodyPaint)
            if (clean.length > 102) {
                cueY += 13f
                c.drawText("    ${clean.drop(102).take(102)}", 34f, cueY, bodyPaint)
            }
            cueY += 18f
        }
        val noteText = customCoachNote.trim().ifBlank {
            "Keep competing pitch-by-pitch, picking up your teammates first out of the dugout, and trusting your preparation!"
        }
        c.drawText("Coach's Note:", 34f, 698f, lblPaint)
        c.drawText(noteText.take(106), 34f, 713f, valPaint)
        if (noteText.length > 106) {
            c.drawText(noteText.drop(106).take(106), 34f, 726f, valPaint)
        }

        // Footer Attestation
        c.drawLine(
            24f,
            PAGE_H - 42f,
            PAGE_W - 24f,
            PAGE_H - 42f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBorder; strokeWidth = 1f },
        )
        c.drawText(
            "Diamond Scorekeeper Verified Coaching Report • 100% Real Scored Games & Cage Logs   |   Coach Signature: ______________________",
            24f,
            PAGE_H - 25f,
            lblPaint,
        )

        doc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = player.name.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Player" }
        val outFile = File(dir, "PlayerCoachingCard_${safeName}_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "#${player.number} ${player.name} — Mid-Season Coaching Card (.PDF)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share Player Mid-Season Coaching Card (.PDF)")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
