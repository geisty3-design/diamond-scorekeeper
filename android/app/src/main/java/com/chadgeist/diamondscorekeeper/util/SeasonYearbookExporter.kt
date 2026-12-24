package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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

/**
 * v14.0.0: End-of-Season Team Yearbook & Personalized Player Stat Certificates (.PDF).
 * Built 100% from real scored games — zero synthetic stats.
 * - Page 1: Official Season Yearbook Cover, Record, Runs For/Against & Category Leaders + Roster Stat Table
 * - Pages 2..N: Print-Ready Gold-Bordered Player Season Stat & Award Certificates (2 per Landscape Page)
 */
object SeasonYearbookExporter {

    private const val PAGE_W = 792
    private const val PAGE_H = 612

    fun generateAndShareYearbookPdf(
        context: Context,
        team: TeamModel,
        allGames: List<GameModel>,
    ): Result<File> = runCatching {
        val summary = ScoreEngine.aggregateTeamSeasonStats(team, allGames)
        val cards = team.players.map { pl -> ScoreEngine.buildPlayerCareerCard(pl, team, allGames) }

        val doc = PdfDocument()
        val certChunks = cards.chunked(2)
        val totalPages = 1 + certChunks.size

        val emeraldDark = Color.rgb(11, 38, 27)
        val gold = Color.rgb(217, 158, 43)
        val goldBright = Color.rgb(243, 190, 88)

        // ---------------- PAGE 1: TEAM SEASON YEARBOOK COVER & LEADERBOARDS ----------------
        val coverPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val c1 = coverPage.canvas
        c1.drawColor(Color.WHITE)

        c1.drawRoundRect(
            RectF(24f, 18f, PAGE_W - 24f, 94f),
            14f,
            14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldDark },
        )
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldBright
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10.5f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 22f
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 14f
            textAlign = Paint.Align.RIGHT
        }
        val subRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldBright
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }

        c1.drawText("OFFICIAL SEASON YEARBOOK & REAL-DATA STAT SUMMARY", 40f, 40f, eyePaint)
        c1.drawText("${team.name.uppercase()} (${team.division.ifBlank { team.sport.uppercase() }})", 40f, 70f, titlePaint)
        c1.drawText("Record: ${summary.record} (${summary.gamesCount} GP)", PAGE_W - 40f, 52f, rightPaint)
        c1.drawText("RF ${summary.runsFor}  •  RA ${summary.runsAgainst}  •  Page 1 of $totalPages", PAGE_W - 40f, 72f, subRight)

        // Category Leaders Row (Strictly from real scored games)
        val topHits = summary.battingRows.filter { it.h > 0 }.maxByOrNull { it.h }
        val topObp = summary.battingRows.filter { it.pa >= 2 }.maxByOrNull { it.obp.toDoubleOrNull() ?: ("0${it.obp}").toDoubleOrNull() ?: 0.0 }
        val topRbi = summary.battingRows.filter { it.rbi > 0 }.maxByOrNull { it.rbi }
        val topK = summary.pitchingRows.filter { it.k > 0 }.maxByOrNull { it.k }

        val leaderBoxes = listOf(
            "HITS LEADER" to (topHits?.let { "#${it.number} ${it.name} (${it.h} H)" } ?: "— (0 logged)"),
            "ON-BASE LEADER" to (topObp?.let { "#${it.number} ${it.name} (${it.obp} OBP)" } ?: "— (<2 PA)"),
            "RBI LEADER" to (topRbi?.let { "#${it.number} ${it.name} (${it.rbi} RBI)" } ?: "— (0 logged)"),
            "STRIKEOUT ACE" to (topK?.let { "#${it.number} ${it.name} (${it.k} K)" } ?: "— (0 logged)"),
        )
        val lbW = (PAGE_W - 48f - 30f) / 4f
        leaderBoxes.forEachIndexed { idx, (lbl, valTxt) ->
            val lx = 24f + idx * (lbW + 10f)
            val box = RectF(lx, 106f, lx + lbW, 152f)
            c1.drawRoundRect(box, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) })
            c1.drawText(
                lbl,
                lx + 10f,
                122f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = emeraldDark
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 8.5f
                },
            )
            c1.drawText(
                valTxt.take(26),
                lx + 10f,
                140f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(15, 23, 42)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 10.5f
                },
            )
        }

        // Roster Season Table
        val tblTop = 166f
        c1.drawRoundRect(
            RectF(24f, tblTop, PAGE_W - 24f, tblTop + 22f),
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) },
        )
        val colHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
        }
        c1.drawText("# / PLAYER", 34f, tblTop + 15f, colHdr)
        c1.drawText("GP", 230f, tblTop + 15f, colHdr)
        c1.drawText("PA", 270f, tblTop + 15f, colHdr)
        c1.drawText("H", 310f, tblTop + 15f, colHdr)
        c1.drawText("HR", 350f, tblTop + 15f, colHdr)
        c1.drawText("RBI", 390f, tblTop + 15f, colHdr)
        c1.drawText("SB", 435f, tblTop + 15f, colHdr)
        c1.drawText("AVG / OBP / OPS", 480f, tblTop + 15f, colHdr)
        c1.drawText("QAB%", 610f, tblTop + 15f, colHdr)
        c1.drawText("PITCHING (IP / K)", 665f, tblTop + 15f, colHdr)

        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 9.5f
        }
        val rowBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
        }
        val rowById = summary.battingRows.associateBy { it.playerId }
        val pitById = summary.pitchingRows.associateBy { it.playerId }

        var ry = tblTop + 38f
        team.players.take(18).forEachIndexed { idx, pl ->
            if (idx % 2 == 1) {
                c1.drawRect(
                    RectF(24f, ry - 13f, PAGE_W - 24f, ry + 7f),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) },
                )
            }
            val br = rowById[pl.id]
            val pr = pitById[pl.id]
            c1.drawText("#${pl.number} ${pl.name}".take(26), 34f, ry, rowBold)
            c1.drawText("${br?.gp ?: 0}", 230f, ry, rowPaint)
            c1.drawText("${br?.pa ?: 0}", 270f, ry, rowPaint)
            c1.drawText("${br?.h ?: 0}", 310f, ry, rowPaint)
            c1.drawText("${br?.hr ?: 0}", 350f, ry, rowPaint)
            c1.drawText("${br?.rbi ?: 0}", 390f, ry, rowPaint)
            c1.drawText("${br?.sb ?: 0}", 435f, ry, rowPaint)
            val slash = if (br != null && br.pa > 0) "${br.avg} / ${br.obp} / ${br.ops}" else "— / — / —"
            c1.drawText(slash, 480f, ry, rowBold)
            c1.drawText(if (br != null && br.pa > 0) br.qabPct else "—", 610f, ry, rowPaint)
            c1.drawText(if (pr != null) "${pr.ip} IP • ${pr.k} K" else "—", 665f, ry, rowPaint)
            ry += 21f
        }
        doc.finishPage(coverPage)

        // ---------------- PAGES 2..N: PLAYER SEASON AWARD CERTIFICATES (2 PER PAGE) ----------------
        certChunks.forEachIndexed { chunkIdx, pair ->
            val pNum = chunkIdx + 2
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pNum).create())
            val c = page.canvas
            c.drawColor(Color.WHITE)

            val certW = (PAGE_W - 60f) / 2f
            pair.forEachIndexed { colIdx, card ->
                val x0 = 24f + colIdx * (certW + 12f)
                drawPlayerCertificate(
                    c = c,
                    rect = RectF(x0, 24f, x0 + certW, PAGE_H - 24f),
                    card = card,
                    team = team,
                    record = summary.record,
                    emeraldDark = emeraldDark,
                    gold = gold,
                    goldBright = goldBright,
                )
            }
            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeClub = team.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Team" }
        val outFile = File(dir, "DiamondYearbook_${safeClub}_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${team.name} — Official Season Yearbook & Player Certificates")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Season Yearbook & Player Certificates (.PDF)"))
    }

    private fun drawPlayerCertificate(
        c: Canvas,
        rect: RectF,
        card: PlayerCareerCard,
        team: TeamModel,
        record: String,
        emeraldDark: Int,
        gold: Int,
        goldBright: Int,
    ) {
        // Outer & Inner Gold Certificate Borders
        c.drawRoundRect(
            rect,
            14f,
            14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(252, 251, 247) },
        )
        c.drawRoundRect(
            rect,
            14f,
            14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = emeraldDark
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
            },
        )
        val inner = RectF(rect.left + 8f, rect.top + 8f, rect.right - 8f, rect.bottom - 8f)
        c.drawRoundRect(
            inner,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            },
        )

        val cx = rect.centerX()
        val hdrBox = RectF(rect.left + 18f, rect.top + 22f, rect.right - 18f, rect.top + 88f)
        c.drawRoundRect(hdrBox, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldDark })

        c.drawText(
            "OFFICIAL SEASON ACHIEVEMENT CERTIFICATE",
            cx,
            rect.top + 45f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = goldBright
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 10f
                textAlign = Paint.Align.CENTER
            },
        )
        c.drawText(
            team.name.uppercase(),
            cx,
            rect.top + 70f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 16f
                textAlign = Paint.Align.CENTER
            },
        )

        c.drawText(
            "PRESENTED TO",
            cx,
            rect.top + 120f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 9.5f
                textAlign = Paint.Align.CENTER
            },
        )
        c.drawText(
            "#${card.number}  ${card.name}",
            cx,
            rect.top + 150f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = emeraldDark
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textSize = 22f
                textAlign = Paint.Align.CENTER
            },
        )
        c.drawText(
            "${card.posSummary}  •  Bats/Throws ${card.batsThrows}  •  Team Record $record",
            cx,
            rect.top + 172f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 10f
                textAlign = Paint.Align.CENTER
            },
        )

        // Real Season Stat Box
        val statBox = RectF(rect.left + 22f, rect.top + 194f, rect.right - 22f, rect.top + 320f)
        c.drawRoundRect(statBox, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawRoundRect(
            statBox,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            },
        )

        val boldCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 12f
            textAlign = Paint.Align.CENTER
        }
        val subCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }

        if (card.gp == 0) {
            c.drawText("Active Roster Member (${team.division.ifBlank { team.sport.uppercase() }})", cx, statBox.centerY() - 6f, boldCenter)
            c.drawText("0 official games scored in log yet", cx, statBox.centerY() + 14f, subCenter)
        } else {
            c.drawText(
                "AVG ${card.avg}   •   OBP ${card.obp}   •   SLG ${card.slg}   •   OPS ${card.ops}",
                cx,
                statBox.top + 34f,
                boldCenter,
            )
            c.drawText(
                "${card.gp} GP   •   ${card.hits} Hits   •   ${card.hr} HR   •   ${card.rbi} RBI   •   ${card.runs} Runs   •   ${card.sb} SB",
                cx,
                statBox.top + 62f,
                subCenter,
            )
            c.drawText(
                "Quality At-Bat Rate: ${card.qabPct}   •   wOBA: ${card.woba}",
                cx,
                statBox.top + 86f,
                subCenter,
            )
            if (card.pitchApp > 0) {
                c.drawText(
                    "Mound: ${card.ip} IP  •  ${card.pitchK} K  •  ${card.era} ERA  •  ${card.whip} WHIP",
                    cx,
                    statBox.top + 110f,
                    boldCenter,
                )
            }
        }

        // Milestones / Recognition Badges
        if (card.milestones.isNotEmpty()) {
            c.drawText(
                "Season Honors: ${card.milestones.take(3).joinToString("  •  ")}",
                cx,
                rect.top + 356f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = gold
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 10f
                    textAlign = Paint.Align.CENTER
                },
            )
        }

        // Signature & Date Lines
        val sigY = rect.bottom - 52f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            strokeWidth = 1.2f
        }
        c.drawLine(rect.left + 32f, sigY, cx - 14f, sigY, linePaint)
        c.drawLine(cx + 14f, sigY, rect.right - 32f, sigY, linePaint)

        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
        }
        c.drawText("HEAD COACH SIGNATURE", (rect.left + 32f + cx - 14f) / 2f, sigY + 15f, capPaint)
        c.drawText("DATE (${ScoreEngine.todayIso()})", (cx + 14f + rect.right - 32f) / 2f, sigY + 15f, capPaint)
    }
}
