package com.chadgeist.diamondscorekeeper.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.chadgeist.diamondscorekeeper.domain.HighlightBookmarkEntry
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.util.BurnedScorebugMp4Exporter
import com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer
import com.chadgeist.diamondscorekeeper.util.VideoHighlightReelExtractor
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chadgeist.diamondscorekeeper.domain.BroadcastScorebugSkin
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.runtime.rememberCoroutineScope

/**
 * Full-Screen CameraX Broadcast Viewfinder ("Scorebug Cam" on Pixel 10 Pro XL):
 * - Overlays a live ESPN/MLB Network-style TV Scorebug right over the 1080p/4K viewfinder
 * - Records highlight video clips to Photos/Movies + captures composite Scorebug-burned PNG photos
 * - Includes inline translucent Ball / Strike / Swing buttons so you never miss scoring a pitch while filming!
 */
private data class RemoteFenceScoreSnap(
    val awayShort: String,
    val awayColor: String,
    val awayRuns: Int,
    val homeShort: String,
    val homeColor: String,
    val homeRuns: Int,
    val inning: Int,
    val half: String,
    val balls: Int,
    val strikes: Int,
    val outs: Int,
    val b1: Boolean,
    val b2: Boolean,
    val b3: Boolean,
    val batterLine: String,
    val pitcherLine: String,
    val isOver: Boolean,
)

