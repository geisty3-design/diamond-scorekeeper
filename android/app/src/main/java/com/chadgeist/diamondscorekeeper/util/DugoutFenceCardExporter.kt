package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.DefensiveRotationPlan
import java.io.File
import java.io.FileOutputStream

/**
 * v11.0.0: Generates a bold, high-contrast Landscape 11x8.5 Printable Dugout Fence Card (.PDF)
 * combining the Batting Order and 6-Inning Color-Coded Defensive Position Matrix for clipping
 * directly onto the dugout chain-link fence before first pitch.
 */
object DugoutFenceCardExporter {

    private const val PAGE_W = 792 // 11 in * 72 pt
    private const val PAGE_H = 612 // 8.5 in * 72 pt

    fun generateAndShareFencePdf(
        context: Context,
        plan: DefensiveRotationPlan,
        gameMetaLabel: String = "",
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        // Clean white paper background for high-contrast outdoor sunlight readability
        c.drawColor(Color.WHITE)

        val emeraldDark = Color.rgb(11, 38, 27)
        val gold = Color.rgb(243, 190, 88)
        val batteryBg = Color.rgb(254, 243, 199)
        val batteryText = Color.rgb(146, 64, 14)
        val infieldBg = Color.rgb(209, 250, 229)
        val infieldText = Color.rgb(6, 95, 70)
        val outfieldBg = Color.rgb(219, 234, 254)
        val outfieldText = Color.rgb(30, 64, 175)
        val benchBg = Color.rgb(241, 245, 249)
        val benchText = Color.rgb(100, 116, 139)

        // 1. Top Championship Header Banner
        val hdrRect = RectF(24f, 20f, PAGE_W - 24f, 84f)
        c.drawRoundRect(hdrRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldDark })

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10f
        }
        val clubTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 21f
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 228, 216)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 11f
            textAlign = Paint.Align.RIGHT
        }

        c.drawText("DUGOUT FENCE BATTING ORDER & ${plan.inningCount}-INNING DEFENSIVE ROTATION", 40f, 40f, eyebrowPaint)
        c.drawText(plan.teamName.uppercase(), 40f, 68f, clubTitlePaint)
        val statusText = if (plan.isRuleCompliant) "✓ FAIR-PLAY & P↔C ELIGIBILITY VERIFIED" else "⚠ COACH OVERRIDE"
        c.drawText(statusText, PAGE_W - 40f, 44f, Paint(metaPaint).apply { color = gold })
        if (gameMetaLabel.isNotBlank()) {
            c.drawText(gameMetaLabel, PAGE_W - 40f, 66f, metaPaint)
        }

        // 2. Column Headers
        val tableTop = 98f
        val leftX = 24f
        val orderColW = 34f
        val numColW = 38f
        val nameColW = 176f
        val innStart = leftX + orderColW + numColW + nameColW + 8f
        val summaryW = 84f
        val availInnW = (PAGE_W - 24f - summaryW) - innStart
        val innColW = (availInnW / plan.inningCount.coerceAtLeast(1)).coerceAtMost(66f)

        val colHdrBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) }
        c.drawRoundRect(RectF(leftX, tableTop, PAGE_W - 24f, tableTop + 24f), 6f, 6f, colHdrBg)

        val colHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10.5f
        }
        val colHdrCenter = Paint(colHdrPaint).apply { textAlign = Paint.Align.CENTER }

        c.drawText("BAT", leftX + 8f, tableTop + 16f, colHdrPaint)
        c.drawText("#", leftX + orderColW + 10f, tableTop + 16f, colHdrPaint)
        c.drawText("PLAYER (PRI POS)", leftX + orderColW + numColW + 6f, tableTop + 16f, colHdrPaint)

        for (inn in 1..plan.inningCount) {
            val cx = innStart + (inn - 0.5f) * innColW
            c.drawText("INN $inn", cx, tableTop + 16f, colHdrCenter)
        }
        val sumStart = innStart + plan.inningCount * innColW + 8f
        c.drawText("INF", sumStart + 18f, tableTop + 16f, colHdrCenter)
        c.drawText("BN", sumStart + 56f, tableTop + 16f, colHdrCenter)

        // 3. Player Rows (Scaled dynamically to fit up to 16 players on one crisp sheet)
        val rows = plan.rows.take(16)
        val maxRowsH = PAGE_H - 76f - (tableTop + 30f)
        val rowH = (maxRowsH / rows.size.coerceAtLeast(1)).coerceIn(22f, 32f)

        val rowBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 12f
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 11f
            textAlign = Paint.Align.CENTER
        }
        val linePaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 1f
        }

        rows.forEachIndexed { idx, r ->
            val yTop = tableTop + 28f + idx * rowH
            val yText = yTop + rowH * 0.66f

            if (idx % 2 == 1) {
                c.drawRect(leftX, yTop, PAGE_W - 24f, yTop + rowH, Paint().apply { color = Color.rgb(248, 250, 252) })
            }

            c.drawText("${idx + 1}.", leftX + 10f, yText, rowBold)
            c.drawText("#${r.number}", leftX + orderColW + 4f, yText, rowBold)
            val displayPlayer = "${r.name.take(18)} (${r.primaryPos})"
            c.drawText(displayPlayer, leftX + orderColW + numColW + 6f, yText, rowBold)

            r.innings.forEachIndexed { innIdx, pos ->
                val cellL = innStart + innIdx * innColW + 3f
                val cellR = innStart + (innIdx + 1) * innColW - 3f
                val pill = RectF(cellL, yTop + 3f, cellR, yTop + rowH - 3f)
                val (bg, fg) = when (pos) {
                    "P", "C" -> batteryBg to batteryText
                    "1B", "2B", "3B", "SS" -> infieldBg to infieldText
                    "BN" -> benchBg to benchText
                    else -> outfieldBg to outfieldText
                }
                c.drawRoundRect(pill, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
                badgePaint.color = fg
                c.drawText(pos, pill.centerX(), yText, badgePaint)
            }

            badgePaint.color = infieldText
            c.drawText(r.infieldInnings.toString(), sumStart + 18f, yText, badgePaint)
            badgePaint.color = benchText
            c.drawText(r.benchInnings.toString(), sumStart + 56f, yText, badgePaint)

            c.drawLine(leftX, yTop + rowH, PAGE_W - 24f, yTop + rowH, linePaint)
        }

        // 4. Bottom Coaching Legend & Rule Guardrail Strip
        val footY = PAGE_H - 26f
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
        }
        c.drawText(
            "LEGEND:  GOLD = Battery (P/C)  •  GREEN = Infield  •  BLUE = Outfield  •  GRAY = Bench   |   RULE REMINDER: 4+ Inn Caught = Cannot Pitch; 41+ Pitches = Cannot Catch",
            28f,
            footY,
            footPaint,
        )

        doc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTeam = plan.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Club" }
        val outFile = File(dir, "DugoutFenceCard_${safeTeam}_${plan.inningCount}Inn.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }.onSuccess { pdfFile ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${plan.teamName} — Dugout Fence Lineup & ${plan.inningCount}-Inning Defense Card")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Print / Share Dugout Fence Lineup PDF"))
    }
}
