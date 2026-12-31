package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.FieldOpsReference
import com.chadgeist.diamondscorekeeper.domain.MeritBadgeWorkbookRecord
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.YouthSkillProgressEntry
import java.io.File
import java.io.FileOutputStream

/**
 * v26.0.0 Wave 9: Scouting America Sports & Athletics Merit Badge Counselor Review Workbook (.PDF).
 * Built 100% from real requirement checkoffs and real open-day skill/sprint progress entries,
 * aligned with the Scout Oath & Scout Law.
 */
object MeritBadgeWorkbookExporter {

    private const val PAGE_W = 612 // US Letter 8.5" x 11"
    private const val PAGE_H = 792

    fun generateAndShareWorkbookPdf(
        context: Context,
        record: MeritBadgeWorkbookRecord,
        skillLogs: List<YouthSkillProgressEntry>,
    ): Result<File> = runCatching {
        val isAthletics = record.badgeType.equals("ATHLETICS", ignoreCase = true)
        val badgeTitle = if (isAthletics) "ATHLETICS MERIT BADGE" else "SPORTS MERIT BADGE"
        val reqDefs = if (isAthletics) {
            FieldOpsReference.ATHLETICS_MERIT_BADGE_REQUIREMENTS
        } else {
            FieldOpsReference.SPORTS_MERIT_BADGE_REQUIREMENTS
        }
        val scoutLogs = skillLogs.filter {
            record.scoutName.isBlank() || it.athleteName.trim().equals(record.scoutName.trim(), ignoreCase = true)
        }

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val forest = Color.rgb(11, 38, 27)
        val gold = Color.rgb(217, 158, 43)
        val slate900 = Color.rgb(15, 23, 42)
        val slate600 = Color.rgb(71, 85, 105)
        val cardBg = Color.rgb(248, 250, 252)
        val borderCol = Color.rgb(203, 213, 225)
        val checkGreen = Color.rgb(16, 140, 82)

        // Header Banner
        c.drawRoundRect(
            RectF(24f, 20f, PAGE_W - 24f, 98f),
            12f,
            12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = forest },
        )
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
        }
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 18.5f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 10f
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forest
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 11.5f
        }
        val boldBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10f
        }
        val normBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 8.8f
        }

        val completedCnt = reqDefs.count { it.id in record.completedReqIds }
        c.drawText("SCOUTING AMERICA  •  ${record.unitLabel.ifBlank { "FRONTIER DISTRICT" }.uppercase()} COUNSELOR REVIEW", 38f, 39f, eyePaint)
        c.drawText("$badgeTitle — ${record.scoutName.ifBlank { "Scout Workbook" }}", 38f, 63f, hdrPaint)
        c.drawText(
            "Counselor: ${record.counselorName.ifBlank { "Chad Geist" }}  •  Requirements Verified: $completedCnt / ${reqDefs.size}  •  Date: ${record.updatedDate.ifBlank { ScoreEngine.nextOpenPracticeDate() }}",
            38f,
            82f,
            subPaint,
        )

        // Section 1: Official Requirement Checklist
        var y = 118f
        c.drawText("1. REQUIREMENT CHECKLIST (ALIGNED WITH SCOUT OATH & SCOUT LAW)", 28f, y, secPaint)
        y += 12f

        reqDefs.forEach { req ->
            val done = req.id in record.completedReqIds
            val box = RectF(24f, y, PAGE_W - 24f, y + 48f)
            c.drawRoundRect(box, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg })
            c.drawRoundRect(
                box,
                8f,
                8f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (done) checkGreen else borderCol
                    style = Paint.Style.STROKE
                    strokeWidth = if (done) 1.4f else 0.9f
                },
            )
            val statusMark = if (done) "[✓] ${req.code}: ${req.title}" else "[  ] ${req.code}: ${req.title}"
            c.drawText(
                statusMark,
                36f,
                y + 18f,
                Paint(boldBody).apply { if (done) color = checkGreen },
            )
            c.drawText(req.detail.take(102), 36f, y + 34f, normBody)
            if (req.detail.length > 102) {
                c.drawText(req.detail.drop(102).take(102), 36f, y + 44f, normBody)
            }
            y += 54f
        }

        // Section 2: Real Baseline -> Current Skill & Conditioning Improvement Log
        y += 8f
        c.drawText("2. VERIFIED PERSONAL IMPROVEMENT LOG (100% REAL OPEN-DAY SESSIONS)", 28f, y, secPaint)
        y += 14f

        if (scoutLogs.isEmpty()) {
            c.drawText("No skill or sprint progress entries recorded for this Scout yet.", 36f, y + 12f, normBody)
            y += 28f
        } else {
            scoutLogs.take(6).forEach { log ->
                val rowRect = RectF(24f, y, PAGE_W - 24f, y + 28f)
                c.drawRoundRect(rowRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg })
                c.drawText(
                    "${log.skillCategory}:  Baseline ${log.baselineValue} (${log.baselineDate})  →  Current ${log.latestValue} (${log.latestDate})",
                    36f,
                    y + 18f,
                    boldBody,
                )
                y += 33f
            }
        }

        if (record.counselorNotes.isNotBlank()) {
            y += 6f
            c.drawText("Counselor Notes: ${record.counselorNotes.take(110)}", 28f, y + 10f, boldBody)
        }

        // Signature Block Footer
        c.drawLine(
            24f,
            PAGE_H - 52f,
            PAGE_W - 24f,
            PAGE_H - 52f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderCol; strokeWidth = 1f },
        )
        c.drawText(
            "Scout Signature: ________________________     Merit Badge Counselor (${record.counselorName.ifBlank { "Chad Geist" }}): ________________________",
            28f,
            PAGE_H - 32f,
            normBody,
        )
        c.drawText(
            "Protected Schedule Guardrail Active: Zero tasks scheduled on Wed (Roundtable), Thu (Scouts), Fri (Rest), or Sun (Family).",
            28f,
            PAGE_H - 16f,
            normBody,
        )

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeScout = record.scoutName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Scout" }
        val outFile = File(dir, "MeritBadge_${record.badgeType}_${safeScout}_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${record.badgeType} Merit Badge Counselor Review Workbook")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share Merit Badge Counselor Workbook (.PDF)")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