@SuppressLint("MissingPermission")
@Composable
fun ScorebugCameraSheet(
    st: DerivedGameState,
    gameId: String = "",
    broadcastSkin: String = BroadcastScorebugSkin.EMERALD_CLASSIC,
    onSelectBroadcastSkin: (String) -> Unit = {},
    bookmarks: List<HighlightBookmarkEntry> = emptyList(),
    onAddBookmark: (HighlightBookmarkEntry) -> Unit = {},
    onDismiss: () -> Unit,
    onQuickPitch: (String) -> Unit,
    onQuickPlay: (String) -> Unit = {},
    onRecordingSessionChanged: (String, Long) -> Unit = { _, _ -> },
    taggedClipsCount: Int = 0,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val tap = rememberHapticTap()

    var useFrontCamera by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var videoCaptureRef by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSec by remember { mutableIntStateOf(0) }
    var recordingStartEpochMs by remember { mutableStateOf(0L) }
    var currentRecordingPath by remember { mutableStateOf("") }
    var lastSavedFile by remember { mutableStateOf<File?>(null) }
    var showBookmarksDrawer by remember { mutableStateOf(false) }
    var exportingBookmarkId by remember { mutableStateOf("") }

    // v28.0.0 Major Wave 5: Offline Local Hotspot 2-Camera Dugout Switcher (Angle 1 Dugout + Angle 2 Backstop)
    var multiCamMode by remember { mutableStateOf("cam1") } // "cam1" | "pip" | "cam2"
    var showTwoCamBanner by remember { mutableStateOf(false) }
    var cam2Bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var cam2Live by remember { mutableStateOf(false) }
    var cam2PairUrls by remember {
        mutableStateOf<List<String>>(
            if (LocalStadiumTvServer.isRunning) {
                LocalStadiumTvServer.detectLocalLanUrls().map { "$it/cam2" }
            } else emptyList()
        )
    }

    LaunchedEffect(showTwoCamBanner, multiCamMode) {
        while (isActive) {
            val bytes = LocalStadiumTvServer.peekLatestCam2Jpeg()
            cam2Live = bytes != null
            if (bytes != null) {
                val decoded = withContext(Dispatchers.Default) {
                    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                }
                if (decoded != null) cam2Bitmap = decoded
            }
            delay(if (cam2Live) 240L else 1000L)
        }
    }

    // Two-Phone Fence Cam Receiver State (optional link to another scorer's live channel code)
    var showFenceLinkBox by remember { mutableStateOf(false) }
    var remoteChannelCode by remember { mutableStateOf("") }
    var activeRemoteChannel by remember { mutableStateOf("") }
    var remoteSnap by remember { mutableStateOf<RemoteFenceScoreSnap?>(null) }

    LaunchedEffect(activeRemoteChannel) {
        val code = activeRemoteChannel.trim().lowercase()
        if (code.isBlank()) {
            remoteSnap = null
            return@LaunchedEffect
        }
        while (isActive) {
            val fetched = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL("https://ntfy.sh/dsk-$code/json?poll=1&since=3h").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 3500
                        readTimeout = 3500
                    }
                    try {
                        val lines = conn.inputStream.bufferedReader().readLines()
                        var latest: RemoteFenceScoreSnap? = null
                        lines.forEach { ln ->
                            val env = runCatching { JSONObject(ln) }.getOrNull()
                            val msg = env?.optString("message", "").orEmpty()
                            if (msg.startsWith("{")) {
                                val o = JSONObject(msg)
                                if (o.has("aS")) {
                                    latest = RemoteFenceScoreSnap(
                                        awayShort = o.optString("aS", "AWY"),
                                        awayColor = o.optString("aC", "#1E3A8A"),
                                        awayRuns = o.optInt("aR", 0),
                                        homeShort = o.optString("hS", "HOM"),
                                        homeColor = o.optString("hC", "#183829"),
                                        homeRuns = o.optInt("hR", 0),
                                        inning = o.optInt("inn", 1),
                                        half = o.optString("hlf", "top"),
                                        balls = o.optInt("b", 0),
                                        strikes = o.optInt("s", 0),
                                        outs = o.optInt("o", 0),
                                        b1 = o.optString("b1").isNotBlank(),
                                        b2 = o.optString("b2").isNotBlank(),
                                        b3 = o.optString("b3").isNotBlank(),
                                        batterLine = o.optString("bat", ""),
                                        pitcherLine = o.optString("pit", ""),
                                        isOver = o.optBoolean("over", false),
                                    )
                                }
                            }
                        }
                        latest
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
            }
            if (fetched != null) remoteSnap = fetched
            delay(2500L)
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSec = 0
            while (isRecording) {
                delay(1000L)
                recordSec += 1
            }
        }
    }

    DisposableEffect(lifecycleOwner, useFrontCamera) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        val listener = Runnable {
            runCatching {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.FHD))
                    .build()
                val videoCapture = VideoCapture.withOutput(recorder)
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.unbindAll()
                val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                cameraRef = cam
                videoCaptureRef = videoCapture
                cam.cameraControl.setZoomRatio(zoomRatio)
            }.onFailure { err ->
                onToast("Camera init note: ${err.message}")
            }
        }
        providerFuture.addListener(listener, executor)

        onDispose {
            runCatching { activeRecording?.stop() }
            onRecordingSessionChanged("", 0L)
            runCatching { providerFuture.get().unbindAll() }
        }
    }

    Dialog(
        onDismissRequest = {
            runCatching { activeRecording?.stop() }
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            // 1. Live CameraX Viewfinder (or Full-Screen Angle 2 Backstop Feed when switched to CAM 2!)
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )
            if (multiCamMode == "cam2" && cam2Bitmap != null) {
                Image(
                    bitmap = cam2Bitmap!!,
                    contentDescription = "Angle 2 Backstop Camera",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (multiCamMode == "pip" && cam2Bitmap != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 14.dp)
                        .size(width = 172.dp, height = 104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, Gold400, RoundedCornerShape(14.dp))
                        .background(Color.Black)
                        .clickable { multiCamMode = "cam2" },
                ) {
                    Image(
                        bitmap = cam2Bitmap!!,
                        contentDescription = "Angle 2 Backstop PiP",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Text(
                        text = "CAM 2 • BACKSTOP",
                        color = Gold400,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            // 2. Top Broadcast Header + Live ESPN/MLB TV Scorebug Overlay
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    // Authentic TV Broadcast Scorebug Box (Local or Linked Dugout Channel)
                    val normSkin = BroadcastScorebugSkin.normalize(broadcastSkin)
                    val cycleNextSkin = {
                        val codes = BroadcastScorebugSkin.ALL_SKINS.map { it.first }
                        val idx = codes.indexOf(normSkin).coerceAtLeast(0)
                        val nextCode = codes[(idx + 1) % codes.size]
                        onSelectBroadcastSkin(nextCode)
                        val nextTitle = BroadcastScorebugSkin.ALL_SKINS.first { it.first == nextCode }.second
                        onToast("Scorebug Theme: $nextTitle")
                    }
                    TvBroadcastScorebugOverlay(
                        st = st,
                        remote = remoteSnap,
                        skin = normSkin,
                        onCycleSkin = cycleNextSkin,
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    tap()
                                    cycleNextSkin()
                                },
                        ) {
                            Text(
                                text = when (normSkin) {
                                    BroadcastScorebugSkin.RETRO_1980S_CABLE -> "📺 '80s Retro"
                                    BroadcastScorebugSkin.VARSITY_NETWORK -> "🏟 Varsity"
                                    BroadcastScorebugSkin.COMPACT_CORNER_PILL -> "💊 Compact"
                                    else -> "🎨 Emerald"
                                },
                                color = Gold400,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                        if (isRecording) {
                            Surface(
                                shape = CircleShape,
                                color = Gold400,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        tap()
                                        val elapsedMs = if (recordingStartEpochMs > 0L) {
                                            (System.currentTimeMillis() - recordingStartEpochMs).coerceAtLeast(0L)
                                        } else {
                                            recordSec * 1000L
                                        }
                                        val bm = ScoreEngine.buildHighlightBookmarkFromState(
                                            gameId = gameId,
                                            st = st,
                                            videoUri = currentRecordingPath,
                                            markElapsedMs = elapsedMs,
                                        )
                                        onAddBookmark(bm)
                                        onToast("★ Highlight Marked (${bm.startMs / 1000}s–${bm.endMs / 1000}s) — ready for Burned-In Scorebug .MP4!")
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = Turf950, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "Mark Highlight",
                                        color = Turf950,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = OutCrimson,
                            ) {
                                Text(
                                    text = "● %02d:%02d (${taggedClipsCount + bookmarks.size})".format(recordSec / 60, recordSec % 60),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        } else {
                            if (bookmarks.isNotEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = Gold400,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { showBookmarksDrawer = !showBookmarksDrawer },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = Turf950, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "★ Clips (${bookmarks.size})",
                                            color = Turf950,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (cam2Live) BallEmerald else Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        tap()
                                        if (!LocalStadiumTvServer.isRunning) {
                                            LocalStadiumTvServer.start(null, st, LocalStadiumTvServer.DEFAULT_PORT)
                                        }
                                        cam2PairUrls = LocalStadiumTvServer.detectLocalLanUrls().map { "$it/cam2" }
                                        showTwoCamBanner = !showTwoCamBanner
                                    },
                            ) {
                                Text(
                                    text = if (cam2Live) "🎥 2-Cam LIVE" else "🎥 2-Cam",
                                    color = if (cam2Live) Turf950 else Gold400,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (activeRemoteChannel.isNotBlank()) BallEmerald else Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { showFenceLinkBox = !showFenceLinkBox },
                            ) {
                                Text(
                                    text = if (activeRemoteChannel.isNotBlank()) "📡 Linked ${activeRemoteChannel.uppercase()}" else "📡 Fence Link",
                                    color = if (activeRemoteChannel.isNotBlank()) Turf950 else Gold400,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                        ) {
                            IconButton(
                                onClick = {
                                    runCatching { activeRecording?.stop() }
                                    onDismiss()
                                },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close Camera", tint = Color.White)
                            }
                        }
                    }
                }
                if (showTwoCamBanner) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Turf950.copy(alpha = 0.94f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Gold400.copy(alpha = 0.65f), RoundedCornerShape(16.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Offline 2-Camera Local Hotspot Switcher (Zero Cell Data)",
                                color = Gold400,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "Open ${cam2PairUrls.firstOrNull() ?: "http://192.168.43.1:8088/cam2"} on a spare backstop phone on your Wi-Fi / Hotspot.",
                                color = Turf100,
                                fontSize = 10.5.sp,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(
                                    "cam1" to "CAM 1 (Dugout)",
                                    "pip" to "PiP Split",
                                    "cam2" to "CAM 2 (Backstop)",
                                ).forEach { (code, lbl) ->
                                    SmallActionPill(
                                        text = lbl,
                                        containerColor = if (multiCamMode == code) Gold400 else Color.White.copy(alpha = 0.14f),
                                        contentColor = if (multiCamMode == code) Turf950 else Color.White,
                                        onClick = { multiCamMode = code },
                                    )
                                }
                                SmallActionPill(
                                    text = "★ Sync Clip",
                                    containerColor = BallEmerald,
                                    contentColor = Turf950,
                                    onClick = {
                                        val seq = LocalStadiumTvServer.triggerSyncedCam2Highlight(
                                            "${st.away.shortName} ${st.away.runs}-${st.home.runs} ${st.home.shortName} (${if (st.half == "top") "▲" else "▼"}${st.inning})"
                                        )
                                        onToast("★ Synced 2-Cam Highlight #$seq pulsed to Dugout + Backstop!")
                                    },
                                )
                            }
                        }
                    }
                }
                if (showFenceLinkBox) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Turf950.copy(alpha = 0.92f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Gold400.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ModernTextField(
                                value = remoteChannelCode,
                                onValueChange = { remoteChannelCode = it.uppercase().take(12) },
                                label = "Scorer Channel Code",
                                modifier = Modifier.weight(1f),
                            )
                            SmallActionPill(
                                text = if (activeRemoteChannel.isNotBlank()) "Unlink" else "Connect",
                                containerColor = Gold400,
                                contentColor = Turf950,
                                onClick = {
                                    if (activeRemoteChannel.isNotBlank()) {
                                        activeRemoteChannel = ""
                                    } else {
                                        activeRemoteChannel = remoteChannelCode.trim()
                                        showFenceLinkBox = false
                                    }
                                },
                            )
                        }
                    }
                }
                if (showBookmarksDrawer && bookmarks.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Turf950.copy(alpha = 0.94f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Gold400.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "★ BOOKMARKED HIGHLIGHTS — BURNED-IN SCOREBUG .MP4",
                                color = Gold400,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            bookmarks.take(4).forEach { bm ->
                                val isBusy = exportingBookmarkId == bm.id
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = bm.label,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Window: ${bm.startMs / 1000}s – ${bm.endMs / 1000}s",
                                            color = Turf100,
                                            fontSize = 10.5.sp,
                                        )
                                    }
                                    SmallActionPill(
                                        text = if (isBusy) "Encoding..." else "Burn Scorebug .MP4",
                                        containerColor = Gold400,
                                        contentColor = Turf950,
                                        enabled = exportingBookmarkId.isEmpty() && !isRecording,
                                        onClick = {
                                            exportingBookmarkId = bm.id
                                            onToast("Burning TV Scorebug graphic into trimmed .MP4 clip...")
                                            scope.launch {
                                                val res = BurnedScorebugMp4Exporter.exportBurnedScorebugClip(context, bm)
                                                exportingBookmarkId = ""
                                                res.onSuccess { mp4 ->
                                                    VideoHighlightReelExtractor.shareClipFile(
                                                        context = context,
                                                        file = mp4,
                                                        shareCaption = bm.label,
                                                    )
                                                }.onFailure { err ->
                                                    onToast("Clip export note: ${err.message}")
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Bottom Broadcast Camera Controls + Inline Pitch & Hit Auto-Clipper
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Inline Mini Pitch Strip so you can score pitches while filming!
                if (!st.isOver) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.62f),
                            modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CamQuickPitchChip("BALL", BallEmerald, Turf950) {
                                    tap(); onQuickPitch("BALL")
                                }
                                CamQuickPitchChip("STRIKE", StrikeAmber, Turf950) {
                                    tap(); onQuickPitch("CALLED_STRIKE")
                                }
                                CamQuickPitchChip("SWING", OutCrimson, Color.White) {
                                    tap(); onQuickPitch("SWINGING_STRIKE")
                                }
                                CamQuickPitchChip("FOUL", Color.White.copy(alpha = 0.88f), Turf950) {
                                    tap(); onQuickPitch("FOUL")
                                }
                                CamQuickPitchChip("1B", Gold400, Turf950) {
                                    tap(); onQuickPlay("1B")
                                }
                                CamQuickPitchChip("HR", Gold400, Turf950) {
                                    tap(); onQuickPlay("HR")
                                }
                                CamQuickPitchChip("OUT", Color.White.copy(alpha = 0.28f), Color.White) {
                                    tap(); onQuickPlay("GO")
                                }
                            }
                        }
                    }
                }

                // Shutter Row: Zoom | Snap Scorebug Photo | Record Video | Flip / Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 1x / 2x Telephoto Zoom Toggle
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                            .clip(CircleShape)
                            .clickable {
                                tap()
                                val nextZoom = if (zoomRatio < 1.5f) 2.0f else 1.0f
                                zoomRatio = nextZoom
                                cameraRef?.cameraControl?.setZoomRatio(nextZoom)
                            },
                    ) {
                        Text(
                            text = "${zoomRatio.toInt()}x",
                            color = Gold400,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }

                    // Burned Scorebug Broadcast Photo Capture & Share!
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier
                            .border(1.5.dp, Gold400, CircleShape)
                            .clip(CircleShape)
                            .clickable {
                                tap()
                                val frame = previewView.bitmap
                                if (frame != null) {
                                    captureAndShareCompositeScorebugPhoto(
                                        context = context,
                                        cameraFrame = frame,
                                        st = st,
                                        skin = BroadcastScorebugSkin.normalize(broadcastSkin),
                                        onToast = onToast,
                                    )
                                } else {
                                    onToast("Camera preview warming up — tap again in a moment")
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = "Scorebug Photo", tint = Gold400, modifier = Modifier.size(20.dp))
                            Text("Bug Photo", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    // Record Highlight Video Clip Button (with Live Auto-Clip Play Bookmarking!)
                    Surface(
                        shape = CircleShape,
                        color = if (isRecording) Color.White else OutCrimson,
                        modifier = Modifier
                            .size(64.dp)
                            .border(3.dp, Color.White, CircleShape)
                            .clip(CircleShape)
                            .clickable {
                                tap()
                                if (isRecording) {
                                    activeRecording?.stop()
                                    activeRecording = null
                                    isRecording = false
                                    onRecordingSessionChanged("", 0L)
                                } else {
                                    val vc = videoCaptureRef ?: return@clickable
                                    val startTs = System.currentTimeMillis()
                                    val vidDir = File(context.filesDir, "videos").apply { mkdirs() }
                                    val outFile = File(vidDir, "Diamond_${st.away.shortName}_vs_${st.home.shortName}_$startTs.mp4")
                                    currentRecordingPath = outFile.absolutePath
                                    val outOpts = FileOutputOptions.Builder(outFile).build()

                                    var pending = vc.output.prepareRecording(context, outOpts)
                                    val hasMic = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasMic) {
                                        pending = pending.withAudioEnabled()
                                    }
                                    isRecording = true
                                    activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { ev ->
                                        when (ev) {
                                            is VideoRecordEvent.Start -> {
                                                val nowMs = System.currentTimeMillis()
                                                recordingStartEpochMs = nowMs
                                                onRecordingSessionChanged(outFile.absolutePath, nowMs)
                                                onToast("Recording live — tap ★ Mark Highlight anytime to bookmark an AB!")
                                            }
                                            is VideoRecordEvent.Finalize -> {
                                                isRecording = false
                                                onRecordingSessionChanged("", 0L)
                                                if (!ev.hasError()) {
                                                    lastSavedFile = outFile
                                                    scope.launch(Dispatchers.IO) {
                                                        exportFileToMediaStoreMovies(context, outFile)
                                                    }
                                                    onToast("Saved to Movies + linked to Player Highlight Reels!")
                                                } else {
                                                    onToast("Video stop code: ${ev.error}")
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                                contentDescription = "Record Highlight Video",
                                tint = if (isRecording) OutCrimson else Color.White,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }

                    // Share Last Video or Flip Camera
                    if (lastSavedFile != null && !isRecording) {
                        Surface(
                            shape = CircleShape,
                            color = BallEmerald,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val f = lastSavedFile ?: return@clickable
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share Highlight Video"))
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share Clip", tint = Turf950, modifier = Modifier.size(18.dp))
                                Text("Share Clip", color = Turf950, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (!isRecording) {
                                        tap()
                                        useFrontCamera = !useFrontCamera
                                    }
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Cameraswitch, contentDescription = "Flip Lens", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvBroadcastScorebugOverlay(
    st: DerivedGameState,
    remote: RemoteFenceScoreSnap? = null,
    skin: String = BroadcastScorebugSkin.EMERALD_CLASSIC,
    onCycleSkin: () -> Unit = {},
) {
    val awayShort = remote?.awayShort ?: st.away.shortName
    val homeShort = remote?.homeShort ?: st.home.shortName
    val awayRuns = remote?.awayRuns ?: st.away.runs
    val homeRuns = remote?.homeRuns ?: st.home.runs
    val awayCol = parseHexColor(remote?.awayColor ?: st.away.colorHex, Turf950)
    val homeCol = parseHexColor(remote?.homeColor ?: st.home.colorHex, Turf950)
    val isOver = remote?.isOver ?: st.isOver
    val half = remote?.half ?: st.half
    val inning = remote?.inning ?: st.inning
    val balls = remote?.balls ?: st.balls
    val strikes = remote?.strikes ?: st.strikes
    val outs = remote?.outs ?: st.outs
    val occ1 = remote?.b1 ?: (st.bases[1] != null)
    val occ2 = remote?.b2 ?: (st.bases[2] != null)
    val occ3 = remote?.b3 ?: (st.bases[3] != null)

    if (skin == BroadcastScorebugSkin.COMPACT_CORNER_PILL) {
        Surface(
            shape = CircleShape,
            color = Color(0xE6081510),
            shadowElevation = 8.dp,
            modifier = Modifier
                .border(1.2.dp, Gold400.copy(alpha = 0.75f), CircleShape)
                .clip(CircleShape)
                .clickable { onCycleSkin() },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("$awayShort $awayRuns", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                Text("•", color = Gold400, fontWeight = FontWeight.Bold)
                Text("$homeShort $homeRuns", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                Text(
                    text = if (isOver) "FINAL" else "${if (half == "top") "▲" else "▼"}$inning",
                    color = Gold400,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                )
                ComposeCanvas(modifier = Modifier.size(22.dp)) {
                    val w = size.width
                    val h = size.height
                    listOf(
                        occ1 to Offset(w * 0.78f, h * 0.54f),
                        occ2 to Offset(w * 0.50f, h * 0.22f),
                        occ3 to Offset(w * 0.22f, h * 0.54f),
                    ).forEach { (occ, pt) ->
                        rotate(45f, pt) {
                            drawRect(
                                color = if (occ) Gold400 else Color.White.copy(alpha = 0.30f),
                                topLeft = Offset(pt.x - 3.5f, pt.y - 3.5f),
                                size = Size(7f, 7f),
                            )
                        }
                    }
                }
                Text("$balls-$strikes • ${outs}O", color = Turf100, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
        return
    }

    val isRetro = skin == BroadcastScorebugSkin.RETRO_1980S_CABLE
    val isVarsity = skin == BroadcastScorebugSkin.VARSITY_NETWORK
    val shape = when {
        isRetro -> RoundedCornerShape(3.dp)
        isVarsity -> RoundedCornerShape(10.dp)
        else -> RoundedCornerShape(16.dp)
    }
    val cardBg = when {
        isRetro -> Color(0xF00B1E5B)
        isVarsity -> Color(0xF5F8FAFC)
        else -> Turf950.copy(alpha = 0.88f)
    }
    val borderCol = when {
        isRetro -> Color(0xFFFFE600)
        isVarsity -> Color(0xFF1E293B)
        else -> Gold400.copy(alpha = 0.55f)
    }
    val mainTextCol = if (isVarsity) Color(0xFF0F172A) else Color.White
    val accentCol = when {
        isRetro -> Color(0xFFFFE600)
        isVarsity -> Color(0xFFB91C1C)
        else -> Gold400
    }
    val subTextCol = when {
        isRetro -> Color(0xFFBAE6FD)
        isVarsity -> Color(0xFF334155)
        else -> Turf100
    }
    val emptyBaseCol = if (isVarsity) Color(0xFF94A3B8) else Color.White.copy(alpha = 0.28f)

    Surface(
        shape = shape,
        color = cardBg,
        shadowElevation = 8.dp,
        modifier = Modifier
            .border(if (isRetro) 2.dp else 1.2.dp, borderCol, shape)
            .clip(shape)
            .clickable { onCycleSkin() },
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (isRetro) {
                Text(
                    text = "CABLE SPORTSVISION • LIVE",
                    color = Color(0xFFFFE600),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ScorebugTeamStrip(
                        shortName = awayShort,
                        runs = awayRuns,
                        teamColor = awayCol,
                        isBatting = !isOver && half == "top",
                        runTextColor = if (!isOver && half == "top") accentCol else mainTextCol,
                    )
                    ScorebugTeamStrip(
                        shortName = homeShort,
                        runs = homeRuns,
                        teamColor = homeCol,
                        isBatting = !isOver && half != "top",
                        runTextColor = if (!isOver && half != "top") accentCol else mainTextCol,
                    )
                }

                ComposeCanvas(modifier = Modifier.size(38.dp)) {
                    val w = size.width
                    val h = size.height
                    val pts = listOf(
                        occ1 to Offset(w * 0.78f, h * 0.52f),
                        occ2 to Offset(w * 0.50f, h * 0.22f),
                        occ3 to Offset(w * 0.22f, h * 0.52f),
                    )
                    pts.forEach { (occ, pt) ->
                        rotate(45f, pt) {
                            drawRect(
                                color = if (occ) accentCol else emptyBaseCol,
                                topLeft = Offset(pt.x - 5.5f, pt.y - 5.5f),
                                size = Size(11f, 11f),
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isOver) "FINAL" else "${if (half == "top") "▲" else "▼"} $inning",
                        color = accentCol,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                    )
                    Text(
                        text = "$balls-$strikes • $outs OUT",
                        color = mainTextCol,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                    )
                    if (remote == null) {
                        val pCnt = st.currentPitcherStats?.pitches ?: 0
                        Text(text = "P: $pCnt", color = subTextCol, fontSize = 10.sp)
                    }
                }
            }

            val batTxt = if (remote != null) {
                remote.batterLine.takeIf { it.isNotBlank() && it != "—" }?.let { "AB: $it" }.orEmpty()
            } else {
                st.currentBatter?.let { "AB: #${it.number} ${it.name.substringAfterLast(' ')}" }.orEmpty()
            }
            val pitTxt = if (remote != null) {
                remote.pitcherLine.takeIf { it.isNotBlank() && it != "—" }?.let { "P: $it" }.orEmpty()
            } else {
                st.currentPitcher?.let { "P: #${it.number} ${it.name.substringAfterLast(' ')}" }.orEmpty()
            }
            if (batTxt.isNotBlank() || pitTxt.isNotBlank()) {
                Text(
                    text = listOf(batTxt, pitTxt).filter { it.isNotBlank() }.joinToString("  •  "),
                    color = subTextCol,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun exportFileToMediaStoreMovies(context: Context, srcFile: File) {
    runCatching {
        if (!srcFile.exists()) return
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, srcFile.name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/DiamondScorekeeper")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv) ?: return
        context.contentResolver.openOutputStream(uri)?.use { out ->
            FileInputStream(srcFile).use { input -> input.copyTo(out) }
        }
    }
}

@Composable
private fun ScorebugTeamStrip(
    shortName: String,
    runs: Int,
    teamColor: Color,
    isBatting: Boolean,
    runTextColor: Color = if (isBatting) Gold400 else Color.White,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(teamColor)
                .padding(horizontal = 5.dp, vertical = 2.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = shortName.take(4),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Text(
            text = runs.toString(),
            color = runTextColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.width(22.dp),
        )
    }
}

@Composable
private fun CamQuickPitchChip(
    label: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = bg,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

/**
 * Burns the live TV Scorebug directly onto the captured CameraX Bitmap frame and launches Android Share!
 */
private fun captureAndShareCompositeScorebugPhoto(
    context: Context,
    cameraFrame: Bitmap,
    st: DerivedGameState,
    skin: String = BroadcastScorebugSkin.EMERALD_CLASSIC,
    onToast: (String) -> Unit,
) {
    runCatching {
        val outBmp = cameraFrame.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(outBmp)
        val scale = (outBmp.width / 1080f).coerceAtLeast(0.65f)
        val isRetro = skin == BroadcastScorebugSkin.RETRO_1980S_CABLE
        val isVarsity = skin == BroadcastScorebugSkin.VARSITY_NETWORK
        val isCompact = skin == BroadcastScorebugSkin.COMPACT_CORNER_PILL

        val pad = 34f * scale
        val bugW = (if (isCompact) 540f else 470f) * scale
        val bugH = (if (isCompact) 76f else 165f) * scale
        val rect = RectF(pad, pad, pad + bugW, pad + bugH)
        val corner = when {
            isRetro -> 6f * scale
            isCompact -> 38f * scale
            else -> 24f * scale
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                isRetro -> android.graphics.Color.argb(242, 11, 30, 91)
                isVarsity -> android.graphics.Color.argb(245, 248, 250, 252)
                else -> android.graphics.Color.argb(232, 7, 22, 16)
            }
        }
        val accentInt = when {
            isRetro -> android.graphics.Color.rgb(255, 230, 0)
            isVarsity -> android.graphics.Color.rgb(185, 28, 28)
            else -> Gold400.toArgb()
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isVarsity) android.graphics.Color.rgb(30, 41, 59) else accentInt
            style = Paint.Style.STROKE
            strokeWidth = (if (isRetro) 4.5f else 3f) * scale
        }
        canvas.drawRoundRect(rect, corner, corner, bgPaint)
        canvas.drawRoundRect(rect, corner, corner, borderPaint)

        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isVarsity) android.graphics.Color.rgb(15, 23, 42) else android.graphics.Color.WHITE
            typeface = Typeface.create(if (isRetro) Typeface.MONOSPACE else Typeface.DEFAULT, Typeface.BOLD)
            textSize = 30f * scale
        }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            typeface = Typeface.create(if (isRetro) Typeface.MONOSPACE else Typeface.DEFAULT, Typeface.BOLD)
            textSize = 28f * scale
        }
        val innStr = if (st.isOver) "FINAL" else "${if (st.half == "top") "TOP" else "BOT"} ${st.inning}"
        if (isCompact) {
            txtPaint.textSize = 25f * scale
            canvas.drawText(
                "${st.away.shortName} ${st.away.runs}  •  ${st.home.shortName} ${st.home.runs}   |   $innStr   |   ${st.balls}-${st.strikes} • ${st.outs} OUT",
                pad + 24f * scale,
                pad + 47f * scale,
                txtPaint,
            )
        } else {
            canvas.drawText("${st.away.shortName}  ${st.away.runs}", pad + 24f * scale, pad + 54f * scale, txtPaint)
            canvas.drawText("${st.home.shortName}  ${st.home.runs}", pad + 24f * scale, pad + 102f * scale, txtPaint)
            canvas.drawText(innStr, pad + 235f * scale, pad + 54f * scale, goldPaint)
            txtPaint.textSize = 24f * scale
            canvas.drawText("${st.balls}-${st.strikes} • ${st.outs} OUT", pad + 235f * scale, pad + 98f * scale, txtPaint)
        }

        if (!isCompact) {
            // Base cushions mini graphic
            val cx = pad + 185f * scale
            val cy = pad + 72f * scale
            val d = 14f * scale
            listOf(
                1 to (cx + d to cy),
                2 to (cx to cy - d),
                3 to (cx - d to cy),
            ).forEach { (bNum, pt) ->
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (st.bases[bNum] != null) accentInt
                    else if (isVarsity) android.graphics.Color.rgb(148, 163, 184)
                    else android.graphics.Color.argb(90, 255, 255, 255)
                }
                val diamond = Path().apply {
                    moveTo(pt.first, pt.second - 8f * scale)
                    lineTo(pt.first + 8f * scale, pt.second)
                    lineTo(pt.first, pt.second + 8f * scale)
                    lineTo(pt.first - 8f * scale, pt.second)
                    close()
                }
                canvas.drawPath(diamond, p)
            }

            // Batter / Pitcher ticker
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isVarsity) android.graphics.Color.rgb(51, 65, 85) else Turf100.toArgb()
                textSize = 20f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val ticker = buildString {
                st.currentBatter?.let { append("AB: #${it.number} ${it.name.substringAfterLast(' ')}   ") }
                st.currentPitcher?.let { append("P: #${it.number} ${it.name.substringAfterLast(' ')} (${st.currentPitcherStats?.pitches ?: 0}P)") }
            }
            canvas.drawText(ticker, pad + 24f * scale, pad + 144f * scale, subPaint)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Diamond_BroadcastCam_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> outBmp.compress(Bitmap.CompressFormat.PNG, 96, out) }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Broadcast Scorebug Photo"))
    }.onFailure { err ->
        onToast("Snapshot error: ${err.message}")
    }
}
