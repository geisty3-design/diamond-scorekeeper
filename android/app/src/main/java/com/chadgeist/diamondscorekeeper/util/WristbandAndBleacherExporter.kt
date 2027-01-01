package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.domain.WristbandWindowCard
import java.io.File
import java.io.FileOutputStream

/**
 * v27.4.0 Phase II Wave 4:
 * 1. 3-Column Catcher & Dugout Forearm Wristband Insert Generator (.PDF — Youth 3.25"x2.0" & Varsity 4.75"x2.75" 1:1 Cut Scale)
 * 2. Bleacher-Friendly "Grandparent & Parent Roster Spotter Card" (.PNG & .PDF — First Name + Last Initial Only, Zero Sensitive PII)
 */
object WristbandAndBleacherExporter {

    private const val PAGE_W = 612 // US Letter 8.5" x 11" at exact 72 DPI (1 inch = 72.0 pt)
    private const val PAGE_H = 792

    fun generateAndShareForearmWristbandPdf(
        context: Context,
        team: TeamModel,
        sizePreset: String = "YOUTH", // "YOUTH" | "VARSITY"
        seriesSeed: Int = 1,
    ): Result<File> = runCatching {
        val spec = ScoreEngine.buildForearmWristbandSpec(team, sizePreset, seriesSeed)
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val clubColor = runCatching { Color.parseColor(team.colorHex) }.getOrDefault(Color.rgb(15, 48, 34))
        val gold = Color.rgb(217, 158, 43)
        val greenBand = Color.rgb(20, 110, 66)
        val goldBand = Color.rgb(180, 118, 12)
        val redBand = Color.rgb(178, 34, 48)
        val slate900 = Color.rgb(15, 23, 42)
        val slate600 = Color.rgb(71, 85, 105)

        val hdrEye = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9f
        }
        val hdrTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 15.5f
        }
        val hdrSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 8.8f
        }

        // Top Banner
        c.drawRoundRect(RectF(22f, 16f, PAGE_W - 22f, 74f), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clubColor })
        val sizeInchLabel = if (spec.sizePreset == "VARSITY") "VARSITY 4.75\" × 2.75\"" else "YOUTH 3.25\" × 2.00\""
        c.drawText("3-WINDOW FOREARM WRISTBAND INSERTS  •  $sizeInchLabel  •  SERIES KEY #${spec.seriesSeed}", 34f, 33f, hdrEye)
        c.drawText("${team.name} — Catcher, Pitcher & Infield Sign Inserts", 34f, 52f, hdrTitle)
        c.drawText("Print at 100% Actual Size (Do NOT 'Fit to Page') • Cut along dashed lines & slide into 3-window wristband.", 34f, 66f, hdrSub)

        val cutBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
            pathEffect = DashPathEffect(floatArrayOf(5f, 3f), 0f)
        }

        fun drawSingleWindowInsert(left: Float, top: Float, w: Float, h: Float, card: WristbandWindowCard) {
            val rect = RectF(left, top, left + w, top + h)
            c.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            c.drawRect(rect, cutBorderPaint)

            // Window Title Strip
            val titleH = if (spec.sizePreset == "VARSITY") 18f else 14f
            c.drawRect(left, top, left + w, top + titleH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900 })
            val wTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = if (spec.sizePreset == "VARSITY") 8.6f else 7.1f
            }
            c.drawText("${card.windowTitle}  •  KEY #${spec.seriesSeed}", left + 6f, top + titleH - 4f, wTitlePaint)

            // 3 Color-Coded Column Headers
            val colHeaderH = if (spec.sizePreset == "VARSITY") 15f else 12f
            val colW = w / 3f
            val bandColors = listOf(greenBand, goldBand, redBand)
            val colHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = if (spec.sizePreset == "VARSITY") 7.6f else 6.3f
            }
            for (col in 0..2) {
                val cl = left + col * colW
                c.drawRect(cl, top + titleH, cl + colW, top + titleH + colHeaderH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bandColors[col] })
                c.drawText(card.colHeaders.getOrElse(col) { "COL ${col + 1}" }, cl + colW / 2f, top + titleH + colHeaderH - 3.5f, colHdrPaint)
            }

            // Rows inside Window
            val bodyTop = top + titleH + colHeaderH
            val bodyH = (h - titleH - colHeaderH).coerceAtLeast(40f)
            val rowCount = card.rows.size.coerceAtLeast(1)
            val rowH = bodyH / rowCount.toFloat()

            val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = if (spec.sizePreset == "VARSITY") 9.2f else 7.2f
            }
            val callPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slate900
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = if (spec.sizePreset == "VARSITY") 8.2f else 6.3f
            }
            val gridLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                strokeWidth = 0.7f
            }

            card.rows.forEachIndexed { rIdx, rowCells ->
                val ry = bodyTop + rIdx * rowH
                if (rIdx % 2 == 1) {
                    c.drawRect(left + 1f, ry, left + w - 1f, ry + rowH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) })
                }
                c.drawLine(left, ry, left + w, ry, gridLinePaint)
                for (col in 0..2) {
                    val cell = rowCells.getOrNull(col) ?: continue
                    val cl = left + col * colW
                    if (col > 0) c.drawLine(cl, top + titleH, cl, top + h, gridLinePaint)
                    codePaint.color = bandColors[col]
                    val textBaseline = ry + rowH * 0.64f
                    c.drawText(cell.codeNumber, cl + 4f, textBaseline, codePaint)
                    val codeOffset = if (spec.sizePreset == "VARSITY") 25f else 19f
                    val maxChars = if (spec.sizePreset == "VARSITY") 15 else 13
                    c.drawText(cell.callLabel.take(maxChars), cl + codeOffset, textBaseline, callPaint)
                }
            }
        }

        val wPt = spec.widthPoints
        val hPt = spec.heightPoints
        if (spec.sizePreset == "YOUTH") {
            // Print TWO complete sets side-by-side (Catcher Set + Pitcher/SS Backup Set!) at exact 3.25" x 2.00" (234 x 144 pt)
            val leftColX = 36f
            val rightColX = 318f
            val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slate600
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 8.5f
            }
            c.drawText("✂ SET A — CATCHER WRISTBAND (3.25\" × 2.00\")", leftColX, 92f, lblP)
            c.drawText("✂ SET B — PITCHER / INFIELD CAPTAIN COPY", rightColX, 92f, lblP)
            spec.windows.forEachIndexed { idx, win ->
                val y = 100f + idx * (hPt + 14f)
                drawSingleWindowInsert(leftColX, y, wPt, hPt, win)
                drawSingleWindowInsert(rightColX, y, wPt, hPt, win)
            }
        } else {
            // Varsity 4.75" x 2.75" (342 x 198 pt): stack 3 windows on left + Coach Dugout Master Call-Sheet on right!
            spec.windows.forEachIndexed { idx, win ->
                val y = 88f + idx * (hPt + 12f)
                drawSingleWindowInsert(24f, y, wPt, hPt, win)
            }
        }

        // Coach Master Dugout Quick-Call Strip at bottom (or right column for Varsity)
        val masterBox = if (spec.sizePreset == "YOUTH") {
            RectF(24f, 580f, PAGE_W - 24f, 756f)
        } else {
            RectF(378f, 88f, PAGE_W - 22f, 756f)
        }
        c.drawRoundRect(masterBox, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) })
        c.drawRoundRect(
            masterBox,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            },
        )
        val masterHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = clubColor
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
        }
        val masterBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 8.1f
        }
        c.drawText("COACH DUGOUT MASTER CALL-SHEET (KEY #${spec.seriesSeed})", masterBox.left + 10f, masterBox.top + 16f, masterHdr)

        val allEntries = spec.windows.flatMap { w -> w.rows.flatten().map { "W${w.windowNumber}" to it } }
        if (spec.sizePreset == "YOUTH") {
            val perCol = (allEntries.size + 2) / 3
            val cWidth = (masterBox.width() - 20f) / 3f
            allEntries.chunked(perCol).forEachIndexed { cIdx, chunk ->
                var cy = masterBox.top + 32f
                chunk.forEach { (wTag, entry) ->
                    c.drawText("${entry.codeNumber} → ${entry.callLabel} ($wTag)", masterBox.left + 10f + cIdx * cWidth, cy, masterBody)
                    cy += 11.5f
                }
            }
        } else {
            var cy = masterBox.top + 34f
            allEntries.forEach { (wTag, entry) ->
                if (cy < masterBox.bottom - 10f) {
                    c.drawText("${entry.codeNumber} → ${entry.callLabel} ($wTag)", masterBox.left + 10f, cy, masterBody)
                    cy += 14.5f
                }
            }
        }

        // 1-Inch Calibration Scale Bar at Footer
        val scalePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            strokeWidth = 1.4f
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        c.drawLine(24f, PAGE_H - 16f, 96f, PAGE_H - 16f, scalePaint) // 72 pt = exact 1.00 inch!
        c.drawLine(24f, PAGE_H - 20f, 24f, PAGE_H - 12f, scalePaint)
        c.drawLine(96f, PAGE_H - 20f, 96f, PAGE_H - 12f, scalePaint)
        c.drawText("1.00\" Scale Check (72 pt)  •  ${team.name} Forearm Wristband Sheet", 104f, PAGE_H - 13f, scalePaint)

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTeam = team.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Club" }
        val outFile = File(dir, "ForearmWristbands_${safeTeam}_${spec.sizePreset}_Key${spec.seriesSeed}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${team.name} — 3-Window Forearm Wristband Inserts (.PDF)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share 3-Window Forearm Wristband Inserts (.PDF)")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /**
     * Bleacher-Friendly "Grandparent & Parent Roster Spotter Card" (.PDF) —
     * Strictly `#Number`, `FirstName L.`, `Positions`, and `B/T` (zero full last names, zero ages/DOBs, zero PII).
     */
    fun generateAndShareBleacherSpotterPdf(
        context: Context,
        team: TeamModel,
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        drawBleacherSpotterCanvas(page.canvas, PAGE_W.toFloat(), PAGE_H.toFloat(), team, scale = 1f)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTeam = team.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Club" }
        val outFile = File(dir, "GrandparentRosterCard_${safeTeam}_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${team.name} — Grandparent & Bleacher Roster Spotter Card (.PDF)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share Grandparent & Family Bleacher Card (.PDF)")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /**
     * Shareable High-Contrast `.PNG` Bleacher Roster Spotter Card for texting straight to Grandparents or BAND chat!
     */
    fun generateAndShareBleacherSpotterPng(
        context: Context,
        team: TeamModel,
    ): Result<File> = runCatching {
        val scale = 2f
        val bmp = Bitmap.createBitmap((PAGE_W * scale).toInt(), (PAGE_H * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawBleacherSpotterCanvas(canvas, PAGE_W * scale, PAGE_H * scale, team, scale = scale)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTeam = team.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Club" }
        val outFile = File(dir, "GrandparentRosterCard_${safeTeam}_${ScoreEngine.todayIso()}.png")
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 96, it) }
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${team.name} — Grandparent & Bleacher Roster Card")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share Grandparent & Family Bleacher Card (.PNG)")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun drawBleacherSpotterCanvas(
        c: Canvas,
        w: Float,
        h: Float,
        team: TeamModel,
        scale: Float,
    ) {
        c.drawColor(Color.WHITE)
        val clubColor = runCatching { Color.parseColor(team.colorHex) }.getOrDefault(Color.rgb(15, 48, 34))
        val gold = Color.rgb(217, 158, 43)
        val slate900 = Color.rgb(15, 23, 42)
        val slate600 = Color.rgb(71, 85, 105)

        c.drawRoundRect(
            RectF(24f * scale, 20f * scale, w - 24f * scale, 102f * scale),
            14f * scale,
            14f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clubColor },
        )
        val eyeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10.5f * scale
        }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 22f * scale
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 10.5f * scale
        }
        c.drawText("GRANDPARENT & FAMILY BLEACHER JERSEY SPOTTER CARD", 38f * scale, 42f * scale, eyeP)
        c.drawText("${team.name} (${team.division.ifBlank { team.sport.uppercase() }})", 38f * scale, 69f * scale, titleP)
        c.drawText("Privacy-Safe Family Edition • First Name & Last Initial Only • Sorted by Jersey Number", 38f * scale, 88f * scale, subP)

        val sorted = team.players.sortedWith(compareBy({ it.number.toIntOrNull() ?: 999 }, { it.name }))
        val twoCols = sorted.size > 10
        val numBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clubColor }
        val numTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = (if (twoCols) 14.5f else 17f) * scale
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = (if (twoCols) 13.5f else 16f) * scale
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = (if (twoCols) 10f else 11.5f) * scale
        }

        if (sorted.isEmpty()) {
            c.drawText("Add players to ${team.name} to print a family bleacher jersey card.", 38f * scale, 150f * scale, namePaint)
        } else {
            val perCol = if (twoCols) (sorted.size + 1) / 2 else sorted.size
            val cardW = if (twoCols) ((w - 60f * scale) / 2f) else (w - 48f * scale)
            val rowH = ((565f * scale) / perCol.coerceAtLeast(8)).coerceIn(34f * scale, 54f * scale)

            sorted.forEachIndexed { idx, pl ->
                val colIdx = if (twoCols) idx / perCol else 0
                val rowIdx = if (twoCols) idx % perCol else idx
                val left = (24f * scale) + colIdx * (cardW + 12f * scale)
                val top = (116f * scale) + rowIdx * rowH

                val rowRect = RectF(left, top, left + cardW, top + rowH - 5f * scale)
                c.drawRoundRect(
                    rowRect,
                    9f * scale,
                    9f * scale,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) },
                )
                c.drawRoundRect(
                    rowRect,
                    9f * scale,
                    9f * scale,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(203, 213, 225)
                        style = Paint.Style.STROKE
                        strokeWidth = 1f * scale
                    },
                )

                val badgeRect = RectF(left + 6f * scale, top + 4f * scale, left + 54f * scale, rowRect.bottom - 4f * scale)
                c.drawRoundRect(badgeRect, 7f * scale, 7f * scale, numBadgePaint)
                c.drawText("#${pl.number}", badgeRect.centerX(), badgeRect.centerY() + 5f * scale, numTxtPaint)

                val safeName = ScoreEngine.formatBleacherSafePlayerName(pl.name)
                val posList = listOf(pl.primaryPos, pl.secondaryPos).filter { it.isNotBlank() }.joinToString(" / ").ifBlank { "ATH" }
                c.drawText(safeName, left + 64f * scale, badgeRect.centerY() + 1f * scale, namePaint)
                c.drawText("$posList  •  Bats ${pl.bats} / Throws ${pl.throwsHand}", left + 64f * scale, badgeRect.centerY() + 14f * scale, metaPaint)
            }
        }

        // Friendly Bleacher Legend Box at Bottom
        val legRect = RectF(24f * scale, h - 84f * scale, w - 24f * scale, h - 24f * scale)
        c.drawRoundRect(legRect, 10f * scale, 10f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) })
        val legTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = clubColor
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10f * scale
        }
        val legBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 9.2f * scale
        }
        c.drawText("QUICK BLEACHER CHEERING & SCOREBOARD GUIDE", legRect.left + 12f * scale, legRect.top + 18f * scale, legTitle)
        c.drawText("Positions: P Pitcher • C Catcher • 1B/2B/3B/SS Infield • LF/CF/RF Outfield   |   QAB: Quality At-Bat (team-first hustle at the plate!)", legRect.left + 12f * scale, legRect.top + 35f * scale, legBody)
        c.drawText("Thank you for cheering positively for every player on both teams and respecting our volunteer umpires!", legRect.left + 12f * scale, legRect.top + 50f * scale, legBody)
    }
}
