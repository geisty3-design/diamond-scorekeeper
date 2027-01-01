package com.chadgeist.diamondscorekeeper.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.AnimatedGameStorySpec
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

/**
 * v28.0.0 Major Wave 5: No-Camera Animated "30-Second Game Story" Video Exporter (`.MP4`)!
 * Renders an ESPN / MLB Network-style 720p HD H.264 `.MP4` diamond highlight video directly on
 * the Pixel 10 Pro XL via hardware `MediaCodec` (`video/avc` Surface encoder) + `MediaMuxer` —
 * **100% offline and even when nobody recorded a single second of camera video**:
 * - Act 1 (`0%–25%`): Stadium Floodlight Hero Scoreboard & Inning-by-Inning Line Score Reveal
 * - Act 2 (`25%–52%`): Animated Play-by-Play Win-Probability Curve & Key Momentum Swing
 * - Act 3 (`52%–80%`): Emerald Diamond with Animated Golden Parabolic Spray-Arc Flight Trails
 * - Act 4 (`80%–100%`): Game MVP Stat Plaque & Pitch Smart / Error Extra-Pitch Arm-Care Audit
 */
object AnimatedGameStoryMp4Exporter {

    private const val OUT_W = 1280
    private const val OUT_H = 720
    private const val FPS = 20
    private const val FRAME_INTERVAL_US = 1_000_000L / FPS

