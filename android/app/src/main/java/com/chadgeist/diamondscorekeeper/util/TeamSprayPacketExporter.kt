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
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PlayerCareerCard
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.max

/**
 * v13.0.0: Full-Team Season Spray-Chart & Hitting Tendency Booklet (.PDF)
 * Renders a landscape 3x2 stadium card grid (6 players per page) with each player's vector diamond
 * spray chart, real plotted hits/outs, and 100% real slash line — zero synthetic or estimated numbers.
 */
object TeamSprayPacketExporter {

    private const val PAGE_W = 792
    private const val PAGE_H = 612

    fun generateAndShareTeamSprayPacketPdf(
        context: Context,
        team: TeamModel,
        allGames: List<GameModel>,
    ): Result<File> = runCatching {
        val cards: List<PlayerCareerCard> = team.players.map { pl ->
            ScoreEngine.buildPlayerCareerCard(pl, team, allGames)
        }
        val sampledGames = allGames.count {
            it.away.teamId == team.id || it.home.teamId == team.id ||
                it.away.name.equals(team.name, ignoreCase = true) ||
                it.home.name.equals(team.name, ignoreCase = true)
        }

        val doc = PdfDocument()
        val chunks = if (cards.isEmpty()) listOf(emptyList()) else cards.chunked(6)
        val totalPages = max(1, ceil(cards.size / 6.0).toInt())

        val emeraldDark = Color.rgb(11, 38, 27)
        val turfField = Color.rgb(18, 62, 42)
        val clayInfield = Color.rgb(176, 128, 78)
        val gold = Color.rgb(243, 190, 88)
        val hitGreen = Color.rgb(34, 197, 94)
        val outRed = Color.rgb(220, 38, 38)

        chunks.forEachIndexed { pageIdx, pageCards ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas
            c.drawColor(Color.WHITE)

            // Header Banner
            c.drawRoundRect(
                RectF(22f, 16f, PAGE_W - 22f, 70f),
                11f,
                11f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldDark },
            )
            val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 9.5f
            }
            val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 18f
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(205, 228, 216)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 10f
                textAlign = Paint.Align.RIGHT
            }
            c.drawText("100% REAL-DATA SEASON SPRAY-CHART & HITTING TENDENCY BOOKLET", 36f, 34f, eyePaint)
            c.drawText("${team.name.uppercase()} (${team.shortName})", 36f, 56f, hdrPaint)
            c.drawText(
                "Real Games Sampled: $sampledGames  •  Page ${pageIdx + 1} of $totalPages",
                PAGE_W - 36f,
                47f,
                metaPaint,
            )

            if (pageCards.isEmpty()) {
                val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(71, 85, 105)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 14f
                    textAlign = Paint.Align.CENTER
                }
                c.drawText(
                    "Add players to ${team.name} to generate visual spray-chart cards.",
                    PAGE_W / 2f,
                    PAGE_H / 2f,
                    emptyPaint,
                )
            } else {
                val gridLeft = 22f
                val gridTop = 80f
                val gapX = 12f
                val gapY = 12f
                val cardW = (PAGE_W - 44f - gapX * 2f) / 3f
                val cardH = (PAGE_H - gridTop - 28f - gapY) / 2f

                pageCards.forEachIndexed { idx, card ->
                    val col = idx % 3
                    val row = idx / 3
                    val x0 = gridLeft + col * (cardW + gapX)
                    val y0 = gridTop + row * (cardH + gapY)
                    drawPlayerSprayCard(
                        c = c,
                        rect = RectF(x0, y0, x0 + cardW, y0 + cardH),
                        card = card,
                        emeraldDark = emeraldDark,
                        turfField = turfField,
                        clayInfield = clayInfield,
                        gold = gold,
                        hitGreen = hitGreen,
                        outRed = outRed,
                    )
                }
            }

            // Legend Footer
            val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textSize = 8.5f
            }
            c.drawText(
                "Legend: Gold Dot = HR  •  Green Dot = 1B/2B/3B Hit  •  Red Dot = Out in Play  •  Zero synthetic data (untracked hitters display 0 BIP).",
                26f,
                PAGE_H - 10f,
                footPaint,
            )

            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = team.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Club" }
        val outFile = File(dir, "DiamondSprayBooklet_${safeName}_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${team.name} — Real-Data Season Spray-Chart Booklet")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Team Season Spray-Chart Booklet (.PDF)"))
    }

    private fun drawPlayerSprayCard(
        c: Canvas,
        rect: RectF,
        card: PlayerCareerCard,
        emeraldDark: Int,
        turfField: Int,
        clayInfield: Int,
        gold: Int,
        hitGreen: Int,
        outRed: Int,
    ) {
        c.drawRoundRect(
            rect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) },
        )
        c.drawRoundRect(
            rect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            },
        )

        // Card Top Strip
        val hdrRect = RectF(rect.left, rect.top, rect.right, rect.top + 38f)
        c.drawRoundRect(hdrRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldDark })

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 11f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 8.5f
        }
        val titleLine = "#${card.number} ${card.name}".take(24)
        c.drawText("$titleLine (${card.batsThrows})", rect.left + 10f, rect.top + 15f, namePaint)
        val statText = if (card.gp > 0) {
            "${card.avg} AVG • ${card.obp} OBP • ${card.ops} OPS • ${card.hits}H ${card.hr}HR (${card.gp}G)"
        } else {
            "0 GP logged — no artificial stats"
        }
        c.drawText(statText, rect.left + 10f, rect.top + 30f, subPaint)

        // Diamond Spray Canvas Box
        val fieldBox = RectF(rect.left + 10f, rect.top + 44f, rect.right - 10f, rect.bottom - 30f)
        c.drawRoundRect(fieldBox, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = turfField })

        val fw = fieldBox.width()
        val fh = fieldBox.height()
        val homeX = fieldBox.left + fw * 0.50f
        val homeY = fieldBox.top + fh * 0.88f
        val firstX = fieldBox.left + fw * 0.67f
        val firstY = fieldBox.top + fh * 0.63f
        val secondX = fieldBox.left + fw * 0.50f
        val secondY = fieldBox.top + fh * 0.41f
        val thirdX = fieldBox.left + fw * 0.33f
        val thirdY = fieldBox.top + fh * 0.63f

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(130, 255, 255, 255)
            strokeWidth = 1.3f
            style = Paint.Style.STROKE
        }
        // Outfield arc + foul lines
        val arcRect = RectF(fieldBox.left + fw * 0.06f, fieldBox.top + fh * 0.08f, fieldBox.right - fw * 0.06f, fieldBox.top + fh * 1.15f)
        c.drawArc(arcRect, 205f, 130f, false, linePaint)
        c.drawLine(homeX, homeY, fieldBox.left + fw * 0.09f, fieldBox.top + fh * 0.28f, linePaint)
        c.drawLine(homeX, homeY, fieldBox.right - fw * 0.09f, fieldBox.top + fh * 0.28f, linePaint)

        val dirtPath = Path().apply {
            moveTo(homeX, homeY)
            lineTo(firstX, firstY)
            lineTo(secondX, secondY)
            lineTo(thirdX, thirdY)
            close()
        }
        c.drawPath(dirtPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clayInfield })
        c.drawPath(dirtPath, linePaint)

        val pts = card.spray.points
        if (pts.isEmpty()) {
            val emptyFieldTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(210, 226, 232, 240)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 9.5f
                textAlign = Paint.Align.CENTER
            }
            c.drawText("No balls in play recorded", fieldBox.centerX(), fieldBox.top + fh * 0.26f, emptyFieldTxt)
        } else {
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            pts.forEach { pt ->
                val px = (fieldBox.left + pt.x.coerceIn(0.06f, 0.94f) * fw)
                val py = (fieldBox.top + pt.y.coerceIn(0.06f, 0.92f) * fh)
                val fillCol = when {
                    pt.code == "HR" -> gold
                    pt.isHit -> hitGreen
                    else -> outRed
                }
                val rad = if (pt.isExtraBase) 4.8f else 3.8f
                c.drawCircle(px, py, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillCol })
                c.drawCircle(px, py, rad, ringPaint)
            }
        }

        // Bottom Tendency Line
        val footBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 8.4f
        }
        val footSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 8f
        }
        val splitLine = if (pts.isEmpty()) {
            "BIP: 0  •  LF — / CF — / RF —"
        } else {
            "BIP: ${pts.size}  •  LF ${card.spray.pullLeftPct}% / CF ${card.spray.centerPct}% / RF ${card.spray.rightPct}%"
        }
        val cueLine = if (pts.isEmpty()) "No prior batted-ball tendency" else card.spray.shadeAdvice.take(40)
        c.drawText(splitLine, rect.left + 10f, rect.bottom - 16f, footBold)
        c.drawText(cueLine, rect.left + 10f, rect.bottom - 5.5f, footSub)
    }
}
