package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.DraftedTeamBucket
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamExpenseEntry
import com.chadgeist.diamondscorekeeper.domain.TeamExpenseSummary
import com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * v16.0.0: Printable Tryout & Serpentine Snake-Draft PDF / CSV Exporter
 * and Coach & Treasurer Umpire/Tournament Expense Ledger CSV Exporter.
 */
object TryoutAndExpenseExporter {

    fun exportAndShareTryoutDraftPdf(
        context: Context,
        candidates: List<TryoutCandidateEntry>,
        draftedTeams: List<DraftedTeamBucket>,
        divisionLabel: String = "League Evaluation & Snake Draft",
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 792 // Landscape Letter (11" x 8.5" @ 72 DPI)
        val pageHeight = 612

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 16f
            color = Color.WHITE
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 10f
            color = Color.rgb(215, 242, 228)
        }
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
            color = Color.rgb(13, 58, 39)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 9f
            color = Color.rgb(24, 32, 28)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9f
            color = Color.rgb(13, 58, 39)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Page 1: Ranked Tryout Evaluation Leaderboard
        val page1 = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val c1 = page1.canvas

        fillPaint.color = Color.rgb(9, 34, 24)
        c1.drawRoundRect(RectF(24f, 20f, pageWidth - 24f, 74f), 10f, 10f, fillPaint)
        c1.drawText("DIAMOND SCOREKEEPER  •  TRYOUT EVALUATION BOARD", 38f, 44f, titlePaint)
        c1.drawText(
            "$divisionLabel  •  ${candidates.size} Evaluated Players  •  100% Real Measured Drills",
            38f,
            61f,
            subPaint,
        )

        var y = 98f
        fillPaint.color = Color.rgb(232, 244, 237)
        c1.drawRect(24f, y - 13f, pageWidth - 24f, y + 6f, fillPaint)
        val cols = listOf(
            32f to "BIB",
            72f to "PLAYER",
            205f to "AGE / B-T",
            272f to "POS",
            335f to "H->1B / 60YD",
            420f to "ARM / POP",
            495f to "FIELDING",
            585f to "HITTING BP",
            675f to "COMPOSITE",
        )
        cols.forEach { (x, lbl) -> c1.drawText(lbl, x, y, hdrPaint) }
        y += 18f

        val ranked = candidates
            .map { it to ScoreEngine.computeTryoutCompositeScore(it) }
            .sortedByDescending { it.second }

        ranked.take(26).forEachIndexed { idx, (pl, comp) ->
            if (idx % 2 == 1) {
                fillPaint.color = Color.rgb(247, 250, 248)
                c1.drawRect(24f, y - 11f, pageWidth - 24f, y + 5f, fillPaint)
            }
            val spdTxt = when {
                pl.homeToFirstSec > 0.0 -> String.format(Locale.US, "%.2fs H-1B", pl.homeToFirstSec)
                pl.sixtyYdSec > 0.0 -> String.format(Locale.US, "%.2fs 60yd", pl.sixtyYdSec)
                else -> "—"
            }
            val armTxt = buildList {
                if (pl.armVeloMph > 0) add("${pl.armVeloMph} mph")
                if (pl.popTimeSec > 0.0) add(String.format(Locale.US, "%.2fs pop", pl.popTimeSec))
            }.joinToString(" / ").ifBlank { "—" }
            val posFlags = buildString {
                append(pl.primaryPos)
                if (pl.pitcherReady && pl.primaryPos != "P") append("+P")
                if (pl.catcherReady && pl.primaryPos != "C") append("+C")
            }

            c1.drawText("#${pl.bibNumber}", 32f, y, boldPaint)
            c1.drawText(pl.name.take(20), 72f, y, bodyPaint)
            c1.drawText("${pl.age} • ${pl.bats}/${pl.throwsHand}", 205f, y, bodyPaint)
            c1.drawText(posFlags, 272f, y, bodyPaint)
            c1.drawText(spdTxt, 335f, y, bodyPaint)
            c1.drawText(armTxt, 420f, y, bodyPaint)
            c1.drawText(pl.fieldingPctText, 495f, y, bodyPaint)
            c1.drawText(pl.hittingPctText, 585f, y, bodyPaint)
            c1.drawText(if (comp > 0.0) String.format(Locale.US, "%.1f", comp) else "—", 675f, y, boldPaint)
            y += 17f
        }
        doc.finishPage(page1)

