package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.ScorebookCell
import com.chadgeist.diamondscorekeeper.domain.SideDerivedState
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object PdfScorebookExporter {

    // Landscape US Letter at 72 dpi (11" x 8.5")
    private const val PAGE_W = 792
    private const val PAGE_H = 612

    /**
     * Generates the landscape paper scorebook PDF silently into persistent internal storage
     * (filesDir/scorebooks or cacheDir/exports) without opening a chooser—used by End-of-Game Autopilot.
     */
    fun generatePdfFile(context: Context, game: GameModel, persistent: Boolean = false): Result<File> = runCatching {
        val st = ScoreEngine.deriveGameState(game)
        val doc = PdfDocument()
        try {
            // Page 1: Away / Visitor Scorebook Sheet
            val p1 = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            drawSideScorebookPage(p1.canvas, game, st, st.away, st.home, isVisitor = true)
            doc.finishPage(p1)

            // Page 2: Home Scorebook Sheet
            val p2 = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 2).create())
            drawSideScorebookPage(p2.canvas, game, st, st.home, st.away, isVisitor = false)
            doc.finishPage(p2)

            val baseDir = if (persistent) File(context.filesDir, "scorebooks") else File(context.cacheDir, "exports")
            baseDir.mkdirs()
            val safeAway = st.away.shortName.replace(Regex("[^A-Za-z0-9]"), "")
            val safeHome = st.home.shortName.replace(Regex("[^A-Za-z0-9]"), "")
            val outFile = File(baseDir, "Scorebook_${game.date}_${safeAway}_at_${safeHome}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            outFile
        } finally {
            doc.close()
        }
    }

    fun generateAndSharePdf(context: Context, game: GameModel): Result<File> =
        generatePdfFile(context, game, persistent = false).onSuccess { pdfFile ->
            sharePdfFile(context, game, pdfFile)
        }

    fun sharePdfFile(context: Context, game: GameModel, pdfFile: File) {
        val exportCopy = if (pdfFile.parentFile?.name == "exports") {
            pdfFile
        } else {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val dst = File(exportsDir, pdfFile.name)
            pdfFile.copyTo(dst, overwrite = true)
            dst
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exportCopy)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Diamond Scorebook — ${game.away.name} at ${game.home.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(share, "Share or Print Paper Scorebook PDF")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun drawSideScorebookPage(
        canvas: Canvas,
        game: GameModel,
        st: DerivedGameState,
        side: SideDerivedState,
        oppSide: SideDerivedState,
        isVisitor: Boolean,
    ) {
        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), bgPaint)

        val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 48, 36) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 202, 195)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val boldDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 28, 24)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10f
        }
        val regDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(45, 58, 52)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 8.5f
        }
        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 14f
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 238, 228)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 9.5f
        }

        val margin = 24f
        // Top banner
        canvas.drawRoundRect(RectF(margin, 18f, PAGE_W - margin, 60f), 8f, 8f, headerFill)
        val roleTag = if (isVisitor) "VISITOR" else "HOME"
        canvas.drawText("$roleTag: ${side.name} (${side.shortName})", margin + 12f, 37f, whiteTitle)
        val statusStr = if (st.isOver) "FINAL" else "LIVE (${if (st.half == "top") "Top" else "Bot"} ${st.inning})"
        val wxPart = if (game.rules.weatherSummary.isNotBlank()) {
            " • ${game.rules.weatherSummary}${if (game.rules.windMph > 0) " (${game.rules.windMph}mph ${game.rules.windDirLabel})" else ""}"
        } else ""
        val metaLine = "${game.away.shortName} ${st.away.runs} at ${game.home.shortName} ${st.home.runs} • $statusStr • ${game.date}${if (game.location.isNotBlank()) " • ${game.location}" else ""}$wxPart"
        canvas.drawText(metaLine, margin + 12f, 52f, whiteSub)
        canvas.drawText("R: ${side.runs}   H: ${side.hits}   E: ${side.errors}", PAGE_W - margin - 130f, 38f, whiteTitle)

        val maxInn = max(st.maxInning, max(st.regInnings, 7)).coerceAtMost(12)
        val gridTop = 68f
        val headerH = 20f
        val playerColW = 136f
        val statColW = 86f
        val availInnW = (PAGE_W - 2 * margin - playerColW - statColW)
        val innColW = availInnW / maxInn

        val rows = side.lineup.take(13)
        val rowCount = max(9, rows.size)
        val gridBottom = 505f
        val rowH = ((gridBottom - gridTop - headerH) / rowCount).coerceAtMost(42f)

        // Table Header Row
        val thFill = Paint().apply { color = Color.rgb(235, 241, 238) }
        canvas.drawRect(margin, gridTop, PAGE_W - margin, gridTop + headerH, thFill)
        canvas.drawRect(margin, gridTop, PAGE_W - margin, gridTop + headerH, borderPaint)
        canvas.drawText("#   BATTER / POS", margin + 6f, gridTop + 13.5f, boldDark)

        for (inn in 1..maxInn) {
            val x = margin + playerColW + (inn - 1) * innColW
            canvas.drawLine(x, gridTop, x, gridTop + headerH + rowCount * rowH, borderPaint)
            canvas.drawText(inn.toString(), x + innColW / 2f - 3f, gridTop + 13.5f, boldDark)
        }
        val statX = margin + playerColW + maxInn * innColW
        canvas.drawLine(statX, gridTop, statX, gridTop + headerH + rowCount * rowH, borderPaint)
        canvas.drawText("AB  R  H  RBI", statX + 8f, gridTop + 13.5f, boldDark)

        // Player Rows + Scorebook Diamond Cells
        for (rIdx in 0 until rowCount) {
            val y = gridTop + headerH + rIdx * rowH
            if (rIdx % 2 == 1) {
                val stripe = Paint().apply { color = Color.rgb(249, 251, 250) }
                canvas.drawRect(margin, y, PAGE_W - margin, y + rowH, stripe)
            }
            canvas.drawRect(margin, y, PAGE_W - margin, y + rowH, borderPaint)

            val slot = rows.getOrNull(rIdx)
            if (slot != null) {
                val posTag = if (slot.startPos.isNotBlank()) " (${slot.startPos})" else ""
                val label = "${rIdx + 1}. #${slot.number} ${slot.name}$posTag"
                canvas.drawText(label.take(24), margin + 5f, y + rowH / 2f + 3f, boldDark.apply { textSize = 8.8f })

                for (inn in 1..maxInn) {
                    val cx = margin + playerColW + (inn - 1) * innColW
                    val cells = side.scorebook[rIdx]?.get(inn).orEmpty()
                    drawDiamondCell(canvas, cx, y, innColW, rowH, cells.lastOrNull(), cells.size)
                }

                val bs = side.batterStats[slot.playerId]
                val statLine = "${bs?.ab ?: 0}   ${bs?.r ?: 0}   ${bs?.h ?: 0}   ${bs?.rbi ?: 0}"
                canvas.drawText(statLine, statX + 10f, y + rowH / 2f + 3f, regDark)
            } else {
                canvas.drawText("${rIdx + 1}.", margin + 5f, y + rowH / 2f + 3f, regDark)
                for (inn in 1..maxInn) {
                    val cx = margin + playerColW + (inn - 1) * innColW
                    drawDiamondCell(canvas, cx, y, innColW, rowH, null, 0)
                }
            }
        }

        // Inning Runs Totals Row
        val totY = gridTop + headerH + rowCount * rowH
        canvas.drawRect(margin, totY, PAGE_W - margin, totY + 20f, thFill)
        canvas.drawRect(margin, totY, PAGE_W - margin, totY + 20f, borderPaint)
        boldDark.textSize = 9.5f
        canvas.drawText("INNING RUNS", margin + 6f, totY + 14f, boldDark)
        for (inn in 1..maxInn) {
            val x = margin + playerColW + (inn - 1) * innColW
            val r = side.inningRuns[inn] ?: 0
            canvas.drawText(r.toString(), x + innColW / 2f - 3f, totY + 14f, boldDark)
        }
        canvas.drawText("TOT: ${side.runs}R ${side.hits}H", statX + 6f, totY + 14f, boldDark)

        // Opposing Pitching Summary Footer
        val pitchY = totY + 34f
        canvas.drawText("OPPOSING PITCHERS (${oppSide.name}):", margin, pitchY, boldDark)
        val pitchSummaries = oppSide.pitcherOrder.mapNotNull { oppSide.pitcherStats[it] }
            .joinToString("   |   ") { p ->
                "#${p.number} ${p.name}: ${ScoreEngine.formatIp(p.outsRecorded)} IP, ${p.h} H, ${p.r} R, ${p.er} ER, ${p.bb} BB, ${p.k} K (${p.pitches} P / ${p.strikes} S)"
            }.ifBlank { "No pitches recorded yet." }
        canvas.drawText(pitchSummaries.take(125), margin, pitchY + 14f, regDark)
    }

    private fun drawDiamondCell(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        cell: ScorebookCell?,
        batAroundCount: Int,
    ) {
        val midX = x + w / 2f
        val midY = y + h / 2f + 2f
        val r = (minOf(w, h) * 0.30f).coerceAtLeast(7f)

        val faintDiamond = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(212, 222, 217)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val activeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 56, 41)
            style = Paint.Style.STROKE
            strokeWidth = 1.7f
        }
        val scoredFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 24, 125, 78)
            style = Paint.Style.FILL
        }

        val homePt = midX to (midY + r)
        val firstPt = (midX + r) to midY
        val secondPt = midX to (midY - r)
        val thirdPt = (midX - r) to midY

        val fullPath = Path().apply {
            moveTo(homePt.first, homePt.second)
            lineTo(firstPt.first, firstPt.second)
            lineTo(secondPt.first, secondPt.second)
            lineTo(thirdPt.first, thirdPt.second)
            close()
        }
        canvas.drawPath(fullPath, faintDiamond)

        if (cell == null) return

        if (cell.scored || cell.maxBase >= 4) {
            canvas.drawPath(fullPath, scoredFill)
        }

        if (cell.maxBase >= 1) {
            canvas.drawLine(homePt.first, homePt.second, firstPt.first, firstPt.second, activeStroke)
        }
        if (cell.maxBase >= 2) {
            canvas.drawLine(firstPt.first, firstPt.second, secondPt.first, secondPt.second, activeStroke)
        }
        if (cell.maxBase >= 3) {
            canvas.drawLine(secondPt.first, secondPt.second, thirdPt.first, thirdPt.second, activeStroke)
        }
        if (cell.maxBase >= 4 || cell.scored) {
            canvas.drawLine(thirdPt.first, thirdPt.second, homePt.first, homePt.second, activeStroke)
        }

        // Notation top-left
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 28, 24)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 7.2f
        }
        val noteText = if (batAroundCount > 1) "${cell.notation}*" else cell.notation
        canvas.drawText(noteText.take(7), x + 3f, y + 9f, notePaint)

        // B-S count bottom-left
        if (cell.balls > 0 || cell.strikes > 0) {
            val cntPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 108)
                textSize = 6.5f
            }
            canvas.drawText("${cell.balls}-${cell.strikes}", x + 3f, y + h - 3f, cntPaint)
        }

        // Out number circled bottom-right
        if (cell.outNum > 0) {
            val ox = x + w - 8f
            val oy = y + h - 8f
            val outCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(185, 28, 28)
                style = Paint.Style.FILL
            }
            val outTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 6.8f
            }
            canvas.drawCircle(ox, oy, 5.2f, outCircle)
            canvas.drawText(cell.outNum.toString(), ox - 2f, oy + 2.3f, outTxt)
        }
    }

    /**
     * Generates a 1-page Landscape US Letter PDF containing 4 side-by-side Official Home-Plate
     * Lineup Exchange Cards (Plate Umpire Copy, Opposing Coach Copy, Scorekeeper Copy, Dugout Bench Copy)
     * for [sideKey] ("away" or "home")—ready to print or share before first pitch!
     */
    fun generateAndShareLineupCardPdf(
        context: Context,
        game: GameModel,
        sideKey: String = "home",
    ): Result<File> = runCatching {
        val st = ScoreEngine.deriveGameState(game)
        val mySide = if (sideKey == "away") st.away else st.home
        val oppSide = if (sideKey == "away") st.home else st.away

        val doc = PdfDocument()
        try {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            val canvas = page.canvas
            canvas.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), Paint().apply { color = Color.WHITE })

            val copies = listOf("PLATE UMPIRE COPY", "OPPOSING COACH COPY", "SCOREKEEPER COPY", "DUGOUT BENCH COPY")
            val margin = 16f
            val gap = 10f
            val cardW = (PAGE_W - 2 * margin - 3 * gap) / 4f
            val cardTop = 18f
            val cardBot = PAGE_H - 18f

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 48, 36) }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(175, 190, 182)
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 9.5f
            }
            val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(220, 238, 228)
                textSize = 7.2f
            }
            val boldDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(18, 28, 24)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 8f
            }
            val regDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(42, 56, 50)
                textSize = 7.6f
            }

            copies.forEachIndexed { cIdx, copyTitle ->
                val x0 = margin + cIdx * (cardW + gap)
                val x1 = x0 + cardW
                canvas.drawRoundRect(RectF(x0, cardTop, x1, cardBot), 8f, 8f, borderPaint)
                canvas.drawRoundRect(RectF(x0, cardTop, x1, cardTop + 48f), 8f, 8f, headerPaint)

                canvas.drawText(copyTitle, x0 + 8f, cardTop + 14f, subWhite)
                canvas.drawText(mySide.name.take(22), x0 + 8f, cardTop + 28f, titleWhite)
                canvas.drawText("vs ${oppSide.shortName} • ${game.date}", x0 + 8f, cardTop + 40f, subWhite)

                var y = cardTop + 62f
                canvas.drawText("ORD  #   PLAYER                POS", x0 + 8f, y, boldDark)
                y += 6f
                canvas.drawLine(x0 + 6f, y, x1 - 6f, y, borderPaint)

                val maxRows = max(10, mySide.lineup.size.coerceAtMost(14))
                for (r in 0 until maxRows) {
                    y += 22f
                    val slot = mySide.lineup.getOrNull(r)
                    if (slot != null) {
                        val ordLbl = if (slot.isFlexOnly) "FLX" else "${r + 1}."
                        val posLbl = slot.startPos.ifBlank { slot.primaryPos }
                        canvas.drawText(ordLbl, x0 + 8f, y, boldDark)
                        canvas.drawText("#${slot.number}", x0 + 30f, y, boldDark)
                        canvas.drawText(slot.name.take(16), x0 + 54f, y, regDark)
                        canvas.drawText(posLbl, x1 - 26f, y, boldDark)
                    } else {
                        canvas.drawText("${r + 1}.", x0 + 8f, y, regDark)
                    }
                    canvas.drawLine(x0 + 6f, y + 5f, x1 - 6f, y + 5f, borderPaint)
                }

                // Starting Pitcher & Eligible Bench / Bullpen
                y += 20f
                val sp = mySide.findPlayer(mySide.defense["P"])
                canvas.drawText("STARTING PITCHER:", x0 + 8f, y, boldDark)
                y += 12f
                canvas.drawText(sp?.let { "#${it.number} ${it.name} (${it.throwsHand}HP)" } ?: "TBD", x0 + 8f, y, regDark)

                val inLineup = mySide.lineup.map { it.playerId }.toSet()
                val subs = mySide.roster.filterNot { inLineup.contains(it.playerId) }
                y += 18f
                canvas.drawText("ELIGIBLE SUBS / BULLPEN (${subs.size}):", x0 + 8f, y, boldDark)
                subs.take(7).forEach { sub ->
                    y += 11f
                    canvas.drawText("#${sub.number} ${sub.name.take(17)} (${sub.primaryPos})", x0 + 8f, y, regDark)
                }

                // Coach Signature Footer
                canvas.drawLine(x0 + 10f, cardBot - 24f, x1 - 10f, cardBot - 24f, borderPaint)
                canvas.drawText("Coach / Manager Signature", x0 + 10f, cardBot - 12f, regDark)
            }

            doc.finishPage(page)

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeTeam = mySide.shortName.replace(Regex("[^A-Za-z0-9]"), "")
            val outFile = File(dir, "LineupCard_${game.date}_$safeTeam.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            outFile
        } finally {
            doc.close()
        }
    }.onSuccess { pdfFile ->
        sharePdfFile(context, game, pdfFile)
    }
}
