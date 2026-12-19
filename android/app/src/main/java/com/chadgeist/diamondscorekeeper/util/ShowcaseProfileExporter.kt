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
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.domain.PlayerCareerCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Perfect Game / Prep Baseball Report (PBR)-style Player Recruiting & Showcase One-Sheet PDF Exporter:
 * - Combines Studio Headshot Portrait, Verified Combine Stopwatch PBs (60-Yd, Home->1B, 2B Pop Time),
 *   Sabermetric Slash + wOBA/BABIP/RISP/FIP tables, Plotted Spray Chart Diamond, and QR Verification.
 */
object ShowcaseProfileExporter {

    suspend fun generateAndShareShowcasePdf(
        context: Context,
        card: PlayerCareerCard,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val pageW = 612
            val pageH = 792
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas

            val teamColor = runCatching { Color.parseColor(card.colorHex) }.getOrDefault(Color.rgb(24, 56, 41))
            val darkTurf = Color.rgb(8, 24, 17)
            val gold = Color.rgb(243, 190, 88)
            val emerald = Color.rgb(34, 197, 94)
            val crimson = Color.rgb(220, 38, 38)
            val slateBg = Color.rgb(244, 247, 245)

            // Page background
            c.drawColor(slateBg)

            // 1. Top Stadium Photographic Header Banner (0..186)
            val headerRect = RectF(0f, 0f, pageW.toFloat(), 186f)
            runCatching {
                val stadiumBmp = BitmapFactory.decodeResource(context.resources, R.drawable.bg_stadium_hero)
                if (stadiumBmp != null) {
                    val scaled = Bitmap.createScaledBitmap(stadiumBmp, pageW, 186, true)
                    c.drawBitmap(scaled, 0f, 0f, null)
                }
            }
            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, pageW.toFloat(), 186f,
                    intArrayOf(
                        Color.argb(232, Color.red(teamColor), Color.green(teamColor), Color.blue(teamColor)),
                        Color.argb(228, 7, 22, 16),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            c.drawRect(headerRect, scrimPaint)
            c.drawRect(0f, 182f, pageW.toFloat(), 186f, Paint().apply { color = gold })

            // Player Portrait Box (26, 26 -> 150, 150)
            val portraitRect = RectF(26f, 26f, 150f, 150f)
            c.drawRoundRect(portraitRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkTurf })
            val portraitBmp = loadPlayerPortraitBitmap(context, card.playerId, card.photoUri)
            if (portraitBmp != null) {
                val scaledHead = Bitmap.createScaledBitmap(portraitBmp, 124, 124, true)
                c.save()
                val clipPath = Path().apply { addRoundRect(portraitRect, 18f, 18f, Path.Direction.CW) }
                c.clipPath(clipPath)
                c.drawBitmap(scaledHead, 26f, 26f, null)
                c.restore()
            } else {
                // Crisp studio athlete silhouette fallback
                val sil = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(75, 255, 255, 255) }
                c.drawCircle(88f, 74f, 23f, sil)
                c.drawArc(RectF(46f, 100f, 130f, 168f), 180f, 180f, true, sil)
            }
            c.drawRoundRect(
                portraitRect,
                18f,
                18f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = gold
                    style = Paint.Style.STROKE
                    strokeWidth = 2.2f
                },
            )

            // Header Typography
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 10.5f
            }
            c.drawText("OFFICIAL PLAYER SHOWCASE & RECRUITING DOSSIER", 168f, 44f, tagPaint)

            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 26f
            }
            c.drawText("#${card.number}  ${card.name}", 168f, 76f, namePaint)

            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(206, 230, 218)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 12.5f
            }
            c.drawText("${card.teamName} (${card.teamShort})  •  Pos: ${card.posSummary}", 168f, 100f, subHeaderPaint)
            c.drawText("${card.batsThrows}  •  Age ${card.age}  •  ${card.gp} GP", 168f, 120f, subHeaderPaint)

            // Active Streak Pill
            val pillRect = RectF(168f, 132f, 390f, 154f)
            c.drawRoundRect(pillRect, 11f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 243, 190, 88) })
            val pillTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 10.5f
            }
            c.drawText(card.streakBadge.replace(Regex("[^\\x20-\\x7E•-]"), "").trim(), 178f, 147f, pillTxt)

            // QR Code in top-right corner of banner
            val qrUrl = "https://geisty3-design.github.io/diamond-scorekeeper/#player=${card.playerId}"
            val qrBmp = GamedayCastPublisher.generateQrBitmap(qrUrl, 180)
            val qrScaled = Bitmap.createScaledBitmap(qrBmp, 84, 84, true)
            val qrCard = RectF(pageW - 114f, 30f, pageW - 22f, 122f)
            c.drawRoundRect(qrCard, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            c.drawBitmap(qrScaled, pageW - 110f, 34f, null)

            // 2. Verified Combine & Showcase Stopwatch Metrics Strip (y = 202..270)
            val combineItems = listOf(
                "HOME → 1B" to if (card.bestHomeToFirstSec > 0) String.format("%.2fs", card.bestHomeToFirstSec) else "—",
                "2B POP TIME" to if (card.bestPopTimeSec > 0) String.format("%.2fs", card.bestPopTimeSec) else "—",
                "60-YD DASH" to if (card.bestSixtyYdSec > 0) String.format("%.2fs", card.bestSixtyYdSec) else "—",
                "PEAK VELO" to if (card.maxMph > 0) "${card.maxMph} MPH" else "—",
            )
            val boxGap = 10f
            val boxW = (pageW - 48f - boxGap * 3) / 4f
            combineItems.forEachIndexed { idx, (lbl, v) ->
                val lx = 24f + idx * (boxW + boxGap)
                val r = RectF(lx, 202f, lx + boxW, 266f)
                c.drawRoundRect(r, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                c.drawRoundRect(
                    r, 14f, 14f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(214, 226, 219)
                        style = Paint.Style.STROKE
                        strokeWidth = 1.2f
                    },
                )
                val lP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(82, 106, 94)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 9.5f
                }
                val vP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = darkTurf
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 20f
                }
                c.drawText(lbl, lx + 14f, 222f, lP)
                c.drawText(v, lx + 14f, 250f, vP)
            }

            // 3. Sabermetric Offensive Stat Table Card (y = 282..386)
            drawStatTableCard(
                canvas = c,
                top = 282f,
                title = "OFFENSIVE & SABERMETRIC PROFILE",
                accent = darkTurf,
                columns = listOf(
                    "AVG" to card.avg,
                    "OBP" to card.obp,
                    "SLG" to card.slg,
                    "OPS" to card.ops,
                    "wOBA" to card.woba,
                    "BABIP" to card.babip,
                    "RISP" to card.rispAvg,
                    "QAB%" to card.qabPct,
                    "H / HR" to "${card.hits}/${card.hr}",
                    "RBI / SB" to "${card.rbi}/${card.sb}",
                ),
            )

            // 4. Pitching & Catcher Command Card (y = 400..504)
            val cs = card.catcherStats
            val pitchAndCatchCols = buildList {
                add("APP" to card.pitchApp.toString())
                add("IP" to card.ip)
                add("ERA" to card.era)
                add("WHIP" to card.whip)
                add("FIP" to card.fip)
                add("K" to card.pitchK.toString())
                if (cs != null) {
                    add("C INN" to cs.inningsCaught.toString())
                    add("CS%" to cs.csPct)
                    add("PB-FREE" to cs.pbFreePct)
                    add("FRAME%" to cs.framingPct)
                } else {
                    add("MAX MPH" to if (card.maxMph > 0) "${card.maxMph}" else "—")
                    add("BB" to card.bb.toString())
                    add("RUNS" to card.runs.toString())
                }
            }
            drawStatTableCard(
                canvas = c,
                top = 400f,
                title = if (cs != null) "PITCHING & CATCHER COMMAND SUITE" else "PITCHING & RUN PRODUCTION PROFILE",
                accent = teamColor,
                columns = pitchAndCatchCols,
            )

            // 5. Visual Spray Chart Diamond + Career Highlights Split Row (y = 520..736)
            val sprayCard = RectF(24f, 520f, 310f, 736f)
            c.drawRoundRect(sprayCard, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkTurf })
            c.drawText(
                "BATTED-BALL SPRAY CHART (${card.spray.points.size} BIP)",
                38f,
                542f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = gold
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 10f
                },
            )

            // Plot Field Diamond inside (38..296, 552..710)
            val dL = 44f
            val dW = 246f
            val dT = 550f
            val dH = 152f
            val homeX = dL + dW * 0.5f
            val homeY = dT + dH * 0.88f
            val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(110, 255, 255, 255)
                strokeWidth = 1.6f
                style = Paint.Style.STROKE
            }
            c.drawLine(homeX, homeY, dL + dW * 0.06f, dT + dH * 0.30f, lineP)
            c.drawLine(homeX, homeY, dL + dW * 0.94f, dT + dH * 0.30f, lineP)
            c.drawArc(RectF(dL + 10f, dT + 6f, dL + dW - 10f, dT + dH * 1.15f), 205f, 130f, false, lineP)

            card.spray.points.forEach { pt ->
                val px = dL + pt.x * dW
                val py = dT + pt.y * dH
                val col = when {
                    pt.isExtraBase -> gold
                    pt.isHit -> emerald
                    else -> crimson
                }
                c.drawLine(
                    homeX, homeY, px, py,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(150, Color.red(col), Color.green(col), Color.blue(col))
                        strokeWidth = if (pt.isExtraBase) 2.2f else 1.4f
                    },
                )
                c.drawCircle(px, py, if (pt.isExtraBase) 4.2f else 3.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
            }

            c.drawText(
                "Pull/L ${card.spray.pullLeftPct}%  •  Mid ${card.spray.centerPct}%  •  Oppo/R ${card.spray.rightPct}%",
                38f,
                724f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(190, 220, 205)
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                },
            )

            // Right-side Milestones & Tagged Video Highlights Box
            val notesCard = RectF(324f, 520f, pageW - 24f, 736f)
            c.drawRoundRect(notesCard, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            c.drawRoundRect(
                notesCard, 16f, 16f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(214, 226, 219)
                    style = Paint.Style.STROKE
                    strokeWidth = 1.2f
                },
            )
            val secTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkTurf
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 11f
            }
            c.drawText("SCOUTING NOTES & VERIFIED CLIPS", 340f, 544f, secTitle)

            val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(44, 62, 53)
                textSize = 10.5f
            }
            var ny = 568f
            c.drawText("• ${card.spray.shadeAdvice}", 340f, ny, bodyP)
            ny += 20f
            card.milestones.take(4).forEach { ms ->
                val cleanMs = ms.replace(Regex("[^\\x20-\\x7E•-]"), "").trim()
                c.drawText("• $cleanMs", 340f, ny, bodyP)
                ny += 18f
            }
            ny += 6f
            c.drawText(
                "Tagged Video Highlights: ${card.highlightClips.size} Clip${if (card.highlightClips.size == 1) "" else "s"}",
                340f,
                ny,
                secTitle,
            )
            ny += 18f
            card.highlightClips.take(3).forEach { cl ->
                val line = "${cl.gameDate} (${cl.matchupLabel}): ${cl.playCode}".take(38)
                c.drawText("▶ $line", 340f, ny, bodyP)
                ny += 16f
            }

            // Footer
            c.drawText(
                "Generated by Diamond Scorekeeper Pro Studio • Verified Game-Event & Stopwatch Telemetry",
                24f,
                768f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(110, 130, 120)
                    textSize = 9f
                },
            )

            doc.finishPage(page)
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = card.name.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "Player" }
            val outFile = File(dir, "Showcase_${card.number}_${safeName}.pdf")
            FileOutputStream(outFile).use { out -> doc.writeTo(out) }
            doc.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "#${card.number} ${card.name} (${card.teamName}) Showcase & Recruiting Profile — OPS ${card.ops} • wOBA ${card.woba}",
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(share, "Share Player Showcase PDF"))
            outFile
        }
    }

    private fun drawStatTableCard(
        canvas: Canvas,
        top: Float,
        title: String,
        accent: Int,
        columns: List<Pair<String, String>>,
    ) {
        val rect = RectF(24f, top, 588f, top + 102f)
        canvas.drawRoundRect(rect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(
            rect, 16f, 16f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(214, 226, 219)
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            },
        )
        canvas.drawText(
            title,
            38f,
            top + 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 10.5f
            },
        )

        val count = columns.size.coerceAtLeast(1)
        val colW = (564f - 28f) / count
        val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 120, 110)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 28, 20)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 14f
            textAlign = Paint.Align.CENTER
        }
        columns.forEachIndexed { i, (h, v) ->
            val cx = 38f + colW * (i + 0.5f)
            canvas.drawText(h, cx, top + 50f, hPaint)
            canvas.drawText(v, cx, top + 76f, vPaint)
        }
    }

    private fun loadPlayerPortraitBitmap(context: Context, playerId: String, photoUri: String): Bitmap? = runCatching {
        val model = PlayerPhotoManager.resolveHeadshotModel(playerId, photoUri) ?: return null
        when (model) {
            is File -> BitmapFactory.decodeFile(model.absolutePath)
            is String -> {
                if (model.startsWith("http")) {
                    val conn = (URL(model).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 3500
                        readTimeout = 3500
                    }
                    try {
                        conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    } finally {
                        conn.disconnect()
                    }
                } else {
                    BitmapFactory.decodeFile(model)
                }
            }
            is android.net.Uri -> context.contentResolver.openInputStream(model)?.use { BitmapFactory.decodeStream(it) }
            else -> null
        }
    }.getOrNull()
}