        // Page 2: Balanced Serpentine Snake-Draft Team Board
        if (draftedTeams.isNotEmpty()) {
            val page2 = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 2).create())
            val c2 = page2.canvas

            fillPaint.color = Color.rgb(9, 34, 24)
            c2.drawRoundRect(RectF(24f, 20f, pageWidth - 24f, 72f), 10f, 10f, fillPaint)
            c2.drawText("BALANCED SERPENTINE SNAKE-DRAFT ROSTERS (${draftedTeams.size} TEAMS)", 38f, 44f, titlePaint)
            c2.drawText("Pitchers, Catchers & Real Composite Drill Scores Balanced Automatically", 38f, 60f, subPaint)

            val colsPerRow = draftedTeams.size.coerceAtMost(4)
            val cardGap = 12f
            val availW = pageWidth - 48f - cardGap * (colsPerRow - 1)
            val cardW = availW / colsPerRow

            draftedTeams.forEachIndexed { idx, bucket ->
                val rowIdx = idx / 4
                val colIdx = idx % 4
                val left = 24f + colIdx * (cardW + cardGap)
                val top = 88f + rowIdx * 252f
                val cardH = if (draftedTeams.size > 4) 238f else 486f

                fillPaint.color = Color.rgb(241, 247, 244)
                c2.drawRoundRect(RectF(left, top, left + cardW, top + cardH), 8f, 8f, fillPaint)

                fillPaint.color = Color.rgb(18, 72, 48)
                c2.drawRoundRect(RectF(left, top, left + cardW, top + 34f), 8f, 8f, fillPaint)
                c2.drawText(bucket.teamName.take(18), left + 8f, top + 15f, subPaint.apply { isFakeBoldText = true })
                subPaint.isFakeBoldText = false
                c2.drawText(
                    "Avg ${if (bucket.avgCompositeScore > 0) bucket.avgCompositeScore else "—"} • P:${bucket.pitcherCount} C:${bucket.catcherCount}",
                    left + 8f,
                    top + 28f,
                    subPaint,
                )

                var py = top + 50f
                bucket.players.take(if (draftedTeams.size > 4) 11 else 22).forEachIndexed { pIdx, pl ->
                    if (py < top + cardH - 8f) {
                        val comp = ScoreEngine.computeTryoutCompositeScore(pl)
                        val scoreTag = if (comp > 0) " (${String.format(Locale.US, "%.0f", comp)})" else ""
                        c2.drawText(
                            "${pIdx + 1}. #${pl.bibNumber} ${pl.name.take(14)} [${pl.primaryPos}]$scoreTag",
                            left + 8f,
                            py,
                            bodyPaint,
                        )
                        py += 15f
                    }
                }
            }
            doc.finishPage(page2)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Diamond_Tryout_SnakeDraft_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }.onSuccess { file ->
        shareExportFile(context, file, "application/pdf", "Share Tryout & Snake-Draft Board PDF")
    }

    fun exportAndShareTryoutCsv(
        context: Context,
        candidates: List<TryoutCandidateEntry>,
    ): Result<File> = runCatching {
        val sb = StringBuilder()
        sb.appendLine("Bib,Name,Age,Bats,Throws,PrimaryPos,PitcherReady,CatcherReady,HomeTo1B_Sec,SixtyYd_Sec,PopTime_Sec,Arm_MPH,FieldingClean,FieldingTotal,HittingBarrels,HittingSwings,CompositeScore,Notes")
        candidates.forEach { c ->
            val comp = ScoreEngine.computeTryoutCompositeScore(c)
            sb.appendLine(
                listOf(
                    csvEsc(c.bibNumber),
                    csvEsc(c.name),
                    c.age.toString(),
                    c.bats,
                    c.throwsHand,
                    c.primaryPos,
                    c.pitcherReady.toString(),
                    c.catcherReady.toString(),
                    if (c.homeToFirstSec > 0) String.format(Locale.US, "%.2f", c.homeToFirstSec) else "",
                    if (c.sixtyYdSec > 0) String.format(Locale.US, "%.2f", c.sixtyYdSec) else "",
                    if (c.popTimeSec > 0) String.format(Locale.US, "%.2f", c.popTimeSec) else "",
                    if (c.armVeloMph > 0) c.armVeloMph.toString() else "",
                    c.fieldingClean.toString(),
                    c.fieldingTotal.toString(),
                    c.hittingBarrels.toString(),
                    c.hittingSwings.toString(),
                    if (comp > 0) String.format(Locale.US, "%.1f", comp) else "",
                    csvEsc(c.notes),
                ).joinToString(",")
            )
        }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Diamond_Tryout_Evaluations_${ScoreEngine.todayIso()}.csv")
        file.writeText(sb.toString(), Charsets.UTF_8)
        file
    }.onSuccess { file ->
        shareExportFile(context, file, "text/csv", "Export Tryout Evaluations CSV")
    }

    fun exportAndShareExpensesCsv(
        context: Context,
        entries: List<TeamExpenseEntry>,
        summary: TeamExpenseSummary,
    ): Result<File> = runCatching {
        val sb = StringBuilder()
        sb.appendLine("Date,Club,Category,Description,AmountUSD,PaidBy,Reimbursed")
        entries.sortedBy { it.date }.forEach { e ->
            sb.appendLine(
                listOf(
                    csvEsc(e.date),
                    csvEsc(e.teamShort.ifBlank { "All Clubs" }),
                    csvEsc(e.category),
                    csvEsc(e.description),
                    ScoreEngine.formatCentsUsd(e.amountCents),
                    csvEsc(e.paidBy),
                    if (e.reimbursed) "Yes" else "No",
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("SUMMARY,,Total Logged,,${ScoreEngine.formatCentsUsd(summary.totalCents)},,")
        sb.appendLine("SUMMARY,,Umpire Fees,,${ScoreEngine.formatCentsUsd(summary.umpireCents)},,")
        sb.appendLine("SUMMARY,,Tournament Entries,,${ScoreEngine.formatCentsUsd(summary.tournamentCents)},,")
        sb.appendLine("SUMMARY,,Unreimbursed Balance,,${ScoreEngine.formatCentsUsd(summary.unreimbursedCents)},,")
        sb.appendLine("SUMMARY,,Cost Per Scored Game,,${ScoreEngine.formatCentsUsd(summary.costPerScoredGameCents)},,")

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Diamond_Umpire_Tournament_Ledger_${ScoreEngine.todayIso()}.csv")
        file.writeText(sb.toString(), Charsets.UTF_8)
        file
    }.onSuccess { file ->
        shareExportFile(context, file, "text/csv", "Share Umpire & Tournament Fee Ledger CSV")
    }

    private fun csvEsc(raw: String): String {
        val clean = raw.replace("\"", "\"\"")
        return if (clean.any { it == ',' || it == '"' || it == '\n' }) "\"$clean\"" else clean
    }

    private fun shareExportFile(context: Context, file: File, mime: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, chooserTitle))
    }
}
