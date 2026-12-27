package com.chadgeist.diamondscorekeeper.util

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import com.chadgeist.diamondscorekeeper.domain.HighlightBookmarkEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

/**
 * v21.0.0 Wave 4: Hardware Burned-In Scorebug `.MP4` Highlight Clip Exporter!
 * Trims `[bookmark.startMs .. bookmark.endMs]` from a recorded CameraX video, composites the
 * live TV Broadcast Scorebug directly onto every frame via Android's hardware `MediaCodec` H.264
 * Surface encoder (`video/avc`), muxes the matching audio track, and returns a shareable `.MP4`!
 */
object BurnedScorebugMp4Exporter {

    private const val TARGET_FPS = 20
    private const val FRAME_INTERVAL_US = 1_000_000L / TARGET_FPS

    @SuppressLint("WrongConstant")
    suspend fun exportBurnedScorebugClip(
        context: Context,
        bookmark: HighlightBookmarkEntry,
    ): Result<File> = withContext(Dispatchers.IO) {
        val burnedAttempt = runCatching {
            encodeScorebugBurnedMp4Internal(context, bookmark)
        }
        if (burnedAttempt.isSuccess) {
            burnedAttempt
        } else {
            // Hardware fallback to lossless segment slice if a custom ROM lacks AVC Surface encoder
            VideoHighlightReelExtractor.extractSingleClipFile(
                context = context,
                videoUriStr = bookmark.videoUri,
                startMs = bookmark.startMs,
                endMs = bookmark.endMs,
                fileBaseName = "Scorebug_${bookmark.awayShort}_vs_${bookmark.homeShort}",
            )
        }
    }

    @SuppressLint("WrongConstant")
    private fun encodeScorebugBurnedMp4Internal(
        context: Context,
        bookmark: HighlightBookmarkEntry,
    ): File {
        val srcUri = if (bookmark.videoUri.startsWith("/")) {
            Uri.fromFile(File(bookmark.videoUri))
        } else {
            Uri.parse(bookmark.videoUri)
        }

        val mmr = MediaMetadataRetriever()
        if (srcUri.scheme == "file") {
            val path = srcUri.path ?: bookmark.videoUri
            check(File(path).exists()) { "Source recording file not found" }
            mmr.setDataSource(path)
        } else {
            mmr.setDataSource(context.applicationContext, srcUri)
        }

        val totalDurMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 15_000L
        val firstFrame = mmr.getFrameAtTime(bookmark.startMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: mmr.getFrameAtTime()
            ?: throw IllegalStateException("Could not decode video frame")

        // Normalize output dimensions to 720p-class 16-pixel-aligned H.264 dimensions for fast export
        val srcW = firstFrame.width.coerceAtLeast(320)
        val srcH = firstFrame.height.coerceAtLeast(320)
        firstFrame.recycle()
        val maxEdge = 1280f
        val scaleDown = if (kotlin.math.max(srcW, srcH) > maxEdge) maxEdge / kotlin.math.max(srcW, srcH) else 1f
        val outW = (((srcW * scaleDown).toInt() / 16) * 16).coerceAtLeast(320)
        val outH = (((srcH * scaleDown).toInt() / 16) * 16).coerceAtLeast(320)

        val clipStartMs = bookmark.startMs.coerceIn(0L, (totalDurMs - 1000L).coerceAtLeast(0L))
        val clipEndMs = bookmark.endMs.coerceIn(clipStartMs + 1000L, totalDurMs.coerceAtLeast(clipStartMs + 1000L))
        val clipDurationMs = (clipEndMs - clipStartMs).coerceIn(1_000L, 25_000L)
        val totalFrames = ((clipDurationMs * TARGET_FPS) / 1000L).toInt().coerceIn(20, 500)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "ScorebugClip_${bookmark.awayShort}_${bookmark.homeShort}_${System.currentTimeMillis()}.mp4")

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 4_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, TARGET_FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoMuxTrack = -1
        var audioMuxTrack = -1
        var muxerStarted = false

        // Optional audio track passthrough from source recording
        val audioExtractor = MediaExtractor()
        var srcAudioTrack = -1
        val pfd = if (srcUri.scheme == "file") null else runCatching {
            context.contentResolver.openFileDescriptor(srcUri, "r")
        }.getOrNull()

        runCatching {
            if (pfd != null) {
                audioExtractor.setDataSource(pfd.fileDescriptor)
            } else {
                audioExtractor.setDataSource(srcUri.path ?: bookmark.videoUri)
            }
            for (i in 0 until audioExtractor.trackCount) {
                val fmt = audioExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    srcAudioTrack = i
                    audioExtractor.selectTrack(i)
                    audioMuxTrack = muxer.addTrack(fmt)
                    break
                }
            }
        }

        val bufferInfo = MediaCodec.BufferInfo()