    @SuppressLint("WrongConstant")
    suspend fun generateAndShareGameStoryMp4(
        context: Context,
        game: GameModel,
        durationSeconds: Int = 20, // Snappy 20–30s animated broadcast story (<6s hardware encode!)
        autoShare: Boolean = true,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val spec = ScoreEngine.buildAnimatedGameStorySpec(game)
            val clampedSec = durationSeconds.coerceIn(12, 30)
            val totalFrames = clampedSec * FPS

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeAway = spec.awayShort.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "VIS" }
            val safeHome = spec.homeShort.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "HOME" }
            val outFile = File(dir, "DiamondStory_${safeAway}_at_${safeHome}_${game.date}.mp4")

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, OUT_W, OUT_H).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 4_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrack = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()

            fun drain(endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            videoTrack = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (outIdx >= 0) {
                        val buf = encoder.getOutputBuffer(outIdx)
                        if (buf != null && bufferInfo.size > 0 &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted
                        ) {
                            buf.position(bufferInfo.offset)
                            buf.limit(bufferInfo.offset + bufferInfo.size)
                            bufferInfo.presentationTimeUs = bufferInfo.presentationTimeUs.coerceAtLeast(0L)
                            muxer.writeSampleData(videoTrack, buf, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }

            try {
                for (frameIdx in 0 until totalFrames) {
                    val progress = frameIdx.toFloat() / (totalFrames - 1).coerceAtLeast(1).toFloat()
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        drawAnimatedStoryFrame(canvas, OUT_W.toFloat(), OUT_H.toFloat(), spec, progress, frameIdx)
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drain(endOfStream = false)
                }
                drain(endOfStream = true)
            } finally {
                runCatching { encoder.stop() }
                runCatching { encoder.release() }
                runCatching { inputSurface.release() }
                if (muxerStarted) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }

            check(outFile.exists() && outFile.length() > 1024L) { "Animated Game Story .MP4 was empty." }
            if (autoShare) {
                withContext(Dispatchers.Main) {
                    shareStoryMp4(context, outFile, spec)
                }
            }
            outFile
        }
    }

    fun shareStoryMp4(context: Context, file: File, spec: AnimatedGameStorySpec) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Diamond Game Story: ${spec.headlineScore}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(send, "Share Animated Game Story (.MP4)")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun drawAnimatedStoryFrame(
        c: Canvas,
        w: Float,
        h: Float,
        spec: AnimatedGameStorySpec,
        progress: Float,
        frameIdx: Int,
    ) {
        val bgGrad = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(Color.rgb(12, 46, 33), Color.rgb(5, 19, 13), Color.rgb(2, 9, 6)),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, w, h, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = bgGrad })

        val gold = Color.rgb(243, 190, 88)
        val emerald = Color.rgb(34, 197, 94)
        val mint = Color.rgb(174, 212, 193)
        val awayCol = runCatching { Color.parseColor(spec.awayColorHex) }.getOrDefault(Color.rgb(30, 58, 138))
        val homeCol = runCatching { Color.parseColor(spec.homeColorHex) }.getOrDefault(Color.rgb(20, 83, 45))

        // Top Persistent Broadcast Header Ribbon
        val topRect = RectF(38f, 26f, w - 38f, 108f)
        c.drawRoundRect(topRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(225, 6, 22, 15) })
        c.drawRoundRect(
            topRect, 20f, 20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                style = Paint.Style.STROKE
                strokeWidth = 2.4f
            },
        )
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 18f
        }
        val hdrScorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 30f
            textAlign = Paint.Align.RIGHT
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mint
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 17f
        }
        c.drawText("DIAMOND SCOREKEEPER  •  GAME STORY HIGHLIGHT REEL", 62f, 58f, brandPaint)
        c.drawText(spec.subHeadline, 62f, 86f, subPaint)
        c.drawText(spec.headlineScore, w - 62f, 76f, hdrScorePaint)

        // Timeline Progress Bar at bottom
        c.drawRect(38f, h - 18f, w - 38f, h - 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) })
        c.drawRect(38f, h - 18f, 38f + (w - 76f) * progress, h - 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold })

        when {
            // ACT 1: Hero Final Scoreboard + Animated Line Score Reveal
            progress < 0.25f -> {
                val localP = (progress / 0.25f).coerceIn(0f, 1f)
                drawAct1LineScore(c, w, h, spec, localP, awayCol, homeCol, gold, mint)
            }
            // ACT 2: Animated Win-Probability Graph & Biggest Momentum Swing
            progress < 0.52f -> {
                val localP = ((progress - 0.25f) / 0.27f).coerceIn(0f, 1f)
                drawAct2MomentumGraph(c, w, h, spec, localP, gold, emerald, mint)
            }
            // ACT 3: Emerald Diamond with Animated Parabolic Spray-Arc Hit Trails
            progress < 0.80f -> {
                val localP = ((progress - 0.52f) / 0.28f).coerceIn(0f, 1f)
                drawAct3AnimatedSprayDiamond(c, w, h, spec, localP, gold, emerald, mint, frameIdx)
            }
            // ACT 4: Game MVP Stat Plaque & Pitch Smart / Error Arm-Care Summary
            else -> {
                val localP = ((progress - 0.80f) / 0.20f).coerceIn(0f, 1f)
                drawAct4MvpAndArmPlaque(c, w, h, spec, localP, gold, emerald, mint)
            }
        }
    }

    private fun drawAct1LineScore(
        c: Canvas,
        w: Float,
        h: Float,
        spec: AnimatedGameStorySpec,
        localP: Float,
        awayCol: Int,
        homeCol: Int,
        gold: Int,
        mint: Int,
    ) {
        val card = RectF(56f, 138f, w - 56f, h - 46f)
        c.drawRoundRect(card, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(218, 8, 28, 20) })

        val teamTitleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 42f
        }
        val bigRunP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 76f
            textAlign = Paint.Align.RIGHT
        }

        // Away & Home Hero Score Rows
        c.drawRoundRect(RectF(88f, 174f, 188f, 248f), 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = awayCol })
        c.drawText(spec.awayShort, 106f, 224f, Paint(teamTitleP).apply { textSize = 32f })
        c.drawText(spec.awayName, 212f, 226f, teamTitleP)
        c.drawText(spec.awayRuns.toString(), w - 104f, 236f, bigRunP)

        c.drawRoundRect(RectF(88f, 274f, 188f, 348f), 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = homeCol })
        c.drawText(spec.homeShort, 106f, 324f, Paint(teamTitleP).apply { textSize = 32f })
        c.drawText(spec.homeName, 212f, 326f, teamTitleP)
        c.drawText(spec.homeRuns.toString(), w - 104f, 336f, bigRunP)

        // Animated Inning-by-Inning Line Score Table
        val cols = spec.inningNumbers.size.coerceAtLeast(1)
        val visibleCols = ((cols * (localP * 1.35f)).toInt()).coerceIn(1, cols)
        val tableLeft = 92f
        val tableTop = 410f
        val clubColW = 160f
        val cellW = min(68f, (w - 184f - clubColW - 210f) / cols.toFloat())

        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mint
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 21f
            textAlign = Paint.Align.CENTER
        }
        val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        val clubLblP = Paint(valP).apply { textAlign = Paint.Align.LEFT }
        c.drawText(spec.awayShort, tableLeft, tableTop + 56f, clubLblP)
        c.drawText(spec.homeShort, tableLeft, tableTop + 108f, clubLblP)

        for (i in 0 until visibleCols) {
            val cx = tableLeft + clubColW + i * cellW + cellW * 0.5f
            c.drawText(spec.inningNumbers[i].toString(), cx, tableTop + 10f, hdrP)
            c.drawText(spec.awayInningRuns.getOrElse(i) { "0" }, cx, tableTop + 56f, valP)
            c.drawText(spec.homeInningRuns.getOrElse(i) { "0" }, cx, tableTop + 108f, valP)
        }

        // R / H / E Summary Columns
        val rheStart = tableLeft + clubColW + cols * cellW + 30f
        listOf("R", "H", "E").forEachIndexed { idx, hLbl ->
            val cx = rheStart + idx * 64f
            c.drawText(hLbl, cx, tableTop + 10f, Paint(hdrP).apply { color = gold })
        }
        val awayRhe = listOf(spec.awayRuns, spec.awayHits, spec.awayErrors)
        val homeRhe = listOf(spec.homeRuns, spec.homeHits, spec.homeErrors)
        for (idx in 0..2) {
            val cx = rheStart + idx * 64f
            c.drawText(awayRhe[idx].toString(), cx, tableTop + 56f, Paint(valP).apply { if (idx == 0) color = gold })
            c.drawText(homeRhe[idx].toString(), cx, tableTop + 108f, Paint(valP).apply { if (idx == 0) color = gold })
        }
    }

    private fun drawAct2MomentumGraph(
        c: Canvas,
        w: Float,
        h: Float,
        spec: AnimatedGameStorySpec,
        localP: Float,
        gold: Int,
        emerald: Int,
        mint: Int,
    ) {
        val card = RectF(56f, 138f, w - 56f, h - 46f)
        c.drawRoundRect(card, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(222, 8, 28, 20) })

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 26f
        }
        c.drawText("WIN-PROBABILITY CURVE & KEY MOMENTUM SWING", 92f, 186f, titleP)

        val gLeft = 104f
        val gRight = w - 104f
        val gTop = 224f
        val gBot = 532f
        val midY = (gTop + gBot) * 0.5f

        c.drawLine(gLeft, midY, gRight, midY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 255, 255, 255)
            strokeWidth = 2f
        })

        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mint
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 18f
        }
        c.drawText("${spec.homeShort} 100%", gLeft, gTop - 8f, lblP)
        c.drawText("50%", gLeft - 46f, midY + 6f, lblP)
        c.drawText("${spec.awayShort} 100%", gLeft, gBot + 24f, lblP)

        val pts = spec.winProbCurveHomePct
        val drawCount = ((pts.size * (localP * 1.25f)).toInt()).coerceIn(1, pts.size)
        if (drawCount >= 2) {
            val path = Path()
            for (i in 0 until drawCount) {
                val x = gLeft + (gRight - gLeft) * (i.toFloat() / (pts.size - 1).coerceAtLeast(1))
                val homePct = pts[i].coerceIn(0, 100) / 100f
                val y = gBot - (gBot - gTop) * homePct
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            c.drawPath(
                path,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = emerald
                    style = Paint.Style.STROKE
                    strokeWidth = 6f
                },
            )
        }

        // Biggest Momentum Callout Strip
        val callRect = RectF(92f, 574f, w - 92f, 646f)
        c.drawRoundRect(callRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 17, 52, 37) })
        c.drawText(
            "⚡ ${spec.biggestMomentumCallout.take(78)}",
            116f,
            618f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 23f
            },
        )
    }

    private fun drawAct3AnimatedSprayDiamond(
        c: Canvas,
        w: Float,
        h: Float,
        spec: AnimatedGameStorySpec,
        localP: Float,
        gold: Int,
        emerald: Int,
        mint: Int,
        frameIdx: Int,
    ) {
        // Left: Turf Diamond Canvas; Right: Hit Ticker
        val fieldCx = 390f
        val homeY = 618f
        val fenceR = 395f

        // Outfield grass fan
        val fanRect = RectF(fieldCx - fenceR, homeY - fenceR, fieldCx + fenceR, homeY + fenceR)
        c.drawArc(fanRect, 225f, 90f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(19, 78, 52) })
        c.drawArc(
            fanRect, 225f, 90f, true,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
            },
        )

        // Infield dirt diamond
        val inf = 112f
        val infPath = Path().apply {
            moveTo(fieldCx, homeY)
            lineTo(fieldCx + inf, homeY - inf)
            lineTo(fieldCx, homeY - inf * 2f)
            lineTo(fieldCx - inf, homeY - inf)
            close()
        }
        c.drawPath(infPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(122, 82, 48) })
        c.drawPath(infPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        })

        // Animate Real Hit Spray Arcs!
        val arcs = spec.sprayArcs
        if (arcs.isEmpty()) {
            c.drawText(
                "0 Base Hits Charted in Scorebook",
                730f, 360f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = mint
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 26f
                },
            )
        } else {
            val scaled = localP * arcs.size
            val completedCount = scaled.toInt().coerceIn(0, arcs.size)
            val activePartial = (scaled - completedCount).coerceIn(0f, 1f)

            for (idx in 0 until min(completedCount + 1, arcs.size)) {
                val arc = arcs[idx]
                val t = if (idx < completedCount) 1f else activePartial
                val targetX = (fieldCx - 290f) + arc.endNormX * 580f
                val targetY = 185f + arc.endNormY * 410f
                val curX = fieldCx + (targetX - fieldCx) * t
                val lift = if (arc.isHomeRun) 115f else 58f
                val curY = homeY + (targetY - homeY) * t - (4f * t * (1f - t) * lift)

                val arcPath = Path().apply {
                    moveTo(fieldCx, homeY)
                    val ctrlX = (fieldCx + curX) * 0.5f
                    val ctrlY = min(homeY, curY) - lift * t
                    quadTo(ctrlX, ctrlY, curX, curY)
                }
                c.drawPath(
                    arcPath,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (arc.isHomeRun) gold else emerald
                        style = Paint.Style.STROKE
                        strokeWidth = if (arc.isHomeRun) 5.5f else 3.8f
                    },
                )
                c.drawCircle(
                    curX, curY,
                    if (arc.isHomeRun) 9f + (frameIdx % 4) else 6.5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (arc.isHomeRun) gold else Color.WHITE },
                )
            }

            // Right-side Charted Hits Feed
            val listBox = RectF(715f, 146f, w - 48f, h - 46f)
            c.drawRoundRect(listBox, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 8, 28, 20) })
            c.drawText(
                "ANIMATED SPRAY HIGHLIGHTS (${arcs.size})",
                742f, 188f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = gold
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 22f
                },
            )
            var ry = 232f
            arcs.take(min(completedCount + 1, 8)).forEach { a ->
                c.drawText(
                    "${a.inningLabel} • ${a.playCode} • ${a.batterLabel}",
                    742f, ry,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (a.isHomeRun) gold else Color.WHITE
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textSize = 21f
                    },
                )
                c.drawText(
                    a.summary.take(44),
                    742f, ry + 24f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = mint
                        textSize = 16.5f
                    },
                )
                ry += 56f
            }
        }
    }

    private fun drawAct4MvpAndArmPlaque(
        c: Canvas,
        w: Float,
        h: Float,
        spec: AnimatedGameStorySpec,
        localP: Float,
        gold: Int,
        emerald: Int,
        mint: Int,
    ) {
        val alpha = (140 + (115 * min(1f, localP * 2.5f)).toInt()).coerceIn(0, 255)
        val plaque = RectF(88f, 156f, w - 88f, h - 64f)
        c.drawRoundRect(plaque, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(alpha, 9, 34, 24) })
        c.drawRoundRect(
            plaque, 30f, 30f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
            },
        )

        val centerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 38f
            textAlign = Paint.Align.CENTER
        }
        val centerStat = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 46f
            textAlign = Paint.Align.CENTER
        }
        val centerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        val armPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mint
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }

        c.drawText(spec.mvpHeadline, w * 0.5f, 266f, centerTitle)
        c.drawText(spec.mvpStatLine, w * 0.5f, 344f, centerStat)
        c.drawText("FINAL: ${spec.headlineScore}  (${spec.awayHits}H / ${spec.homeHits}H)", w * 0.5f, 430f, centerSub)
        c.drawText("Arm-Care & Error Audit: ${spec.armCareHeadline}", w * 0.5f, 502f, armPaint)
        c.drawText("Scored 100% Offline with Diamond Scorekeeper • Pixel 10 Pro XL + Pixel Watch 4", w * 0.5f, 582f, Paint(armPaint).apply { textSize = 18f })
    }
}
