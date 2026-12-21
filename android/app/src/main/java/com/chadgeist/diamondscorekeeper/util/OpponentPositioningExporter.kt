package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import java.io.File
import java.io.FileOutputStream

/**
 * v12.0.0: Generates a 1-Page Landscape Dugout Defensive Positioning & Scouting Cheat Sheet (.PDF)
 * built strictly from 100% REAL recorded plate appearances & batted balls in scored games.
 * Any player with 0 recorded balls in play honestly prints "No prior balls in play recorded".
 */
object OpponentPositioningExporter {

    private const val PAGE_W = 792
    private const val PAGE_H = 612

    fun generateAndSharePositioningPdf(
        context: Context,
        opponent: TeamModel,
        allGames: List<GameModel>,
    ): Result<File> = runCatching {
        val rows = ScoreEngine.buildOpponentPositioningRows(opponent, allGames)
        val gamesSampled = allGames.count {
            it.away.teamId == opponent.id || it.home.teamId == opponent.id ||
                it.away.name.equals(opponent.name, ignoreCase = true) ||
                it.home.name.equals(opponent.name, ignoreCase = true)
        }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val emeraldDark = Color.rgb(11, 38, 27)
        val gold = Color.rgb(243, 190, 88)

        val hdrRect = RectF(24f, 20f, PAGE_W - 24f, 84f)
        c.drawRoundRect(hdrRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldDark })

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 20f
        }
        val rightMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 228, 216)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 11f
            textAlign = Paint.Align.RIGHT
        }

        c.drawText("100% REAL-DATA OPPONENT DEFENSIVE POSITIONING & TENDENCY SHEET", 40f, 40f, eyePaint)
        c.drawText("SCOUTING: ${opponent.name.uppercase()}", 40f, 68f, titlePaint)
        c.drawText("Real Scored Games Sampled: $gamesSampled", PAGE_W - 40f, 56f, rightMeta)

        val top = 98f
        c.drawRoundRect(
            RectF(24f, top, PAGE_W - 24f, top + 24f),
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) },
        )

        val colHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10f
        }
        c.drawText("# / HITTER (BATS)", 34f, top + 16f, colHdr)
        c.drawText("H-AB", 220f, top + 16f, colHdr)
        c.drawText("BB / K", 276f, top + 16f, colHdr)
        c.drawText("SB-ATT", 336f, top + 16f, colHdr)
        c.drawText("LF / CF / RF BIP", 398f, top + 16f, colHdr)
        c.drawText("DEFENSIVE ALIGNMENT & PITCH NOTE (REAL DATA ONLY)", 508f, top + 16f, colHdr)

        val visibleRows = rows.take(16)
        val rowH = ((PAGE_H - 166f) / visibleRows.size.coerceAtLeast(1)).coerceIn(22f, 30f)

        val boldCell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 11f
        }
        val normCell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 10.5f
        }
        val divider = Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 1f }

        visibleRows.forEachIndexed { idx, r ->
            val yTop = top + 28f + idx * rowH
            val yTxt = yTop + rowH * 0.66f
            if (idx % 2 == 1) {
                c.drawRect(24f, yTop, PAGE_W - 24f, yTop + rowH, Paint().apply { color = Color.rgb(248, 250, 252) })
            }
            c.drawText("#${r.number} ${r.name.take(18)} (${r.bats})", 34f, yTxt, boldCell)
            c.drawText(if (r.pa > 0) "${r.hits}-${r.ab}" else "0 PA", 220f, yTxt, normCell)
            c.drawText(if (r.pa > 0) "${r.bb}BB / ${r.k}K" else "—", 276f, yTxt, normCell)
            c.drawText(if (r.sb + r.cs > 0) "${r.sb}-${r.sb + r.cs}" else "0-0", 336f, yTxt, normCell)
            c.drawText(if (r.bipCount > 0) "${r.leftCount}L / ${r.centerCount}C / ${r.rightCount}R" else "0 BIP", 398f, yTxt, boldCell)
            c.drawText(r.positioningNote.take(46), 508f, yTxt, if (r.bipCount > 0) boldCell else normCell)
            c.drawLine(24f, yTop + rowH, PAGE_W - 24f, yTop + rowH, divider)
        }

        c.drawText(
            "SOURCE GUARANTEE: Every number above comes strictly from real scored games in your local scorebook — zero estimated or synthetic stats.",
            28f,
            PAGE_H - 22f,
            Paint(normCell).apply { textSize = 9.5f },
        )

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeShort = opponent.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Opp" }
        val outFile = File(dir, "OpponentPositioning_${safeShort}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }.onSuccess { pdfFile ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Defensive Positioning Sheet — ${opponent.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Opponent Defensive Positioning PDF"))
    }
}