        fun drainEncoder(endOfStream: Boolean) {
            if (endOfStream) {
                encoder.signalEndOfInputStream()
            }
            while (true) {
                val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (!endOfStream) break
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (!muxerStarted) {
                        videoMuxTrack = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                } else if (outIdx >= 0) {
                    val encodedData = encoder.getOutputBuffer(outIdx)
                    if (encodedData != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(videoMuxTrack, encodedData, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }

        try {
            val dstRect = Rect(0, 0, outW, outH)
            for (frameIdx in 0 until totalFrames) {
                val sampleTimeUs = (clipStartMs * 1000L) + frameIdx * FRAME_INTERVAL_US
                val frameBmp = mmr.getFrameAtTime(sampleTimeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                val surfaceCanvas = inputSurface.lockCanvas(null)
                try {
                    surfaceCanvas.drawColor(Color.BLACK)
                    if (frameBmp != null) {
                        surfaceCanvas.drawBitmap(frameBmp, null, dstRect, null)
                        frameBmp.recycle()
                    }
                    drawBroadcastScorebugOntoCanvas(surfaceCanvas, outW, outH, bookmark)
                } finally {
                    inputSurface.unlockCanvasAndPost(surfaceCanvas)
                }
                drainEncoder(endOfStream = false)
            }
            drainEncoder(endOfStream = true)

            // Copy matching audio samples for `[clipStartMs .. clipEndMs]`
            if (muxerStarted && srcAudioTrack >= 0 && audioMuxTrack >= 0) {
                val startUs = clipStartMs * 1000L
                val endUs = clipEndMs * 1000L
                audioExtractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val audBuf = ByteBuffer.allocate(256 * 1024)
                val audInfo = MediaCodec.BufferInfo()
                var baseAudUs = -1L
                while (true) {
                    val trk = audioExtractor.sampleTrackIndex
                    if (trk < 0) break
                    val pts = audioExtractor.sampleTime
                    if (pts > endUs && baseAudUs >= 0L) break
                    if (pts >= startUs) {
                        audInfo.offset = 0
                        audInfo.size = audioExtractor.readSampleData(audBuf, 0)
                        if (audInfo.size < 0) break
                        if (baseAudUs < 0L) baseAudUs = pts
                        audInfo.presentationTimeUs = (pts - baseAudUs).coerceAtLeast(0L)
                        audInfo.flags = audioExtractor.sampleFlags
                        muxer.writeSampleData(audioMuxTrack, audBuf, audInfo)
                    }
                    audioExtractor.advance()
                }
            }
        } finally {
            runCatching { mmr.release() }
            runCatching { audioExtractor.release() }
            runCatching { pfd?.close() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }

        check(outFile.exists() && outFile.length() > 1024L) { "Scorebug clip export produced empty file" }
        return outFile
    }

    /**
     * Renders the crisp ESPN/MLB Network-style TV Scorebug onto any Bitmap or Surface [Canvas].
     */
    fun drawBroadcastScorebugOntoCanvas(
        canvas: Canvas,
        width: Int,
        height: Int,
        bookmark: HighlightBookmarkEntry,
    ) {
        val scale = (width / 1080f).coerceIn(0.48f, 1.45f)
        val pad = 28f * scale
        val bugW = 500f * scale
        val bugH = 166f * scale
        val rect = RectF(pad, pad, pad + bugW, pad + bugH)

        val darkBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(232, 7, 22, 16) }
        val goldColor = Color.rgb(243, 190, 88)
        val goldBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldColor
            style = Paint.Style.STROKE
            strokeWidth = 3f * scale
        }
        canvas.drawRoundRect(rect, 24f * scale, 24f * scale, darkBg)
        canvas.drawRoundRect(rect, 24f * scale, 24f * scale, goldBorder)

        val awayTeamCol = runCatching { Color.parseColor(bookmark.awayColorHex) }.getOrDefault(Color.rgb(30, 58, 138))
        val homeTeamCol = runCatching { Color.parseColor(bookmark.homeColorHex) }.getOrDefault(Color.rgb(24, 56, 41))

        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 24f * scale
        }
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldColor
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 32f * scale
        }

        // Away & Home Team Color Chips + Runs
        val awayChip = RectF(pad + 18f * scale, pad + 20f * scale, pad + 114f * scale, pad + 62f * scale)
        canvas.drawRoundRect(awayChip, 10f * scale, 10f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = awayTeamCol })
        canvas.drawText(bookmark.awayShort.take(4), awayChip.left + 12f * scale, awayChip.bottom - 12f * scale, badgeTextPaint)
        canvas.drawText("${bookmark.awayRuns}", awayChip.right + 16f * scale, awayChip.bottom - 10f * scale, scorePaint)

        val homeChip = RectF(pad + 18f * scale, pad + 70f * scale, pad + 114f * scale, pad + 112f * scale)
        canvas.drawRoundRect(homeChip, 10f * scale, 10f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = homeTeamCol })
        canvas.drawText(bookmark.homeShort.take(4), homeChip.left + 12f * scale, homeChip.bottom - 12f * scale, badgeTextPaint)
        canvas.drawText("${bookmark.homeRuns}", homeChip.right + 16f * scale, homeChip.bottom - 10f * scale, scorePaint)

        // Base Cushions Diamond
        val cx = pad + 216f * scale
        val cy = pad + 68f * scale
        val d = 16f * scale
        listOf(
            bookmark.b1 to (cx + d to cy),
            bookmark.b2 to (cx to cy - d),
            bookmark.b3 to (cx - d to cy),
        ).forEach { (occ, pt) ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (occ) goldColor else Color.argb(85, 255, 255, 255)
            }
            val diamond = Path().apply {
                moveTo(pt.first, pt.second - 9f * scale)
                lineTo(pt.first + 9f * scale, pt.second)
                lineTo(pt.first, pt.second + 9f * scale)
                lineTo(pt.first - 9f * scale, pt.second)
                close()
            }
            canvas.drawPath(diamond, p)
        }

        // Inning + Count & Outs
        val innPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldColor
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 27f * scale
        }
        val cntPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 23f * scale
        }
        canvas.drawText(bookmark.inningLabel, pad + 268f * scale, pad + 54f * scale, innPaint)
        canvas.drawText(bookmark.countOutsLabel, pad + 268f * scale, pad + 96f * scale, cntPaint)

        // Bottom Batter / Pitcher Ticker
        if (bookmark.batterPitcherTicker.isNotBlank()) {
            val tickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(205, 230, 218)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 19f * scale
            }
            canvas.drawText(bookmark.batterPitcherTicker.take(44), pad + 18f * scale, pad + 146f * scale, tickerPaint)
        }
    }
}
