package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Undo
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.util.MajorWave10Systems
import com.chadgeist.diamondscorekeeper.util.NormJointPt
import com.chadgeist.diamondscorekeeper.util.PoseSkeletonLandmarks
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.roundToInt

sealed class TelestratorShape(val color: Color) {
    class Line(val start: Offset, val end: Offset, color: Color) : TelestratorShape(color) // Normalized 0..1 coords
    class Circle(val center: Offset, val radiusNorm: Float, color: Color) : TelestratorShape(color)
    class Freehand(val points: List<Offset>, color: Color) : TelestratorShape(color)
    class Angle(val p1: Offset, val vertex: Offset, val p2: Offset, color: Color) : TelestratorShape(color) {
        val degrees: Int
            get() {
                val v1x = p1.x - vertex.x
                val v1y = p1.y - vertex.y
                val v2x = p2.x - vertex.x
                val v2y = p2.y - vertex.y
                val d1 = hypot(v1x, v1y)
                val d2 = hypot(v2x, v2y)
                if (d1 < 0.001f || d2 < 0.001f) return 0
                val cosVal = ((v1x * v2x + v1y * v2y) / (d1 * d2)).coerceIn(-1f, 1f)
                return (acos(cosVal) * (180.0 / PI)).roundToInt()
            }
    }
}

/**
 * v11.0.0: Bullpen & Batting-Cage Slow-Mo Mechanics Telestrator Lab (OnForm / Hudl Style):
 * - Frame-by-frame (+/- 33ms) scrubbing & 0.10x / 0.25x / 0.50x slow-motion playback
 * - Side-by-side Foot-Strike Sync comparison (Dual Video A/B OR Pro Hitter/Pitcher Kinematic Overlay)
 * - Vector Telestrator tools: Head Circle, Spine/Stride Line, 3-Point Joint Angle (°), & Bat-Path Freehand
 * - 1-Tap Annotated Coaching Snapshot (.PNG) export & share to players/parents
 */
