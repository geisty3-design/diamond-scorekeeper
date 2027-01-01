package com.chadgeist.diamondscorekeeper.wear

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TurfBg = Color(0xFF071610)
private val TurfSurface = Color(0xFF112A1F)
private val TurfCard = Color(0xFF17382A)
private val GoldAccent = Color(0xFFF3BE58)
private val BallGreen = Color(0xFF22C55E)
private val StrikeGold = Color(0xFFF59E0B)
private val OutRed = Color(0xFFEF4444)
private val MutedMint = Color(0xFFA7C7B8)

class WearMainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WearStateStore.init(applicationContext)

        setContent {
            val st by WearStateStore.state.collectAsStateWithLifecycle()
            val ota by WearOtaUpdater.state.collectAsStateWithLifecycle()
            MaterialTheme {
                DiamondWearApp(
                    st = st,
                    ota = ota,
                    onKeepAwake = { awake ->
                        if (awake) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        WearStateStore.requestSyncFromPhone(applicationContext)
        WearOtaUpdater.autoCheckOnResume(applicationContext)
    }
}

@Composable
private fun DiamondWearApp(
    st: WearLiveState,
    ota: WearOtaUiState,
    onKeepAwake: (Boolean) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { 8 })
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(TurfBg),
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TurfBg),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                when (page) {
                    0 -> WristLivePitchPage(st = st)
                    1 -> WristQuickOutcomesPage(st = st)
                    2 -> WristBaseCoachGlancePage(st = st, isCurrentPage = pagerState.currentPage == 2)
                    3 -> WristRotaryPlayLogPage(st = st, isCurrentPage = pagerState.currentPage == 3)
                    4 -> WristProMlbTickerPage(st = st)
                    5 -> WristPitchClockPage(st = st, onKeepAwake = onKeepAwake)
                    6 -> WristBallparkDjPage(st = st)
                    else -> WristModeSettingsPage(st = st, ota = ota)
                }
            }

            // Floating Watch OTA Update Ready Capsule (1-tap jump to OTA Page!)
            if ((ota.isUpdateAvailable || ota.downloading || ota.installing) && pagerState.currentPage != 7) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                        .clip(CircleShape)
                        .background(GoldAccent)
                        .clickable { scope.launch { pagerState.animateScrollToPage(7) } }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = when {
                            ota.installing -> "⬆ Installing..."
                            ota.downloading -> "⬆ OTA ${ota.progressPct}%"
                            else -> "⬆ Update ${ota.latestTag}"
                        },
                        color = TurfBg,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            // Round Bottom 8-Dot Page Indicator inside Pixel Watch 4 bezel
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 0 until 8) {
                    val active = pagerState.currentPage == i
                    Box(
                        modifier = Modifier
                            .size(if (active) 6.5.dp else 4.dp)
                            .clip(CircleShape)
                            .background(if (active) GoldAccent else Color.White.copy(alpha = 0.28f)),
                    )
                }
            }
        }
    }
}

/**
 * Page 1: Live Scoreboard + Mini Base-Runner Diamond + Tactile Ball / Strike / Swing / Foul / Undo Wrist Pad
 */
