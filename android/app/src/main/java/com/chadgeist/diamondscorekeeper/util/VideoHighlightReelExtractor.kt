package com.chadgeist.diamondscorekeeper.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.TaggedHighlightClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

/**
 * Hardware-fast, zero-reencode MP4 Highlight Slicer & Player Highlight Reel Builder
 * powered by Android's native [MediaExtractor] + [MediaMuxer] (zero external FFmpeg bloat, $0 subscription!).
 */
object VideoHighlightReelExtractor {

    private const val BUFFER_BYTES = 2 * 1024 * 1024 // 2 MB sample buffer

    @SuppressLint("WrongConstant")
    suspend fun extractSingleClipFile(
        context: Context,
        videoUriStr: String,
        startMs: Long,
        endMs: Long,
        fileBaseName: String = "Diamond_PlayClip",
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = parseSourceUri(videoUriStr)
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, "${sanitizeName(fileBaseName)}_${System.currentTimeMillis()}.mp4")

            val extractor = MediaExtractor()
            val pfd = if (uri.scheme == "file") null else context.contentResolver.openFileDescriptor(uri, "r")
            try {
                if (pfd != null) {
                    extractor.setDataSource(pfd.fileDescriptor)
                } else {
                    extractor.setDataSource(uri.path ?: videoUriStr)
                }

                val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val trackIndexMap = mutableMapOf<Int, Int>()
                var rotationHint = 0

                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                        extractor.selectTrack(i)
                        trackIndexMap[i] = muxer.addTrack(format)
                        if (mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_ROTATION)) {
                            rotationHint = format.getInteger(MediaFormat.KEY_ROTATION)
                        }
                    }
                }
                check(trackIndexMap.isNotEmpty()) { "No video/audio tracks found in recording" }
                if (rotationHint != 0) muxer.setOrientationHint(rotationHint)

                val startUs = (startMs.coerceAtLeast(0L)) * 1000L
                val endUs = if (endMs > startMs) endMs * 1000L else startUs + 16_000_000L
                if (startUs > 0L) {
                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                }

                muxer.start()
                val buffer = ByteBuffer.allocate(BUFFER_BYTES)
                val info = MediaCodec.BufferInfo()
                var basePtsUs = -1L
                var wroteSamples = 0

                try {
                    while (true) {
                        val trackIdx = extractor.sampleTrackIndex
                        if (trackIdx < 0) break
                        val sampleTimeUs = extractor.sampleTime
                        if (sampleTimeUs > endUs && wroteSamples > 10) break

                        val muxTrack = trackIndexMap[trackIdx]
                        if (muxTrack != null) {
                            info.offset = 0
                            info.size = extractor.readSampleData(buffer, 0)
                            if (info.size < 0) break
                            if (basePtsUs < 0L) basePtsUs = sampleTimeUs.coerceAtLeast(0L)
                            info.presentationTimeUs = (sampleTimeUs - basePtsUs).coerceAtLeast(0L)
                            info.flags = extractor.sampleFlags
                            muxer.writeSampleData(muxTrack, buffer, info)
                            wroteSamples++
                        }
                        extractor.advance()
                    }
                } finally {
                    runCatching { muxer.stop() }
                    runCatching { muxer.release() }
                }
                check(wroteSamples > 0) { "Recording clip window not flushed yet — stop recording first" }
                outFile
            } finally {
                runCatching { extractor.release() }
                runCatching { pfd?.close() }
            }
        }
    }

    /**
     * Stitches multiple [TaggedHighlightClip] segments for a player into one combined MP4 Highlight Reel!
     */
    @SuppressLint("WrongConstant")
    suspend fun buildPlayerHighlightReelFile(
        context: Context,
        playerName: String,
        clips: List<TaggedHighlightClip>,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(clips.isNotEmpty()) { "No tagged highlight clips yet" }
            if (clips.size == 1) {
                val single = clips.first()
                return@runCatching extractSingleClipFile(
                    context = context,
                    videoUriStr = single.videoUri,
                    startMs = single.startMs,
                    endMs = single.endMs,
                    fileBaseName = "Highlight_${playerName}",
                ).getOrThrow()
            }

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, "Reel_${sanitizeName(playerName)}_${System.currentTimeMillis()}.mp4")

            var muxer: MediaMuxer? = null
            var videoMuxTrack = -1
            var audioMuxTrack = -1
            var timelineOffsetUs = 0L
            var totalSamples = 0
            val buffer = ByteBuffer.allocate(BUFFER_BYTES)
            val info = MediaCodec.BufferInfo()

            try {
                for (clip in clips.asReversed().take(12)) {
                    val uri = parseSourceUri(clip.videoUri)
                    val extractor = MediaExtractor()
                    val pfd = if (uri.scheme == "file") null else runCatching {
                        context.contentResolver.openFileDescriptor(uri, "r")
                    }.getOrNull()

                    try {
                        if (pfd != null) {
                            extractor.setDataSource(pfd.fileDescriptor)
                        } else {
                            val path = uri.path ?: continue
                            if (!File(path).exists()) continue
                            extractor.setDataSource(path)
                        }

                        var srcVidTrack = -1
                        var srcAudTrack = -1
                        var vidFormat: MediaFormat? = null
                        var audFormat: MediaFormat? = null
                        for (i in 0 until extractor.trackCount) {
                            val fmt = extractor.getTrackFormat(i)
                            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                            if (mime.startsWith("video/") && srcVidTrack == -1) {
                                srcVidTrack = i
                                vidFormat = fmt
                            } else if (mime.startsWith("audio/") && srcAudTrack == -1) {
                                srcAudTrack = i
                                audFormat = fmt
                            }
                        }
                        if (srcVidTrack == -1 || vidFormat == null) continue

                        if (muxer == null) {
                            val m = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                            videoMuxTrack = m.addTrack(vidFormat)
                            if (audFormat != null) {
                                audioMuxTrack = m.addTrack(audFormat)
                            }
                            if (vidFormat.containsKey(MediaFormat.KEY_ROTATION)) {
                                m.setOrientationHint(vidFormat.getInteger(MediaFormat.KEY_ROTATION))
                            }
                            m.start()
                            muxer = m
                        }

                        extractor.selectTrack(srcVidTrack)
                        if (srcAudTrack != -1 && audioMuxTrack != -1) {
                            extractor.selectTrack(srcAudTrack)
                        }

                        val startUs = clip.startMs.coerceAtLeast(0L) * 1000L
                        val endUs = if (clip.endMs > clip.startMs) clip.endMs * 1000L else startUs + 15_000_000L
                        if (startUs > 0L) {
                            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                        }

                        var segBaseUs = -1L
                        var segMaxDeltaUs = 0L
                        while (true) {
                            val trk = extractor.sampleTrackIndex
                            if (trk < 0) break
                            val pts = extractor.sampleTime
                            if (pts > endUs && segBaseUs >= 0L) break

                            val dstTrack = when (trk) {
                                srcVidTrack -> videoMuxTrack
                                srcAudTrack -> audioMuxTrack
                                else -> -1
                            }
                            if (dstTrack >= 0) {
                                info.offset = 0
                                info.size = extractor.readSampleData(buffer, 0)
                                if (info.size < 0) break
                                if (segBaseUs < 0L) segBaseUs = pts.coerceAtLeast(0L)
                                val deltaUs = (pts - segBaseUs).coerceAtLeast(0L)
                                if (deltaUs > segMaxDeltaUs) segMaxDeltaUs = deltaUs
                                info.presentationTimeUs = timelineOffsetUs + deltaUs
                                info.flags = extractor.sampleFlags
                                muxer?.writeSampleData(dstTrack, buffer, info)
                                totalSamples++
                            }
                            extractor.advance()
                        }
                        timelineOffsetUs += segMaxDeltaUs + 40_000L // +40ms frame gap between clips
                    } finally {
                        runCatching { extractor.release() }
                        runCatching { pfd?.close() }
                    }
                }
            } finally {
                runCatching { muxer?.stop() }
                runCatching { muxer?.release() }
            }

            check(totalSamples > 0 && outFile.exists()) { "Unable to stitch clips — check video permissions" }
            outFile
        }
    }

    fun shareClipFile(context: Context, file: File, shareCaption: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareCaption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Highlight Video"))
    }

    fun shareRawUriFallback(context: Context, videoUriStr: String, shareCaption: String) {
        val uri = parseSourceUri(videoUriStr)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareCaption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Game Video"))
    }

    private fun parseSourceUri(raw: String): Uri =
        if (raw.startsWith("/")) Uri.fromFile(File(raw)) else Uri.parse(raw)

    private fun sanitizeName(s: String): String =
        s.filter { it.isLetterOrDigit() || it == '_' }.take(24).ifBlank { "Clip" }
}