@Composable
fun MechanicsTelestratorSheet(
    playerLabel: String,
    initialClipUri: String = "",
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var clipAUri by remember { mutableStateOf(initialClipUri) }
    var clipBUri by remember { mutableStateOf("") }
    var compareMode by remember { mutableStateOf("single") } // "single" | "dual" | "pro_hit" | "pro_pitch"

    var isPlaying by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(0.25f) }
    var durationAMs by remember { mutableIntStateOf(4000) }
    var posAMs by remember { mutableIntStateOf(0) }
    var durationBMs by remember { mutableIntStateOf(4000) }
    var posBMs by remember { mutableIntStateOf(0) }
    var footStrikeAnchorAMs by remember { mutableIntStateOf(0) }
    var footStrikeAnchorBMs by remember { mutableIntStateOf(0) }
    var syncLocked by remember { mutableStateOf(false) }

    var playerA by remember { mutableStateOf<MediaPlayer?>(null) }
    var playerB by remember { mutableStateOf<MediaPlayer?>(null) }

    var activeTool by remember { mutableStateOf("line") } // "line" | "circle" | "angle" | "free" | "pose"
    var poseOverlayEnabled by remember { mutableStateOf(false) }
    var posePitcherPreset by remember { mutableStateOf(false) }
    var poseLandmarks by remember { mutableStateOf(PoseSkeletonLandmarks.defaultAthleticStance(isPitcher = false)) }
    var draggingJointIdx by remember { mutableIntStateOf(-1) }
    val palette = remember {
        listOf(
            Color(0xFFF3BE58) to "Gold",
            Color(0xFFEF4444) to "Red",
            Color(0xFF22C55E) to "Green",
            Color(0xFF38BDF8) to "Cyan",
        )
    }
    var strokeColor by remember { mutableStateOf(palette.first().first) }

    val shapes = remember { mutableStateListOf<TelestratorShape>() }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCur by remember { mutableStateOf<Offset?>(null) }
    val freeBuffer = remember { mutableStateListOf<Offset>() }
    val angleTapBuffer = remember { mutableStateListOf<Offset>() }

    val pickClipALauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            isPlaying = false
            clipAUri = uri.toString()
        }
    }
    val pickClipBLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            isPlaying = false
            clipBUri = uri.toString()
            compareMode = "dual"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { playerA?.release() }
            runCatching { playerB?.release() }
        }
    }

    // Poll playhead while playing & keep Clip B phase-locked to shared Foot-Plant / Contact Sync Lock
    LaunchedEffect(isPlaying, speed, playerA, syncLocked) {
        val mpA = playerA ?: return@LaunchedEffect
        if (isPlaying) {
            runCatching {
                mpA.playbackParams = PlaybackParams().setSpeed(speed)
                mpA.start()
                if (compareMode == "dual") {
                    playerB?.let { mpB ->
                        if (syncLocked) {
                            val syncedB = ScoreEngine.computeSyncedClipBPositionMs(
                                posAMs = mpA.currentPosition,
                                anchorAMs = footStrikeAnchorAMs,
                                anchorBMs = footStrikeAnchorBMs,
                                durationBMs = durationBMs,
                            )
                            posBMs = syncedB
                            mpB.seekTo(syncedB.toLong(), MediaPlayer.SEEK_CLOSEST)
                        }
                        mpB.playbackParams = PlaybackParams().setSpeed(speed)
                        mpB.start()
                    }
                }
            }
            while (isPlaying) {
                runCatching {
                    if (mpA.isPlaying) {
                        posAMs = mpA.currentPosition
                        if (compareMode == "dual" && playerB != null) {
                            posBMs = if (syncLocked) {
                                ScoreEngine.computeSyncedClipBPositionMs(posAMs, footStrikeAnchorAMs, footStrikeAnchorBMs, durationBMs)
                            } else {
                                playerB?.currentPosition ?: posBMs
                            }
                        }
                    } else {
                        isPlaying = false
                    }
                }
                delay(40L)
            }
        } else {
            runCatching { if (mpA.isPlaying) mpA.pause() }
            runCatching { if (playerB?.isPlaying == true) playerB?.pause() }
        }
    }

    fun seekClipA(targetAMs: Int) {
        val clampedA = targetAMs.coerceIn(0, durationAMs.coerceAtLeast(100))
        posAMs = clampedA
        runCatching { playerA?.seekTo(clampedA.toLong(), MediaPlayer.SEEK_CLOSEST) }
        if (syncLocked && compareMode == "dual") {
            val targetB = ScoreEngine.computeSyncedClipBPositionMs(
                posAMs = clampedA,
                anchorAMs = footStrikeAnchorAMs,
                anchorBMs = footStrikeAnchorBMs,
                durationBMs = durationBMs,
            )
            posBMs = targetB
            runCatching { playerB?.seekTo(targetB.toLong(), MediaPlayer.SEEK_CLOSEST) }
        }
    }

    fun seekClipBIndependent(targetBMs: Int) {
        val clampedB = targetBMs.coerceIn(0, durationBMs.coerceAtLeast(100))
        posBMs = clampedB
        runCatching { playerB?.seekTo(clampedB.toLong(), MediaPlayer.SEEK_CLOSEST) }
    }

    ProBottomSheet(
        title = "Mechanics Telestrator Lab",
        subtitle = "$playerLabel • Frame-by-Frame Slow-Mo & Posture Overlay",
        onDismiss = {
            isPlaying = false
            onDismiss()
        },
        trailingHeader = {
            SmallActionPill(
                text = "Share .PNG",
                icon = Icons.Rounded.Share,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = {
                    scope.launch {
                        exportAnnotatedCoachingPng(
                            context = context,
                            playerLabel = playerLabel,
                            clipAUriStr = clipAUri,
                            posAMs = posAMs,
                            clipBUriStr = if (compareMode == "dual") clipBUri else "",
                            posBMs = posBMs,
                            shapes = shapes.toList(),
                            poseSkeleton = if (poseOverlayEnabled) poseLandmarks else null,
                        )
                    }
                },
            )
        },
    ) {
        // 1. Source Clip Loaders & Side-by-Side Comparison Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallActionPill(
                text = if (clipAUri.isBlank()) "Load Baseline (Clip A)" else "Baseline Clip A ✓",
                icon = Icons.Rounded.FolderOpen,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = { pickClipALauncher.launch("video/*") },
            )
            SmallActionPill(
                text = if (clipBUri.isBlank()) "+ Today (Clip B)" else "Today Clip B ✓",
                icon = Icons.Rounded.FolderOpen,
                containerColor = if (clipBUri.isNotBlank()) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (clipBUri.isNotBlank()) Turf950 else MaterialTheme.colorScheme.onSurface,
                onClick = { pickClipBLauncher.launch("video/*") },
            )
        }

        SegmentedPillRow(
            options = listOf(
                "single" to "Single",
                "dual" to "Baseline vs Today",
                "pro_hit" to "vs Pro Swing",
                "pro_pitch" to "vs Pro Arm",
            ),
            selected = compareMode,
            onSelect = { compareMode = it },
        )

        // 2. Main Telestrator Viewport (Single or Side-by-Side Split)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(276.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF06110C))
                .border(1.5.dp, Gold400.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left / Primary Video Pane
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (clipAUri.isNotBlank()) {
                        VideoTexturePane(
                            uriStr = clipAUri,
                            onReady = { mp ->
                                playerA = mp
                                durationAMs = mp.duration.coerceAtLeast(500)
                                posAMs = 0
                                runCatching { mp.seekTo(1L, MediaPlayer.SEEK_CLOSEST) }
                            },
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Text(
                                text = "Tap 'Load Swing/Pitch Clip' or draw directly on the coaching telestrator grid",
                                style = MaterialTheme.typography.labelMedium,
                                color = Turf100,
                            )
                        }
                    }
                }

                // Right Comparison Pane (Clip B OR Pro Kinematic Reference Skeleton)
                if (compareMode != "single") {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(Gold400.copy(alpha = 0.65f)),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(Color(0xFF091A13)),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (compareMode) {
                            "dual" -> {
                                if (clipBUri.isNotBlank()) {
                                    VideoTexturePane(
                                        uriStr = clipBUri,
                                        onReady = { mp ->
                                            playerB = mp
                                            durationBMs = mp.duration.coerceAtLeast(500)
                                            posBMs = 0
                                            runCatching { mp.seekTo(1L, MediaPlayer.SEEK_CLOSEST) }
                                        },
                                    )
                                } else {
                                    SmallActionPill(
                                        text = "Pick Today (Clip B)",
                                        icon = Icons.Rounded.FolderOpen,
                                        containerColor = Gold400,
                                        contentColor = Turf950,
                                        onClick = { pickClipBLauncher.launch("video/*") },
                                    )
                                }
                            }
                            "pro_hit" -> ProKinematicReferenceCanvas(
                                isPitcher = false,
                                phase = (posAMs.toFloat() / durationAMs.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
                            )
                            "pro_pitch" -> ProKinematicReferenceCanvas(
                                isPitcher = true,
                                phase = (posAMs.toFloat() / durationAMs.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
                            )
                        }
                    }
                }
            }

            // Interactive Vector Telestrator Overlay across the entire viewport!
            val anglePaint = remember {
                AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.WHITE
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 30f
                    setShadowLayer(5f, 0f, 2f, AndroidColor.BLACK)
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeTool, strokeColor, poseOverlayEnabled) {
                        if (activeTool == "pose" && poseOverlayEnabled) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val w = size.width.coerceAtLeast(1).toFloat()
                                    val h = size.height.coerceAtLeast(1).toFloat()
                                    val joints = poseLandmarks.jointsAsIndexedList()
                                    val nearest = joints.indices.minByOrNull { idx ->
                                        val jp = joints[idx].second
                                        hypot(start.x - jp.x * w, start.y - jp.y * h)
                                    } ?: -1
                                    draggingJointIdx = nearest
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    if (draggingJointIdx in 0..12) {
                                        val normX = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0.03f, 0.97f)
                                        val normY = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0.03f, 0.97f)
                                        poseLandmarks = poseLandmarks.withUpdatedJoint(draggingJointIdx, NormJointPt(normX, normY))
                                    }
                                },
                                onDragEnd = { draggingJointIdx = -1 },
                            )
                        } else if (activeTool == "angle") {
                            detectTapGestures { tapOffset ->
                                val norm = Offset(
                                    (tapOffset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                    (tapOffset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                )
                                angleTapBuffer.add(norm)
                                if (angleTapBuffer.size == 3) {
                                    shapes.add(
                                        TelestratorShape.Angle(
                                            p1 = angleTapBuffer[0],
                                            vertex = angleTapBuffer[1],
                                            p2 = angleTapBuffer[2],
                                            color = strokeColor,
                                        )
                                    )
                                    angleTapBuffer.clear()
                                }
                            }
                        } else {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val norm = Offset(
                                        (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                        (start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                    )
                                    dragStart = norm
                                    dragCur = norm
                                    if (activeTool == "free") {
                                        freeBuffer.clear()
                                        freeBuffer.add(norm)
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val norm = Offset(
                                        (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                        (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                    )
                                    dragCur = norm
                                    if (activeTool == "free") {
                                        freeBuffer.add(norm)
                                    }
                                },
                                onDragEnd = {
                                    val s = dragStart
                                    val e = dragCur
                                    if (s != null && e != null) {
                                        when (activeTool) {
                                            "line" -> shapes.add(TelestratorShape.Line(s, e, strokeColor))
                                            "circle" -> {
                                                val r = hypot(e.x - s.x, e.y - s.y).coerceAtLeast(0.03f)
                                                shapes.add(TelestratorShape.Circle(s, r, strokeColor))
                                            }
                                            "free" -> if (freeBuffer.size > 1) {
                                                shapes.add(TelestratorShape.Freehand(freeBuffer.toList(), strokeColor))
                                            }
                                        }
                                    }
                                    dragStart = null
                                    dragCur = null
                                    freeBuffer.clear()
                                },
                            )
                        }
                    },
            ) {
                shapes.forEach { drawTelestratorShape(it, anglePaint) }
                if (poseOverlayEnabled) {
                    drawBiomechanicalPoseOverlay(poseLandmarks)
                }

                // Live preview while dragging or tapping 3-point angle
                val s = dragStart
                val e = dragCur
                if (s != null && e != null) {
                    when (activeTool) {
                        "line" -> drawTelestratorShape(TelestratorShape.Line(s, e, strokeColor), anglePaint)
                        "circle" -> drawTelestratorShape(
                            TelestratorShape.Circle(s, hypot(e.x - s.x, e.y - s.y).coerceAtLeast(0.02f), strokeColor),
                            anglePaint,
                        )
                        "free" -> if (freeBuffer.size > 1) {
                            drawTelestratorShape(TelestratorShape.Freehand(freeBuffer, strokeColor), anglePaint)
                        }
                    }
                }
                angleTapBuffer.forEach { pt ->
                    drawCircle(
                        color = strokeColor,
                        radius = 8f,
                        center = Offset(pt.x * size.width, pt.y * size.height),
                    )
                }
            }
            if (compareMode == "dual") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatusCapsule(text = "BASELINE (A)", containerColor = Turf950.copy(alpha = 0.82f), contentColor = Gold400)
                    StatusCapsule(text = "TODAY (B)", containerColor = Turf950.copy(alpha = 0.82f), contentColor = BallEmerald)
                }
            }
        }

        // 3. Independent & Phase-Locked Frame Scrubbers + Shared Sync Lock Point (Foot Plant / Contact)
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallActionPill(
                        text = "◀ -1F",
                        onClick = {
                            isPlaying = false
                            seekClipA(posAMs - 33)
                        },
                    )
                    SmallActionPill(
                        text = if (isPlaying) "Pause" else "Play",
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = { isPlaying = !isPlaying },
                    )
                    SmallActionPill(
                        text = "+1F ▶",
                        onClick = {
                            isPlaying = false
                            seekClipA(posAMs + 33)
                        },
                    )
                }
                Text(
                    text = if (compareMode == "dual") {
                        "Baseline: %.2fs / %.2fs".format(Locale.US, posAMs / 1000.0, durationAMs / 1000.0)
                    } else {
                        "%.2fs / %.2fs".format(Locale.US, posAMs / 1000.0, durationAMs / 1000.0)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            Slider(
                value = posAMs.toFloat().coerceIn(0f, durationAMs.coerceAtLeast(100).toFloat()),
                onValueChange = {
                    isPlaying = false
                    seekClipA(it.roundToInt())
                },
                valueRange = 0f..durationAMs.coerceAtLeast(100).toFloat(),
            )

            // Independent Today (Clip B) Scrubber & Shared Sync Lock Point when comparing Baseline vs Today!
            if (compareMode == "dual") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmallActionPill(
                            text = "B -1F",
                            enabled = !syncLocked,
                            onClick = {
                                isPlaying = false
                                seekClipBIndependent(posBMs - 33)
                            },
                        )
                        SmallActionPill(
                            text = "B +1F",
                            enabled = !syncLocked,
                            onClick = {
                                isPlaying = false
                                seekClipBIndependent(posBMs + 33)
                            },
                        )
                        SmallActionPill(
                            text = if (syncLocked) "🔒 Sync Locked" else "Lock Sync Point",
                            icon = if (syncLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            containerColor = if (syncLocked) BallEmerald else Gold400,
                            contentColor = Turf950,
                            onClick = {
                                isPlaying = false
                                if (!syncLocked) {
                                    footStrikeAnchorAMs = posAMs
                                    footStrikeAnchorBMs = posBMs
                                    syncLocked = true
                                } else {
                                    syncLocked = false
                                }
                            },
                        )
                    }
                    Text(
                        text = "Today: %.2fs / %.2fs".format(Locale.US, posBMs / 1000.0, durationBMs / 1000.0),
                        style = MaterialTheme.typography.labelMedium,
                        color = BallEmerald,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                Slider(
                    value = posBMs.toFloat().coerceIn(0f, durationBMs.coerceAtLeast(100).toFloat()),
                    enabled = !syncLocked,
                    onValueChange = {
                        isPlaying = false
                        seekClipBIndependent(it.roundToInt())
                    },
                    valueRange = 0f..durationBMs.coerceAtLeast(100).toFloat(),
                )
                Text(
                    text = if (syncLocked) {
                        "✓ Locked at Baseline %.2fs ↔ Today %.2fs — scrubbing or slow-mo plays both clips in exact phase!".format(
                            Locale.US,
                            footStrikeAnchorAMs / 1000.0,
                            footStrikeAnchorBMs / 1000.0,
                        )
                    } else {
                        "Scrub Baseline (A) and Today (B) independently to Foot Plant or Ball Contact, then tap 'Lock Sync Point'."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (syncLocked) BallEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(0.10f to "0.10x", 0.25f to "0.25x", 0.50f to "0.50x", 1.0f to "1.0x").forEach { (spd, lbl) ->
                    FilterChip(
                        selected = speed == spd,
                        onClick = { speed = spd },
                        label = { Text(lbl) },
                    )
                }
            }
        }

        // 4. Telestrator Drawing Tool & Color Palette Bar
        TonalListTile {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    "line" to "📏 Spine/Line",
                    "circle" to "⭕ Head/Zone",
                    "angle" to "📐 3-Pt Angle",
                    "free" to "✏️ Path",
                    "pose" to "🦴 Pose AI",
                ).forEach { (tool, lbl) ->
                    FilterChip(
                        selected = activeTool == tool,
                        onClick = {
                            angleTapBuffer.clear()
                            activeTool = tool
                            if (tool == "pose") {
                                poseOverlayEnabled = true
                            }
                        },
                        label = { Text(lbl) },
                    )
                }
            }

            if (poseOverlayEnabled) {
                val poseReport = remember(poseLandmarks) {
                    MajorWave10Systems.computeBiomechanicalPoseAngles(poseLandmarks)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmallActionPill(
                        text = "Auto-Fit Frame",
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = {
                            scope.launch {
                                val snapped = withContext(Dispatchers.IO) {
                                    var bmp: Bitmap? = null
                                    if (clipAUri.isNotBlank()) {
                                        runCatching {
                                            val mmr = MediaMetadataRetriever()
                                            mmr.setDataSource(context.applicationContext, Uri.parse(clipAUri))
                                            bmp = mmr.getFrameAtTime(posAMs.toLong() * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                                                ?: mmr.getFrameAtTime()
                                            mmr.release()
                                        }
                                    }
                                    val est = MajorWave10Systems.estimateOnDeviceFramePoseLandmarks(bmp, posePitcherPreset)
                                    bmp?.recycle()
                                    est
                                }
                                poseLandmarks = snapped
                                activeTool = "pose"
                            }
                        },
                    )
                    SmallActionPill(
                        text = if (posePitcherPreset) "Pitcher Pose" else "Hitter Pose",
                        onClick = {
                            posePitcherPreset = !posePitcherPreset
                            poseLandmarks = PoseSkeletonLandmarks.defaultAthleticStance(isPitcher = posePitcherPreset)
                        },
                    )
                    SmallActionPill(
                        text = "Hide Pose",
                        onClick = {
                            poseOverlayEnabled = false
                            if (activeTool == "pose") activeTool = "line"
                        },
                    )
                }
                Text(
                    text = "🦴 Elbow Slot: ${poseReport.rearOrThrowingElbowDeg}° • Lead Knee: ${poseReport.leadKneeFlexionDeg}° • Shoulder Tilt: ${poseReport.shoulderTiltDeg}° • Hip-Hinge: ${poseReport.hipHingeSpineDeg}° • Stride: ${poseReport.strideToHeightPct}% Ht",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Gold400,
                )
                Text(
                    text = "${poseReport.coachingCueSummary} (Drag any joint handle on video to refine!)",
                    style = MaterialTheme.typography.labelSmall,
                    color = BallEmerald,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    palette.forEach { (col, _) ->
                        Box(
                            modifier = Modifier
                                .size(if (strokeColor == col) 28.dp else 22.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(
                                    width = if (strokeColor == col) 2.5.dp else 1.dp,
                                    color = Color.White,
                                    shape = CircleShape,
                                )
                                .clickable { strokeColor = col },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallActionPill(
                        text = "Undo",
                        icon = Icons.Rounded.Undo,
                        enabled = shapes.isNotEmpty(),
                        onClick = {
                            if (shapes.isNotEmpty()) shapes.removeAt(shapes.lastIndex)
                        },
                    )
                    SmallActionPill(
                        text = "Clear",
                        icon = Icons.Rounded.Delete,
                        enabled = shapes.isNotEmpty(),
                        onClick = {
                            shapes.clear()
                            angleTapBuffer.clear()
                        },
                    )
                }
            }
            if (activeTool == "angle") {
                Text(
                    text = "Tap 3 points (Point A → Joint Vertex → Point B) to measure exact knee, elbow, or bat angle in degrees.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun DrawScope.drawBiomechanicalPoseOverlay(pose: PoseSkeletonLandmarks) {
    val w = size.width
    val h = size.height
    fun pt(j: NormJointPt) = Offset(j.x * w, j.y * h)
    val bones = listOf(
        pose.leftShoulder to pose.rightShoulder,
        pose.leftShoulder to pose.leftElbow,
        pose.leftElbow to pose.leftWrist,
        pose.rightShoulder to pose.rightElbow,
        pose.rightElbow to pose.rightWrist,
        pose.leftShoulder to pose.leftHip,
        pose.rightShoulder to pose.rightHip,
        pose.leftHip to pose.rightHip,
        pose.leftHip to pose.leftKnee,
        pose.leftKnee to pose.leftAnkle,
        pose.rightHip to pose.rightKnee,
        pose.rightKnee to pose.rightAnkle,
    )
    val midShoulder = Offset((pose.leftShoulder.x + pose.rightShoulder.x) * 0.5f * w, (pose.leftShoulder.y + pose.rightShoulder.y) * 0.5f * h)
    drawLine(Color(0xFF38BDF8), pt(pose.head), midShoulder, strokeWidth = 5.5f, cap = StrokeCap.Round)
    bones.forEach { (a, b) ->
        drawLine(Color(0xFF22C55E), pt(a), pt(b), strokeWidth = 5.5f, cap = StrokeCap.Round)
    }
    drawCircle(Gold400.copy(alpha = 0.35f), radius = 19f, center = pt(pose.head))
    pose.jointsAsIndexedList().forEach { (_, jp) ->
        drawCircle(Gold400, radius = 8.5f, center = pt(jp))
        drawCircle(Color(0xFF06150E), radius = 3.5f, center = pt(jp))
    }
}

private fun DrawScope.drawTelestratorShape(shape: TelestratorShape, anglePaint: AndroidPaint) {
    val w = size.width
    val h = size.height
    when (shape) {
        is TelestratorShape.Line -> {
            val p1 = Offset(shape.start.x * w, shape.start.y * h)
            val p2 = Offset(shape.end.x * w, shape.end.y * h)
            drawLine(shape.color, p1, p2, strokeWidth = 6f, cap = StrokeCap.Round)
            drawCircle(shape.color, radius = 7f, center = p1)
            drawCircle(shape.color, radius = 7f, center = p2)
        }
        is TelestratorShape.Circle -> {
            val c = Offset(shape.center.x * w, shape.center.y * h)
            val r = shape.radiusNorm * hypot(w, h) * 0.55f
            drawCircle(shape.color, radius = r, center = c, style = Stroke(width = 6f))
        }
        is TelestratorShape.Freehand -> {
            if (shape.points.size > 1) {
                val path = Path().apply {
                    val first = shape.points.first()
                    moveTo(first.x * w, first.y * h)
                    shape.points.drop(1).forEach { pt -> lineTo(pt.x * w, pt.y * h) }
                }
                drawPath(path, shape.color, style = Stroke(width = 6f, cap = StrokeCap.Round))
            }
        }
        is TelestratorShape.Angle -> {
            val a = Offset(shape.p1.x * w, shape.p1.y * h)
            val v = Offset(shape.vertex.x * w, shape.vertex.y * h)
            val b = Offset(shape.p2.x * w, shape.p2.y * h)
            drawLine(shape.color, v, a, strokeWidth = 6f, cap = StrokeCap.Round)
            drawLine(shape.color, v, b, strokeWidth = 6f, cap = StrokeCap.Round)
            drawCircle(Color.White, radius = 8f, center = v)
            anglePaint.color = shape.color.toArgb()
            drawContext.canvas.nativeCanvas.drawText("${shape.degrees}°", v.x + 14f, v.y - 12f, anglePaint)
        }
    }
}

@Composable
private fun VideoTexturePane(
    uriStr: String,
    onReady: (MediaPlayer) -> Unit,
) {
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    private var mp: MediaPlayer? = null

                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        bindUri(ctx, Surface(st), uriStr)
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        runCatching { mp?.release() }
                        mp = null
                        return true
                    }

                    private fun bindUri(c: Context, surf: Surface, u: String) {
                        runCatching {
                            mp?.release()
                            val player = MediaPlayer().apply {
                                setDataSource(c.applicationContext, Uri.parse(u))
                                setSurface(surf)
                                isLooping = true
                                setVolume(0f, 0f)
                                setOnPreparedListener { prepared ->
                                    onReady(prepared)
                                }
                                prepareAsync()
                            }
                            mp = player
                            tag = u to surf
                        }
                    }
                }
            }
        },
        update = { tv ->
            val prevPair = tv.tag as? Pair<*, *>
            val prevUri = prevPair?.first as? String
            val st = tv.surfaceTexture
            if (prevUri != uriStr && st != null) {
                runCatching {
                    val player = MediaPlayer().apply {
                        setDataSource(tv.context.applicationContext, Uri.parse(uriStr))
                        setSurface(Surface(st))
                        isLooping = true
                        setVolume(0f, 0f)
                        setOnPreparedListener { prepared ->
                            onReady(prepared)
                        }
                        prepareAsync()
                    }
                    tv.tag = uriStr to st
                    val _unused = player
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

/**
 * Built-In Pro Biomechanics Reference Skeleton synced to Scrubber Phase (Load -> Foot-Strike -> Contact/Release -> Follow-Through).
 */
@Composable
private fun ProKinematicReferenceCanvas(
    isPitcher: Boolean,
    phase: Float,
) {
    val labelPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(243, 190, 88)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 23f
        }
    }
    val stageText = if (isPitcher) {
        when {
            phase < 0.28f -> "1. Balance & Coil"
            phase < 0.58f -> "2. Foot Plant & Hip Lead"
            phase < 0.82f -> "3. High-3/4 Release Extension"
            else -> "4. Chest-Over-Front-Knee Finish"
        }
    } else {
        when {
            phase < 0.28f -> "1. Scap Load & Gather"
            phase < 0.56f -> "2. Heel Plant (Head Quiet)"
            phase < 0.80f -> "3. Firm Front Side + Barrel Lag"
            else -> "4. Extension Through Ball"
        }
    }

    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        val w = size.width
        val h = size.height
        // Reference plumb line + ground line
        drawLine(Color.White.copy(alpha = 0.22f), Offset(w * 0.5f, h * 0.1f), Offset(w * 0.5f, h * 0.88f), strokeWidth = 2f)
        drawLine(Turf100.copy(alpha = 0.35f), Offset(w * 0.1f, h * 0.88f), Offset(w * 0.9f, h * 0.88f), strokeWidth = 3f)

        val strideShift = (phase.coerceIn(0.15f, 0.75f) - 0.15f) / 0.60f * (w * 0.16f)
        val head = Offset(w * 0.45f + strideShift * 0.35f, h * 0.24f)
        val shoulder = Offset(w * 0.45f + strideShift * 0.4f, h * 0.36f)
        val hip = Offset(w * 0.44f + strideShift * 0.55f, h * 0.56f)
        val backFoot = Offset(w * 0.32f, h * 0.88f)
        val frontFoot = Offset(w * 0.54f + strideShift, h * 0.88f)
        val frontKnee = Offset(w * 0.52f + strideShift * 0.8f, h * 0.72f)
        val backKnee = Offset(w * 0.38f + strideShift * 0.25f, h * 0.73f)

        // Head stability ring (Gold checkpoint!)
        drawCircle(Gold400.copy(alpha = 0.45f), radius = 20f, center = head, style = Stroke(width = 3f))
        drawCircle(BallEmerald, radius = 13f, center = head)

        // Spine & Lower Half
        drawLine(BallEmerald, shoulder, hip, strokeWidth = 6f, cap = StrokeCap.Round)
        drawLine(BallEmerald, hip, frontKnee, strokeWidth = 5.5f, cap = StrokeCap.Round)
        drawLine(BallEmerald, frontKnee, frontFoot, strokeWidth = 5.5f, cap = StrokeCap.Round)
        drawLine(Turf100, hip, backKnee, strokeWidth = 5f, cap = StrokeCap.Round)
        drawLine(Turf100, backKnee, backFoot, strokeWidth = 5f, cap = StrokeCap.Round)

        // Firm front-side vertical wall guide
        drawLine(Gold400.copy(alpha = 0.6f), Offset(frontFoot.x, h * 0.22f), frontFoot, strokeWidth = 2.5f)

        if (isPitcher) {
            val handX = shoulder.x + (phase - 0.35f) * w * 0.58f
            val handY = shoulder.y - (if (phase in 0.45f..0.78f) h * 0.14f else -h * 0.06f)
            val hand = Offset(handX.coerceIn(w * 0.18f, w * 0.88f), handY.coerceIn(h * 0.14f, h * 0.62f))
            drawLine(Gold400, shoulder, hand, strokeWidth = 5.5f, cap = StrokeCap.Round)
            drawCircle(Color.White, radius = 7f, center = hand)
        } else {
            val hands = Offset(shoulder.x - w * 0.08f + strideShift * 0.7f, shoulder.y + h * 0.04f)
            val barrelTip = if (phase < 0.55f) {
                Offset(hands.x - w * 0.10f, hands.y - h * 0.18f)
            } else {
                Offset(hands.x + w * 0.28f, hands.y - h * 0.03f)
            }
            drawLine(BallEmerald, shoulder, hands, strokeWidth = 5f, cap = StrokeCap.Round)
            drawLine(Gold400, hands, barrelTip, strokeWidth = 7f, cap = StrokeCap.Round)
        }

        drawContext.canvas.nativeCanvas.drawText("PRO REF: $stageText", 8f, h - 8f, labelPaint)
    }
}

private suspend fun exportAnnotatedCoachingPng(
    context: Context,
    playerLabel: String,
    clipAUriStr: String,
    posAMs: Int,
    clipBUriStr: String = "",
    posBMs: Int = 0,
    shapes: List<TelestratorShape>,
    poseSkeleton: PoseSkeletonLandmarks? = null,
) {
    withContext(Dispatchers.IO) {
        runCatching {
            val isDual = clipBUriStr.isNotBlank()
            val outW = if (isDual) 1280 else 1080
            val outH = 1080
            val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            canvas.drawColor(AndroidColor.rgb(7, 22, 16))

            val frameRect = RectF(40f, 130f, outW - 40f, outH - 90f)
            if (isDual) {
                val midX = frameRect.centerX()
                val leftRect = RectF(frameRect.left, frameRect.top, midX - 4f, frameRect.bottom)
                val rightRect = RectF(midX + 4f, frameRect.top, frameRect.right, frameRect.bottom)
                if (clipAUriStr.isNotBlank()) {
                    runCatching {
                        val mmr = MediaMetadataRetriever()
                        mmr.setDataSource(context.applicationContext, Uri.parse(clipAUriStr))
                        val rawA = mmr.getFrameAtTime(posAMs.toLong() * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                            ?: mmr.getFrameAtTime()
                        mmr.release()
                        if (rawA != null) {
                            canvas.drawBitmap(rawA, null, leftRect, null)
                            rawA.recycle()
                        }
                    }
                }
                runCatching {
                    val mmrB = MediaMetadataRetriever()
                    mmrB.setDataSource(context.applicationContext, Uri.parse(clipBUriStr))
                    val rawB = mmrB.getFrameAtTime(posBMs.toLong() * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: mmrB.getFrameAtTime()
                    mmrB.release()
                    if (rawB != null) {
                        canvas.drawBitmap(rawB, null, rightRect, null)
                        rawB.recycle()
                    }
                }
                canvas.drawRect(
                    midX - 3f,
                    frameRect.top,
                    midX + 3f,
                    frameRect.bottom,
                    AndroidPaint().apply { color = AndroidColor.rgb(243, 190, 88) },
                )
            } else if (clipAUriStr.isNotBlank()) {
                runCatching {
                    val mmr = MediaMetadataRetriever()
                    mmr.setDataSource(context.applicationContext, Uri.parse(clipAUriStr))
                    val rawFrame = mmr.getFrameAtTime(posAMs.toLong() * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: mmr.getFrameAtTime()
                    mmr.release()
                    if (rawFrame != null) {
                        canvas.drawBitmap(rawFrame, null, frameRect, null)
                        rawFrame.recycle()
                    }
                }
            }

            // Composite all vector telestrator overlays onto the frameRect
            val fw = frameRect.width()
            val fh = frameRect.height()
            val strokePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                style = AndroidPaint.Style.STROKE
                strokeWidth = 9f
                strokeCap = AndroidPaint.Cap.ROUND
            }
            val textPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 42f
                setShadowLayer(6f, 0f, 2f, AndroidColor.BLACK)
            }

            shapes.forEach { sh ->
                strokePaint.color = sh.color.toArgb()
                textPaint.color = sh.color.toArgb()
                when (sh) {
                    is TelestratorShape.Line -> {
                        canvas.drawLine(
                            frameRect.left + sh.start.x * fw,
                            frameRect.top + sh.start.y * fh,
                            frameRect.left + sh.end.x * fw,
                            frameRect.top + sh.end.y * fh,
                            strokePaint,
                        )
                    }
                    is TelestratorShape.Circle -> {
                        val r = sh.radiusNorm * hypot(fw, fh) * 0.55f
                        canvas.drawCircle(
                            frameRect.left + sh.center.x * fw,
                            frameRect.top + sh.center.y * fh,
                            r,
                            strokePaint,
                        )
                    }
                    is TelestratorShape.Freehand -> {
                        for (i in 1 until sh.points.size) {
                            val p0 = sh.points[i - 1]
                            val p1 = sh.points[i]
                            canvas.drawLine(
                                frameRect.left + p0.x * fw,
                                frameRect.top + p0.y * fh,
                                frameRect.left + p1.x * fw,
                                frameRect.top + p1.y * fh,
                                strokePaint,
                            )
                        }
                    }
                    is TelestratorShape.Angle -> {
                        val vx = frameRect.left + sh.vertex.x * fw
                        val vy = frameRect.top + sh.vertex.y * fh
                        canvas.drawLine(vx, vy, frameRect.left + sh.p1.x * fw, frameRect.top + sh.p1.y * fh, strokePaint)
                        canvas.drawLine(vx, vy, frameRect.left + sh.p2.x * fw, frameRect.top + sh.p2.y * fh, strokePaint)
                        canvas.drawText("${sh.degrees}°", vx + 18f, vy - 18f, textPaint)
                    }
                }
            }

            // Header & Footer stamps
            if (poseSkeleton != null) {
                val bonePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.rgb(34, 197, 94)
                    style = AndroidPaint.Style.STROKE
                    strokeWidth = 8f
                    strokeCap = AndroidPaint.Cap.ROUND
                }
                val jointPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.rgb(243, 190, 88)
                    style = AndroidPaint.Style.FILL
                }
                fun jx(j: NormJointPt) = frameRect.left + j.x * fw
                fun jy(j: NormJointPt) = frameRect.top + j.y * fh
                val bones = listOf(
                    poseSkeleton.leftShoulder to poseSkeleton.rightShoulder,
                    poseSkeleton.leftShoulder to poseSkeleton.leftElbow,
                    poseSkeleton.leftElbow to poseSkeleton.leftWrist,
                    poseSkeleton.rightShoulder to poseSkeleton.rightElbow,
                    poseSkeleton.rightElbow to poseSkeleton.rightWrist,
                    poseSkeleton.leftShoulder to poseSkeleton.leftHip,
                    poseSkeleton.rightShoulder to poseSkeleton.rightHip,
                    poseSkeleton.leftHip to poseSkeleton.rightHip,
                    poseSkeleton.leftHip to poseSkeleton.leftKnee,
                    poseSkeleton.leftKnee to poseSkeleton.leftAnkle,
                    poseSkeleton.rightHip to poseSkeleton.rightKnee,
                    poseSkeleton.rightKnee to poseSkeleton.rightAnkle,
                )
                bones.forEach { (a, b) -> canvas.drawLine(jx(a), jy(a), jx(b), jy(b), bonePaint) }
                poseSkeleton.jointsAsIndexedList().forEach { (_, jp) ->
                    canvas.drawCircle(jx(jp), jy(jp), 11f, jointPaint)
                }
                val rep = MajorWave10Systems.computeBiomechanicalPoseAngles(poseSkeleton)
                val poseHudPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.rgb(243, 190, 88)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 28f
                    setShadowLayer(4f, 0f, 2f, AndroidColor.BLACK)
                }
                canvas.drawText(
                    "POSE AI • Elbow ${rep.rearOrThrowingElbowDeg}° • Lead Knee ${rep.leadKneeFlexionDeg}° • Shoulder Tilt ${rep.shoulderTiltDeg}° • Hip-Hinge ${rep.hipHingeSpineDeg}° • Stride ${rep.strideToHeightPct}%",
                    44f,
                    outH - 36f,
                    poseHudPaint,
                )
            }
            val hdrPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(243, 190, 88)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 32f
            }
            val subPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 40f
            }
            canvas.drawText("DIAMOND MECHANICS TELESTRATOR LAB", 44f, 54f, hdrPaint)
            val frameStamp = if (isDual) {
                "$playerLabel  •  Baseline %.2fs  vs  Today %.2fs".format(Locale.US, posAMs / 1000.0, posBMs / 1000.0)
            } else {
                "$playerLabel  •  Frame @ %.2fs".format(Locale.US, posAMs / 1000.0)
            }
            canvas.drawText(frameStamp, 44f, 102f, subPaint)

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, "MechanicsLab_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            outFile
        }.onSuccess { file ->
            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Mechanics Lab Analysis — $playerLabel")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Share Mechanics Coaching Frame"))
            }
        }
    }
}