@Composable
private fun WristLivePitchPage(st: WearLiveState) {
    val context = LocalContext.current
    val listState = rememberScalingLazyListState()

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                WearStateStore.dispatchAction(context, "VOICE", "phrase", spoken)
            }
        }
    }

    ScalingLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 26.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 1. Scoreboard + Inning Pill
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(TurfCard)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${st.awayShort} ${st.awayRuns}",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = if (st.isOver) "FINAL"
                    else "${if (st.half == "top") "▲" else "▼"}${st.inning}${if (st.isClutch) "🔥" else ""}",
                    color = GoldAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${st.homeRuns} ${st.homeShort}",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        // 2. Mini Base-Runner Diamond + Glowing B-S-O Dots + Pitch Count
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniBaseDiamond(b1 = st.base1, b2 = st.base2, b3 = st.base3)

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    WristLedRow("B", st.balls, 3, BallGreen)
                    WristLedRow("S", st.strikes, 2, StrikeGold)
                    WristLedRow("O", st.outs, 2, OutRed)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val pCol = when (st.pitchLevel) {
                        "danger" -> OutRed
                        "warn" -> StrikeGold
                        else -> GoldAccent
                    }
                    Text(
                        text = "${st.pitches}P",
                        color = pCol,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = st.pitchAlert.ifBlank { "Live" }.take(9),
                        color = MutedMint,
                        fontSize = 9.sp,
                        maxLines = 1,
                    )
                }
            }
        }

        // 3. Primary 2x2 Wrist Pitch Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WristActionButton(
                    label = "BALL",
                    bg = BallGreen,
                    fg = TurfBg,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "PITCH", "call", "BALL") },
                )
                WristActionButton(
                    label = "STRIKE",
                    bg = StrikeGold,
                    fg = TurfBg,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "PITCH", "call", "CALLED_STRIKE") },
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WristActionButton(
                    label = "SWING",
                    bg = OutRed,
                    fg = Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "PITCH", "call", "SWINGING_STRIKE") },
                )
                WristActionButton(
                    label = "FOUL",
                    bg = TurfCard,
                    fg = Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "PITCH", "call", "FOUL") },
                )
            }
        }

        // 4. Undo, Wrist Voice Mic & Sync Row + Matchup Line
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                WristSmallPill(
                    label = "↶ Undo",
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "UNDO") },
                )
                WristSmallPill(
                    label = "🎤 Voice",
                    bg = GoldAccent.copy(alpha = 0.26f),
                    fg = GoldAccent,
                    modifier = Modifier.weight(1.1f),
                    onClick = {
                        WearStateStore.buzzTick(context)
                        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say Ball, Strike, Single, 6-3...")
                        }
                        runCatching { voiceLauncher.launch(speechIntent) }
                    },
                )
                WristSmallPill(
                    label = if (st.pendingOfflineEventsCount > 0) "⌚+${st.pendingOfflineEventsCount}" else if (st.standaloneMode) "⌚" else "⟳",
                    bg = if (st.pendingOfflineEventsCount > 0) GoldAccent.copy(alpha = 0.28f) else TurfSurface,
                    fg = if (st.pendingOfflineEventsCount > 0) GoldAccent else Color.White,
                    modifier = Modifier.weight(0.78f),
                    onClick = {
                        WearStateStore.buzzTick(context)
                        WearStateStore.flushPendingStandaloneQueueToPhone(context)
                        WearStateStore.requestSyncFromPhone(context)
                    },
                )
            }
        }

        item {
            Text(
                text = if (st.batterText != "—") "AB: ${st.batterText}" else st.lastPlay,
                color = MutedMint,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Page 2: Swipe Right -> 1-Tap Ball-In-Play Outcomes, Steal, Runs & End Half
 */
@Composable
private fun WristQuickOutcomesPage(st: WearLiveState) {
    val context = LocalContext.current
    val listState = rememberScalingLazyListState()

    ScalingLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 26.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Text(
                text = "QUICK OUTCOMES",
                color = GoldAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        // Base Hits
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("1B", "2B", "3B", "HR").forEach { code ->
                    WristSmallPill(
                        label = code,
                        bg = BallGreen.copy(alpha = 0.25f),
                        fg = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { WearStateStore.dispatchAction(context, "QUICK_PLAY", "code", code) },
                    )
                }
            }
        }

        // Outs
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("GO", "FO", "LO", "K").forEach { code ->
                    WristSmallPill(
                        label = code,
                        bg = OutRed.copy(alpha = 0.25f),
                        fg = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { WearStateStore.dispatchAction(context, "QUICK_PLAY", "code", code) },
                    )
                }
            }
        }

        // Walks, Error, Double Play & Steal
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                WristSmallPill(
                    label = "BB",
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "QUICK_PLAY", "code", "BB") },
                )
                WristSmallPill(
                    label = "HBP",
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "QUICK_PLAY", "code", "HBP") },
                )
                WristSmallPill(
                    label = "Steal",
                    bg = GoldAccent.copy(alpha = 0.28f),
                    modifier = Modifier.weight(1.2f),
                    onClick = { WearStateStore.dispatchAction(context, "STEAL_LEAD") },
                )
            }
        }

        // v28.0.0 Untethered Full-Game Extras: Double Play, Error, Advance Runners & Pitcher Sub
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                WristSmallPill(
                    label = "DP",
                    bg = OutRed.copy(alpha = 0.25f),
                    modifier = Modifier.weight(0.9f),
                    onClick = { WearStateStore.dispatchAction(context, "QUICK_PLAY", "code", "DP") },
                )
                WristSmallPill(
                    label = "ROE",
                    modifier = Modifier.weight(0.95f),
                    onClick = { WearStateStore.dispatchAction(context, "QUICK_PLAY", "code", "ROE") },
                )
                WristSmallPill(
                    label = "WP/PB",
                    modifier = Modifier.weight(1.05f),
                    onClick = { WearStateStore.dispatchAction(context, "ADVANCE_RUNNERS") },
                )
                WristSmallPill(
                    label = "New P",
                    bg = GoldAccent.copy(alpha = 0.24f),
                    fg = GoldAccent,
                    modifier = Modifier.weight(1.1f),
                    onClick = { WearStateStore.dispatchAction(context, "PITCHER_SUB") },
                )
            }
        }

        // Quick Scoreboard Run Adjust & End Half
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                WristSmallPill(
                    label = "+1 ${st.awayShort}",
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "BOOTH", "target", "AWAY_RUN", 1) },
                )
                WristSmallPill(
                    label = "+1 ${st.homeShort}",
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "BOOTH", "target", "HOME_RUN", 1) },
                )
            }
        }

        item {
            WristSmallPill(
                label = "Next Half-Inning →",
                bg = TurfCard,
                modifier = Modifier.fillMaxWidth(),
                onClick = { WearStateStore.dispatchAction(context, "END_HALF") },
            )
        }
    }
}

