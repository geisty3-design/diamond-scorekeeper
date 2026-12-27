package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.domain.TradingCardData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * v21.0.0 Wave 4: Printable Youth Baseball & Softball Collector Trading Card Generator (`.PNG` & `.PDF`).
 * - Classic 2.5" x 3.5" collector front with real athlete portrait photo, jersey number medallion, position pennant,
 *   and team crest shield.
 * - Verified back with 100% real season/career batting, pitching & fielding stats (`"—"` when untracked),
 *   batted-ball spray diamond, and Scout Law sportsmanship badge.
 * - Exports side-by-side Front+Back `.PNG` for family texts AND 8.5"x11" exact-size cut-and-fold `.PDF` sheets!
 */
object TradingCardExporter {

    private const val CARD_W = 750
    private const val CARD_H = 1050

    fun renderCardFrontBitmap(context: Context, card: TradingCardData): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val teamCol = runCatching { Color.parseColor(card.colorHex) }.getOrDefault(Color.rgb(24, 56, 41))
        val gold = Color.rgb(243, 190, 88)
        val cream = Color.rgb(247, 241, 224)
        val darkTurf = Color.rgb(9, 25, 18)

        // Vintage Collector Cardstock Outer Border
        c.drawColor(cream)
        val outerFrame = RectF(24f, 24f, CARD_W - 24f, CARD_H - 24f)
        c.drawRoundRect(outerFrame, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teamCol })
        c.drawRoundRect(
            outerFrame,
            28f,
            28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                style = Paint.Style.STROKE
                strokeWidth = 7f
            },
        )

        // Inner Photo Window (48, 48 -> 702, 838)
        val photoRect = RectF(48f, 48f, CARD_W - 48f, 838f)
        c.save()
        val clip = Path().apply { addRoundRect(photoRect, 20f, 20f, Path.Direction.CW) }
        c.clipPath(clip)

        // Stadium Floodlights background inside photo frame
        c.drawColor(darkTurf)
        runCatching {
            val stadium = BitmapFactory.decodeResource(context.resources, R.drawable.bg_stadium_hero)
            if (stadium != null) {
                c.drawBitmap(stadium, null, Rect(48, 48, CARD_W - 48, 838), null)
                stadium.recycle()
            }
        }

        val portrait = loadPortraitBitmap(context, card.playerId, card.photoUri)
        if (portrait != null) {
            // Scale center-crop into photoRect
            val scale = kotlin.math.max(photoRect.width() / portrait.width, photoRect.height() / portrait.height)
            val dw = portrait.width * scale
            val dh = portrait.height * scale
            val dx = photoRect.centerX() - dw / 2f
            val dy = photoRect.top + (photoRect.height() - dh) * 0.25f
            c.drawBitmap(portrait, null, RectF(dx, dy, dx + dw, dy + dh), null)
            portrait.recycle()
        } else {
            // Custom collector jersey silhouette + bold jersey number when no portrait is attached yet
            val scrim = Paint().apply {
                shader = LinearGradient(
                    0f, 48f, 0f, 838f,
                    intArrayOf(Color.argb(120, 7, 22, 16), Color.argb(235, Color.red(teamCol), Color.green(teamCol), Color.blue(teamCol))),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            c.drawRect(photoRect, scrim)
            val silPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(72, 255, 255, 255) }
            c.drawCircle(CARD_W / 2f, 320f, 92f, silPaint)
            c.drawArc(RectF(175f, 430f, CARD_W - 175f, 860f), 180f, 180f, true, silPaint)
            val jerseyNumP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 180f
                textAlign = Paint.Align.CENTER
            }
            c.drawText("#${card.number}", CARD_W / 2f, 650f, jerseyNumP)
        }

        // Bottom vignette inside photo window
        val botGrad = Paint().apply {
            shader = LinearGradient(
                0f, 640f, 0f, 838f,
                intArrayOf(Color.TRANSPARENT, Color.argb(215, 7, 22, 16)),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(48f, 640f, CARD_W - 48f, 838f, botGrad)
        c.restore()

        c.drawRoundRect(
            photoRect,
            20f,
            20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                style = Paint.Style.STROKE
                strokeWidth = 4f
            },
        )

        // Top-Left Position Pennant Pill
        val posPill = RectF(66f, 68f, 226f, 126f)
        c.drawRoundRect(posPill, 29f, 29f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkTurf })
        c.drawRoundRect(posPill, 29f, 29f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; style = Paint.Style.STROKE; strokeWidth = 3f })
        val posTextP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }
        c.drawText(card.posBadge.take(7), posPill.centerX(), posPill.centerY() + 10f, posTextP)

        // Top-Right Team Crest Circle
        val crestCx = CARD_W - 118f
        val crestCy = 116f
        c.drawCircle(crestCx, crestCy, 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teamCol })
        c.drawCircle(crestCx, crestCy, 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; style = Paint.Style.STROKE; strokeWidth = 4f })
        val crestTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }
        c.drawText(card.teamShort.take(4), crestCx, crestCy + 10f, crestTxt)

        // Lower Collector Nameplate Banner (854..996)
        val plate = RectF(48f, 854f, CARD_W - 48f, 998f)
        c.drawRoundRect(plate, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkTurf })
        c.drawRoundRect(plate, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; style = Paint.Style.STROKE; strokeWidth = 3.5f })

        // Gold Jersey Medallion on Left of Nameplate
        val medCx = 122f
        val medCy = 926f
        c.drawCircle(medCx, medCy, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold })
        val medNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkTurf
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        c.drawText("#${card.number}", medCx, medCy + 12f, medNum)

        val athleteNameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 40f
        }
        val teamSubP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 24f
        }
        c.drawText(card.name.take(20), 190f, 916f, athleteNameP)
        c.drawText("${card.teamName.uppercase()}  •  ${card.divisionLabel}".take(34), 190f, 962f, teamSubP)

        return bmp
    }

    fun renderCardBackBitmap(card: TradingCardData): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val teamCol = runCatching { Color.parseColor(card.colorHex) }.getOrDefault(Color.rgb(24, 56, 41))
        val gold = Color.rgb(243, 190, 88)
        val cream = Color.rgb(247, 241, 224)
        val darkTurf = Color.rgb(9, 25, 18)

        c.drawColor(cream)
        val frame = RectF(24f, 24f, CARD_W - 24f, CARD_H - 24f)
        c.drawRoundRect(
            frame,
            26f,
            26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = teamCol
                style = Paint.Style.STROKE
                strokeWidth = 10f
            },
        )

        // 1. Top Bio Header Block
        val hdrRect = RectF(46f, 46f, CARD_W - 46f, 212f)
        c.drawRoundRect(hdrRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkTurf })
        val seriesP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 20f
            letterSpacing = 0.08f
        }
        val backNameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 40f
        }
        val bioSubP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(202, 228, 214)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 23f
        }
        c.drawText("DIAMOND COLLECTOR SERIES  •  CARD #${card.number}", 72f, 84f, seriesP)
        c.drawText(card.name.take(22), 72f, 136f, backNameP)
        val bioBits = listOf(card.teamName, card.posBadge, card.batsThrows, card.ageLabel).filter { it != "—" && it.isNotBlank() }
        c.drawText(bioBits.joinToString("  •  ").take(42), 72f, 182f, bioSubP)

        // 2. Verified Hitting & Base-Running Stat Grid (100% Real Data, "—" when untracked!)
        val hitBox = RectF(46f, 234f, CARD_W - 46f, 464f)
        c.drawRoundRect(hitBox, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawRoundRect(hitBox, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teamCol; style = Paint.Style.STROKE; strokeWidth = 3f })

        val secTitleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = teamCol
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 22f
        }
        c.drawText("VERIFIED SEASON BATTING & SPEED", 68f, 272f, secTitleP)

        val statLblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(95, 114, 105)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 19f
            textAlign = Paint.Align.CENTER
        }
        val statValP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkTurf
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }

        val row1 = listOf("GP" to card.gpText, "AVG" to card.avgText, "OBP" to card.obpText, "SLG" to card.slgText, "OPS" to card.opsText)
        val row2 = listOf("H" to card.hitsText, "HR" to card.hrText, "RBI" to card.rbiText, "SB" to card.sbText, "FPCT" to card.fpctText)
        val colStep = (hitBox.width() - 40f) / 5f
        row1.forEachIndexed { i, (l, v) ->
            val cx = hitBox.left + 20f + colStep * (i + 0.5f)
            c.drawText(l, cx, 314f, statLblP)
            c.drawText(v, cx, 352f, statValP)
        }
        c.drawLine(68f, 374f, CARD_W - 68f, 374f, Paint().apply { color = Color.rgb(224, 232, 228); strokeWidth = 2f })
        row2.forEachIndexed { i, (l, v) ->
            val cx = hitBox.left + 20f + colStep * (i + 0.5f)
            c.drawText(l, cx, 408f, statLblP)
            c.drawText(v, cx, 444f, statValP)
        }

        // 3. Pitching & Fielding Box (y = 484..622)
        val pitBox = RectF(46f, 484f, CARD_W - 46f, 622f)
        c.drawRoundRect(pitBox, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawRoundRect(pitBox, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teamCol; style = Paint.Style.STROKE; strokeWidth = 3f })
        c.drawText("MOUND & DEFENSIVE RECORD", 68f, 522f, secTitleP)

        val pitCols = listOf("IP" to card.ipText, "ERA" to card.eraText, "SO" to card.pitchKText, "FPCT" to card.fpctText)
        val pitStep = (pitBox.width() - 40f) / 4f
        pitCols.forEachIndexed { i, (l, v) ->
            val cx = pitBox.left + 20f + pitStep * (i + 0.5f)
            c.drawText(l, cx, 562f, statLblP)
            c.drawText(v, cx, 600f, statValP)
        }

        // 4. Batted-Ball Spray Chart Diamond + Character Badge (y = 642..924)
        val sprayBox = RectF(46f, 642f, CARD_W - 46f, 916f)
        c.drawRoundRect(sprayBox, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkTurf })
        c.drawText(
            "REAL SPRAY CHART (${card.sprayPoints.size} BALLS IN PLAY)",
            70f,
            680f,
            Paint(seriesP).apply { textSize = 19f },
        )

        val dL = 195f
        val dW = 360f
        val dT = 694f
        val dH = 204f
        val homeX = dL + dW * 0.5f
        val homeY = dT + dH * 0.88f
        val foulP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        c.drawLine(homeX, homeY, dL + dW * 0.08f, dT + dH * 0.30f, foulP)
        c.drawLine(homeX, homeY, dL + dW * 0.92f, dT + dH * 0.30f, foulP)
        c.drawArc(RectF(dL + 16f, dT + 8f, dL + dW - 16f, dT + dH * 1.12f), 205f, 130f, false, foulP)

        card.sprayPoints.forEach { pt ->
            val px = dL + pt.x.coerceIn(0.06f, 0.94f) * dW
            val py = dT + pt.y.coerceIn(0.06f, 0.90f) * dH
            val dotCol = when {
                pt.isExtraBase -> gold
                pt.isHit -> Color.rgb(52, 211, 153)
                else -> Color.argb(170, 248, 113, 113)
            }
            c.drawCircle(px, py, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotCol })
        }

        // 5. Uplifting Character & Hustle Ribbon
        val mottoRect = RectF(46f, 934f, CARD_W - 46f, 998f)
        c.drawRoundRect(mottoRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teamCol })
        val mottoP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        c.drawText("★ ${card.characterMotto.uppercase()} ★", CARD_W / 2f, 974f, mottoP)

        return bmp
    }

    /**
     * Shares a 1560x1130 Side-by-Side Front & Back Collector Trading Card `.PNG`.
     */
    suspend fun shareFrontAndBackPng(
        context: Context,
        card: TradingCardData,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val front = renderCardFrontBitmap(context, card)
            val back = renderCardBackBitmap(card)
            val outW = CARD_W * 2 + 90
            val outH = CARD_H + 80
            val sheet = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val c = Canvas(sheet)
            c.drawColor(Color.rgb(7, 22, 16))
            c.drawBitmap(front, 30f, 40f, null)
            c.drawBitmap(back, (30 + CARD_W + 30).toFloat(), 40f, null)
            front.recycle()
            back.recycle()

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = card.name.filter { it.isLetterOrDigit() }.ifBlank { "Player" }
            val file = File(dir, "TradingCard_${card.number}_$safeName.png")
            FileOutputStream(file).use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            sheet.recycle()
            file
        }
    }.onSuccess { file ->
        withContext(Dispatchers.Main) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "#${card.number} ${card.name} (${card.teamName}) Official Trading Card")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(share, "Share Player Trading Card (.PNG)"))
        }
    }

    /**
     * Generates a Printable 8.5"x11" `.PDF` with exact `2.5" x 3.5"` (`180 x 252 pt`) cut-and-fold trading cards
     * for either 1 player or an entire team roster (2 players = 4 Front+Back cards per cardstock page!).
     */
    suspend fun sharePrintableTradingCardsPdf(
        context: Context,
        titleLabel: String,
        cards: List<TradingCardData>,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(cards.isNotEmpty()) { "No roster players available to print" }
            val pageW = 612 // 8.5 in * 72 pt
            val pageH = 792 // 11.0 in * 72 pt
            val cardPtW = 180f // Exact 2.5 inches!
            val cardPtH = 252f // Exact 3.5 inches!

            val doc = PdfDocument()
            val cutGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(150, 160, 155)
                style = Paint.Style.STROKE
                strokeWidth = 1f
                pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(12, 34, 25)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 13f
            }
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(88, 104, 96)
                textSize = 9.5f
            }

            val chunks = cards.chunked(2) // 2 athletes (Front + Back side-by-side) per 8.5x11 page
            chunks.forEachIndexed { pageIdx, pair ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create()
                val page = doc.startPage(pageInfo)
                val c = page.canvas
                c.drawColor(Color.WHITE)

                c.drawText("DIAMOND SCOREKEEPER  •  PRINTABLE 2.5\" × 3.5\" TRADING CARDS ($titleLabel)", 42f, 38f, titlePaint)
                c.drawText("Print at 100% scale on cardstock • Cut along outer dashed rectangle and fold down center seam for instant 2-sided card!", 42f, 54f, notePaint)

                pair.forEachIndexed { slotIdx, cardData ->
                    val topY = 82f + slotIdx * (cardPtH + 54f)
                    val frontLeft = 122f
                    val backLeft = frontLeft + cardPtW // Touching along center fold seam!

                    val frontBmp = renderCardFrontBitmap(context, cardData)
                    val backBmp = renderCardBackBitmap(cardData)

                    val frontRect = RectF(frontLeft, topY, frontLeft + cardPtW, topY + cardPtH)
                    val backRect = RectF(backLeft, topY, backLeft + cardPtW, topY + cardPtH)
                    c.drawBitmap(frontBmp, null, frontRect, null)
                    c.drawBitmap(backBmp, null, backRect, null)
                    frontBmp.recycle()
                    backBmp.recycle()

                    val combinedCutRect = RectF(frontLeft - 2f, topY - 2f, backLeft + cardPtW + 2f, topY + cardPtH + 2f)
                    c.drawRect(combinedCutRect, cutGuidePaint)
                    c.drawLine(backLeft, topY - 10f, backLeft, topY + cardPtH + 10f, cutGuidePaint)
                    c.drawText("#${cardData.number} ${cardData.name} — FRONT (Left)  |  FOLD SEAM  |  VERIFIED STATS BACK (Right)", frontLeft, topY + cardPtH + 16f, notePaint)
                }

                c.drawText("Page ${pageIdx + 1} of ${chunks.size}  •  100% Verified Real Game Stats", 42f, pageH - 26f, notePaint)
                doc.finishPage(page)
            }

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safe = titleLabel.filter { it.isLetterOrDigit() }.take(20).ifBlank { "Team" }
            val outFile = File(dir, "TradingCards_${safe}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()
            outFile
        }
    }.onSuccess { file ->
        withContext(Dispatchers.Main) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "$titleLabel — Printable 2.5\"x3.5\" Collector Trading Cards (.PDF)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(share, "Print / Share Trading Cards (.PDF)"))
        }
    }

    private fun loadPortraitBitmap(context: Context, playerId: String, photoUri: String): Bitmap? = runCatching {
        val model = PlayerPhotoManager.resolveHeadshotModel(playerId, photoUri) ?: return null
        when (model) {
            is File -> BitmapFactory.decodeFile(model.absolutePath)
            is String -> if (model.startsWith("http")) {
                val conn = (URL(model).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3500
                    readTimeout = 3500
                }
                try {
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                } finally {
                    conn.disconnect()
                }
            } else null
            is Uri -> context.contentResolver.openInputStream(model)?.use { BitmapFactory.decodeStream(it) }
            else -> null
        }
    }.getOrNull()
}