/**
 * Page 3: Wrist 15s / 18s Pitch Clock (with 5s & 0s Haptic Buzz!) + Pitch Smart Monitor
 */
@Composable
private fun WristPitchClockPage(
    st: WearLiveState,
    onKeepAwake: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val targetSec = if (st.base1 || st.base2 || st.base3) 18 else st.pitchClockSec.coerceAtLeast(15)
    var remaining by remember(targetSec, st.pitches) { mutableIntStateOf(targetSec) }
    var running by remember { mutableStateOf(false) }
    var nowEpochMs by remember { mutableStateOf(System.currentTimeMillis()) }

    DisposableEffect(running) {
        onKeepAwake(running)
        onDispose { onKeepAwake(false) }
    }

    LaunchedEffect(st.firstPitchEpochMs) {
        if (st.firstPitchEpochMs > 0L) {
            while (true) {
                nowEpochMs = System.currentTimeMillis()
                delay(10000L)
            }
        }
    }

    LaunchedEffect(running, remaining) {
        if (running && remaining > 0) {
            delay(1000L)
            remaining -= 1
            if (remaining == 5) {
                WearStateStore.buzzTick(context)
            } else if (remaining == 0) {
                WearStateStore.buzzWrist(context, strong = true)
                running = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "WRIST PITCH CLOCK",
            color = GoldAccent,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${remaining}s",
            color = if (remaining <= 5) OutRed else Color.White,
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "Pitches: ${st.pitches}/${st.maxPitches} • ${st.pitchAlert.ifBlank { "OK" }}",
            color = MutedMint,
            fontSize = 10.sp,
            maxLines = 1,
        )
        if (st.firstPitchEpochMs > 0L) {
            val elapsedMin = ((nowEpochMs - st.firstPitchEpochMs).coerceAtLeast(0L) / 60_000L).toInt()
            val tourneyTxt = if (st.noNewInningMin > 0) {
                val left = (st.noNewInningMin - elapsedMin).coerceAtLeast(0)
                "No-New Clock: ${left / 60}h %02dm left".format(left % 60)
            } else {
                "Game Elapsed: ${elapsedMin / 60}h %02dm".format(elapsedMin % 60)
            }
            Text(
                text = tourneyTxt,
                color = if (st.noNewInningMin > 0 && (st.noNewInningMin - elapsedMin) <= 15) StrikeGold else GoldAccent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        } else if (st.noNewInningMin > 0) {
            WristSmallPill(
                label = "⏱ Stamp 1st Pitch (${st.noNewInningMin}m)",
                bg = TurfCard,
                fg = GoldAccent,
                onClick = { WearStateStore.dispatchAction(context, "FIRST_PITCH") },
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WristActionButton(
                label = if (running) "PAUSE" else "START",
                bg = if (running) StrikeGold else BallGreen,
                fg = TurfBg,
                modifier = Modifier.weight(1f),
                onClick = {
                    WearStateStore.buzzTick(context)
                    if (remaining == 0) remaining = targetSec
                    running = !running
                },
            )
            WristActionButton(
                label = "RESET",
                bg = TurfCard,
                fg = Color.White,
                modifier = Modifier.weight(1f),
                onClick = {
                    WearStateStore.buzzTick(context)
                    running = false
                    remaining = targetSec
                },
            )
        }
    }
}

/**
 * Page 6: v16.0.0 Pixel Watch 4 Remote Ballpark DJ & Dugout Bluetooth Speaker Horn Controller
 */
@Composable
private fun WristBallparkDjPage(st: WearLiveState) {
    val context = LocalContext.current
    val listState = rememberScalingLazyListState()

    ScalingLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 26.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Text(
                text = "BALLPARK DJ REMOTE",
                color = GoldAccent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        item {
            WristActionButton(
                label = if (st.batterText != "—") "▶ Walk-Up + PA" else "▶ Walk-Up Riff",
                bg = BallGreen,
                fg = TurfBg,
                modifier = Modifier.fillMaxWidth(),
                onClick = { WearStateStore.dispatchAction(context, "DJ_TRIGGER", "stinger", "walkup_pa") },
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                WristSmallPill(
                    label = "🎺 Charge!",
                    bg = GoldAccent,
                    fg = TurfBg,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "DJ_TRIGGER", "stinger", "charge") },
                )
                WristSmallPill(
                    label = "🎹 Rally",
                    bg = TurfCard,
                    fg = Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "DJ_TRIGGER", "stinger", "organ_rally") },
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                WristSmallPill(
                    label = "🚨 HR Horn",
                    bg = OutRed.copy(alpha = 0.85f),
                    fg = Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "DJ_TRIGGER", "stinger", "hr_horn") },
                )
                WristSmallPill(
                    label = "⚾ 7th Inn",
                    bg = TurfCard,
                    fg = Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "DJ_TRIGGER", "stinger", "seventh_stretch") },
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                WristSmallPill(
                    label = "🎵 Inning Mix",
                    bg = GoldAccent.copy(alpha = 0.26f),
                    fg = GoldAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "DJ_TRIGGER", "stinger", "inning_break_mix") },
                )
                WristSmallPill(
                    label = "■ Fade Out",
                    bg = TurfSurface,
                    fg = StrikeGold,
                    modifier = Modifier.weight(0.9f),
                    onClick = { WearStateStore.dispatchAction(context, "DJ_TRIGGER", "stinger", "stop") },
                )
            }
        }
        item {
            Text(
                text = "Fires Pixel 10 Bluetooth speaker from wrist",
                color = MutedMint,
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Page 7: Paired Pixel 10 Pro XL Bluetooth Mode, Standalone Coach/Umpire Mode & Built-In Watch OTA Auto-Updater
 */
@Composable
private fun WristModeSettingsPage(
    st: WearLiveState,
    ota: WearOtaUiState,
) {
    val context = LocalContext.current
    val listState = rememberScalingLazyListState()

    ScalingLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 26.dp, bottom = 28.dp, start = 14.dp, end = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Text(
                text = "WATCH v${BuildConfig.VERSION_NAME} • OTA",
                color = GoldAccent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        item {
            WristActionButton(
                label = when {
                    ota.installing -> "Installing OTA..."
                    ota.downloading -> "Downloading ${ota.progressPct}%..."
                    ota.checking -> "Checking GitHub..."
                    ota.isUpdateAvailable -> "⬆ Install ${ota.latestTag}"
                    else -> "⬆ Check OTA Update"
                },
                bg = if (ota.isUpdateAvailable) GoldAccent else TurfCard,
                fg = if (ota.isUpdateAvailable) TurfBg else GoldAccent,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (ota.isUpdateAvailable) {
                        WearOtaUpdater.startWatchOtaUpdate(context)
                    } else {
                        WearOtaUpdater.checkForUpdates(context, silent = false)
                    }
                },
            )
        }
        if (!ota.isUpdateAvailable && !ota.downloading && !ota.installing) {
            item {
                WristSmallPill(
                    label = "Force OTA Pull via Phone/Wi-Fi",
                    bg = TurfSurface,
                    fg = MutedMint,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { WearOtaUpdater.startWatchOtaUpdate(context) },
                )
            }
        }
        if (ota.statusMessage.isNotBlank()) {
            item {
                Text(
                    text = ota.statusMessage,
                    color = MutedMint,
                    fontSize = 9.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        item {
            WristActionButton(
                label = if (!st.standaloneMode) "✓ Paired w/ Pixel 10" else "Switch to Phone Sync",
                bg = if (!st.standaloneMode) BallGreen else TurfCard,
                fg = if (!st.standaloneMode) TurfBg else Color.White,
                modifier = Modifier.fillMaxWidth(),
                onClick = { WearStateStore.setStandaloneMode(context, false) },
            )
        }
        item {
            WristActionButton(
                label = if (st.standaloneMode) "✓ Standalone Wrist" else "Use Standalone Mode",
                bg = if (st.standaloneMode) GoldAccent else TurfCard,
                fg = if (st.standaloneMode) TurfBg else Color.White,
                modifier = Modifier.fillMaxWidth(),
                onClick = { WearStateStore.setStandaloneMode(context, true) },
            )
        }
        if (st.pendingOfflineEventsCount > 0) {
            item {
                WristActionButton(
                    label = "⬆ Merge ${st.pendingOfflineEventsCount} Wrist Events to Pixel",
                    bg = BallGreen,
                    fg = TurfBg,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        WearStateStore.buzzTick(context)
                        WearStateStore.flushPendingStandaloneQueueToPhone(context)
                    },
                )
            }
        }
        if (st.standaloneMode) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(50, 75, 85, 95).forEach { lim ->
                        WristSmallPill(
                            label = "${lim}P",
                            bg = if (st.maxPitches == lim) GoldAccent else TurfSurface,
                            fg = if (st.maxPitches == lim) TurfBg else Color.White,
                            modifier = Modifier.weight(1f),
                            onClick = { WearStateStore.setStandaloneMaxPitches(context, lim) },
                        )
                    }
                }
            }
            item {
                WristSmallPill(
                    label = "Reset Standalone Game",
                    bg = OutRed.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { WearStateStore.resetStandaloneGame(context) },
                )
            }
        }
    }
}

/**
 * v22.0.0 Wave 5: Pixel Watch 4 Base-Coach Wrist Glance Card (1B / 3B Coaching Mode)
 * High-contrast coaching-box view showing Outs, Count, Base-Runner notes, Batter Career H2H, Due-Up & Wrist Signs.
 */
@Composable
private fun WristBaseCoachGlancePage(
    st: WearLiveState,
    isCurrentPage: Boolean = false,
) {
    val context = LocalContext.current
    val listState = rememberScalingLazyListState()
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    var coachBox by remember { mutableStateOf("3B") } // "1B" | "3B" | "SIGNS"

    LaunchedEffect(isCurrentPage) {
        if (isCurrentPage) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val signs = listOf(
        "4-Seam In" to "2-Seam Away",
        "Change Low" to "Curve Dirt",
        "Hold 1B" to "Bunt Wheel",
        "Green Light" to "Take 1",
    )

    ScalingLazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent { event ->
                scope.launch { listState.scrollBy(event.verticalScrollPixels) }
                true
            }
            .focusRequester(focusRequester)
            .focusable(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 28.dp, start = 11.dp, end = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("1B" to "1B Box", "3B" to "3B Box", "SIGNS" to "Signs").forEach { (k, lbl) ->
                    val active = coachBox == k
                    WristSmallPill(
                        label = lbl,
                        bg = if (active) GoldAccent else TurfSurface,
                        fg = if (active) TurfBg else Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            WearStateStore.buzzTick(context)
                            coachBox = k
                        },
                    )
                }
            }
        }

        // High-Contrast Outs + Count + Pitcher Count Bar
        item {
            val outBg = when (st.outs) {
                2 -> OutRed
                1 -> StrikeGold
                else -> BallGreen
            }
            val outFg = if (st.outs == 2) Color.White else TurfBg
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(TurfCard)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(outBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${st.outs} OUT${if (st.outs == 1) "" else "S"}",
                        color = outFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Text(
                    text = "${st.balls}-${st.strikes}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${st.pitches}P",
                    color = if (st.pitchLevel == "danger") OutRed else GoldAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        if (coachBox != "SIGNS") {
            // Active Base-Runner Notes for 1B / 3B Coach
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(TurfSurface)
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val r1 = st.runner1Text.ifBlank { if (st.base1) "Occupied" else "—" }
                    val r2 = st.runner2Text.ifBlank { if (st.base2) "Occupied" else "—" }
                    val r3 = st.runner3Text.ifBlank { if (st.base3) "Occupied" else "—" }
                    val ordered = if (coachBox == "1B") {
                        listOf("1B" to r1, "2B" to r2, "3B" to r3)
                    } else {
                        listOf("3B" to r3, "2B" to r2, "1B" to r1)
                    }
                    ordered.forEach { (bLbl, rTxt) ->
                        val onBase = rTxt != "—"
                        Text(
                            text = "$bLbl: $rTxt",
                            color = if (onBase) GoldAccent else MutedMint,
                            fontSize = if (onBase) 11.sp else 9.5.sp,
                            fontWeight = if (onBase) FontWeight.ExtraBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Batter Career H2H + Spray/Shift Cue + Due-Up Strip
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(TurfCard)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = st.batterText,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (st.batterH2hText.isNotBlank()) {
                        Text(
                            text = "H2H: ${st.batterH2hText}",
                            color = BallGreen,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (coachBox == "1B") st.defenseShiftCue else st.batterTendency,
                        color = GoldAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (st.dueUpText.isNotBlank()) {
                        Text(
                            text = st.dueUpText,
                            color = MutedMint,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "SIGN: ${st.activeCoachSign.uppercase()}",
                    color = BallGreen,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            signs.forEach { (leftSign, rightSign) ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        listOf(leftSign, rightSign).forEach { s ->
                            val active = st.activeCoachSign == s
                            WristSmallPill(
                                label = s,
                                bg = if (active) GoldAccent else TurfSurface,
                                fg = if (active) TurfBg else Color.White,
                                modifier = Modifier.weight(1f),
                                onClick = { WearStateStore.selectCoachWristSign(context, s) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * v22.0.0 Wave 5: Pixel Watch 4 Rotary-Crown Play-by-Play Scroller & Tactile Wrist Undo / Redo.
 */
@Composable
private fun WristRotaryPlayLogPage(
    st: WearLiveState,
    isCurrentPage: Boolean = false,
) {
    val context = LocalContext.current
    val listState = rememberScalingLazyListState()
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(isCurrentPage) {
        if (isCurrentPage) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    ScalingLazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent { event ->
                scope.launch { listState.scrollBy(event.verticalScrollPixels) }
                true
            }
            .focusRequester(focusRequester)
            .focusable(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Text(
                text = "CROWN PLAY LOG",
                color = GoldAccent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        // 1-Tap Tactile Wrist Undo + Redo Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                WristActionButton(
                    label = "↶ UNDO",
                    bg = OutRed.copy(alpha = 0.85f),
                    fg = Color.White,
                    modifier = Modifier.weight(1.2f),
                    onClick = { WearStateStore.dispatchAction(context, "UNDO") },
                )
                WristActionButton(
                    label = "↷ REDO",
                    bg = TurfCard,
                    fg = GoldAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { WearStateStore.dispatchAction(context, "REDO") },
                )
            }
        }

        if (st.recentPlays.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(TurfCard)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = st.lastPlay.ifBlank { "No plays logged yet — spin crown as plays stream in." },
                        color = MutedMint,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            st.recentPlays.forEachIndexed { idx, item ->
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (idx == 0) Color(0xFF1F3F2E) else TurfCard)
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.inningBadge,
                            color = GoldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = item.summary,
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WristProMlbTickerPage(st: WearLiveState) {
    val context = LocalContext.current
    val listState = rememberScalingLazyListState()

    ScalingLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 26.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "★ PRO MLB / MiLB",
                    color = GoldAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                WristSmallPill(
                    label = "↻ Sync",
                    bg = TurfCard,
                    fg = GoldAccent,
                    onClick = { WearStateStore.dispatchAction(context, "REFRESH_PRO_SLATE") },
                )
            }
        }

        if (st.proGames.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(TurfCard)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Tap ↻ Sync to pull live Phillies, Pirates, IronPigs & MLB scores from your Pixel.",
                        color = MutedMint,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            st.proGames.forEach { g ->
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (g.isStarred) Color(0xFF1F3F2E) else TurfCard)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${if (g.isStarred) "★ " else ""}${g.awayAbbr} ${g.awayScore} - ${g.homeAbbr} ${g.homeScore}",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = "${g.levelCode} • ${g.statusText}",
                                color = if (g.isLive) BallGreen else GoldAccent,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                        if (g.isLive) {
                            MiniBaseDiamond(b1 = g.base1, b2 = g.base2, b3 = g.base3)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniBaseDiamond(b1: Boolean, b2: Boolean, b3: Boolean) {
    Canvas(modifier = Modifier.size(38.dp)) {
        val w = size.width
        val h = size.height
        val home = Offset(w * 0.5f, h * 0.85f)
        val first = Offset(w * 0.82f, h * 0.5f)
        val second = Offset(w * 0.5f, h * 0.16f)
        val third = Offset(w * 0.18f, h * 0.5f)

        val path = Path().apply {
            moveTo(home.x, home.y)
            lineTo(first.x, first.y)
            lineTo(second.x, second.y)
            lineTo(third.x, third.y)
            close()
        }
        drawPath(path, color = Color.White.copy(alpha = 0.35f), style = Stroke(width = 2f))

        listOf(first to b1, second to b2, third to b3).forEach { (pt, occ) ->
            rotate(45f, pivot = pt) {
                drawRect(
                    color = if (occ) GoldAccent else Color.White.copy(alpha = 0.35f),
                    topLeft = Offset(pt.x - 4.5f, pt.y - 4.5f),
                    size = Size(9f, 9f),
                )
            }
        }
    }
}

@Composable
private fun WristLedRow(label: String, active: Int, total: Int, col: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(text = label, color = MutedMint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        for (i in 1..total) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (i <= active) col else Color.White.copy(alpha = 0.18f)),
            )
        }
    }
}

@Composable
private fun WristActionButton(
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun WristSmallPill(
    label: String,
    modifier: Modifier = Modifier,
    bg: Color = TurfSurface,
    fg: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
