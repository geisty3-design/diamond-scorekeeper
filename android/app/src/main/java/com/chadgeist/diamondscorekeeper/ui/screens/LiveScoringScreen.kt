package com.chadgeist.diamondscorekeeper.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.Typeface
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.domain.BattingOutOfOrderResolution
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import com.chadgeist.diamondscorekeeper.domain.LiveOpponentScoutingCue
import com.chadgeist.diamondscorekeeper.domain.PaPitchDot
import com.chadgeist.diamondscorekeeper.domain.PlayLogEntry
import com.chadgeist.diamondscorekeeper.domain.PlayOutcomeDef
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.RunnerMove
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.DiamondTab
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.AnimatedScoreNumber
import com.chadgeist.diamondscorekeeper.ui.components.AtBatSequenceReplaySheet
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.BullpenWarmupHorizonSheet
import com.chadgeist.diamondscorekeeper.ui.components.CatcherPopTimeQuickSheet
import com.chadgeist.diamondscorekeeper.ui.components.DefensiveShiftCardSheet
import com.chadgeist.diamondscorekeeper.ui.components.DoubleheaderGame2FlipSheet
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.FieldOpsToolkitSheet
import com.chadgeist.diamondscorekeeper.ui.components.HistoricalPlayEditorSheet
import com.chadgeist.diamondscorekeeper.ui.components.JerseyAvatarBadge
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.NfcLineupExchangeSheet
import com.chadgeist.diamondscorekeeper.ui.components.OpponentScoutingCardSheet
import com.chadgeist.diamondscorekeeper.ui.components.PlayerPortraitAvatar
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.RadialStatGauge
import com.chadgeist.diamondscorekeeper.ui.components.Re24AndMandatoryPlaySheet
import com.chadgeist.diamondscorekeeper.ui.components.ScorebookDiscrepancySheet
import com.chadgeist.diamondscorekeeper.ui.components.ScorebugCameraSheet
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.UmpireCrewAndProtestSheet
import com.chadgeist.diamondscorekeeper.ui.components.UmpireZoneReportSheet
import com.chadgeist.diamondscorekeeper.ui.components.rememberHapticTap
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.ClayDirt
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.ProSapphire
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.domain.BroadcastScorebugSkin
import com.chadgeist.diamondscorekeeper.ui.components.Wave4WristbandAndFirstAidSheet
import com.chadgeist.diamondscorekeeper.ui.theme.Turf500
import com.chadgeist.diamondscorekeeper.ui.theme.Turf700
import com.chadgeist.diamondscorekeeper.ui.theme.Turf800
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor
import com.chadgeist.diamondscorekeeper.util.BallparkAudioController
import com.chadgeist.diamondscorekeeper.util.BallparkDjController
import com.chadgeist.diamondscorekeeper.util.GameHandoffManager
import com.chadgeist.diamondscorekeeper.util.GamedayCastPublisher
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter
import com.chadgeist.diamondscorekeeper.util.VideoHighlightReelExtractor
import com.chadgeist.diamondscorekeeper.util.VoiceScoreAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveScoringScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    val game = state.activeGame
    val st = state.activeDerived
    val context = LocalContext.current
    val tap = rememberHapticTap()

    if (game == null || st == null) {
        val recentGame = state.games.firstOrNull { it.status == "live" } ?: state.games.firstOrNull()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BentoCard {
                Text("No Active Game Selected", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Start a new Baseball, Fastpitch Softball, MiLB, or MLB game — or reopen a saved game — to enter the Live & Scorebook workspace.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExpressivePrimaryButton(
                    text = "Set Up New Game",
                    icon = Icons.Rounded.Add,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { vm.selectTab(DiamondTab.NEW_GAME) },
                )
                if (recentGame != null) {
                    OutlinedButton(
                        onClick = { vm.selectGame(recentGame.id, DiamondTab.LIVE) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Open ${recentGame.away.shortName} @ ${recentGame.home.shortName}")
                    }
                }
            }
        }
        return
    }

    // Keep Pixel 10 Pro XL screen awake while actively scoring a live game
    DisposableEffect(st.isOver) {
        val window = (context as? Activity)?.window
        if (!st.isOver) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Bottom Sheet states
    var pendingPlayCode by remember { mutableStateOf<String?>(null) }
    var showInPlayPicker by remember { mutableStateOf(false) }
    var selectedRunnerBase by remember { mutableStateOf<Int?>(null) }
    var subsSheetTab by remember { mutableStateOf<String?>(null) } // null | "defense" | "lineup"
    var initialDefPos by remember { mutableStateOf("P") }
    var showToolsDrawer by remember { mutableStateOf(false) }
    var showOverrideSheet by remember { mutableStateOf(false) }
    var showAbsSheet by remember { mutableStateOf(false) }
    var showReplaySheet by remember { mutableStateOf(false) }
    var showClockViolationSheet by remember { mutableStateOf(false) }
    var showRulesCheckSheet by remember { mutableStateOf(false) }
    var showFieldOpsToolkit by remember { mutableStateOf(false) }
    var fieldOpsInitialTab by remember { mutableStateOf("rules") }
    var showBroadcastCam by remember { mutableStateOf(false) }
    var showCastQrSheet by remember { mutableStateOf(false) }
    var showDjSheet by remember { mutableStateOf(false) }
    var showScoutSheet by remember { mutableStateOf(false) }
    var showSprayOverlay by remember { mutableStateOf(false) }
    var isVoiceListening by remember { mutableStateOf(false) }
    var lastVoiceConfirmBanner by remember { mutableStateOf("") }
    var activeAtBatSequenceEvIdx by remember { mutableStateOf<Int?>(null) }
    var editingPlayEntry by remember { mutableStateOf<PlayLogEntry?>(null) }
    var showUmpireZoneSheet by remember { mutableStateOf(false) }
    var showDefensiveShiftSheet by remember { mutableStateOf(false) }
    var showBullpenHorizonSheet by remember { mutableStateOf(false) }
    var showCatcherPopTimeSheet by remember { mutableStateOf(false) }
    var showOpponentRematchSheet by remember { mutableStateOf(false) }
    var showNfcHandoffSheet by remember { mutableStateOf(false) }
    var showUmpireProtestSheet by remember { mutableStateOf(false) }
    var showBookDiscrepancySheet by remember { mutableStateOf(false) }
    var showRe24AndMandatorySheet by remember { mutableStateOf(false) }
    var re24InitialTab by remember { mutableStateOf("re24") }
    var showDoubleheaderFlipSheet by remember { mutableStateOf(false) }
    var showWave4DugoutSheet by remember { mutableStateOf(false) }
    var wave4DugoutTab by remember { mutableStateOf("wristband") }
    var activeDefensiveAlignment by remember(game.id) { mutableStateOf("STANDARD") }
    var forceSingleColInLandscape by remember { mutableStateOf(false) }
    var liveClockTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(st.isOver, st.firstPitchEpochMs) {
        while (!st.isOver) {
            liveClockTickMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    LaunchedEffect(lastVoiceConfirmBanner) {
        if (lastVoiceConfirmBanner.isNotBlank()) {
            delay(6_500L)
            lastVoiceConfirmBanner = ""
        }
    }

    val timeAndMercyStatus = remember(game, st, liveClockTickMs) {
        ScoreEngine.evaluateTimeLimitAndMercyStatus(game, st, liveClockTickMs)
    }
    val mandatoryCompliance = remember(game, st) {
        ScoreEngine.computeMandatoryPlayCompliance(game, st)
    }

    val djPlaying by BallparkDjController.isPlaying.collectAsState()
    val djTrackLabel by BallparkDjController.nowPlaying.collectAsState()
    val scope = rememberCoroutineScope()

    val opponentCue = remember(st, state.games) {
        ScoreEngine.computeLiveOpponentScoutingCue(st, state.games)
    }
    val h2hSummary = remember(st.currentBatter?.playerId, st.currentPitcher?.playerId, state.games) {
        ScoreEngine.computeCareerHeadToHeadMatchup(st.currentBatter, st.currentPitcher, state.games)
    }

    // Animated FieldCast Replay state (auto-plays latest ball-in-play + tap-any-play scrubber!)
    var activeReplayEntry by remember { mutableStateOf<PlayLogEntry?>(null) }
    var replayTriggerKey by remember { mutableIntStateOf(0) }
    var lastAutoPlayedEvIdx by remember(game.id) { mutableIntStateOf(st.playLog.lastOrNull()?.evIndex ?: -1) }

    LaunchedEffect(st.playLog.size) {
        val newest = st.playLog.lastOrNull()
        if (newest != null && newest.evIndex > lastAutoPlayedEvIdx && newest.playCode.isNotBlank()) {
            lastAutoPlayedEvIdx = newest.evIndex
            activeReplayEntry = newest
            replayTriggerKey += 1
        }
    }

    val linkVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) vm.linkGameVideoToPlays(uri.toString())
    }

    val batterSpray = remember(st.currentBatter?.playerId, state.games, showSprayOverlay) {
        if (showSprayOverlay && st.currentBatter != null) {
            ScoreEngine.collectBatterSprayTendency(st.currentBatter.playerId, state.games)
        } else null
    }

    // Pitch Clock timer state (auto-starts after each pitch/play when Autopilot Pitch Clock is enabled!)
    val anyRunners = st.bases.values.any { it != null }
    val targetClockSec = if (anyRunners) st.rules.pitchClockRunnersSec else st.rules.pitchClockEmptySec
    var pitchClockSec by remember(game.events.size, anyRunners) { mutableIntStateOf(targetClockSec) }
    var clockRunning by remember(game.events.size, state.autopilot.autoStartPitchClock) {
        mutableStateOf(state.autopilot.autoStartPitchClock && st.rules.proRules && game.events.isNotEmpty() && !st.isOver)
    }

    val isProMatchup = remember(game, state.teams) {
        game.mlbGamePk > 0L || state.teams.any { (it.id == game.away.teamId || it.id == game.home.teamId) && it.mlbId > 0 }
    }

    // Smart 1-Tap Play dispatcher: skips modal confirmation on unambiguous plays when Autopilot is ON
    fun triggerPlayCode(code: String, fromQuickMode: Boolean) {
        if (state.autopilot.oneTapRoutinePlays && ScoreEngine.isRoutineOneTapPlay(code, st)) {
            tap()
            val autoEv = ScoreEngine.buildAutoPlayEvent(code, st, fromQuickMode = fromQuickMode)
            vm.pushEvent(
                if (activeDefensiveAlignment.isNotBlank()) autoEv.copy(defensiveAlignment = activeDefensiveAlignment)
                else autoEv
            )
        } else {
            pendingPlayCode = code
        }
    }

    fun startVoiceCapture() {
        BallparkAudioController.listenOnce(
            context = context,
            onListeningState = { isVoiceListening = it },
            onResult = { transcript, action ->
                when (action) {
                    is VoiceScoreAction.Pitch -> {
                        vm.pushEvent(
                            GameEvent(
                                type = "PITCH",
                                call = action.call,
                                pitchType = action.pitchType,
                                velocityMph = action.velocityMph,
                            )
                        )
                        val extra = listOfNotNull(
                            action.pitchType.takeIf { it.isNotBlank() },
                            action.velocityMph.takeIf { it > 0 }?.let { "$it MPH" },
                        ).joinToString(" ")
                        lastVoiceConfirmBanner = "🎙 \"$transcript\" → ${action.label}${if (extra.isNotBlank()) " ($extra)" else ""}"
                    }
                    is VoiceScoreAction.Play -> {
                        val autoEv = ScoreEngine.buildAutoPlayEvent(action.code, st, fromQuickMode = state.scoringMode == "quick")
                        val coords = if (action.zone.isNotBlank()) {
                            ScoreEngine.defaultSprayCoordsForZone(action.zone, action.code in setOf("2B", "3B", "HR"))
                        } else null
                        val finalNotation = action.notation.ifBlank { autoEv.notation }
                        vm.pushEvent(
                            autoEv.copy(
                                location = action.zone.ifBlank { autoEv.location },
                                notation = finalNotation,
                                sprayX = coords?.first,
                                sprayY = coords?.second,
                            )
                        )
                        lastVoiceConfirmBanner = "🎙 \"$transcript\" → Scored $finalNotation"
                    }
                    is VoiceScoreAction.Runner -> {
                        val runnerEv = BallparkAudioController.resolveRunnerVoiceEvent(action, st)
                        if (runnerEv != null) {
                            vm.pushEvent(runnerEv)
                            lastVoiceConfirmBanner = "🎙 \"$transcript\" → ${action.label}"
                        } else {
                            vm.showToast("Heard \"${action.label}\" — no runner currently on base")
                        }
                    }
                    VoiceScoreAction.Undo -> {
                        vm.undo()
                        lastVoiceConfirmBanner = ""
                        vm.showToast("Voice: Undid last event")
                    }
                    VoiceScoreAction.EndHalf -> {
                        vm.pushEvent(GameEvent(type = "END_HALF"))
                        lastVoiceConfirmBanner = "🎙 \"$transcript\" → Ended Half-Inning"
                    }
                    is VoiceScoreAction.Unrecognized -> {
                        vm.showToast("Heard \"${action.raw}\" — try 'Ball', 'Strike swinging', 'Six to three', or 'Runner steals second'")
                    }
                }
            },
            onError = { err -> vm.showToast(err) },
        )
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceCapture() else vm.showToast("Microphone permission is needed for voice scoring")
    }

    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showBroadcastCam = true else vm.showToast("Camera permission is needed for Scorebug Broadcast Cam")
    }

    LaunchedEffect(clockRunning, pitchClockSec) {
        if (clockRunning && pitchClockSec > 0) {
            delay(1000L)
            pitchClockSec -= 1
        } else if (pitchClockSec == 0) {
            clockRunning = false
        }
    }

    val configuration = LocalConfiguration.current
    val isWideLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || configuration.screenWidthDp >= 700
    val useThreePanePressBox = !forceSingleColInLandscape &&
        (state.pressBoxThreePaneEnabled || configuration.screenWidthDp >= 840)
    val useTwoPaneCockpit = isWideLandscape && !forceSingleColInLandscape && !useThreePanePressBox
    var pressBoxBookSide by remember(st.offenseKey) { mutableStateOf(st.offenseKey) }

    val renderAlertBanners: @Composable () -> Unit = {
        // Hands-Free Voice Confirmation Pill with 1-Tap Undo
        if (lastVoiceConfirmBanner.isNotBlank()) {
            Surface(
                shape = CircleShape,
                color = BallEmerald,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = lastVoiceConfirmBanner,
                        style = MaterialTheme.typography.labelLarge,
                        color = Turf950,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    SmallActionPill(
                        text = "Undo",
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        containerColor = Turf950,
                        contentColor = Gold400,
                        onClick = {
                            vm.undo()
                            lastVoiceConfirmBanner = ""
                        },
                    )
                }
            }
        }

        // Phase II Wave 1: Little League Reg IV(i) Mandatory-Play Late-Inning Guardrail Pill
        if (mandatoryCompliance.isWarningWindowActive) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Gold400.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, Gold400, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        re24InitialTab = "mandatory"
                        showRe24AndMandatorySheet = true
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = mandatoryCompliance.headlineBanner,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusCapsule(
                        text = "FIX →",
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                }
            }
        }

        // Live Time-Limit ("No New Inning" / "Drop-Dead") & Mercy Run-Rule Survival / Walk-Off Banner
        if (timeAndMercyStatus.hasAnyBanner) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (timeAndMercyStatus.isNoNewInningReached || timeAndMercyStatus.isDropDeadReached) {
                    OutCrimson.copy(alpha = 0.20f)
                } else {
                    StrikeAmber.copy(alpha = 0.22f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.2.dp,
                        color = if (timeAndMercyStatus.isNoNewInningReached || timeAndMercyStatus.isDropDeadReached) OutCrimson else Gold400,
                        shape = RoundedCornerShape(18.dp),
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (timeAndMercyStatus.hasActiveTimeAlert) {
                        Text(
                            text = timeAndMercyStatus.timeBadgeText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    if (timeAndMercyStatus.hasMercyWatch) {
                        Text(
                            text = timeAndMercyStatus.mercyHeadline,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        // Live Ballpark DJ Floating Now-Playing Pill (1-Tap Box-Entry Fade Out!)
        if (djPlaying) {
            Surface(
                shape = CircleShape,
                color = Gold400,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .clickable { BallparkDjController.fadeOutAndStop() },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "🎵 $djTrackLabel",
                        style = MaterialTheme.typography.labelLarge,
                        color = Turf950,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Fade Out ■",
                        style = MaterialTheme.typography.labelMedium,
                        color = Turf950,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        // 30:00 NFHS / Little League Lightning Delay Safety Clock (Active when triggered)
        if (st.lightningDelayEpochMs > 0L && !st.isOver) {
            LightningDelayBanner(
                delayStartEpochMs = st.lightningDelayEpochMs,
                onNewFlashReset = { vm.triggerLightningDelay(clear = false) },
                onResumePlay = { vm.triggerLightningDelay(clear = true) },
                onOpenSuspendSnapshot = {
                    fieldOpsInitialTab = "delay"
                    showFieldOpsToolkit = true
                },
            )
        }

        // Wave 12.6: Live Opponent Short-Game (Slap / Drag Bunt) Threat Alert Banner
        val shortGameThreat = remember(st.currentBatter?.playerId, game.events.size, state.games.size) {
            FastpitchChampionshipEngine.checkLiveBatterShortGameThreat(
                batter = st.currentBatter,
                activeGame = game,
                allGames = state.games,
            )
        }
        if (shortGameThreat.isThreatActive && !st.isOver) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Gold400.copy(alpha = 0.20f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, Gold400, RoundedCornerShape(18.dp))
                    .clickable { vm.openFastpitchSuiteSheet("slap") },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = shortGameThreat.bannerHeadline,
                        style = MaterialTheme.typography.labelMedium,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusCapsule(
                        text = "5-ZONE →",
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                }
            }
        }

        // Wave 6: Real-Data Pitcher Command / Velocity Drop-Off Early Warning Pill
        val activeScout = st.pitcherScouting
        if (activeScout != null && activeScout.isFatiguing && !st.isOver) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OutCrimson.copy(alpha = 0.18f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, OutCrimson, RoundedCornerShape(18.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "⚠ PITCHER FATIGUE EARLY WARNING",
                            style = MaterialTheme.typography.labelSmall,
                            color = OutCrimson,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = activeScout.fatigueHeadline,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallActionPill(
                            text = "Scout",
                            onClick = { showScoutSheet = true },
                        )
                        SmallActionPill(
                            text = "Bullpen",
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = { showBullpenHorizonSheet = true },
                        )
                    }
                }
            }
        }
    }

    val renderProRulesStrip: @Composable () -> Unit = {
        if (st.rules.proRules && !st.isOver) {
            BentoCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(12.dp),
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val clockUrgent = pitchClockSec <= 5
                    SmallActionPill(
                        text = "${if (clockRunning) "⏸" else "▶"} ${pitchClockSec}s Clock",
                        icon = Icons.Rounded.Timer,
                        containerColor = if (clockUrgent) OutCrimson else ProSapphire,
                        contentColor = Color.White,
                        onClick = { clockRunning = !clockRunning },
                    )
                    SmallActionPill(
                        text = "Reset ${targetClockSec}s",
                        onClick = {
                            clockRunning = false
                            pitchClockSec = targetClockSec
                        },
                    )
                    SmallActionPill(
                        text = "Violation",
                        onClick = { showClockViolationSheet = true },
                    )
                    if (st.rules.disengagementLimit > 0) {
                        SmallActionPill(
                            text = "Disengage ${st.disengagements}/${st.rules.disengagementLimit}",
                            containerColor = if (st.disengagements >= st.rules.disengagementLimit) StrikeAmber else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (st.disengagements >= st.rules.disengagementLimit) Turf950 else MaterialTheme.colorScheme.onSurface,
                            onClick = { vm.pushEvent(GameEvent(type = "DISENGAGEMENT")) },
                        )
                    }
                    if (st.rules.moundVisitLimit > 0) {
                        SmallActionPill(
                            text = "Mound (${st.defense.moundVisitsLeft})",
                            onClick = {
                                vm.pushEvent(
                                    GameEvent(
                                        type = "PRO_EVENT",
                                        action = "MOUND_VISIT",
                                        side = st.defenseKey,
                                    )
                                )
                            },
                        )
                    }
                    if (st.rules.absChallengeLimit > 0) {
                        SmallActionPill(
                            text = "ABS (${st.offense.absChallengesLeft}/${st.defense.absChallengesLeft})",
                            onClick = { showAbsSheet = true },
                        )
                    }
                    if (st.rules.replayChallengeLimit > 0) {
                        SmallActionPill(
                            text = "Replay (${st.offense.replayChallengesLeft}/${st.defense.replayChallengesLeft})",
                            onClick = { showReplaySheet = true },
                        )
                    }
                }
            }
        }
    }

    val renderFieldAndScoringPad: @Composable () -> Unit = {
        if (state.scoringMode == "booth") {
            BoothScoreboardBody(game = game, st = st, vm = vm)
        } else if (state.scoringMode == "clicker" && !st.isOver) {
            SunlightBackstopClickerBody(
                st = st,
                h2hBadgeText = h2hSummary.badgeText,
                canUndo = game.events.isNotEmpty(),
                onPitchCall = { call ->
                    tap()
                    vm.pushEvent(GameEvent(type = "PITCH", call = call))
                },
                onQuickPlay = { code -> triggerPlayCode(code, fromQuickMode = false) },
                onOpenInPlay = { showInPlayPicker = true },
                onUndo = { vm.undo() },
            )
        } else {
            if (opponentCue.hasAnyCue) {
                LiveOpponentScoutingBanner(cue = opponentCue)
            }

            InteractiveFieldDiamondCard(
                st = st,
                showSprayOverlay = showSprayOverlay,
                batterSpray = batterSpray,
                replayEntry = activeReplayEntry,
                replayKey = replayTriggerKey,
                onToggleSprayOverlay = { showSprayOverlay = !showSprayOverlay },
                onTapDefender = { pos ->
                    tap()
                    initialDefPos = pos
                    subsSheetTab = "defense"
                },
                onTapBase = { baseNum ->
                    if (st.bases[baseNum] != null) {
                        tap()
                        selectedRunnerBase = baseNum
                    } else {
                        vm.showToast("${baseNum}B empty — open Dugout Menu > Manual Override to place a runner")
                    }
                },
            )

            if (st.isOver) {
                BentoCard {
                    Text(
                        text = "Game Complete — ${st.endReason}",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Final Score: ${st.away.name} ${st.away.runs}, ${st.home.name} ${st.home.runs}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ExpressivePrimaryButton(
                            text = "Paper Scorebook & PDF",
                            icon = Icons.Rounded.MenuBook,
                            modifier = Modifier.weight(1f),
                            onClick = { vm.selectTab(DiamondTab.SCOREBOOK) },
                        )
                        SmallActionPill(
                            text = "Reopen",
                            icon = Icons.Rounded.Refresh,
                            onClick = { vm.reopenGame(game.id) },
                        )
                    }
                }
            } else if (state.scoringMode == "pitch") {
                PitchByPitchPad(
                    st = st,
                    presetId = game.presetId,
                    oneTapAutopilot = state.autopilot.oneTapRoutinePlays,
                    onToggleOneTap = { vm.updateAutopilotToggle("oneTap", !state.autopilot.oneTapRoutinePlays) },
                    onPitch = { call, zone, pType, mph ->
                        vm.pushEvent(
                            GameEvent(
                                type = "PITCH",
                                call = call,
                                pitchZone = zone,
                                pitchType = pType,
                                velocityMph = mph,
                            )
                        )
                    },
                    onOpenInPlay = { showInPlayPicker = true },
                    onQuickOutcome = { code -> triggerPlayCode(code, fromQuickMode = false) },
                    onRuleEvent = { ev -> vm.pushEvent(ev) },
                )
            } else {
                QuickAtBatPad(
                    st = st,
                    oneTapAutopilot = state.autopilot.oneTapRoutinePlays,
                    onToggleOneTap = { vm.updateAutopilotToggle("oneTap", !state.autopilot.oneTapRoutinePlays) },
                    onSelectOutcome = { code -> triggerPlayCode(code, fromQuickMode = true) },
                )
            }
        }
    }

    val renderPlayByPlayFeed: @Composable () -> Unit = {
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Play-by-Play Feed (${st.playLog.size})", style = MaterialTheme.typography.titleMedium)
                if (game.events.isNotEmpty()) {
                    SmallActionPill(
                        text = "Undo Last",
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        onClick = { vm.undo() },
                    )
                }
            }
            if (st.playLog.isEmpty()) {
                Text(
                    "First pitch ready — tap a pitch or at-bat outcome.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                st.playLog.takeLast(12).asReversed().forEach { entry ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${if (entry.half == "top") "▲" else "▼"}${entry.inning}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = entry.summary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                if (entry.evIndex in game.events.indices && game.events[entry.evIndex].type in setOf("PLAY", "RUNNER_EVENT")) {
                                    SmallActionPill(
                                        text = "✎",
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                        onClick = {
                                            tap()
                                            editingPlayEntry = entry
                                        },
                                    )
                                }
                                if (entry.evIndex in game.events.indices && game.events[entry.evIndex].type in setOf("PLAY", "PITCH")) {
                                    SmallActionPill(
                                        text = "🎯 AB",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        onClick = {
                                            tap()
                                            activeAtBatSequenceEvIdx = entry.evIndex
                                        },
                                    )
                                }
                                if (entry.playCode.isNotBlank()) {
                                    SmallActionPill(
                                        text = "▶",
                                        onClick = {
                                            tap()
                                            activeReplayEntry = entry
                                            replayTriggerKey += 1
                                        },
                                    )
                                }
                                if (entry.videoUri.isNotBlank()) {
                                    SmallActionPill(
                                        text = "🎬 Clip",
                                        containerColor = Gold400,
                                        contentColor = Turf950,
                                        onClick = {
                                            scope.launch {
                                                VideoHighlightReelExtractor.extractSingleClipFile(
                                                    context = context,
                                                    videoUriStr = entry.videoUri,
                                                    startMs = entry.videoStartMs,
                                                    endMs = entry.videoEndMs,
                                                    fileBaseName = "Clip_${entry.playCode}",
                                                ).onSuccess { file ->
                                                    VideoHighlightReelExtractor.shareClipFile(context, file, entry.summary)
                                                }.onFailure {
                                                    VideoHighlightReelExtractor.shareRawUriFallback(context, entry.videoUri, entry.summary)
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
        }
    }

    val renderActionBar: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallActionPill(
                text = "Undo",
                icon = Icons.AutoMirrored.Rounded.Undo,
                enabled = game.events.isNotEmpty(),
                onClick = { vm.undo() },
            )
            SmallActionPill(
                text = "Redo",
                icon = Icons.AutoMirrored.Rounded.Redo,
                enabled = game.redoStack.isNotEmpty(),
                onClick = { vm.redo() },
            )
            if (!st.isOver) {
                SmallActionPill(
                    text = if (isVoiceListening) "Listening" else "Voice",
                    icon = Icons.Rounded.Mic,
                    containerColor = if (isVoiceListening) OutCrimson else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (isVoiceListening) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startVoiceCapture()
                        } else {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                )
            }
            SmallActionPill(
                text = "Subs",
                icon = Icons.Rounded.SwapHoriz,
                onClick = {
                    initialDefPos = "P"
                    subsSheetTab = "defense"
                },
            )
            SmallActionPill(
                text = "Cam",
                icon = Icons.Rounded.Videocam,
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        showBroadcastCam = true
                    } else {
                        camPermLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
            )
            SmallActionPill(
                text = "Dugout Menu",
                icon = Icons.Rounded.MoreHoriz,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = { showToolsDrawer = true },
            )
            SmallActionPill(
                text = "🎙 Q&A",
                onClick = { vm.openWave10StudioSheet("voice") },
            )
            SmallActionPill(
                text = if (game.sport == "softball") "🥎 FP Lab" else "📘 IQ & Affidavit",
                onClick = {
                    if (game.sport == "softball") vm.openFastpitchSuiteSheet("dpflex")
                    else vm.openEpoch2Sheet("tourney")
                },
            )
            if (isWideLandscape) {
                SmallActionPill(
                    text = if (useTwoPaneCockpit) "1-Col" else "2-Pane Cockpit",
                    onClick = { forceSingleColInLandscape = !forceSingleColInLandscape },
                )
            }
        }
    }

    if (useThreePanePressBox) {
        // =====================================================================
        // v28.0.0 MAJOR WAVE 5: 3-PANE TABLET, CHROMEBOOK & FOLDABLE PRESS-BOX MASTER DESK
        // Pane 1: Lineups, Bullpen & Pitch Smart Rest
        // Pane 2: Live Scoreboard + Interactive Field & Pitch/Outcome Pad
        // Pane 3: Live Traditional Paper Scorebook Grid & Play-by-Play Ticker
        // =====================================================================
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // PANE 1: LINEUPS & BULLPEN
            Column(
                modifier = Modifier
                    .weight(0.76f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BentoCard(contentPadding = PaddingValues(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "PRESS-BOX DESK",
                            style = MaterialTheme.typography.labelMedium,
                            color = Gold400,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (state.pressBoxThreePaneEnabled) {
                            SmallActionPill(
                                text = "Exit 3-Pane",
                                onClick = { vm.togglePressBoxThreePaneDesk(false) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SmallActionPill(
                            text = "Bullpen",
                            containerColor = Gold400,
                            contentColor = Turf950,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                initialDefPos = "P"
                                subsSheetTab = "defense"
                            },
                        )
                        SmallActionPill(
                            text = "Subs",
                            modifier = Modifier.weight(1f),
                            onClick = { subsSheetTab = "lineup" },
                        )
                    }
                }

                // Active Pitching & Pitch Smart Gauge
                if (state.scoringMode !in setOf("booth", "clicker") || st.isOver) {
                    MatchupCard(
                        st = st,
                        pitchRules = state.pitchRules,
                        h2hBadgeText = h2hSummary.badgeText,
                        onOpenBullpen = {
                            initialDefPos = "P"
                            subsSheetTab = "defense"
                        },
                        onOpenPinchHitter = { subsSheetTab = "lineup" },
                        onOpenDugoutScout = { showScoutSheet = true },
                        onLockPitchThreshold = { pid, locked ->
                            vm.pushEvent(GameEvent(type = "FINISH_BATTER_LOCK", pitcherId = pid, lockedCount = locked))
                        },
                    )
                }

                // Live Offense Batting Order Card
                BentoCard(contentPadding = PaddingValues(10.dp)) {
                    Text(
                        text = "${st.offense.shortName} BATTING ORDER",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    st.offense.lineup.forEachIndexed { idx, slot ->
                        val isAtBat = idx == st.offense.batterIdx && !st.isOver
                        val bs = st.offense.batterStats[slot.playerId]
                        TonalListTile(
                            onClick = { subsSheetTab = "lineup" },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${if (isAtBat) "▶ " else ""}${idx + 1}. #${slot.number} ${slot.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isAtBat) Gold400 else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isAtBat) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (bs != null && bs.pa > 0) "${bs.h}-${bs.ab}" else slot.startPos.ifBlank { slot.primaryPos },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(84.dp))
            }

            // PANE 2: INTERACTIVE FIELD & PITCH/PLAY PAD
            Column(
                modifier = Modifier
                    .weight(1.14f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiveScoreboardCard(
                    st = st,
                    liveCastActive = state.liveCastEnabled,
                    onStampFirstPitch = { vm.stampFirstPitch(reset = false) },
                    onOpenPlateAndClock = {
                        fieldOpsInitialTab = "plate"
                        showFieldOpsToolkit = true
                    },
                    onOpenCastQr = { showCastQrSheet = true },
                )
                SegmentedPillRow(
                    options = listOf(
                        "pitch" to "Pitch",
                        "quick" to "Quick",
                        "clicker" to "Click",
                        "booth" to "Booth",
                    ),
                    selected = state.scoringMode,
                    onSelect = { vm.setScoringMode(it) },
                )
                renderActionBar()
                renderAlertBanners()
                renderProRulesStrip()
                renderFieldAndScoringPad()
                Spacer(Modifier.height(84.dp))
            }

            // PANE 3: LIVE TRADITIONAL PAPER SCOREBOOK GRID & PLAY LOG
            Column(
                modifier = Modifier
                    .weight(1.10f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SegmentedPillRow(
                    options = listOf(
                        "away" to "${st.away.shortName} Book (${st.away.runs}R)",
                        "home" to "${st.home.shortName} Book (${st.home.runs}R)",
                    ),
                    selected = pressBoxBookSide,
                    onSelect = { pressBoxBookSide = it },
                )
                val bookSide = if (pressBoxBookSide == "away") st.away else st.home
                PaperScorebookGridCard(st = st, side = bookSide)
                renderPlayByPlayFeed()
                Spacer(Modifier.height(84.dp))
            }
        }
    } else if (useTwoPaneCockpit) {
        // =====================================================================
        // v22.0.0 WAVE 5: TWO-PANE LANDSCAPE / TABLET PRESS-BOX COCKPIT CONSOLE
        // Left: Interactive Field Diamond + Pitch/Outcome Pad
        // Right: Live Scoreboard + Matchup + Box Score + Pitch Tunnel + Play Log
        // =====================================================================
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1.06f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SegmentedPillRow(
                            options = listOf(
                                "live" to "⚾ Live",
                                "book" to "📖 Book",
                            ),
                            selected = "live",
                            onSelect = { mode ->
                                if (mode == "book") vm.selectTab(DiamondTab.SCOREBOOK)
                            },
                        )
                    }
                    Box(modifier = Modifier.weight(1.5f)) {
                        SegmentedPillRow(
                            options = listOf(
                                "pitch" to "Pitch",
                                "quick" to "Quick",
                                "clicker" to "Click",
                                "booth" to "Booth",
                            ),
                            selected = state.scoringMode,
                            onSelect = { vm.setScoringMode(it) },
                        )
                    }
                }

                renderActionBar()
                renderAlertBanners()
                renderProRulesStrip()
                renderFieldAndScoringPad()
                Spacer(Modifier.height(84.dp))
            }

            Column(
                modifier = Modifier
                    .weight(0.94f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiveScoreboardCard(
                    st = st,
                    liveCastActive = state.liveCastEnabled,
                    onStampFirstPitch = { vm.stampFirstPitch(reset = false) },
                    onOpenPlateAndClock = {
                        fieldOpsInitialTab = "plate"
                        showFieldOpsToolkit = true
                    },
                    onOpenCastQr = { showCastQrSheet = true },
                )

                if (state.scoringMode !in setOf("booth", "clicker") || st.isOver) {
                    MatchupCard(
                        st = st,
                        pitchRules = state.pitchRules,
                        h2hBadgeText = h2hSummary.badgeText,
                        onOpenBullpen = {
                            initialDefPos = "P"
                            subsSheetTab = "defense"
                        },
                        onOpenPinchHitter = {
                            subsSheetTab = "lineup"
                        },
                        onOpenDugoutScout = {
                            showScoutSheet = true
                        },
                        onLockPitchThreshold = { pid, locked ->
                            vm.pushEvent(GameEvent(type = "FINISH_BATTER_LOCK", pitcherId = pid, lockedCount = locked))
                        },
                    )
                }

                PressBoxMiniBoxAndTunnelCard(st = st)
                renderPlayByPlayFeed()
                Spacer(Modifier.height(84.dp))
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 0. Unified Live & Scorebook Workspace Switcher
            SegmentedPillRow(
                options = listOf(
                    "live" to "⚾ Live Scorepad",
                    "book" to "📖 Book & Recap",
                ),
                selected = "live",
                onSelect = { mode ->
                    if (mode == "book") vm.selectTab(DiamondTab.SCOREBOOK)
                },
            )

            // 1. Scoring Mode Switcher
            SegmentedPillRow(
                options = listOf(
                    "pitch" to "Pitch",
                    "quick" to "Quick",
                    "clicker" to "Clicker",
                    "booth" to "Booth",
                ),
                selected = state.scoringMode,
                onSelect = { vm.setScoringMode(it) },
            )

            // 2. Clean 6-Essential Action Bar
            renderActionBar()

            renderAlertBanners()

            // 3. Broadcast Stadium Scoreboard Strip
            LiveScoreboardCard(
                st = st,
                liveCastActive = state.liveCastEnabled,
                onStampFirstPitch = { vm.stampFirstPitch(reset = false) },
                onOpenPlateAndClock = {
                    fieldOpsInitialTab = "plate"
                    showFieldOpsToolkit = true
                },
                onOpenCastQr = { showCastQrSheet = true },
            )

            // 4. Pro MLB / MiLB Rules Bar
            renderProRulesStrip()

            // 5. Mode-specific Main Body
            if (state.scoringMode !in setOf("booth") && !(state.scoringMode == "clicker" && !st.isOver)) {
                MatchupCard(
                    st = st,
                    pitchRules = state.pitchRules,
                    h2hBadgeText = h2hSummary.badgeText,
                    onOpenBullpen = {
                        initialDefPos = "P"
                        subsSheetTab = "defense"
                    },
                    onOpenPinchHitter = {
                        subsSheetTab = "lineup"
                    },
                    onOpenDugoutScout = {
                        showScoutSheet = true
                    },
                    onLockPitchThreshold = { pid, locked ->
                        vm.pushEvent(GameEvent(type = "FINISH_BATTER_LOCK", pitcherId = pid, lockedCount = locked))
                    },
                )
            }
            renderFieldAndScoringPad()

            // 6. Recent Play-by-Play Log
            renderPlayByPlayFeed()

            Spacer(Modifier.height(86.dp))
        }
    }

    // =========================================================================
    // PRO BOTTOM SHEETS (ZERO CENTER-SCREEN POPUP CLUTTER)
    // =========================================================================

    if (showToolsDrawer) {
        LiveGameToolsSheet(
            game = game,
            st = st,
            state = state,
            isProMatchup = isProMatchup,
            onDismiss = { showToolsDrawer = false },
            onOpenShift = {
                showToolsDrawer = false
                showDefensiveShiftSheet = true
            },
            onOpenRe24Matrix = {
                showToolsDrawer = false
                re24InitialTab = "re24"
                showRe24AndMandatorySheet = true
            },
            onOpenMandatoryPlay = {
                showToolsDrawer = false
                re24InitialTab = "mandatory"
                showRe24AndMandatorySheet = true
            },
            onOpenDoubleheaderFlip = {
                showToolsDrawer = false
                showDoubleheaderFlipSheet = true
            },
            onOpenWristbandCallPad = {
                showToolsDrawer = false
                wave4DugoutTab = "wristband"
                showWave4DugoutSheet = true
            },
            onOpenFirstAidVault = {
                showToolsDrawer = false
                wave4DugoutTab = "firstaid"
                showWave4DugoutSheet = true
            },
            onOpenBullpen = {
                showToolsDrawer = false
                showBullpenHorizonSheet = true
            },
            onOpenCatcherPopTime = {
                showToolsDrawer = false
                showCatcherPopTimeSheet = true
            },
            onOpenRematchCard = {
                showToolsDrawer = false
                showOpponentRematchSheet = true
            },
            onOpenBroadcastCam = {
                showToolsDrawer = false
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    showBroadcastCam = true
                } else {
                    camPermLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onOpenCastQr = {
                showToolsDrawer = false
                showCastQrSheet = true
            },
            onOpenDj = {
                showToolsDrawer = false
                showDjSheet = true
            },
            onOpenScout = {
                showToolsDrawer = false
                showScoutSheet = true
            },
            onOpenPlateToolkit = {
                showToolsDrawer = false
                fieldOpsInitialTab = "plate"
                showFieldOpsToolkit = true
            },
            onOpenRulesToolkit = {
                showToolsDrawer = false
                fieldOpsInitialTab = "rules"
                showFieldOpsToolkit = true
            },
            onOpenUmpireZone = {
                showToolsDrawer = false
                showUmpireZoneSheet = true
            },
            onOpenUmpireCrewAndProtest = {
                showToolsDrawer = false
                showUmpireProtestSheet = true
            },
            onOpenBookDiscrepancy = {
                showToolsDrawer = false
                showBookDiscrepancySheet = true
            },
            onOpenNfcHandoff = {
                showToolsDrawer = false
                showNfcHandoffSheet = true
            },
            onShareHandoff = {
                showToolsDrawer = false
                val awayTm = state.teams.find { it.id == game.away.teamId }
                val homeTm = state.teams.find { it.id == game.home.teamId }
                GameHandoffManager.exportAndShareHandoffPacket(context, game, awayTm, homeTm)
                    .onFailure { vm.showToast("Handoff error: ${it.message}") }
            },
            onStampOrResetClock = {
                showToolsDrawer = false
                vm.stampFirstPitch(reset = st.firstPitchEpochMs > 0L)
            },
            onStampWeather = {
                showToolsDrawer = false
                vm.stampWeatherOnActiveGame()
            },
            onToggleLightningDelay = {
                showToolsDrawer = false
                vm.triggerLightningDelay(clear = st.lightningDelayEpochMs > 0L)
            },
            onLinkGameVideo = {
                showToolsDrawer = false
                linkVideoLauncher.launch("video/*")
            },
            onSyncMlbFeed = {
                showToolsDrawer = false
                vm.syncLiveMlbPlayByPlay()
            },
            onTogglePa = { vm.togglePaAnnouncer() },
            onToggleBatterySaver = { vm.toggleBatterySaverMode() },
            onTogglePressBoxThreePane = {
                showToolsDrawer = false
                vm.togglePressBoxThreePaneDesk()
            },
            onFairPlayRotate = {
                showToolsDrawer = false
                vm.autoRotateCurrentDefense()
            },
            onOpenScorebook = {
                showToolsDrawer = false
                vm.selectTab(DiamondTab.SCOREBOOK)
            },
            onExportUmpireCard = {
                showToolsDrawer = false
                PdfScorebookExporter.generateAndShareLineupCardPdf(context, game, st.offenseKey)
                    .onFailure { vm.showToast("Lineup PDF error: ${it.message}") }
            },
            onOpenRulesCheck = {
                showToolsDrawer = false
                showRulesCheckSheet = true
            },
            onOpenOverride = {
                showToolsDrawer = false
                showOverrideSheet = true
            },
            onEndHalf = {
                showToolsDrawer = false
                vm.pushEvent(GameEvent(type = "END_HALF"))
            },
            onEndOrReopenGame = {
                showToolsDrawer = false
                if (!st.isOver) vm.markGameFinal("Final") else vm.reopenGame(game.id)
            },
        )
    }

    if (showBroadcastCam) {
        val taggedCount = remember(game.events) { game.events.count { it.videoUri.isNotBlank() } }
        val gameBookmarks = remember(state.highlightBookmarks, game.id) {
            state.highlightBookmarks.filter { it.gameId == game.id }
        }
        ScorebugCameraSheet(
            st = st,
            gameId = game.id,
            broadcastSkin = state.broadcastScorebugSkin,
            onSelectBroadcastSkin = { vm.setBroadcastScorebugSkin(it) },
            bookmarks = gameBookmarks,
            onAddBookmark = { vm.saveHighlightBookmark(it) },
            onDismiss = { showBroadcastCam = false },
            onQuickPitch = { call -> vm.pushEvent(GameEvent(type = "PITCH", call = call)) },
            onQuickPlay = { code -> triggerPlayCode(code, fromQuickMode = true) },
            onRecordingSessionChanged = { uri, startMs -> vm.updateActiveRecordingSession(uri, startMs) },
            taggedClipsCount = taggedCount,
            onToast = { vm.showToast(it) },
        )
    }

    if (showWave4DugoutSheet) {
        val activeDefTeamId = (if (st.defenseKey == "away") game.away.teamId else game.home.teamId).orEmpty()
        Wave4WristbandAndFirstAidSheet(
            teams = state.teams,
            initialTeamId = activeDefTeamId,
            initialTab = wave4DugoutTab,
            firstAidLogs = state.privateFirstAidLogs,
            onSaveFirstAid = { vm.savePrivateFirstAidLog(it) },
            onMarkFirstAidCleared = { id, dt -> vm.markPrivateFirstAidCleared(id, dt) },
            onDeleteFirstAid = { vm.deletePrivateFirstAidLog(it) },
            onToast = { vm.showToast(it) },
            onDismiss = { showWave4DugoutSheet = false },
        )
    }

    if (showCastQrSheet) {
        LiveGamedayCastSheet(
            game = game,
            st = st,
            liveCastEnabled = state.liveCastEnabled,
            broadcastSkin = state.broadcastScorebugSkin,
            onSelectBroadcastSkin = { vm.setBroadcastScorebugSkin(it) },
            coPilotHostCode = state.coPilotHostCode,
            coPilotStatusNote = state.coPilotLastSyncNote,
            localTvServerPort = state.localTvServerPort,
            localTvServerUrls = state.localTvServerUrls,
            onToggleLiveCast = { vm.toggleLiveCast() },
            onStartCoPilotHost = { vm.startHostingCoPilot() },
            onStopCoPilotHost = { vm.stopHostingCoPilot() },
            onToggleLocalTvServer = { vm.toggleLocalStadiumTvServer() },
            onDismiss = { showCastQrSheet = false },
            onToast = { vm.showToast(it) },
        )
    }

    if (showDjSheet) {
        BallparkDjSheet(
            st = st,
            autoWalkupEnabled = state.djAutoWalkupEnabled,
            walkupFadeIntoPaEnabled = state.walkupFadeIntoPaEnabled,
            inningBreakEnabled = state.inningBreakMusicEnabled,
            onToggleAutoWalkup = { vm.toggleDjAutoWalkup() },
            onToggleWalkupFadeIntoPa = { vm.toggleWalkupFadeIntoPa() },
            onToggleInningBreak = { vm.toggleInningBreakMusic() },
            onAttachBatterWalkupUri = { uriStr -> vm.assignActiveBatterCustomWalkup(uriStr) },
            onDismiss = { showDjSheet = false },
        )
    }

    if (showDefensiveShiftSheet) {
        DefensiveShiftCardSheet(
            st = st,
            allGames = state.games,
            activeAlignmentCode = activeDefensiveAlignment,
            onSelectActiveAlignment = { activeDefensiveAlignment = it },
            onDismiss = { showDefensiveShiftSheet = false },
        )
    }

    if (showRe24AndMandatorySheet) {
        Re24AndMandatoryPlaySheet(
            game = game,
            st = st,
            allGames = state.games,
            initialTab = re24InitialTab,
            onAutoSubMandatoryPlayers = { sideKey, nextDef ->
                showRe24AndMandatorySheet = false
                vm.pushEvent(GameEvent(type = "DEF_SUB", side = sideKey, defenseMap = nextDef, note = "Reg IV(i) Mandatory-Play Rotation"))
            },
            onDismiss = { showRe24AndMandatorySheet = false },
        )
    }

    if (showDoubleheaderFlipSheet) {
        DoubleheaderGame2FlipSheet(
            game1 = game,
            pitchRules = state.pitchRules,
            onLaunchGame2 = { game2 ->
                showDoubleheaderFlipSheet = false
                vm.launchDoubleheaderGame2(game2)
            },
            onDismiss = { showDoubleheaderFlipSheet = false },
        )
    }

    if (showBullpenHorizonSheet) {
        BullpenWarmupHorizonSheet(
            game = game,
            st = st,
            teams = state.teams,
            allGames = state.games,
            pitchRules = state.pitchRules,
            onSendPitcherToMound = { sideKey, pid, pName ->
                val targetSide = if (sideKey == "away") st.away else st.home
                val nextDef = targetSide.defense.toMutableMap().apply { put("P", pid) }
                showBullpenHorizonSheet = false
                vm.pushEvent(GameEvent(type = "DEF_SUB", side = sideKey, defenseMap = nextDef, note = "Bullpen -> $pName"))
            },
            onDismiss = { showBullpenHorizonSheet = false },
        )
    }

    if (showCatcherPopTimeSheet) {
        val defTeamId = (if (st.defenseKey == "away") game.away.teamId else game.home.teamId).orEmpty()
        val activeCatcherId = st.defense.defense["C"].orEmpty()
        val activePitcherId = st.defense.defense["P"].orEmpty()
        CatcherPopTimeQuickSheet(
            teams = state.teams,
            initialTeamId = defTeamId,
            initialCatcherId = activeCatcherId,
            initialPitcherId = activePitcherId,
            onRecordPlayerPopTime = { tmId, plId, sec -> vm.recordPlayerPopTime(tmId, plId, sec) },
            onRecordPlayerSlideStep = { tmId, plId, sec -> vm.recordPlayerSlideStepTime(tmId, plId, sec) },
            onDismiss = { showCatcherPopTimeSheet = false },
        )
    }

    if (showNfcHandoffSheet) {
        val awayTm = state.teams.find { it.id == game.away.teamId }
        val homeTm = state.teams.find { it.id == game.home.teamId }
        NfcLineupExchangeSheet(
            title = "NFC / QR Live Scorekeeper Handoff",
            outboundHandoffGame = game,
            awayTeamForHandoff = awayTm,
            homeTeamForHandoff = homeTm,
            allowTargetSidePick = false,
            onHandoffReceived = { rawJson -> vm.importOrMergeGameHandoff(rawJson) },
            onToast = { vm.showToast(it) },
            onDismiss = { showNfcHandoffSheet = false },
        )
    }

    if (showOpponentRematchSheet) {
        val oppTeamId = (if (st.offenseKey == "away") game.away.teamId else game.home.teamId).orEmpty()
        OpponentScoutingCardSheet(
            teams = state.teams,
            allGames = state.games,
            favoriteMlbIds = state.favoriteMlbIds,
            initialTeamId = oppTeamId,
            onToast = { vm.showToast(it) },
            onDismiss = { showOpponentRematchSheet = false },
        )
    }

    activeAtBatSequenceEvIdx?.let { evIdx ->
        val seq = remember(game, evIdx) { ScoreEngine.extractAtBatSequenceForPlay(game, evIdx) }
        if (seq != null) {
            AtBatSequenceReplaySheet(
                sequence = seq,
                onToast = { vm.showToast(it) },
                onDismiss = { activeAtBatSequenceEvIdx = null },
            )
        } else {
            activeAtBatSequenceEvIdx = null
        }
    }

    if (showScoutSheet) {
        DugoutScoutSheet(
            st = st,
            allGames = state.games,
            onOpenRematchCard = {
                showScoutSheet = false
                showOpponentRematchSheet = true
            },
            onOpenShiftCard = {
                showScoutSheet = false
                showDefensiveShiftSheet = true
            },
            onDismiss = { showScoutSheet = false },
        )
    }

    if (showInPlayPicker) {
        InPlayOutcomePickerSheet(
            st = st,
            onDismiss = { showInPlayPicker = false },
            onPick = { code ->
                showInPlayPicker = false
                triggerPlayCode(code, fromQuickMode = false)
            },
        )
    }

    pendingPlayCode?.let { code ->
        PlayConfirmationSheet(
            code = code,
            st = st,
            fromQuickMode = state.scoringMode == "quick",
            initialAlignment = activeDefensiveAlignment,
            onAlignmentChanged = { activeDefensiveAlignment = it },
            onDismiss = { pendingPlayCode = null },
            onConfirm = { ev ->
                pendingPlayCode = null
                vm.pushEvent(ev)
            },
        )
    }

    selectedRunnerBase?.let { baseNum ->
        RunnerActionSheet(
            game = game,
            baseNum = baseNum,
            st = st,
            onDismiss = { selectedRunnerBase = null },
            onDispatch = { ev ->
                selectedRunnerBase = null
                vm.pushEvent(ev)
            },
        )
    }

    subsSheetTab?.let { activeSubTab ->
        SubstitutionsSheet(
            game = game,
            st = st,
            initialTab = activeSubTab,
            initialDefPos = initialDefPos,
            onOpenBullpenWarmup = {
                subsSheetTab = null
                showBullpenHorizonSheet = true
            },
            onDismiss = { subsSheetTab = null },
            onApplyDefense = { side, defMap, note ->
                subsSheetTab = null
                vm.pushEvent(GameEvent(type = "DEF_SUB", side = side, defenseMap = defMap, note = note))
            },
            onApplyLineup = { ev ->
                subsSheetTab = null
                vm.pushEvent(ev)
            },
        )
    }

    if (showOverrideSheet) {
        ManualOverrideSheet(
            st = st,
            onDismiss = { showOverrideSheet = false },
            onApply = { ev ->
                showOverrideSheet = false
                vm.pushEvent(ev)
            },
        )
    }

    if (showAbsSheet) {
        AbsChallengeSheet(
            st = st,
            hasPriorPitch = game.events.any { it.type == "PITCH" },
            onDismiss = { showAbsSheet = false },
            onOverturnFlipPitch = { side ->
                showAbsSheet = false
                vm.flipLastPitchForAbs(side)
            },
            onRecordResult = { side, overturned ->
                showAbsSheet = false
                vm.pushEvent(GameEvent(type = "PRO_EVENT", action = "ABS_CHALLENGE", side = side, overturned = overturned))
            },
        )
    }

    if (showReplaySheet) {
        ReplayChallengeSheet(
            st = st,
            onDismiss = { showReplaySheet = false },
            onRecord = { side, overturned ->
                showReplaySheet = false
                vm.pushEvent(GameEvent(type = "PRO_EVENT", action = "REPLAY_CHALLENGE", side = side, overturned = overturned))
            },
        )
    }

    if (showClockViolationSheet) {
        ProBottomSheet(
            title = "Pitch Clock Violation",
            subtitle = "Award an automatic Ball (Pitcher violation) or automatic Strike (Batter violation).",
            onDismiss = { showClockViolationSheet = false },
        ) {
            ExpressivePrimaryButton(
                text = "Pitcher Violation (+1 Automatic Ball)",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    showClockViolationSheet = false
                    vm.pushEvent(GameEvent(type = "PRO_EVENT", action = "PITCH_CLOCK_VIOLATION", violator = "pitcher"))
                },
            )
            OutlinedButton(
                onClick = {
                    showClockViolationSheet = false
                    vm.pushEvent(GameEvent(type = "PRO_EVENT", action = "PITCH_CLOCK_VIOLATION", violator = "batter"))
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Batter Violation (+1 Automatic Strike)", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showRulesCheckSheet) {
        SituationalRulesQuickCheckSheet(
            st = st,
            onEnforceBooAppeal = { res ->
                showRulesCheckSheet = false
                if (res.recordProperBatterOut) {
                    val newOuts = st.outs + 1
                    if (newOuts >= 3) {
                        vm.pushEvent(
                            GameEvent(
                                type = "OVERRIDE",
                                overrideBatterIdx = res.nextProperSlotIdx,
                                note = "OBR 6.03(b) BOO Out",
                            )
                        )
                        vm.pushEvent(GameEvent(type = "END_HALF", note = "3rd Out via OBR 6.03(b) Batting Out of Order"))
                    } else {
                        vm.pushEvent(
                            GameEvent(
                                type = "OVERRIDE",
                                overrideBalls = 0,
                                overrideStrikes = 0,
                                overrideOuts = newOuts,
                                overrideBatterIdx = res.nextProperSlotIdx,
                                note = "OBR 6.03(b): ${res.properBatterLabel} Out",
                            )
                        )
                    }
                } else {
                    vm.pushEvent(
                        GameEvent(
                            type = "OVERRIDE",
                            overrideBatterIdx = res.nextProperSlotIdx,
                            note = "OBR 6.03(b): Next ${res.nextProperBatterLabel}",
                        )
                    )
                }
                vm.showToast(res.rulingHeadline)
            },
            onDispatchRuleEvent = { ev ->
                showRulesCheckSheet = false
                vm.pushEvent(ev)
            },
            onDismiss = { showRulesCheckSheet = false },
        )
    }

    editingPlayEntry?.let { entry ->
        val rawEv = game.events.getOrNull(entry.evIndex)
        if (rawEv != null) {
            HistoricalPlayEditorSheet(
                evIndex = entry.evIndex,
                originalSummary = entry.summary,
                event = rawEv,
                onApplyEdit = { newCode, newNotation, newLoc, newNote, awardRbi, newCq, newSg, newH2f ->
                    vm.editHistoricalPlayEvent(
                        evIndex = entry.evIndex,
                        newCode = newCode,
                        newNotation = newNotation,
                        newLocation = newLoc,
                        newNote = newNote,
                        awardRbi = awardRbi,
                        newContactQuality = newCq,
                        newShortGameStyle = newSg,
                        newHomeToFirstSec = newH2f,
                    )
                    editingPlayEntry = null
                },
                onDismiss = { editingPlayEntry = null },
            )
        } else {
            editingPlayEntry = null
        }
    }

    if (showUmpireZoneSheet) {
        UmpireZoneReportSheet(
            game = game,
            onDismiss = { showUmpireZoneSheet = false },
        )
    }

    if (showUmpireProtestSheet) {
        UmpireCrewAndProtestSheet(
            game = game,
            st = st,
            onSaveUmpireCrew = { plate, bases -> vm.updateActiveGameUmpireCrew(plate, bases) },
            onLogUmpireExpense = { entry -> vm.saveTeamExpense(entry) },
            onStampProtestEvent = { ev ->
                showUmpireProtestSheet = false
                vm.pushEvent(ev)
                vm.showToast("Stamped Official OBR 7.04 Protest in play log!")
            },
            onToast = { vm.showToast(it) },
            onDismiss = { showUmpireProtestSheet = false },
        )
    }

    if (showBookDiscrepancySheet) {
        ScorebookDiscrepancySheet(
            game = game,
            st = st,
            onToast = { vm.showToast(it) },
            onDismiss = { showBookDiscrepancySheet = false },
        )
    }

    if (showFieldOpsToolkit) {
        FieldOpsToolkitSheet(
            initialTab = fieldOpsInitialTab,
            currentNoNewInningMin = st.rules.noNewInningMin,
            currentDropDeadMin = st.rules.dropDeadMin,
            firstPitchEpochMs = st.firstPitchEpochMs,
            activeGame = game,
            activeDerived = st,
            onTriggerGameLightningDelay = { clear -> vm.triggerLightningDelay(clear = clear) },
            onApplyTimeLimitsAndStamp = { nniMin, dropMin, restamp ->
                vm.updateActiveGameTimeLimits(nniMin, dropMin, restamp)
                showFieldOpsToolkit = false
            },
            onDismiss = { showFieldOpsToolkit = false },
        )
    }
}

@Composable
private fun SunlightBackstopClickerBody(
    st: DerivedGameState,
    h2hBadgeText: String,
    canUndo: Boolean,
    onPitchCall: (String) -> Unit,
    onQuickPlay: (String) -> Unit,
    onOpenInPlay: () -> Unit,
    onUndo: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.Black,
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, Gold400, RoundedCornerShape(26.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusCapsule(
                    text = "☀️ SUNLIGHT / ONE-HAND CLICKER",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                if (canUndo) {
                    SmallActionPill(
                        text = "UNDO",
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        containerColor = Color.White.copy(alpha = 0.20f),
                        contentColor = Color.White,
                        onClick = onUndo,
                    )
                }
            }

            // Giant Umpire Indicator Count Display
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("BALL", style = MaterialTheme.typography.labelMedium, color = BallEmerald, fontWeight = FontWeight.ExtraBold)
                    Text("${st.balls}", fontSize = 46.sp, color = BallEmerald, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("STRIKE", style = MaterialTheme.typography.labelMedium, color = Gold400, fontWeight = FontWeight.ExtraBold)
                    Text("${st.strikes}", fontSize = 46.sp, color = Gold400, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("OUT", style = MaterialTheme.typography.labelMedium, color = OutCrimson, fontWeight = FontWeight.ExtraBold)
                    Text("${st.outs}", fontSize = 46.sp, color = OutCrimson, fontWeight = FontWeight.Black)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "AB: #${st.currentBatter?.number ?: "—"} ${st.currentBatter?.name ?: "Batter"}  •  P: ${st.currentPitcher?.name ?: "Pitcher"} (${st.currentPitcherStats?.pitches ?: 0}P)",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (h2hBadgeText.isNotBlank()) {
                    Text(h2hBadgeText, style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.Bold)
                }
            }

            // Giant Glove-Friendly Full-Width Pitch Targets
            Button(
                onClick = { onPitchCall("BALL") },
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BallEmerald, contentColor = Turf950),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp),
            ) {
                Text("BALL (+1)", fontSize = 24.sp, fontWeight = FontWeight.Black)
            }

            Button(
                onClick = { onPitchCall("CALLED_STRIKE") },
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold400, contentColor = Turf950),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp),
            ) {
                Text("CALLED STRIKE (+1)", fontSize = 24.sp, fontWeight = FontWeight.Black)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onPitchCall("SWINGING_STRIKE") },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StrikeAmber, contentColor = Turf950),
                    modifier = Modifier
                        .weight(1f)
                        .height(68.dp),
                ) {
                    Text("SWING K", fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
                Button(
                    onClick = { onPitchCall("FOUL") },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Turf950),
                    modifier = Modifier
                        .weight(1f)
                        .height(68.dp),
                ) {
                    Text("FOUL", fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onOpenInPlay,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ProSapphire, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(56.dp),
                ) {
                    Text("IN PLAY…", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { onQuickPlay("1B") },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BallEmerald.copy(alpha = 0.88f), contentColor = Turf950),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                ) {
                    Text("1B", fontWeight = FontWeight.Black)
                }
                Button(
                    onClick = { onQuickPlay("GO") },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OutCrimson, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                ) {
                    Text("OUT", fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun LightningDelayBanner(
    delayStartEpochMs: Long,
    onNewFlashReset: () -> Unit,
    onResumePlay: () -> Unit,
    onOpenSuspendSnapshot: () -> Unit = {},
) {
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(delayStartEpochMs) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val totalSec = 30 * 60
    val elapsedSec = ((nowMs - delayStartEpochMs).coerceAtLeast(0L) / 1000L).toInt()
    val remSec = (totalSec - elapsedSec).coerceAtLeast(0)
    val mm = remSec / 60
    val ss = remSec % 60
    val cleared = remSec == 0
    val safeAtText = remember(delayStartEpochMs) {
        java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(java.util.Date(delayStartEpochMs + 30L * 60_000L))
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (cleared) BallEmerald.copy(alpha = 0.22f) else OutCrimson.copy(alpha = 0.18f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.4.dp,
                color = if (cleared) BallEmerald else OutCrimson,
                shape = RoundedCornerShape(24.dp),
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadialStatGauge(
                valuePct = ((elapsedSec * 100) / totalSec).coerceIn(0, 100),
                label = if (cleared) "CLEAR" else "DELAY",
                centerText = "%02d:%02d".format(mm, ss),
                accentColor = if (cleared) BallEmerald else OutCrimson,
                size = 64.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (cleared) "30:00 All-Clear Reached" else "30:00 Hold • Resume $safeAtText",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SmallActionPill(
                        text = "New Flash (30:00)",
                        icon = Icons.Rounded.Bolt,
                        containerColor = StrikeAmber,
                        contentColor = Turf950,
                        onClick = onNewFlashReset,
                    )
                    SmallActionPill(
                        text = "Suspend Card",
                        onClick = onOpenSuspendSnapshot,
                    )
                    SmallActionPill(
                        text = "Resume",
                        icon = Icons.Rounded.CheckCircle,
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                        onClick = onResumePlay,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveScoreboardCard(
    st: DerivedGameState,
    liveCastActive: Boolean = false,
    onStampFirstPitch: () -> Unit = {},
    onOpenPlateAndClock: () -> Unit = {},
    onOpenCastQr: () -> Unit = {},
) {
    val tap = rememberHapticTap()
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var warned15 by remember(st.firstPitchEpochMs) { mutableStateOf(false) }
    var warned5 by remember(st.firstPitchEpochMs) { mutableStateOf(false) }
    var warnedExpired by remember(st.firstPitchEpochMs) { mutableStateOf(false) }

    LaunchedEffect(st.firstPitchEpochMs, st.isOver) {
        if (st.firstPitchEpochMs > 0L && !st.isOver) {
            while (true) {
                nowMs = System.currentTimeMillis()
                val elapsedSec = ((nowMs - st.firstPitchEpochMs).coerceAtLeast(0L) / 1000L).toInt()
                val primaryLimitSec = when {
                    st.rules.noNewInningMin > 0 -> st.rules.noNewInningMin * 60
                    st.rules.dropDeadMin > 0 -> st.rules.dropDeadMin * 60
                    else -> 0
                }
                if (primaryLimitSec > 0) {
                    val remSec = primaryLimitSec - elapsedSec
                    if (remSec in 301..900 && !warned15) {
                        warned15 = true
                        tap()
                    } else if (remSec in 1..300 && !warned5) {
                        warned5 = true
                        tap()
                    } else if (remSec <= 0 && !warnedExpired) {
                        warnedExpired = true
                        tap()
                    }
                }
                delay(1_000L)
            }
        }
    }

    val scrimBrush = Brush.linearGradient(
        colors = listOf(
            Turf950.copy(alpha = 0.90f),
            Turf900.copy(alpha = 0.82f),
            Turf950.copy(alpha = 0.93f),
        ),
        start = Offset(0f, 0f),
        end = Offset(900f, 500f),
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = Turf950,
        shadowElevation = 6.dp,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.bg_stadium_hero),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(scrimBrush),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            // Top Status Row + Tournament Clock + B-S-O LED Dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                ) {
                    StatusCapsule(
                        text = if (st.isOver) st.endReason.ifBlank { "FINAL" }.uppercase()
                        else "${if (st.half == "top") "▲ TOP" else "▼ BOT"} ${st.inning}",
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                    if (!st.isOver && st.firstPitchEpochMs > 0L) {
                        val elapsedSec = ((nowMs - st.firstPitchEpochMs).coerceAtLeast(0L) / 1000L).toInt()
                        if (st.rules.noNewInningMin > 0) {
                            val leftSec = st.rules.noNewInningMin * 60 - elapsedSec
                            val clkBg = when {
                                leftSec <= 300 -> OutCrimson
                                leftSec <= 900 -> StrikeAmber
                                else -> Color.White.copy(alpha = 0.16f)
                            }
                            val clkFg = when {
                                leftSec <= 300 -> Color.White
                                leftSec <= 900 -> Turf950
                                else -> Turf100
                            }
                            val clkTxt = if (leftSec <= 0) {
                                "⏱ NO NEW INNING"
                            } else {
                                val hh = leftSec / 3600
                                val mm = (leftSec % 3600) / 60
                                val ss = leftSec % 60
                                if (hh > 0) "⏱ NNI %d:%02d:%02d".format(hh, mm, ss) else "⏱ NNI %02d:%02d".format(mm, ss)
                            }
                            Surface(
                                shape = CircleShape,
                                color = clkBg,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onOpenPlateAndClock() },
                            ) {
                                Text(
                                    text = clkTxt,
                                    color = clkFg,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                                )
                            }
                        }
                        if (st.rules.dropDeadMin > 0) {
                            val dropLeftSec = st.rules.dropDeadMin * 60 - elapsedSec
                            val dropBg = if (dropLeftSec <= 300) OutCrimson else Gold400.copy(alpha = 0.25f)
                            val dropFg = if (dropLeftSec <= 300) Color.White else Gold400
                            val dropTxt = if (dropLeftSec <= 0) {
                                "🚨 DROP-DEAD REACHED"
                            } else {
                                val hh = dropLeftSec / 3600
                                val mm = (dropLeftSec % 3600) / 60
                                val ss = dropLeftSec % 60
                                if (hh > 0) "🛑 DROP %d:%02d:%02d".format(hh, mm, ss) else "🛑 DROP %02d:%02d".format(mm, ss)
                            }
                            Surface(
                                shape = CircleShape,
                                color = dropBg,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onOpenPlateAndClock() },
                            ) {
                                Text(
                                    text = dropTxt,
                                    color = dropFg,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                                )
                            }
                        }
                        if (st.rules.noNewInningMin == 0 && st.rules.dropDeadMin == 0) {
                            val elapsedMin = elapsedSec / 60
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onOpenPlateAndClock() },
                            ) {
                                Text(
                                    text = "⏱ ${elapsedMin / 60}h %02dm".format(elapsedMin % 60),
                                    color = Turf100,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                                )
                            }
                        }
                    } else if (!st.isOver) {
                        val hasPresetClock = st.rules.noNewInningMin > 0 || st.rules.dropDeadMin > 0
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    if (hasPresetClock) onStampFirstPitch() else onOpenPlateAndClock()
                                },
                        ) {
                            Text(
                                text = if (hasPresetClock) {
                                    "⏱ Start ${if (st.rules.noNewInningMin > 0) "${st.rules.noNewInningMin}m NNI" else "${st.rules.dropDeadMin}m Drop"}"
                                } else {
                                    "⏱ Set Time Limit"
                                },
                                color = Gold400,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                            )
                        }
                    }
                    if (liveCastActive) {
                        Surface(
                            shape = CircleShape,
                            color = BallEmerald,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onOpenCastQr() },
                        ) {
                            Text(
                                text = "📡 LIVE CAST",
                                color = Turf950,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                            )
                        }
                    }
                    if (st.rules.weatherSummary.isNotBlank() || st.rules.windMph > 0) {
                        val wxChip = buildString {
                            if (st.rules.weatherSummary.isNotBlank()) append(st.rules.weatherSummary)
                            if (st.rules.windMph > 0) {
                                if (isNotEmpty()) append(" • ")
                                append("${st.rules.windMph} mph ${st.rules.windDirLabel}".trim())
                            }
                        }
                        StatusCapsule(
                            text = wxChip,
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Turf100,
                        )
                    }
                    if (!st.isOver && st.isHighLeverage) {
                        StatusCapsule(
                            text = "🔥 CLUTCH",
                            containerColor = OutCrimson,
                            contentColor = Color.White,
                        )
                    }
                    if (!st.isOver && st.infieldFlyActive) {
                        StatusCapsule(
                            text = "IFF ON",
                            containerColor = StrikeAmber,
                            contentColor = Turf950,
                        )
                    } else if (st.rules.runCapPerInning > 0 && !st.isOver) {
                        StatusCapsule(
                            text = "Inn: ${st.halfRuns}/${st.rules.runCapPerInning}",
                            containerColor = Color.White.copy(alpha = 0.15f),
                            contentColor = Turf100,
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))

                // Glowing B-S-O LED Strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LedDotGroup(label = "B", active = st.balls, total = 3, activeColor = BallEmerald)
                    LedDotGroup(label = "S", active = st.strikes, total = 2, activeColor = StrikeAmber)
                    LedDotGroup(label = "O", active = st.outs, total = 2, activeColor = OutCrimson)
                }
            }

            // Scrollable Inning Line Score + R/H/E with TeamCrestBadge & AnimatedScoreNumber
            val totalCols = max(st.maxInning, st.regInnings)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Header
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "CLUB",
                            style = MaterialTheme.typography.labelSmall,
                            color = Turf100.copy(alpha = 0.7f),
                            modifier = Modifier.width(98.dp),
                        )
                        for (inn in 1..totalCols) {
                            Text(
                                text = inn.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (inn == st.inning && !st.isOver) Gold400 else Turf100.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(24.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        listOf("R", "H", "E").forEach { h ->
                            Text(
                                text = h,
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold400,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.width(30.dp),
                            )
                        }
                    }

                    // Away & Home Rows
                    listOf("away" to st.away, "home" to st.home).forEach { (key, side) ->
                        val isBatting = !st.isOver && st.offenseKey == key
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier.width(98.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                TeamCrestBadge(
                                    shortName = side.shortName,
                                    colorHex = side.colorHex,
                                    size = 26.dp,
                                )
                                Text(
                                    text = "${side.shortName}${if (isBatting) " •" else ""}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isBatting) Gold400 else Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                            for (inn in 1..totalCols) {
                                val cellTxt = when {
                                    side.inningRuns.containsKey(inn) -> side.inningRuns[inn].toString()
                                    inn < st.inning -> "0"
                                    else -> "·"
                                }
                                Text(
                                    text = cellTxt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(24.dp),
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier.width(30.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedScoreNumber(
                                    score = side.runs,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Gold400,
                                )
                            }
                            Text(
                                text = side.hits.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(30.dp),
                            )
                            Text(
                                text = side.errors.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Turf100,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(30.dp),
                            )
                        }
                    }
                }
            }

            // Live Win Probability Bar
            if (!st.isOver) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "WIN PROB • ${st.away.shortName} ${st.awayWinProbPct}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Turf100,
                        )
                        Text(
                            text = "${st.home.shortName} ${st.homeWinProbPct}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(st.awayWinProbPct.coerceAtLeast(2).toFloat())
                                .fillMaxSize()
                                .background(BallEmerald),
                        )
                        Box(
                            modifier = Modifier
                                .weight(st.homeWinProbPct.coerceAtLeast(2).toFloat())
                                .fillMaxSize()
                                .background(Gold400),
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun LedDotGroup(label: String, active: Int, total: Int, activeColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Turf100,
            fontWeight = FontWeight.ExtraBold,
        )
        for (i in 1..total) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (i <= active) activeColor else Color.White.copy(alpha = 0.22f)),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchupCard(
    st: DerivedGameState,
    pitchRules: com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig,
    h2hBadgeText: String = "",
    onOpenBullpen: () -> Unit,
    onOpenPinchHitter: () -> Unit,
    onOpenDugoutScout: () -> Unit,
    onLockPitchThreshold: (String, Int) -> Unit,
) {
    val batter = st.currentBatter
    val bStats = batter?.let { st.offense.batterStats[it.playerId] }
    val pitcher = st.currentPitcher
    val pStats = st.currentPitcherStats
    val offAccent = parseHexColor(st.offense.colorHex, Turf700)
    val defAccent = parseHexColor(st.defense.colorHex, ProSapphire)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = Turf950,
        shadowElevation = 5.dp,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.bg_baseball_turf),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                offAccent.copy(alpha = 0.84f),
                                Turf950.copy(alpha = 0.88f),
                                defAccent.copy(alpha = 0.84f),
                            )
                        )
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Current Batter Studio Portrait Side (Tap for Pinch Hitter)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenPinchHitter() }
                            .padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PlayerPortraitAvatar(
                            playerId = batter?.playerId ?: "",
                            number = batter?.number ?: "0",
                            photoUri = batter?.photoUri ?: "",
                            teamColorHex = st.offense.colorHex,
                            size = 58.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AT BAT • #${st.offense.batterIdx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold400,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = batter?.name ?: "Batter",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val line = if (bStats != null) {
                                "${bStats.h}-${bStats.ab}${if (bStats.rbi > 0) " • ${bStats.rbi} RBI" else ""}"
                            } else "0-0"
                            Text(
                                text = "${batter?.bats ?: "R"} • $line",
                                style = MaterialTheme.typography.labelSmall,
                                color = Turf100,
                                maxLines = 1,
                            )
                        }
                    }

                    // Center VS Medallion
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.border(1.dp, Gold400.copy(alpha = 0.6f), CircleShape),
                    ) {
                        Text(
                            text = "VS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        )
                    }

                    // Current Pitcher Studio Portrait Side (Tap for Bullpen)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenBullpen() }
                            .padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End,
                        ) {
                            Text(
                                text = "MOUND • ${st.defense.shortName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Turf100,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = pitcher?.name ?: "Bullpen",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val pLine = if (pStats != null) {
                                "${ScoreEngine.formatIp(pStats.outsRecorded)} IP • ${pStats.pitches}P"
                            } else "0.0 IP • 0P"
                            Text(
                                text = "${pitcher?.throwsHand ?: "R"}HP • $pLine",
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold400,
                                maxLines = 1,
                            )
                        }
                        PlayerPortraitAvatar(
                            playerId = pitcher?.playerId ?: "",
                            number = pitcher?.number ?: "P",
                            photoUri = pitcher?.photoUri ?: "",
                            teamColorHex = st.defense.colorHex,
                            size = 58.dp,
                        )
                    }
                }

                // Bottom Telemetry Strip: On Deck + Pitch Smart / 3-BF / Scout Capsules
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (h2hBadgeText.isNotBlank()) {
                            StatusCapsule(
                                text = h2hBadgeText,
                                containerColor = Gold400.copy(alpha = 0.24f),
                                contentColor = Gold400,
                            )
                        }
                        st.onDeckBatter?.let { od ->
                            StatusCapsule(
                                text = "On Deck: #${od.number} ${od.name.substringAfterLast(' ')}",
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White,
                            )
                        }
                        st.threeBatterStatus?.let { tbm ->
                            StatusCapsule(
                                text = if (tbm.met) "3-BF ✓" else "${tbm.bf}/3 BF",
                                containerColor = if (tbm.met) BallEmerald.copy(alpha = 0.28f) else StrikeAmber,
                                contentColor = if (tbm.met) Color.White else Turf950,
                            )
                        }
                        if (st.sport == "baseball" && pStats != null && pitcher != null) {
                            val ps = ScoreEngine.computePitchStatus(
                                pitches = pStats.pitches,
                                leagueAge = pitcher.age,
                                config = pitchRules,
                                officialOverride = pStats.officialPitchOverride,
                            )
                            val pillBg = when (ps.level) {
                                "danger" -> OutCrimson
                                "warn" -> StrikeAmber
                                else -> Color.White.copy(alpha = 0.16f)
                            }
                            val pillFg = when (ps.level) {
                                "danger" -> Color.White
                                "warn" -> Turf950
                                else -> Turf100
                            }
                            StatusCapsule(text = ps.alertText, containerColor = pillBg, contentColor = pillFg)
                            if (st.rules.trackPitchLimits && pStats.officialPitchOverride == null && ps.pitches > 0) {
                                SmallActionPill(
                                    text = "Lock ${ps.currentTierMax}P",
                                    icon = Icons.Rounded.Lock,
                                    containerColor = Color.White.copy(alpha = 0.18f),
                                    contentColor = Color.White,
                                    onClick = { onLockPitchThreshold(pitcher.playerId, minOf(ps.pitches, ps.currentTierMax)) },
                                )
                            }
                        }
                        val scout = st.pitcherScouting
                        if (scout != null) {
                            SmallActionPill(
                                text = if (scout.isFatiguing) "Tiring" else "Scout",
                                icon = Icons.Rounded.Analytics,
                                containerColor = if (scout.isFatiguing) StrikeAmber else Color.White.copy(alpha = 0.18f),
                                contentColor = if (scout.isFatiguing) Turf950 else Color.White,
                                onClick = onOpenDugoutScout,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveOpponentScoutingBanner(cue: LiveOpponentScoutingCue) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Turf950,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.1.dp,
                color = if (cue.isHighDangerBatter || cue.isHighStealThreat) StrikeAmber else Gold400.copy(alpha = 0.45f),
                shape = RoundedCornerShape(18.dp),
            ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (cue.batterCue.isNotBlank()) {
                Text(
                    text = cue.batterCue,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (cue.isHighDangerBatter) Gold400 else Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            if (cue.pitchPlanCue.isNotBlank()) {
                Text(
                    text = cue.pitchPlanCue,
                    style = MaterialTheme.typography.labelSmall,
                    color = Turf100,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (cue.firstBaseStealCue.isNotBlank()) {
                Text(
                    text = "⚡ ${cue.firstBaseStealCue}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StrikeAmber,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

/**
 * Broadcast-grade Interactive Diamond with stadium mowing stripes, Animated FieldCast Physics,
 * on-field defensive position pills, and floating base-runner jersey chips!
 */
@Composable
private fun InteractiveFieldDiamondCard(
    st: DerivedGameState,
    showSprayOverlay: Boolean,
    batterSpray: com.chadgeist.diamondscorekeeper.domain.SprayTendencySummary?,
    replayEntry: PlayLogEntry? = null,
    replayKey: Int = 0,
    onToggleSprayOverlay: () -> Unit,
    onTapDefender: (String) -> Unit,
    onTapBase: (Int) -> Unit,
) {
    val animProgress = remember { Animatable(0f) }
    var showReplayOverlay by remember { mutableStateOf(false) }

    LaunchedEffect(replayKey) {
        if (replayKey > 0 && replayEntry != null && replayEntry.playCode.isNotBlank()) {
            showReplayOverlay = true
            animProgress.snapTo(0f)
            animProgress.animateTo(1f, animationSpec = tween(durationMillis = 1250))
            delay(900L)
            showReplayOverlay = false
        }
    }
    val runner1 = st.bases[1]?.let { st.offense.findPlayer(it.playerId) }
    val runner2 = st.bases[2]?.let { st.offense.findPlayer(it.playerId) }
    val runner3 = st.bases[3]?.let { st.offense.findPlayer(it.playerId) }

    val defenderCoords = remember(st.rules.fourOutfielders) {
        if (st.rules.fourOutfielders) {
            listOf(
                Triple("LF", 0.17f, 0.23f),
                Triple("CF", 0.39f, 0.10f),
                Triple("SF", 0.61f, 0.10f),
                Triple("RF", 0.83f, 0.23f),
                Triple("SS", 0.36f, 0.34f),
                Triple("2B", 0.64f, 0.34f),
                Triple("3B", 0.16f, 0.46f),
                Triple("1B", 0.84f, 0.46f),
                Triple("P", 0.50f, 0.55f),
                Triple("C", 0.50f, 0.93f),
            )
        } else {
            listOf(
                Triple("LF", 0.19f, 0.22f),
                Triple("CF", 0.50f, 0.09f),
                Triple("RF", 0.81f, 0.22f),
                Triple("SS", 0.36f, 0.34f),
                Triple("2B", 0.64f, 0.34f),
                Triple("3B", 0.16f, 0.46f),
                Triple("1B", 0.84f, 0.46f),
                Triple("P", 0.50f, 0.55f),
                Triple("C", 0.50f, 0.93f),
            )
        }
    }

    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (showSprayOverlay && batterSpray != null) {
                    batterSpray.shadeAdvice
                } else {
                    "FIELD & BASEPATHS"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (showSprayOverlay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 6.dp),
            )
            SmallActionPill(
                text = if (showSprayOverlay) "Spray: ON" else "Spray",
                icon = Icons.Rounded.MyLocation,
                containerColor = if (showSprayOverlay) Gold400 else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (showSprayOverlay) Turf950 else MaterialTheme.colorScheme.onSurface,
                onClick = onToggleSprayOverlay,
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Turf950),
        ) {
            val boxW = maxWidth
            val boxH = maxHeight

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(runner1, runner2, runner3) {
                        detectTapGestures { tapOffset ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val secondPt = Offset(w * 0.5f, h * 0.23f)
                            val firstPt = Offset(w * 0.76f, h * 0.54f)
                            val thirdPt = Offset(w * 0.24f, h * 0.54f)
                            val hitRadius = 62f
                            when {
                                hypot(tapOffset.x - firstPt.x, tapOffset.y - firstPt.y) <= hitRadius -> onTapBase(1)
                                hypot(tapOffset.x - secondPt.x, tapOffset.y - secondPt.y) <= hitRadius -> onTapBase(2)
                                hypot(tapOffset.x - thirdPt.x, tapOffset.y - thirdPt.y) <= hitRadius -> onTapBase(3)
                            }
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val homePt = Offset(w * 0.5f, h * 0.85f)
                val secondPt = Offset(w * 0.5f, h * 0.23f)
                val firstPt = Offset(w * 0.76f, h * 0.54f)
                val thirdPt = Offset(w * 0.24f, h * 0.54f)
                val moundPt = Offset(w * 0.5f, h * 0.55f)

                // Warning track arc + Outfield radial turf
                drawCircle(
                    color = ClayDirt.copy(alpha = 0.35f),
                    radius = w * 0.52f,
                    center = Offset(w * 0.5f, h * 0.54f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Turf500, Turf700, Turf900),
                        center = moundPt,
                        radius = w * 0.52f,
                    ),
                    radius = w * 0.49f,
                    center = Offset(w * 0.5f, h * 0.54f),
                )

                // Broadcast mowing stripe arcs
                listOf(0.18f, 0.28f, 0.38f, 0.46f).forEach { rFactor ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.045f),
                        radius = w * rFactor,
                        center = homePt,
                        style = Stroke(width = 14f),
                    )
                }

                // Crisp foul lines
                drawLine(
                    color = Color.White.copy(alpha = 0.6f),
                    start = homePt,
                    end = Offset(w * 0.95f, h * 0.31f),
                    strokeWidth = 3f,
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.6f),
                    start = homePt,
                    end = Offset(w * 0.05f, h * 0.31f),
                    strokeWidth = 3f,
                )

                // Infield clay diamond
                val dirtPath = Path().apply {
                    moveTo(homePt.x, homePt.y + 10f)
                    lineTo(firstPt.x + 18f, firstPt.y)
                    lineTo(secondPt.x, secondPt.y - 16f)
                    lineTo(thirdPt.x - 18f, thirdPt.y)
                    close()
                }
                drawPath(path = dirtPath, color = ClayDirt)

                // Inner grass diamond (Baseball)
                if (st.sport != "softball") {
                    val innerGrass = Path().apply {
                        moveTo(homePt.x, homePt.y - 18f)
                        lineTo(firstPt.x - 18f, firstPt.y)
                        lineTo(secondPt.x, secondPt.y + 18f)
                        lineTo(thirdPt.x + 18f, thirdPt.y)
                        close()
                    }
                    drawPath(path = innerGrass, color = Turf700)
                }

                // Basepaths
                val basePath = Path().apply {
                    moveTo(homePt.x, homePt.y)
                    lineTo(firstPt.x, firstPt.y)
                    lineTo(secondPt.x, secondPt.y)
                    lineTo(thirdPt.x, thirdPt.y)
                    close()
                }
                drawPath(path = basePath, color = Color.White.copy(alpha = 0.72f), style = Stroke(width = 3f))

                // Pitching mound / circle
                drawCircle(color = ClayDirt, radius = if (st.sport == "softball") 22f else 15f, center = moundPt)
                if (st.sport == "softball") {
                    drawCircle(color = Color.White, radius = 22f, center = moundPt, style = Stroke(width = 2f))
                }
                drawRect(
                    color = Color.White,
                    topLeft = Offset(moundPt.x - 7f, moundPt.y - 2f),
                    size = Size(14f, 4f),
                )

                // Home plate pentagon
                val platePath = Path().apply {
                    moveTo(homePt.x - 8f, homePt.y - 6f)
                    lineTo(homePt.x + 8f, homePt.y - 6f)
                    lineTo(homePt.x + 8f, homePt.y + 1f)
                    lineTo(homePt.x, homePt.y + 9f)
                    lineTo(homePt.x - 8f, homePt.y + 1f)
                    close()
                }
                drawPath(platePath, color = Color.White)

                // 1B, 2B, 3B Base Cushions (Gold glowing when occupied!)
                listOf(
                    Triple(1, firstPt, runner1 != null),
                    Triple(2, secondPt, runner2 != null),
                    Triple(3, thirdPt, runner3 != null),
                ).forEach { (_, pt, occupied) ->
                    if (occupied) {
                        drawCircle(color = Gold400.copy(alpha = 0.38f), radius = 27f, center = pt)
                    }
                    rotate(degrees = 45f, pivot = pt) {
                        drawRect(
                            color = if (occupied) Gold400 else Color.White,
                            topLeft = Offset(pt.x - 11f, pt.y - 11f),
                            size = Size(22f, 22f),
                        )
                    }
                }

                // Batter Season & Live Spray Chart Trajectories Overlay
                if (showSprayOverlay && batterSpray != null) {
                    batterSpray.points.forEach { pt ->
                        val dst = Offset(w * pt.x, h * pt.y)
                        val lineCol = when {
                            pt.isExtraBase -> Gold400
                            pt.isHit -> BallEmerald
                            else -> OutCrimson.copy(alpha = 0.78f)
                        }
                        drawLine(
                            color = lineCol.copy(alpha = 0.78f),
                            start = homePt,
                            end = dst,
                            strokeWidth = if (pt.isExtraBase) 4.2f else 2.8f,
                        )
                        drawCircle(
                            color = lineCol,
                            radius = if (pt.isExtraBase) 7.5f else 5.5f,
                            center = dst,
                        )
                    }
                }

                // v9.0.0: Animated FieldCast Physics Trajectory & Basepath Sprint Replay!
                if (showReplayOverlay && replayEntry != null) {
                    val p = animProgress.value.coerceIn(0f, 1f)
                    val code = replayEntry.playCode
                    val isHr = code == "HR"
                    val isHit = code in setOf("1B", "BUNT1B", "2B", "3B", "HR")
                    val isInfieldThrow = code == "GO" || replayEntry.notation.contains("-3")
                    val targetNormX = replayEntry.sprayX ?: when (code) {
                        "HR" -> 0.50f
                        "2B", "3B" -> 0.34f
                        "1B" -> 0.52f
                        "GO" -> 0.39f
                        else -> 0.50f
                    }
                    val targetNormY = replayEntry.sprayY ?: when (code) {
                        "HR" -> 0.06f
                        "2B", "3B" -> 0.16f
                        "1B" -> 0.28f
                        "GO" -> 0.41f
                        "K", "KC" -> 0.86f
                        else -> 0.24f
                    }
                    val dstPt = Offset(w * targetNormX, h * targetNormY)
                    val arcColor = when {
                        isHr -> Gold400
                        isHit -> BallEmerald
                        else -> OutCrimson
                    }

                    if (code !in setOf("K", "KC", "BB", "IBB", "HBP")) {
                        val hitPhase = if (isInfieldThrow) (p / 0.55f).coerceIn(0f, 1f) else p
                        val liftPx = if (isHr) 76f else if (code in setOf("FO", "SF", "2B", "3B")) 44f else 14f
                        val groundX = homePt.x + (dstPt.x - homePt.x) * hitPhase
                        val groundY = homePt.y + (dstPt.y - homePt.y) * hitPhase
                        val parabola = 4f * hitPhase * (1f - hitPhase) * liftPx
                        val ballPt = Offset(groundX, groundY - parabola)

                        // Ball turf shadow + flight trail
                        drawLine(
                            color = arcColor.copy(alpha = 0.55f),
                            start = homePt,
                            end = ballPt,
                            strokeWidth = if (isHr) 5f else 3.2f,
                        )
                        drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = 5f, center = Offset(groundX, groundY))
                        drawCircle(color = Color.White, radius = if (isHr) 8f else 6.2f, center = ballPt)
                        drawCircle(color = arcColor, radius = if (isHr) 8f else 6.2f, center = ballPt, style = Stroke(width = 2.4f))

                        // Secondary infielder throw laser to 1B on groundouts (e.g. 6-3, 4-3, 5-3)
                        if (isInfieldThrow && p > 0.55f) {
                            val throwT = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                            val throwPt = Offset(
                                dstPt.x + (firstPt.x - dstPt.x) * throwT,
                                dstPt.y + (firstPt.y - dstPt.y) * throwT,
                            )
                            drawLine(Color.White.copy(alpha = 0.85f), dstPt, throwPt, strokeWidth = 3f)
                            drawCircle(Color.White, radius = 5.5f, center = throwPt)
                        }

                        if (isHr && p > 0.82f) {
                            val burst = (p - 0.82f) / 0.18f
                            drawCircle(
                                color = Gold400.copy(alpha = (1f - burst).coerceIn(0f, 1f)),
                                radius = 12f + 34f * burst,
                                center = dstPt,
                                style = Stroke(width = 3.5f),
                            )
                        }
                    }

                    // Basepath Runner Sprint Animation (Home -> 1B -> 2B -> 3B -> Home)
                    val totalBases = replayEntry.batterTo.coerceIn(0, 4)
                    if (totalBases > 0) {
                        val waypoints = listOf(homePt, firstPt, secondPt, thirdPt, homePt)
                        val scaledSeg = p * totalBases
                        val segIdx = scaledSeg.toInt().coerceIn(0, totalBases - 1)
                        val segFrac = (scaledSeg - segIdx).coerceIn(0f, 1f)
                        val a = waypoints[segIdx]
                        val b = waypoints[segIdx + 1]
                        val runnerPt = Offset(a.x + (b.x - a.x) * segFrac, a.y + (b.y - a.y) * segFrac)
                        drawCircle(color = Gold400, radius = 8.5f, center = runnerPt)
                        drawCircle(color = Turf950, radius = 4f, center = runnerPt)
                    }
                }
            }

            if (showReplayOverlay && replayEntry != null) {
                Surface(
                    shape = CircleShape,
                    color = Turf950.copy(alpha = 0.90f),
                    modifier = Modifier
                        .padding(10.dp)
                        .align(Alignment.TopEnd)
                        .border(1.dp, Gold400, CircleShape),
                ) {
                    Text(
                        text = "▶ ${replayEntry.notation.ifBlank { replayEntry.playCode }}",
                        color = Gold400,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Live Outfield Wind Vector Compass Overlay (when weather/wind is stamped)
            if (st.rules.windMph > 0 || st.rules.weatherSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Turf950.copy(alpha = 0.84f),
                    modifier = Modifier
                        .padding(10.dp)
                        .align(Alignment.TopStart)
                        .border(1.dp, Gold400.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (st.rules.windMph > 0) {
                            Text(
                                text = "↑",
                                color = Gold400,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.graphicsLayer { rotationZ = st.rules.windAngleDeg.toFloat() },
                            )
                        }
                        Text(
                            text = if (st.rules.windMph > 0) {
                                "${st.rules.windMph} mph ${st.rules.windDirLabel}".trim()
                            } else {
                                st.rules.weatherSummary
                            },
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                }
            }

            // On-Field Defensive Position Pills
            defenderCoords.forEach { (pos, nx, ny) ->
                val defId = st.defense.defense[pos]
                val defPlayer = defId?.let { st.defense.findPlayer(it) }
                val badgeText = if (defPlayer != null) "$pos #${defPlayer.number}" else pos
                Surface(
                    shape = CircleShape,
                    color = Turf950.copy(alpha = 0.76f),
                    modifier = Modifier
                        .offset(
                            x = (boxW * nx) - 24.dp,
                            y = (boxH * ny) - 10.dp,
                        )
                        .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .clip(CircleShape)
                        .clickable { onTapDefender(pos) },
                ) {
                    Text(
                        text = badgeText,
                        color = Turf100,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            // Floating On-Field Base Runner Badges (Anchored directly to 1B, 2B, 3B!)
            val offenseBg = parseHexColor(st.offense.colorHex, Turf800)
            listOf(
                Triple(1, runner1, 0.76f to 0.63f),
                Triple(2, runner2, 0.50f to 0.26f),
                Triple(3, runner3, 0.24f to 0.63f),
            ).forEach { (baseNum, runner, coords) ->
                if (runner != null) {
                    val lastName = runner.name.substringAfterLast(' ').take(9)
                    Surface(
                        shape = CircleShape,
                        color = offenseBg,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .offset(
                                x = (boxW * coords.first) - 42.dp,
                                y = (boxH * coords.second) - 11.dp,
                            )
                            .border(1.5.dp, Gold400, CircleShape)
                            .clip(CircleShape)
                            .clickable { onTapBase(baseNum) },
                    ) {
                        Text(
                            text = "${baseNum}B • #${runner.number} $lastName",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PitchByPitchPad(
    st: DerivedGameState,
    presetId: String,
    oneTapAutopilot: Boolean,
    onToggleOneTap: () -> Unit,
    onPitch: (String, Int, String, Int) -> Unit,
    onOpenInPlay: () -> Unit,
    onQuickOutcome: (String) -> Unit,
    onRuleEvent: (GameEvent) -> Unit = {},
) {
    val tap = rememberHapticTap()
    var showZonePad by remember { mutableStateOf(false) }
    var selectedZone by remember { mutableIntStateOf(0) } // 0=unset, 1..9=strike box, 10..13=chase
    var selectedPitchType by remember { mutableStateOf("") }
    var selectedVeloMph by remember { mutableIntStateOf(0) }
    var radarReleaseNano by remember { mutableStateOf(0L) }
    val moundDistFt = remember(st.sport, presetId) {
        ScoreEngine.moundDistanceFeet(st.sport, presetId)
    }

    val pitchTypes = if (st.sport == "softball") Presets.SOFTBALL_PITCH_TYPES else Presets.BASEBALL_PITCH_TYPES

    fun firePitch(call: String) {
        tap()
        onPitch(call, selectedZone, selectedPitchType, selectedVeloMph)
    }

    BentoCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Pitch-by-Pitch Scorepad", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val zoneBtnLabel = if (st.currentPaPitches.isNotEmpty()) {
                    "Gameday (${st.currentPaPitches.size})"
                } else {
                    "Gameday Zone"
                }
                SmallActionPill(
                    text = if (showZonePad) "$zoneBtnLabel ▲" else zoneBtnLabel,
                    icon = Icons.Rounded.MyLocation,
                    containerColor = if (showZonePad) Gold400 else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (showZonePad) Turf950 else MaterialTheme.colorScheme.onSurface,
                    onClick = { showZonePad = !showZonePad },
                )
                SmallActionPill(
                    text = if (oneTapAutopilot) "⚡ 1-Tap" else "1-Tap Off",
                    icon = Icons.Rounded.Bolt,
                    containerColor = if (oneTapAutopilot) BallEmerald.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = onToggleOneTap,
                )
            }
        }

        // Wave 7: 8U Coach / Machine Pitch Dedicated Counter Strip (Zero Kid Pitch Pollution!)
        if (st.rules.coachPitch) {
            val maxCap = max(3, st.rules.coachPitchMaxPitches)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Gold400.copy(alpha = 0.20f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "COACH / MACHINE PITCH: ${st.coachPitchCountInPa} / $maxCap",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "No Walks • Foul #$maxCap Alive",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Live At-Bat Pitch Sequence Capsule Strip (Always visible when pitches have been thrown in PA)
        if (st.currentPaPitches.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                st.currentPaPitches.forEach { dot ->
                    val (dotBg, dotFg, shortCall) = when (dot.call) {
                        "BALL" -> Triple(BallEmerald, Turf950, "B")
                        "SWINGING_STRIKE" -> Triple(OutCrimson, Color.White, "SS")
                        "FOUL" -> Triple(StrikeAmber.copy(alpha = 0.75f), Turf950, "F")
                        else -> Triple(StrikeAmber, Turf950, "CS")
                    }
                    val detail = buildString {
                        append("${dot.seqNum} $shortCall")
                        if (dot.pitchType.isNotBlank()) append(" ${dot.pitchType}")
                        if (dot.velocityMph > 0) append(" ${dot.velocityMph}")
                    }
                    StatusCapsule(
                        text = detail,
                        containerColor = dotBg,
                        contentColor = dotFg,
                    )
                }
            }
        }

        // Interactive MLB Gameday Strike-Zone + Numbered Pitch Sequence & Velocity Drawer
        if (showZonePad) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        pitchTypes.forEach { pt ->
                            FilterChip(
                                selected = selectedPitchType == pt,
                                onClick = { selectedPitchType = if (selectedPitchType == pt) "" else pt },
                                label = { Text(pt) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // MLB Gameday Canvas Strike Zone + Home Plate Pentagon + Numbered Pitch Sequence
                        GamedayStrikeZoneCanvas(
                            selectedZone = selectedZone,
                            paPitches = st.currentPaPitches,
                            onSelectZone = { z ->
                                tap()
                                selectedZone = if (selectedZone == z) 0 else z
                            },
                        )

                        // Chase Quadrants + MPH Velocity Stepper + Target Readout
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = when (selectedZone) {
                                    in 1..9 -> "Target: Strike Zone #$selectedZone"
                                    10 -> "Target: High Chase"
                                    11 -> "Target: Low Dirt Chase"
                                    12 -> "Target: Inside Chase"
                                    13 -> "Target: Outside Chase"
                                    else -> "Tap Strike Box or Chase Border"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                listOf(10 to "High", 11 to "Low", 12 to "In", 13 to "Out").forEach { (zId, lbl) ->
                                    SmallActionPill(
                                        text = lbl,
                                        containerColor = if (selectedZone == zId) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = if (selectedZone == zId) Turf950 else MaterialTheme.colorScheme.onSurface,
                                        onClick = { selectedZone = if (selectedZone == zId) 0 else zId },
                                    )
                                }
                            }

                            Text("Pocket Radar (${moundDistFt.toInt()} ft)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (radarReleaseNano > 0L) OutCrimson else ProSapphire,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        tap()
                                        if (radarReleaseNano == 0L) {
                                            radarReleaseNano = System.nanoTime()
                                        } else {
                                            val dtSec = (System.nanoTime() - radarReleaseNano) / 1_000_000_000.0
                                            radarReleaseNano = 0L
                                            if (dtSec in 0.24..1.65) {
                                                val mph = ((moundDistFt / dtSec) * 0.681818 * 1.045)
                                                    .roundToInt()
                                                    .coerceIn(28, 106)
                                                selectedVeloMph = mph
                                            }
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Rounded.Timer,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (radarReleaseNano > 0L) "TAP MITT POP!" else "Tap Release → Mitt",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SmallActionPill(
                                    text = "−",
                                    onClick = { selectedVeloMph = if (selectedVeloMph <= 28) 0 else selectedVeloMph - 1 },
                                )
                                Text(
                                    text = if (selectedVeloMph > 0) "$selectedVeloMph mph" else "Off",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                SmallActionPill(
                                    text = "+",
                                    onClick = {
                                        selectedVeloMph = if (selectedVeloMph == 0) {
                                            if (st.sport == "softball") 58 else if (st.rules.proRules) 93 else 62
                                        } else (selectedVeloMph + 1).coerceAtMost(106)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary 2x2 Tactile Pitch Buttons
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            PitchPadButton(
                label = "BALL",
                sub = "${st.balls} Balls",
                bg = BallEmerald,
                fg = Turf950,
                modifier = Modifier.weight(1f),
                onClick = { firePitch("BALL") },
            )
            PitchPadButton(
                label = "CALLED STRIKE",
                sub = "Looking (${st.strikes} S)",
                bg = StrikeAmber,
                fg = Turf950,
                modifier = Modifier.weight(1f),
                onClick = { firePitch("CALLED_STRIKE") },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            PitchPadButton(
                label = "SWING STRIKE",
                sub = "Swing & Miss",
                bg = OutCrimson,
                fg = Color.White,
                modifier = Modifier.weight(1f),
                onClick = { firePitch("SWINGING_STRIKE") },
            )
            PitchPadButton(
                label = "FOUL BALL",
                sub = if (st.strikes < 2) "+1 Strike" else "Holds 2 Strikes",
                bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                fg = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                onClick = { firePitch("FOUL") },
            )
        }

        // 1-Tap Fast Ball-In-Play Strip (Zero dialog on routine plays!)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            listOf("1B", "2B", "3B", "HR", "GO", "FO", "LO").forEach { quickCode ->
                SmallActionPill(
                    text = "⚡ $quickCode",
                    containerColor = if (quickCode in setOf("1B", "2B", "3B", "HR")) BallEmerald.copy(alpha = 0.2f) else OutCrimson.copy(alpha = 0.15f),
                    onClick = { onQuickOutcome(quickCode) },
                )
            }
        }

        // Big Ball In Play CTA + Quick Plate Events
        ExpressivePrimaryButton(
            text = "ALL IN-PLAY OUTCOMES & FIELDING...",
            icon = Icons.Rounded.SportsBaseball,
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenInPlay,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SmallActionPill(text = "Hit By Pitch (HBP)", onClick = { onQuickOutcome("HBP") })
            SmallActionPill(text = "Auto IBB (0 P)", onClick = { onQuickOutcome("IBB") })
            if (st.d3kEligible) {
                SmallActionPill(
                    text = "Dropped 3rd K (D3K)",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onQuickOutcome("D3K") },
                )
            }
            SmallActionPill(text = "Catcher Int. (CI)", onClick = { onQuickOutcome("CI") })
            if (st.sport == "softball" && !st.rules.coachPitch) {
                SmallActionPill(
                    text = "Illegal Pitch (+Ball & Adv)",
                    containerColor = StrikeAmber.copy(alpha = 0.24f),
                    onClick = {
                        onRuleEvent(
                            GameEvent(
                                type = "PRO_EVENT",
                                action = "ILLEGAL_PITCH",
                                mode = "BALL_AND_ADVANCE",
                            )
                        )
                    },
                )
                SmallActionPill(
                    text = "Illegal Pitch (Ball Only)",
                    onClick = {
                        onRuleEvent(
                            GameEvent(
                                type = "PRO_EVENT",
                                action = "ILLEGAL_PITCH",
                                mode = "BALL_ONLY",
                            )
                        )
                    },
                )
            }
        }
    }
}

/**
 * Broadcast MLB Gameday Strike Zone Canvas plotting numbered pitch dots (1, 2, 3...)
 * over a 3x3 strike grid + outer chase margin + home plate pentagon perspective!
 */
@Composable
private fun GamedayStrikeZoneCanvas(
    selectedZone: Int,
    paPitches: List<PaPitchDot>,
    onSelectZone: (Int) -> Unit,
) {
    val numPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 24f
        }
    }

    Box(
        modifier = Modifier
            .width(152.dp)
            .height(174.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Turf950),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val boxL = w * 0.20f
                        val boxR = w * 0.80f
                        val boxT = h * 0.14f
                        val boxB = h * 0.72f

                        val tappedZone = if (offset.x in boxL..boxR && offset.y in boxT..boxB) {
                            val col = (((offset.x - boxL) / (boxR - boxL)) * 3f).toInt().coerceIn(0, 2) + 1
                            val row = (((offset.y - boxT) / (boxB - boxT)) * 3f).toInt().coerceIn(0, 2)
                            row * 3 + col
                        } else {
                            when {
                                offset.y < boxT -> 10 // High
                                offset.y > boxB -> 11 // Low
                                offset.x < boxL -> 12 // In
                                else -> 13 // Out
                            }
                        }
                        onSelectZone(tappedZone)
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val boxL = w * 0.20f
            val boxR = w * 0.80f
            val boxT = h * 0.14f
            val boxB = h * 0.72f
            val cellW = (boxR - boxL) / 3f
            val cellH = (boxB - boxT) / 3f

            // Outer chase zone border
            drawRoundRect(
                color = Color.White.copy(alpha = 0.14f),
                topLeft = Offset(w * 0.06f, h * 0.04f),
                size = Size(w * 0.88f, h * 0.77f),
                cornerRadius = CornerRadius(18f, 18f),
                style = Stroke(width = 1.5f),
            )

            // Highlight selected chase zone if 10..13
            when (selectedZone) {
                10 -> drawRect(Gold400.copy(alpha = 0.22f), Offset(boxL, h * 0.04f), Size(boxR - boxL, boxT - h * 0.04f))
                11 -> drawRect(Gold400.copy(alpha = 0.22f), Offset(boxL, boxB), Size(boxR - boxL, h * 0.81f - boxB))
                12 -> drawRect(Gold400.copy(alpha = 0.22f), Offset(w * 0.06f, boxT), Size(boxL - w * 0.06f, boxB - boxT))
                13 -> drawRect(Gold400.copy(alpha = 0.22f), Offset(boxR, boxT), Size(w * 0.94f - boxR, boxB - boxT))
            }

            // 3x3 Strike Zone Cells
            for (r in 0..2) {
                for (c in 0..2) {
                    val zId = r * 3 + (c + 1)
                    val tl = Offset(boxL + c * cellW, boxT + r * cellH)
                    if (selectedZone == zId) {
                        drawRect(color = Gold400.copy(alpha = 0.34f), topLeft = tl, size = Size(cellW, cellH))
                    } else {
                        drawRect(color = Color.White.copy(alpha = 0.05f), topLeft = tl, size = Size(cellW, cellH))
                    }
                    drawRect(
                        color = Color.White.copy(alpha = 0.32f),
                        topLeft = tl,
                        size = Size(cellW, cellH),
                        style = Stroke(width = 1.4f),
                    )
                }
            }

            // Bold outer white strike zone frame
            drawRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(boxL, boxT),
                size = Size(boxR - boxL, boxB - boxT),
                style = Stroke(width = 2.6f),
            )

            // Home Plate Pentagon at Bottom
            val plateY = h * 0.88f
            val plateW = (boxR - boxL) * 0.62f
            val platePath = Path().apply {
                moveTo(w * 0.5f - plateW / 2f, plateY - 6f)
                lineTo(w * 0.5f + plateW / 2f, plateY - 6f)
                lineTo(w * 0.5f + plateW / 2f, plateY + 1f)
                lineTo(w * 0.5f, plateY + 10f)
                lineTo(w * 0.5f - plateW / 2f, plateY + 1f)
                close()
            }
            drawPath(platePath, color = Color.White.copy(alpha = 0.9f))

            // Plot Numbered Pitch Sequence Dots (①, ②, ③...)
            fun centerForPitch(dot: PaPitchDot, idx: Int): Offset {
                val effZone = if (dot.zone in 1..13) {
                    dot.zone
                } else {
                    if (dot.call == "BALL") 10 + (idx % 4) else 5
                }
                val base = when (effZone) {
                    in 1..9 -> {
                        val r = (effZone - 1) / 3
                        val c = (effZone - 1) % 3
                        Offset(boxL + (c + 0.5f) * cellW, boxT + (r + 0.5f) * cellH)
                    }
                    10 -> Offset(w * 0.5f, h * 0.09f)
                    11 -> Offset(w * 0.5f, h * 0.77f)
                    12 -> Offset(w * 0.12f, h * 0.43f)
                    else -> Offset(w * 0.88f, h * 0.43f)
                }
                val jitterX = ((idx % 3) - 1) * 5f
                val jitterY = (((idx / 3) % 3) - 1) * 4f
                return Offset(base.x + jitterX, base.y + jitterY)
            }

            paPitches.forEachIndexed { idx, dot ->
                val center = centerForPitch(dot, idx)
                val (fillCol, txtCol) = when (dot.call) {
                    "BALL" -> BallEmerald to Turf950
                    "SWINGING_STRIKE" -> OutCrimson to Color.White
                    else -> StrikeAmber to Turf950
                }
                drawCircle(color = Color.White, radius = 14.5f, center = center)
                drawCircle(color = fillCol, radius = 12.5f, center = center)
                numPaint.color = txtCol.toArgb()
                numPaint.textSize = 20f
                drawContext.canvas.nativeCanvas.drawText(
                    dot.seqNum.toString(),
                    center.x,
                    center.y + 7f,
                    numPaint,
                )
            }
        }
    }
}

@Composable
private fun PitchPadButton(
    label: String,
    sub: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
        contentPadding = PaddingValues(vertical = 13.dp, horizontal = 10.dp),
        modifier = modifier.height(66.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.82f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAtBatPad(
    st: DerivedGameState,
    oneTapAutopilot: Boolean,
    onToggleOneTap: () -> Unit,
    onSelectOutcome: (String) -> Unit,
) {
    BentoCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Quick At-Bat Outcomes", style = MaterialTheme.typography.titleMedium)
            SmallActionPill(
                text = if (oneTapAutopilot) "⚡ 1-Tap Auto: ON" else "1-Tap Auto: OFF",
                icon = Icons.Rounded.Bolt,
                containerColor = if (oneTapAutopilot) BallEmerald.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                onClick = onToggleOneTap,
            )
        }

        OutcomeCategorySection("Base Hits", Presets.HITS, BallEmerald.copy(alpha = 0.18f), onSelectOutcome)
        OutcomeCategorySection("Outs & Sacrifices", Presets.OUTS, OutCrimson.copy(alpha = 0.15f), onSelectOutcome)
        val filteredSpecial = remember(st.d3kEligible) {
            Presets.PASSES_AND_SPECIAL.filter { it.code != "D3K" || st.d3kEligible }
        }
        OutcomeCategorySection("Walks, Errors & Special", filteredSpecial, StrikeAmber.copy(alpha = 0.18f), onSelectOutcome)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutcomeCategorySection(
    title: String,
    items: List<PlayOutcomeDef>,
    tint: Color,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { def ->
                SmallActionPill(
                    text = "${def.shortLabel} • ${def.label}",
                    containerColor = tint,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = { onSelect(def.code) },
                )
            }
        }
    }
}

@Composable
private fun BoothScoreboardBody(
    game: GameModel? = null,
    st: DerivedGameState,
    vm: DiamondViewModel,
) {
    val context = LocalContext.current
    var showPaCueCards by remember { mutableStateOf(false) }
    var customPaScript by remember { mutableStateOf("") }
    val cueCards = remember(game, st) {
        if (game != null) ScoreEngine.buildPressBoxPaCueCards(game, st) else emptyList()
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Stadium Booth Scoreboard Controls", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Fast +/- scoreboard operator mode for press box or ballpark booth operation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SmallActionPill(
                text = if (showPaCueCards) "PA Script ▲" else "🎙 PA Cue Cards",
                containerColor = if (showPaCueCards) Gold400 else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (showPaCueCards) Turf950 else MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = { showPaCueCards = !showPaCueCards },
            )
        }

        if (showPaCueCards) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Press-Box PA Reader & Between-Inning Cue Cards",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        SmallActionPill(
                            text = "Stop PA",
                            icon = Icons.Rounded.Stop,
                            containerColor = OutCrimson.copy(alpha = 0.18f),
                            contentColor = OutCrimson,
                            onClick = { BallparkAudioController.stopSpeaking() },
                        )
                    }
                    cueCards.forEach { cue ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    StatusCapsule(
                                        text = cue.category,
                                        containerColor = Gold400,
                                        contentColor = Turf950,
                                    )
                                    Text(cue.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                                }
                                SmallActionPill(
                                    text = "🔊 Read PA",
                                    containerColor = BallEmerald.copy(alpha = 0.25f),
                                    onClick = { BallparkAudioController.speak(context, cue.spokenScript) },
                                )
                            }
                            Text(
                                text = cue.spokenScript,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModernTextField(
                            value = customPaScript,
                            onValueChange = { customPaScript = it },
                            label = "Custom Press-Box Announcement (Schedule / Concessions)",
                            modifier = Modifier.weight(1f),
                        )
                        SmallActionPill(
                            text = "🔊 Speak",
                            containerColor = Gold400,
                            contentColor = Turf950,
                            enabled = customPaScript.isNotBlank(),
                            onClick = { BallparkAudioController.speak(context, customPaScript.trim()) },
                        )
                    }
                }
            }
        }

        BoothCounterRow(
            label = "${st.away.name} (${st.away.shortName}) RUNS",
            value = st.away.runs,
            onMinus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "AWAY_RUN", delta = -1)) },
            onPlus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "AWAY_RUN", delta = 1)) },
        )
        BoothCounterRow(
            label = "${st.home.name} (${st.home.shortName}) RUNS",
            value = st.home.runs,
            onMinus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "HOME_RUN", delta = -1)) },
            onPlus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "HOME_RUN", delta = 1)) },
        )
        BoothCounterRow(
            label = "BALLS",
            value = st.balls,
            onMinus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "BALL", delta = -1)) },
            onPlus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "BALL", delta = 1)) },
        )
        BoothCounterRow(
            label = "STRIKES",
            value = st.strikes,
            onMinus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "STRIKE", delta = -1)) },
            onPlus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "STRIKE", delta = 1)) },
        )
        BoothCounterRow(
            label = "OUTS",
            value = st.outs,
            onMinus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "OUT", delta = -1)) },
            onPlus = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "OUT", delta = 1)) },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallActionPill(
                text = "Reset Count (0-0)",
                onClick = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "RESET_COUNT")) },
            )
            SmallActionPill(
                text = "+1 ${st.away.shortName} Hit",
                onClick = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "AWAY_HIT", delta = 1)) },
            )
            SmallActionPill(
                text = "+1 ${st.home.shortName} Hit",
                onClick = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "HOME_HIT", delta = 1)) },
            )
        }
        ExpressivePrimaryButton(
            text = "Advance to Next Half-Inning",
            modifier = Modifier.fillMaxWidth(),
            onClick = { vm.pushEvent(GameEvent(type = "BOOTH_ADJUST", target = "NEXT_HALF")) },
        )
    }
}

@Composable
private fun BoothCounterRow(
    label: String,
    value: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SmallActionPill(text = "−", onClick = onMinus)
                AnimatedScoreNumber(
                    score = value,
                    style = MaterialTheme.typography.headlineMedium,
                )
                SmallActionPill(
                    text = "+",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onPlus,
                )
            }
        }
    }
}

// =============================================================================
// LIVE SCORING MODAL BOTTOM SHEETS
// =============================================================================

@Composable
private fun LiveGameToolsSheet(
    game: GameModel,
    st: DerivedGameState,
    state: DiamondUiState,
    isProMatchup: Boolean,
    onDismiss: () -> Unit,
    onOpenShift: () -> Unit,
    onOpenRe24Matrix: () -> Unit = {},
    onOpenMandatoryPlay: () -> Unit = {},
    onOpenDoubleheaderFlip: () -> Unit = {},
    onOpenWristbandCallPad: () -> Unit = {},
    onOpenFirstAidVault: () -> Unit = {},
    onOpenBullpen: () -> Unit,
    onOpenCatcherPopTime: () -> Unit,
    onOpenRematchCard: () -> Unit,
    onOpenBroadcastCam: () -> Unit,
    onOpenCastQr: () -> Unit,
    onOpenDj: () -> Unit,
    onOpenScout: () -> Unit,
    onOpenPlateToolkit: () -> Unit,
    onOpenRulesToolkit: () -> Unit,
    onOpenUmpireZone: () -> Unit,
    onOpenUmpireCrewAndProtest: () -> Unit = {},
    onOpenBookDiscrepancy: () -> Unit = {},
    onOpenNfcHandoff: () -> Unit,
    onShareHandoff: () -> Unit,
    onStampOrResetClock: () -> Unit,
    onStampWeather: () -> Unit,
    onToggleLightningDelay: () -> Unit,
    onLinkGameVideo: () -> Unit,
    onSyncMlbFeed: () -> Unit,
    onTogglePa: () -> Unit,
    onToggleBatterySaver: () -> Unit = {},
    onTogglePressBoxThreePane: () -> Unit = {},
    onFairPlayRotate: () -> Unit,
    onOpenScorebook: () -> Unit,
    onExportUmpireCard: () -> Unit,
    onOpenRulesCheck: () -> Unit,
    onOpenOverride: () -> Unit,
    onEndHalf: () -> Unit,
    onEndOrReopenGame: () -> Unit,
) {
    ProBottomSheet(
        title = "Dugout & Broadcast Menu",
        subtitle = "${st.away.shortName} ${st.away.runs} — ${st.home.shortName} ${st.home.runs}${if (game.location.isNotBlank()) " • ${game.location}" else ""}",
        onDismiss = onDismiss,
    ) {
        // ---------------------------------------------------------------------
        // CATEGORY 1: STRATEGY, BULLPEN & SCOUTING
        // ---------------------------------------------------------------------
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Text(
                text = "1. Strategy, Bullpen & Scouting",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            TonalListTile(onClick = onOpenShift) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.SportsBaseball, contentDescription = null, tint = BallEmerald)
                    Column {
                        Text("Defensive Shift, Alignment Tag & Audit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("9-fielder spray alignment, per-play alignment stamp & Out% audit.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(onClick = onOpenRe24Matrix) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Analytics, contentDescription = null, tint = Gold400)
                        Column {
                            Text("RE24 Run-Expectancy & Bunt-vs-Swing Matrix", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Live 24-base-out P(≥1 Run) & Big-Inning math + Reg IV(i) Play Check.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SmallActionPill(
                        text = "Reg IV(i)",
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                        onClick = onOpenMandatoryPlay,
                    )
                }
            }
            TonalListTile(onClick = onOpenWristbandCallPad) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.SportsBaseball, contentDescription = null, tint = Gold400)
                        Column {
                            Text("3-Window Wristband Call-Pad & Cut-Out .PDF", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Flash giant 3-digit pitch/bunt/1st-3rd codes or print inserts.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SmallActionPill(
                        text = "First-Aid",
                        containerColor = OutCrimson.copy(alpha = 0.85f),
                        contentColor = Color.White,
                        onClick = onOpenFirstAidVault,
                    )
                }
            }
            TonalListTile(onClick = onOpenBullpen) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Bullpen Warmup & Tomorrow Horizon", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Track warmups and protect tomorrow's Pitch Smart arm eligibility.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(onClick = onOpenCatcherPopTime) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = BallEmerald)
                    Column {
                        Text("Catcher Pop-Time Dual-Tap Stopwatch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Time Mitt-Pop → 2B/3B Tag splits and save directly to catcher profile.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(onClick = onOpenScout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Dugout Pitcher Command Scout", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("2-strike put-away zones, fatigue alert & platoon splits.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SmallActionPill(
                        text = "Rematch .PNG",
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = onOpenRematchCard,
                    )
                }
            }
            if (st.rules.lineupMode == "continuous" && !st.isOver) {
                TonalListTile(onClick = onFairPlayRotate) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Fair-Play Auto-Rotate Defense", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ---------------------------------------------------------------------
        // CATEGORY 2: BROADCAST, CAMERA & AUDIO
        // ---------------------------------------------------------------------
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Text(
                text = "2. Broadcast, Camera & Audio",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            TonalListTile(onClick = onOpenBroadcastCam) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Scorebug Cam & ★ Highlight Clipper", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Record H.264 overlays or link an external game video.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SmallActionPill(
                        text = "Link MP4",
                        onClick = onLinkGameVideo,
                    )
                }
            }
            TonalListTile(onClick = onOpenCastQr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Local Wi-Fi TV Server, QR Cast & Co-Pilot", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Offline hotspot TV scoreboard, backstop QR & 6-digit sync.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    StatusCapsule(
                        text = when {
                            state.localTvServerPort > 0 -> "TV :${state.localTvServerPort}"
                            state.liveCastEnabled -> "LIVE"
                            else -> "QR / TV"
                        },
                        containerColor = if (state.localTvServerPort > 0 || state.liveCastEnabled) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (state.localTvServerPort > 0 || state.liveCastEnabled) Turf950 else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            TonalListTile(onClick = onOpenDj) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Ballpark DJ, Organ & Walk-Up .MP3s", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Stadium soundboard, batter walk-up fades & inning bumpers.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(onClick = onTogglePa) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Stadium PA Voice Announcer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    StatusCapsule(
                        text = if (state.paAnnouncerEnabled) "ON" else "OFF",
                        containerColor = if (state.paAnnouncerEnabled) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (state.paAnnouncerEnabled) Turf950 else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            TonalListTile(onClick = onToggleBatterySaver) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = if (state.batterySaverMode) BallEmerald else Gold400)
                        Column {
                            Text("Triple-Header Battery Saver", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("True-Black OLED zero-draw mode for 3–4 game tournament days.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    StatusCapsule(
                        text = if (state.batterySaverMode) "ON" else "OFF",
                        containerColor = if (state.batterySaverMode) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (state.batterySaverMode) Turf950 else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // CATEGORY 3: UMPIRE, RULES & FIELD OPS
        // ---------------------------------------------------------------------
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Text(
                text = "3. Umpire, Rules & Field Ops",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SmallActionPill(
                    text = "Plate & Timers",
                    icon = Icons.Rounded.Timer,
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPlateToolkit,
                )
                SmallActionPill(
                    text = "Rules & Bats",
                    icon = Icons.Rounded.Gavel,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenRulesToolkit,
                )
            }
            TonalListTile(onClick = onOpenRulesCheck) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("OBR 6.03(b) BOO & Situational Rules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Batting-out-of-order appeal solver, Infield Fly & D3K check.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(onClick = onOpenUmpireZone) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Umpire Strike-Zone Audit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Called-strike consistency & borderline calls by team.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(onClick = onOpenUmpireCrewAndProtest) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Gavel, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Umpire Crew Log, Fee Link & OBR 7.04 Protest", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val crewSub = if (game.rules.plateUmpire.isNotBlank()) {
                            "Plate: ${game.rules.plateUmpire}${if (game.rules.baseUmpires.isNotBlank()) " • Bases: ${game.rules.baseUmpires}" else ""}"
                        } else {
                            "Log officials, send game cash to Fee Ledger, or stamp a rule protest."
                        }
                        Text(crewSub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SmallActionPill(
                    text = if (st.rules.weatherSummary.isNotBlank()) "Weather ✓" else "Stamp Weather",
                    icon = Icons.Rounded.CloudSync,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = onStampWeather,
                )
                SmallActionPill(
                    text = if (st.lightningDelayEpochMs > 0L) "End Delay" else "⚡ 30:00 Delay",
                    icon = Icons.Rounded.Bolt,
                    containerColor = if (st.lightningDelayEpochMs > 0L) BallEmerald else OutCrimson.copy(alpha = 0.16f),
                    contentColor = if (st.lightningDelayEpochMs > 0L) Turf950 else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleLightningDelay,
                )
            }
        }

        // ---------------------------------------------------------------------
        // CATEGORY 4: GAME CONTROL, HANDOFF & FIXES
        // ---------------------------------------------------------------------
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Text(
                text = "4. Game Control, Handoff & Fixes",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            if (isProMatchup) {
                ExpressivePrimaryButton(
                    text = if (state.isSyncingLiveMlbFeed) "Syncing Live MLB Feed..." else "Sync Live MLB Play-by-Play",
                    icon = Icons.Rounded.CloudSync,
                    enabled = !state.isSyncingLiveMlbFeed,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onSyncMlbFeed,
                )
            }
            TonalListTile(onClick = onOpenScorebook) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = Gold400)
                    Text("Switch to Paper Scorebook, Box & Recap", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                }
            }
            TonalListTile(onClick = onTogglePressBoxThreePane) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Analytics, contentDescription = null, tint = BallEmerald)
                    Column {
                        Text(
                            text = if (state.pressBoxThreePaneEnabled) "✓ 3-Pane Press-Box Master Desk Active (Tap to Exit)"
                            else "3-Pane Press-Box Master Desk (Tablet / Landscape)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Displays Lineups & Bullpen + Interactive Diamond Pad + Live Paper Scorebook Grid side-by-side.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            TonalListTile(onClick = onOpenDoubleheaderFlip) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Doubleheader Game 2 Instant Flip", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Swap Home/Visitor, carry Pitch Smart lockouts & rotate batting order.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(onClick = onOpenBookDiscrepancy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Analytics, contentDescription = null, tint = BallEmerald)
                    Column {
                        Text("5-Second Scorebook Discrepancy Checker", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Reconcile Home vs. Visitor Runs, Outs, LOB & Proper Batter in seconds.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(onClick = onOpenNfcHandoff) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Nfc, contentDescription = null, tint = Gold400)
                    Column {
                        Text("NFC Tap / Offline QR Scorekeeper Handoff", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Tap phones or scan QR to hand off the live game book in 2 seconds.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(onClick = onShareHandoff) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Share Mid-Game Handoff File (.JSON)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            TonalListTile(onClick = onExportUmpireCard) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("4-Copy Umpire Lineup Card (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            TonalListTile(onClick = onStampOrResetClock) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (st.firstPitchEpochMs > 0L) "Reset First-Pitch Game Clock" else "Start First-Pitch Game Clock",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            TonalListTile(onClick = onOpenOverride) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Manual Count, Outs & Base Override", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (!st.isOver) {
                    OutlinedButton(
                        onClick = onEndHalf,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("End Half-Inning")
                    }
                }
                ExpressivePrimaryButton(
                    text = if (!st.isOver) "Mark Game Final" else "Reopen Live Game",
                    icon = if (!st.isOver) Icons.Rounded.CheckCircle else Icons.Rounded.Refresh,
                    modifier = Modifier.weight(1f),
                    onClick = onEndOrReopenGame,
                )
            }
        }
    }
}

@Composable
internal fun InPlayOutcomePickerSheet(
    st: DerivedGameState,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    ProBottomSheet(
        title = "Ball-In-Play Outcome",
        subtitle = "Tap an outcome to record play, fielding notation, and spray location.",
        onDismiss = onDismiss,
    ) {
        OutcomeCategorySection("Base Hits", Presets.HITS, BallEmerald.copy(alpha = 0.2f), onPick)
        OutcomeCategorySection(
            "Outs & Sacrifices",
            Presets.OUTS.filter { it.code !in setOf("K", "KC") },
            OutCrimson.copy(alpha = 0.16f),
            onPick,
        )
        OutcomeCategorySection(
            "Errors, Fielder's Choice & Special",
            Presets.PASSES_AND_SPECIAL.filter { it.code != "D3K" || st.d3kEligible },
            StrikeAmber.copy(alpha = 0.2f),
            onPick,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlayConfirmationSheet(
    code: String,
    st: DerivedGameState,
    fromQuickMode: Boolean,
    initialAlignment: String = "STANDARD",
    onAlignmentChanged: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (GameEvent) -> Unit,
) {
    val defaults = remember(code, st.bases, st.outs) {
        ScoreEngine.getSmartRunnerDefaults(code, st.bases, st.outs)
    }
    var batterTo by remember(defaults) { mutableIntStateOf(defaults.batterTo) }
    var batterOut by remember(defaults) { mutableStateOf(defaults.batterOut) }
    var runnerMoves by remember(defaults) { mutableStateOf(defaults.moves) }
    var notation by remember(code) {
        mutableStateOf(Presets.NOTATION_PRESETS[code]?.firstOrNull() ?: code)
    }
    var hitZone by remember { mutableStateOf("") }
    var contactQuality by remember { mutableStateOf("") } // "", "BARREL", "LINER", "MEDIUM", "SOFT"
    var shortGameStyle by remember(code) {
        mutableStateOf(if (code == "SAC") "PUSH_BUNT" else "")
    }
    var defAlignment by remember(initialAlignment) { mutableStateOf(initialAlignment) }
    var homeToFirstSec by remember { mutableDoubleStateOf(0.0) }
    var h2fStartNano by remember { mutableLongStateOf(0L) }
    var sprayX by remember { mutableStateOf<Float?>(null) }
    var sprayY by remember { mutableStateOf<Float?>(null) }
    var pitchesAdded by remember(code, fromQuickMode) {
        val defaultP = when {
            code == "IBB" && st.rules.autoIBBZeroPitches -> 0
            !fromQuickMode -> 1
            code in setOf("BB") -> 4
            code in setOf("K", "KC", "D3K") -> 3
            else -> 1
        }
        mutableIntStateOf(defaultP)
    }

    ProBottomSheet(
        title = "Confirm Play: $code",
        subtitle = "Tap field spray location and verify runner destinations.",
        onDismiss = onDismiss,
    ) {
        val presetNotations = Presets.NOTATION_PRESETS[code].orEmpty()
        if (presetNotations.isNotEmpty()) {
            Text("Quick Scorebook Notation", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                presetNotations.forEach { n ->
                    FilterChip(
                        selected = notation == n,
                        onClick = { notation = n },
                        label = { Text(n) },
                    )
                }
            }
        }

        ModernTextField(
            value = notation,
            onValueChange = { notation = it },
            label = "Scorebook Notation (e.g., 6-3, F8, 1B)",
            modifier = Modifier.fillMaxWidth(),
        )

        Text("Tap Field Spray Location", style = MaterialTheme.typography.labelMedium)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Turf900),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / size.width.toFloat()).coerceIn(0.06f, 0.94f)
                            val ny = (offset.y / size.height.toFloat()).coerceIn(0.06f, 0.90f)
                            sprayX = nx
                            sprayY = ny
                            hitZone = ScoreEngine.zoneFromSprayCoords(nx, ny)
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val home = Offset(w * 0.5f, h * 0.88f)
                drawLine(Color.White.copy(alpha = 0.45f), home, Offset(w * 0.06f, h * 0.28f), strokeWidth = 2f)
                drawLine(Color.White.copy(alpha = 0.45f), home, Offset(w * 0.94f, h * 0.28f), strokeWidth = 2f)
                val inf = Path().apply {
                    moveTo(home.x, home.y)
                    lineTo(w * 0.72f, h * 0.55f)
                    lineTo(w * 0.50f, h * 0.26f)
                    lineTo(w * 0.28f, h * 0.55f)
                    close()
                }
                drawPath(inf, color = ClayDirt.copy(alpha = 0.55f))
                drawPath(inf, color = Color.White.copy(alpha = 0.55f), style = Stroke(width = 1.6f))
                val sx = sprayX
                val sy = sprayY
                if (sx != null && sy != null) {
                    val dst = Offset(w * sx, h * sy)
                    drawLine(Gold400, home, dst, strokeWidth = 3.5f)
                    drawCircle(Gold400, radius = 8f, center = dst)
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Presets.HIT_ZONES.forEach { z ->
                FilterChip(
                    selected = hitZone == z,
                    onClick = {
                        if (hitZone == z) {
                            hitZone = ""
                            sprayX = null
                            sprayY = null
                        } else {
                            hitZone = z
                            val defCoords = ScoreEngine.defaultSprayCoordsForZone(z, code in setOf("2B", "3B", "HR"))
                            sprayX = defCoords?.first
                            sprayY = defCoords?.second
                        }
                    },
                    label = { Text(z) },
                )
            }
        }

        if (code !in setOf("K", "KC", "D3K", "BB", "IBB", "HBP", "CI")) {
            Text(
                text = "1-Tap Contact Quality (Optional — Feeds Hard-Hit % & Soft %):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "BARREL" to "🔥 Barrel",
                    "LINER" to "⚡ Hard Liner",
                    "MEDIUM" to "⚾ Medium",
                    "SOFT" to "🪶 Soft / Roll",
                ).forEach { (cqKey, cqLbl) ->
                    FilterChip(
                        selected = contactQuality == cqKey,
                        onClick = { contactQuality = if (contactQuality == cqKey) "" else cqKey },
                        label = { Text(cqLbl) },
                    )
                }
            }

            // Wave 7: Fastpitch Short-Game / Slap-Hitting Tagging + Home-to-1B Beat-Time Stopwatch
            if (st.sport == "softball" || code in setOf("BUNT1B", "SAC", "1B", "GO", "FC", "ROE")) {
                Text(
                    text = if (st.sport == "softball") "Fastpitch Slap / Short-Game & H→1B Beat-Time:" else "Short-Game / Bunt Style & H→1B Split (Optional):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Presets.SHORT_GAME_STYLES.forEach { (sgKey, sgLbl) ->
                        FilterChip(
                            selected = shortGameStyle == sgKey,
                            onClick = { shortGameStyle = if (shortGameStyle == sgKey) "" else sgKey },
                            label = { Text(sgLbl) },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallActionPill(
                        text = if (h2fStartNano > 0L) "TAP 1B BAG!" else "⏱ Contact → 1B",
                        containerColor = if (h2fStartNano > 0L) OutCrimson else Gold400.copy(alpha = 0.25f),
                        contentColor = if (h2fStartNano > 0L) Color.White else MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            if (h2fStartNano == 0L) {
                                h2fStartNano = System.nanoTime()
                            } else {
                                val elapsed = (System.nanoTime() - h2fStartNano) / 1_000_000_000.0
                                h2fStartNano = 0L
                                if (elapsed in 2.10..8.50) {
                                    homeToFirstSec = (elapsed * 100.0).roundToInt() / 100.0
                                }
                            }
                        },
                    )
                    SmallActionPill(
                        text = "−",
                        onClick = {
                            homeToFirstSec = if (homeToFirstSec <= 2.25) 0.0 else max(0.0, homeToFirstSec - 0.05)
                        },
                    )
                    Text(
                        text = if (homeToFirstSec > 0.0) String.format(Locale.US, "%.2fs", homeToFirstSec) else "—",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    SmallActionPill(
                        text = "+",
                        onClick = {
                            homeToFirstSec = if (homeToFirstSec <= 0.0) {
                                if (st.sport == "softball") 2.85 else 4.20
                            } else (homeToFirstSec + 0.05).coerceAtMost(8.50)
                        },
                    )
                }
            }
        }

        // Batter Destination
        Text(
            text = "Batter (${st.currentBatter?.name ?: "Batter"}):",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                Triple("Out", true, 0),
                Triple("1B", false, 1),
                Triple("2B", false, 2),
                Triple("3B", false, 3),
                Triple("Home (Run)", false, 4),
            ).forEach { (lbl, isOut, dest) ->
                FilterChip(
                    selected = (batterOut && isOut) || (!batterOut && batterTo == dest),
                    onClick = {
                        batterOut = isOut
                        batterTo = dest
                    },
                    label = { Text(lbl) },
                )
            }
        }

        // Runner Destinations
        runnerMoves.forEachIndexed { idx, mv ->
            val occ = st.bases[mv.from]
            val pl = occ?.let { st.offense.findPlayer(it.playerId) }
            Text(
                text = "Runner on ${mv.from}B (${pl?.let { "#${it.number} ${it.name}" } ?: "Runner"}):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple("Stay ${mv.from}B", false, mv.from),
                    Triple("2B", false, 2),
                    Triple("3B", false, 3),
                    Triple("Score", false, 4),
                    Triple("Out", true, mv.from),
                ).filter { (_, isOut, dest) -> isOut || dest >= mv.from }.forEach { (lbl, isOut, dest) ->
                    FilterChip(
                        selected = (mv.out && isOut) || (!mv.out && mv.to == dest),
                        onClick = {
                            runnerMoves = runnerMoves.toMutableList().also { list ->
                                list[idx] = mv.copy(
                                    to = dest,
                                    out = isOut,
                                    scored = !isOut && dest == 4,
                                    rbi = !isOut && dest == 4 && code !in setOf("ROE", "DP"),
                                )
                            }
                        },
                        label = { Text(lbl) },
                    )
                }
            }
        }

        if (fromQuickMode) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Pitches on PA:", style = MaterialTheme.typography.labelMedium)
                SmallActionPill(text = "−", onClick = { pitchesAdded = max(0, pitchesAdded - 1) })
                Text(pitchesAdded.toString(), fontWeight = FontWeight.Bold)
                SmallActionPill(text = "+", onClick = { pitchesAdded += 1 })
            }
        }

        if (code !in setOf("BB", "IBB", "HBP", "K", "KC", "D3K", "CI")) {
            Text("Defensive Alignment Tag:", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScoreEngine.DEFENSIVE_ALIGNMENT_OPTIONS.forEach { (aCode, aLbl) ->
                    FilterChip(
                        selected = defAlignment == aCode,
                        onClick = {
                            defAlignment = aCode
                            onAlignmentChanged(aCode)
                        },
                        label = { Text(aLbl) },
                    )
                }
            }
        }

        ExpressivePrimaryButton(
            text = "Record Play",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onConfirm(
                    GameEvent(
                        type = "PLAY",
                        code = code,
                        notation = notation.ifBlank { code },
                        location = hitZone,
                        fromQuickMode = fromQuickMode,
                        pitchesAdded = pitchesAdded,
                        strikesAdded = if (code == "BB" || code == "HBP") 0 else max(1, pitchesAdded - 1),
                        batterTo = batterTo,
                        batterOut = batterOut,
                        runnerMoves = runnerMoves,
                        sprayX = sprayX,
                        sprayY = sprayY,
                        contactQuality = contactQuality,
                        shortGameStyle = shortGameStyle,
                        homeToFirstSec = homeToFirstSec,
                        defensiveAlignment = if (code !in setOf("BB", "IBB", "HBP", "K", "KC", "D3K", "CI")) defAlignment else "",
                    )
                )
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RunnerActionSheet(
    game: GameModel,
    baseNum: Int,
    st: DerivedGameState,
    onDismiss: () -> Unit,
    onDispatch: (GameEvent) -> Unit,
) {
    val occ = st.bases[baseNum]
    val runner = occ?.let { st.offense.findPlayer(it.playerId) }
    val nextBase = (baseNum + 1).coerceAtMost(4)
    val guidance = remember(game, st, baseNum) {
        ScoreEngine.buildRunnerReplacementOptions(game, st, baseNum)
    }

    ProBottomSheet(
        title = "${baseNum}B Runner: ${runner?.let { "#${it.number} ${it.name}" } ?: "Runner"}${if (guidance.runnerDefensiveRole.isNotBlank()) " (${guidance.runnerDefensiveRole})" else ""}",
        subtitle = guidance.ruleSummaryBanner,
        onDismiss = onDismiss,
    ) {
        Text("Baserunning Events", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (st.rules.allowSteals) {
                SmallActionPill(
                    text = if (nextBase == 4) "Steal Home (SB)" else "Steal ${nextBase}B (SB)",
                    containerColor = BallEmerald.copy(alpha = 0.22f),
                    onClick = {
                        onDispatch(
                            GameEvent(
                                type = "RUNNER_EVENT",
                                action = "SB",
                                runnerMoves = listOf(RunnerMove(baseNum, nextBase, scored = nextBase == 4)),
                            )
                        )
                    },
                )
                SmallActionPill(
                    text = "Caught Stealing (CS)",
                    containerColor = OutCrimson.copy(alpha = 0.2f),
                    onClick = {
                        onDispatch(
                            GameEvent(
                                type = "RUNNER_EVENT",
                                action = "CS",
                                runnerMoves = listOf(RunnerMove(baseNum, nextBase, out = true)),
                            )
                        )
                    },
                )
            }
            SmallActionPill(
                text = "Pickoff Safe (0 Pitches)",
                containerColor = Gold400.copy(alpha = 0.24f),
                onClick = {
                    onDispatch(
                        GameEvent(
                            type = "RUNNER_EVENT",
                            action = "PICKOFF_SAFE",
                            base = baseNum,
                        )
                    )
                },
            )
            SmallActionPill(
                text = "Pickoff Out (PO)",
                containerColor = OutCrimson.copy(alpha = 0.2f),
                onClick = {
                    onDispatch(
                        GameEvent(
                            type = "RUNNER_EVENT",
                            action = "PO",
                            notation = if (baseNum == 2) "1-6" else if (baseNum == 3) "1-5" else "1-3",
                            runnerMoves = listOf(RunnerMove(baseNum, baseNum, out = true)),
                        )
                    )
                },
            )
            if (st.sport == "softball") {
                SmallActionPill(
                    text = "Look-Back Rule Out",
                    containerColor = OutCrimson.copy(alpha = 0.22f),
                    onClick = {
                        onDispatch(
                            GameEvent(
                                type = "RUNNER_EVENT",
                                action = "LOOK_BACK_OUT",
                                base = baseNum,
                                runnerMoves = listOf(RunnerMove(baseNum, baseNum, out = true)),
                            )
                        )
                    },
                )
            }
            if (st.sport == "softball" || !st.rules.proRules) {
                SmallActionPill(
                    text = "Left Base Early Out",
                    containerColor = OutCrimson.copy(alpha = 0.20f),
                    onClick = {
                        onDispatch(
                            GameEvent(
                                type = "RUNNER_EVENT",
                                action = "LEAVING_EARLY_OUT",
                                base = baseNum,
                                runnerMoves = listOf(RunnerMove(baseNum, baseNum, out = true)),
                            )
                        )
                    },
                )
            }
            SmallActionPill(
                text = "Wild Pitch (+1 Base)",
                onClick = {
                    onDispatch(
                        GameEvent(
                            type = "RUNNER_EVENT",
                            action = "WP",
                            runnerMoves = listOf(RunnerMove(baseNum, nextBase, scored = nextBase == 4)),
                        )
                    )
                },
            )
            SmallActionPill(
                text = "Passed Ball (+1 Base)",
                onClick = {
                    onDispatch(
                        GameEvent(
                            type = "RUNNER_EVENT",
                            action = "PB",
                            runnerMoves = listOf(RunnerMove(baseNum, nextBase, scored = nextBase == 4)),
                        )
                    )
                },
            )
            SmallActionPill(
                text = "Balk (All +1)",
                onClick = {
                    val allMoves = listOf(3, 2, 1).mapNotNull { b ->
                        if (st.bases[b] != null) RunnerMove(b, minOf(4, b + 1), scored = b == 3) else null
                    }
                    onDispatch(GameEvent(type = "RUNNER_EVENT", action = "BK", runnerMoves = allMoves))
                },
            )
            if (st.sport == "softball" && !st.rules.coachPitch) {
                SmallActionPill(
                    text = "Illegal Pitch (Ball + All +1)",
                    containerColor = StrikeAmber.copy(alpha = 0.25f),
                    onClick = {
                        onDispatch(
                            GameEvent(
                                type = "PRO_EVENT",
                                action = "ILLEGAL_PITCH",
                                mode = "BALL_AND_ADVANCE",
                            )
                        )
                    },
                )
            }
            if (baseNum < 3) {
                SmallActionPill(
                    text = "Score Run",
                    containerColor = Gold400.copy(alpha = 0.3f),
                    onClick = {
                        onDispatch(
                            GameEvent(
                                type = "RUNNER_EVENT",
                                action = "ADV",
                                runnerMoves = listOf(RunnerMove(baseNum, 4, scored = true)),
                            )
                        )
                    },
                )
            }
        }

        if (guidance.candidates.isNotEmpty()) {
            Text(
                text = if (guidance.isBatteryCourtesyEligible) "Courtesy Runner (${guidance.runnerDefensiveRole}) & Pinch Runner Eligibility" else "Pinch Runner Bench Options",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            guidance.candidates.take(10).forEach { cand ->
                val rep = cand.player
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            JerseyAvatarBadge(number = rep.number, teamColorHex = st.offense.colorHex, size = 30.dp)
                            Column {
                                Text(rep.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (cand.crBadgeText.isNotBlank()) {
                                    Text(
                                        text = cand.crBadgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (cand.isRecommendedCr) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (cand.isRecommendedCr) FontWeight.ExtraBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (cand.crEligible) {
                                SmallActionPill(
                                    text = if (cand.isRecommendedCr) "★ Courtesy" else "Courtesy",
                                    containerColor = if (cand.isRecommendedCr) Gold400 else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (cand.isRecommendedCr) Turf950 else MaterialTheme.colorScheme.onSecondaryContainer,
                                    onClick = {
                                        onDispatch(
                                            GameEvent(
                                                type = "RUNNER_EVENT",
                                                action = "COURTESY_RUNNER",
                                                base = baseNum,
                                                replacementPlayerId = rep.playerId,
                                            )
                                        )
                                    },
                                )
                            }
                            if (cand.prEligible) {
                                SmallActionPill(
                                    text = "Pinch Run",
                                    onClick = {
                                        onDispatch(
                                            GameEvent(
                                                type = "RUNNER_EVENT",
                                                action = "PINCH_RUNNER",
                                                base = baseNum,
                                                replacementPlayerId = rep.playerId,
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Unified Substitutions Bottom Sheet combining Mound/Defense swaps & Lineup/Pinch-Hitter subs
 * with v19.0.0 Rulebook Re-Entry Guardrails & 1-tap Bullpen Warmup Horizon!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SubstitutionsSheet(
    game: GameModel,
    st: DerivedGameState,
    initialTab: String,
    initialDefPos: String,
    onOpenBullpenWarmup: () -> Unit = {},
    onDismiss: () -> Unit,
    onApplyDefense: (String, Map<String, String>, String) -> Unit,
    onApplyLineup: (GameEvent) -> Unit,
) {
    var mode by remember { mutableStateOf(initialTab) } // "defense" | "lineup"
    var defSideKey by remember { mutableStateOf(st.defenseKey) }
    val defSide = if (defSideKey == "away") st.away else st.home
    var targetPos by remember { mutableStateOf(initialDefPos) }
    var draftDefense by remember(defSide) { mutableStateOf(defSide.defense) }

    var offSideKey by remember { mutableStateOf(st.offenseKey) }
    val offSide = if (offSideKey == "away") st.away else st.home
    var slotIdx by remember(offSide) { mutableIntStateOf(offSide.batterIdx.coerceIn(0, max(0, offSide.lineup.lastIndex))) }
    var customNum by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }

    val defPositions = remember(st.rules.fourOutfielders) {
        buildList {
            addAll(listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF"))
            if (st.rules.fourOutfielders) add("SF")
        }
    }

    ProBottomSheet(
        title = "Substitutions & Bullpen",
        subtitle = "Manage pitching changes, defensive switches, and pinch hitters.",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "defense" to "Mound & Defense",
                "lineup" to "Lineup & Pinch Hit",
            ),
            selected = mode,
            onSelect = { mode = it },
        )

        if (mode == "defense") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SegmentedPillRow(
                    options = listOf("away" to st.away.shortName, "home" to st.home.shortName),
                    selected = defSideKey,
                    onSelect = { defSideKey = it },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                SmallActionPill(
                    text = "🔥 Pen Horizon",
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = onOpenBullpenWarmup,
                )
            }

            Text("1. Defensive Position to Assign:", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                defPositions.forEach { pos ->
                    val assigned = draftDefense[pos]?.let { defSide.findPlayer(it) }
                    FilterChip(
                        selected = targetPos == pos,
                        onClick = { targetPos = pos },
                        label = { Text(if (assigned != null) "$pos (#${assigned.number})" else pos) },
                    )
                }
            }

            val selectedPitcherId = draftDefense["P"] ?: ""
            val tbmWarning = st.threeBatterStatus?.let {
                !it.met && defSideKey == st.defenseKey && selectedPitcherId != defSide.defense["P"]
            } == true

            if (tbmWarning) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StrikeAmber.copy(alpha = 0.22f),
                ) {
                    Text(
                        text = "3-Batter Minimum Notice: Current pitcher has faced ${st.threeBatterStatus?.bf ?: 0}/3 batters this half-inning (allowed for injury).",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Text("2. Select Player for $targetPos (${defSide.name}):", style = MaterialTheme.typography.labelMedium)
            val candidates = remember(defSide, targetPos) {
                defSide.roster.sortedBy { if (it.primaryPos == targetPos) 0 else 1 }
            }
            candidates.forEach { pl ->
                val burnedPitcher = targetPos == "P" && !st.rules.allowReEntry && defSide.burnedPitcherIds.contains(pl.playerId)
                val isAssigned = draftDefense[targetPos] == pl.playerId
                TonalListTile(
                    onClick = if (!burnedPitcher) ({
                        val next = draftDefense.toMutableMap()
                        val prevHolder = draftDefense[targetPos]
                        val otherPos = next.entries.firstOrNull { it.key != targetPos && it.value == pl.playerId }?.key
                        if (otherPos != null && prevHolder != null) {
                            next[otherPos] = prevHolder
                        }
                        next[targetPos] = pl.playerId
                        draftDefense = next
                    }) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            JerseyAvatarBadge(number = pl.number, teamColorHex = defSide.colorHex, size = 34.dp)
                            Column {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isAssigned) FontWeight.ExtraBold else FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${pl.throwsHand}HP • Primary ${pl.primaryPos}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (isAssigned) {
                            StatusCapsule(text = targetPos, containerColor = BallEmerald, contentColor = Turf950)
                        } else if (burnedPitcher) {
                            StatusCapsule(
                                text = "BURNED",
                                containerColor = OutCrimson.copy(alpha = 0.2f),
                                contentColor = OutCrimson,
                            )
                        }
                    }
                }
            }

            ExpressivePrimaryButton(
                text = "Save Mound & Defense",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val pName = draftDefense[targetPos]?.let { defSide.findPlayer(it)?.name } ?: targetPos
                    onApplyDefense(defSideKey, draftDefense, "$targetPos -> $pName")
                },
            )
        } else {
            SegmentedPillRow(
                options = listOf("away" to st.away.shortName, "home" to st.home.shortName),
                selected = offSideKey,
                onSelect = { offSideKey = it },
            )

            // Wave 7: Visual 10-Slot Fastpitch DP <-> FLEX Linkage & Compression Board (10 -> 9 -> 10)
            if (st.rules.lineupMode == "dpflex") {
                val dpFlex = remember(game, st, offSideKey) {
                    ScoreEngine.inspectDpFlexLinkage(game, st, offSideKey)
                }
                if (dpFlex.isDpFlexGame) {
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "10-Slot DP ↔ FLEX Board",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            StatusCapsule(
                                text = dpFlex.activeCountBadge,
                                containerColor = if (dpFlex.isCompressedToNine) StrikeAmber else BallEmerald,
                                contentColor = Turf950,
                            )
                        }
                        Text(
                            text = "DP (Slot #${dpFlex.dpSlotIdx + 1}): ${dpFlex.originalDp?.let { "#${it.number} ${it.name}" } ?: "—"}  ↔  FLEX (#10 • ${dpFlex.flexDefensivePos}): ${dpFlex.originalFlex?.let { "#${it.number} ${it.name}" } ?: "—"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = dpFlex.ruleSummaryNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (dpFlex.canFlexBatForDp) {
                                SmallActionPill(
                                    text = "FLEX Bats for DP (10→9)",
                                    containerColor = Gold400,
                                    contentColor = Turf950,
                                    onClick = {
                                        onApplyLineup(
                                            GameEvent(
                                                type = "DP_FLEX_ACTION",
                                                side = offSideKey,
                                                mode = "FLEX_BATS_FOR_DP",
                                            )
                                        )
                                    },
                                )
                            }
                            if (dpFlex.canDpDefendForFlex) {
                                SmallActionPill(
                                    text = "DP Plays ${dpFlex.flexDefensivePos} for FLEX (10→9)",
                                    containerColor = BallEmerald.copy(alpha = 0.25f),
                                    onClick = {
                                        onApplyLineup(
                                            GameEvent(
                                                type = "DP_FLEX_ACTION",
                                                side = offSideKey,
                                                mode = "DP_DEFENDS_FOR_FLEX",
                                            )
                                        )
                                    },
                                )
                            }
                            if (dpFlex.canRestoreTenSlot) {
                                SmallActionPill(
                                    text = "Restore 10-Slot DP + FLEX (9→10)",
                                    containerColor = Gold400,
                                    contentColor = Turf950,
                                    onClick = {
                                        onApplyLineup(
                                            GameEvent(
                                                type = "DP_FLEX_ACTION",
                                                side = offSideKey,
                                                mode = "RESTORE_10_SLOT",
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Text("1. Choose Batting Order Slot:", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                offSide.lineup.forEachIndexed { idx, s ->
                    FilterChip(
                        selected = idx == slotIdx,
                        onClick = { slotIdx = idx },
                        label = { Text("${idx + 1}. #${s.number} ${s.name.substringAfterLast(' ')}") },
                    )
                }
            }

            val inLineupIds = offSide.lineup.map { it.playerId }.toSet()
            val benchWithChecks = offSide.roster
                .filter { p -> !inLineupIds.contains(p.playerId) }
                .map { p -> p to ScoreEngine.evaluateLineupSubLegality(game, st, offSideKey, slotIdx, p.playerId) }
                .filter { (_, chk) -> chk.isAllowed || chk.hasRulebookWarning }

            if (benchWithChecks.isNotEmpty()) {
                Text("2. Tap Bench Player to Sub In (Rulebook Re-Entry Guardrail Active):", style = MaterialTheme.typography.labelMedium)
                benchWithChecks.forEach { (pl, legality) ->
                    TonalListTile(
                        onClick = if (legality.isAllowed) ({
                            onApplyLineup(
                                GameEvent(
                                    type = "LINEUP_SUB",
                                    side = offSideKey,
                                    mode = "sub",
                                    slotIdx = slotIdx,
                                    subPlayer = pl,
                                )
                            )
                        }) else null,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                JerseyAvatarBadge(number = pl.number, teamColorHex = offSide.colorHex, size = 34.dp)
                                Column {
                                    Text("${pl.name} (${pl.bats}/${pl.throwsHand} • ${pl.primaryPos})", fontWeight = FontWeight.SemiBold)
                                    if (legality.warningExplanation.isNotBlank()) {
                                        Text(
                                            text = legality.warningExplanation,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (legality.hasRulebookWarning) OutCrimson else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                            StatusCapsule(
                                text = legality.badgeText,
                                containerColor = when {
                                    !legality.isAllowed -> OutCrimson.copy(alpha = 0.20f)
                                    legality.hasRulebookWarning -> StrikeAmber.copy(alpha = 0.28f)
                                    else -> BallEmerald.copy(alpha = 0.22f)
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            Text("Or Add Walk-Up / Late Player:", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(
                    value = customNum,
                    onValueChange = { customNum = it },
                    label = "#",
                    modifier = Modifier.width(80.dp),
                )
                ModernTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = "Player Name",
                    modifier = Modifier.weight(1f),
                )
            }
            if (customName.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressivePrimaryButton(
                        text = "Sub Into Slot #${slotIdx + 1}",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onApplyLineup(
                                GameEvent(
                                    type = "LINEUP_SUB",
                                    side = offSideKey,
                                    mode = "sub",
                                    slotIdx = slotIdx,
                                    subPlayer = LineupSlot("pl_${System.nanoTime()}", customNum.ifBlank { "0" }, customName.trim()),
                                )
                            )
                        },
                    )
                    SmallActionPill(
                        text = "+ Bottom",
                        onClick = {
                            onApplyLineup(
                                GameEvent(
                                    type = "LINEUP_SUB",
                                    side = offSideKey,
                                    mode = "add",
                                    subPlayer = LineupSlot("pl_${System.nanoTime()}", customNum.ifBlank { "0" }, customName.trim()),
                                )
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualOverrideSheet(
    st: DerivedGameState,
    onDismiss: () -> Unit,
    onApply: (GameEvent) -> Unit,
) {
    var balls by remember { mutableIntStateOf(st.balls) }
    var strikes by remember { mutableIntStateOf(st.strikes) }
    var outs by remember { mutableIntStateOf(st.outs) }
    var batterIdx by remember { mutableIntStateOf(st.offense.batterIdx) }
    var b1 by remember { mutableStateOf(st.bases[1]?.playerId ?: "") }
    var b2 by remember { mutableStateOf(st.bases[2]?.playerId ?: "") }
    var b3 by remember { mutableStateOf(st.bases[3]?.playerId ?: "") }

    ProBottomSheet(
        title = "Manual Situation Override",
        subtitle = "Adjust count, outs, active batter slot, or base occupancy.",
        onDismiss = onDismiss,
    ) {
        Text("Balls: $balls", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..3).forEach { v -> FilterChip(selected = balls == v, onClick = { balls = v }, label = { Text("$v B") }) }
        }
        Text("Strikes: $strikes", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..2).forEach { v -> FilterChip(selected = strikes == v, onClick = { strikes = v }, label = { Text("$v S") }) }
        }
        Text("Outs: $outs", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..2).forEach { v -> FilterChip(selected = outs == v, onClick = { outs = v }, label = { Text("$v Out") }) }
        }

        Text("Current Batter Slot:", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            st.offense.lineup.forEachIndexed { idx, pl ->
                FilterChip(
                    selected = batterIdx == idx,
                    onClick = { batterIdx = idx },
                    label = { Text("${idx + 1}. #${pl.number} ${pl.name.substringAfterLast(' ')}") },
                )
            }
        }

        listOf(
            Triple(1, b1) { v: String -> b1 = v },
            Triple(2, b2) { v: String -> b2 = v },
            Triple(3, b3) { v: String -> b3 = v },
        ).forEach { (baseNum, curId, setter) ->
            Text("${baseNum}B Runner:", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(selected = curId.isBlank(), onClick = { setter("") }, label = { Text("Empty") })
                st.offense.lineup.forEach { pl ->
                    FilterChip(
                        selected = curId == pl.playerId,
                        onClick = { setter(pl.playerId) },
                        label = { Text("#${pl.number} ${pl.name.substringAfterLast(' ')}") },
                    )
                }
            }
        }

        ExpressivePrimaryButton(
            text = "Apply Situation",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val baseMap = mutableMapOf<Int, String>()
                if (b1.isNotBlank()) baseMap[1] = b1
                if (b2.isNotBlank()) baseMap[2] = b2
                if (b3.isNotBlank()) baseMap[3] = b3
                onApply(
                    GameEvent(
                        type = "MANUAL_OVERRIDE",
                        overrideBalls = balls,
                        overrideStrikes = strikes,
                        overrideOuts = outs,
                        overrideBatterIdx = batterIdx,
                        overrideBases = baseMap,
                    )
                )
            },
        )
    }
}

@Composable
private fun AbsChallengeSheet(
    st: DerivedGameState,
    hasPriorPitch: Boolean,
    onDismiss: () -> Unit,
    onOverturnFlipPitch: (String) -> Unit,
    onRecordResult: (String, Boolean) -> Unit,
) {
    var side by remember { mutableStateOf(st.offenseKey) }
    ProBottomSheet(
        title = "ABS Hawk-Eye Pitch Challenge",
        subtitle = "Overturned challenges retain the team's ABS challenge.",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "away" to "${st.away.shortName} (${st.away.absChallengesLeft} left)",
                "home" to "${st.home.shortName} (${st.home.absChallengesLeft} left)",
            ),
            selected = side,
            onSelect = { side = it },
        )
        if (hasPriorPitch) {
            ExpressivePrimaryButton(
                text = "Overturned — Flip Last Pitch (Ball ↔ Strike)",
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOverturnFlipPitch(side) },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SmallActionPill(
                text = "Call Upheld (−1 ABS)",
                containerColor = OutCrimson.copy(alpha = 0.2f),
                onClick = { onRecordResult(side, false) },
            )
            SmallActionPill(
                text = "Overturned (Keep ABS)",
                onClick = { onRecordResult(side, true) },
            )
        }
    }
}

@Composable
private fun ReplayChallengeSheet(
    st: DerivedGameState,
    onDismiss: () -> Unit,
    onRecord: (String, Boolean) -> Unit,
) {
    var side by remember { mutableStateOf(st.offenseKey) }
    ProBottomSheet(
        title = "Manager Replay Challenge",
        subtitle = "Log official video review ruling and update remaining challenges.",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "away" to "${st.away.shortName} (${st.away.replayChallengesLeft} left)",
                "home" to "${st.home.shortName} (${st.home.replayChallengesLeft} left)",
            ),
            selected = side,
            onSelect = { side = it },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ExpressivePrimaryButton(
                text = "Overturned (Keep)",
                modifier = Modifier.weight(1f),
                onClick = { onRecord(side, true) },
            )
            OutlinedButton(
                onClick = { onRecord(side, false) },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Text("Call Stands (−1)")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SituationalRulesQuickCheckSheet(
    st: DerivedGameState,
    onEnforceBooAppeal: (BattingOutOfOrderResolution) -> Unit = {},
    onDispatchRuleEvent: (GameEvent) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val lineup = st.offense.lineup
    val properIdx = if (lineup.isNotEmpty()) st.offense.batterIdx % lineup.size else 0
    var improperIdx by remember(properIdx, lineup.size) {
        mutableIntStateOf(if (lineup.size > 1) (properIdx + 1) % lineup.size else 0)
    }
    var booTiming by remember { mutableStateOf("APPEALED_BEFORE_NEXT_PITCH") }
    val booRes = remember(st, improperIdx, booTiming) {
        ScoreEngine.resolveBattingOutOfOrderAppeal(st, improperIdx, booTiming)
    }

    ProBottomSheet(
        title = "Live Umpire & Situational Rules",
        subtitle = "Evaluated automatically against the live count, outs, base runners & batting order.",
        onDismiss = onDismiss,
    ) {
        if (lineup.size > 1) {
            TonalListTile {
                Text(
                    text = "OBR 6.03(b) Batting-Out-of-Order Appeal Solver",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Proper Batter Now: ${booRes.properBatterLabel}. Select who actually batted out of turn:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    lineup.forEachIndexed { idx, sl ->
                        if (idx != properIdx) {
                            FilterChip(
                                selected = improperIdx == idx,
                                onClick = { improperIdx = idx },
                                label = { Text("${idx + 1}. #${sl.number} ${sl.name.substringAfterLast(' ')}") },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "DURING_AB" to "Caught Mid-AB",
                        "APPEALED_BEFORE_NEXT_PITCH" to "Appealed After AB",
                        "AFTER_NEXT_PITCH" to "Pitch Thrown After",
                    ).forEach { (k, lbl) ->
                        FilterChip(
                            selected = booTiming == k,
                            onClick = { booTiming = k },
                            label = { Text(lbl) },
                        )
                    }
                }
                Text(
                    text = booRes.rulingHeadline,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = booRes.rulingExplanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SmallActionPill(
                    text = "Enforce OBR 6.03(b) Ruling on Game",
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = { onEnforceBooAppeal(booRes) },
                )
            }
        }
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Infield Fly Rule", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StatusCapsule(
                    text = if (st.infieldFlyActive) "IN EFFECT NOW" else "NOT ACTIVE",
                    containerColor = if (st.infieldFlyActive) StrikeAmber else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (st.infieldFlyActive) Turf950 else MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "Requires < 2 outs AND runners on 1B & 2B (or bases loaded) on a fair fly ball (not bunt/line drive) playable by an infielder with ordinary effort. Batter is out; runners may advance at own risk.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Dropped 3rd Strike (D3K)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StatusCapsule(
                    text = if (st.d3kEligible) "ELIGIBLE NOW" else "BATTER AUTO-OUT",
                    containerColor = if (st.d3kEligible) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (st.d3kEligible) Turf950 else MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "Active when 1st base is unoccupied OR there are 2 outs (and enabled in your division rules). Batter may attempt 1st on an uncaught 3rd strike.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        st.threeBatterStatus?.let { tbm ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("MLB / MiLB 3-Batter Minimum", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusCapsule(
                        text = if (tbm.met) "CLEARED (${tbm.bf} BF)" else "${tbm.bf}/3 BATTERS",
                        containerColor = if (tbm.met) BallEmerald else StrikeAmber,
                        contentColor = Turf950,
                    )
                }
                Text(
                    text = "Pitcher must face at least 3 batters or finish the half-inning unless injured/ill.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        TonalListTile {
            Text("Little League Reg VI(c) — Finish Batter Lock", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = "If a pitcher reaches a rest-day threshold (20, 35, 50, 65) or daily max while facing a batter, they may finish that batter and observe the lower threshold—Autopilot locks this automatically!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        TonalListTile {
            Text("Obstruction vs. Interference", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = "• Obstruction (Defense): Fielder without the ball impedes a runner -> Delayed dead ball (MLB Type B / LL/Softball) or immediate award of base runner would have reached.\n• Interference (Offense): Runner hinders a fielder making a play on a batted ball -> Immediate dead ball, runner is OUT.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Wave 7: Fastpitch Look-Back Rule, Illegal Pitch & Leaving-Base-Early Quick Rulings
        TonalListTile {
            Text(
                text = if (st.sport == "softball") "Fastpitch Look-Back, Illegal Pitch & Leaving Early" else "Leaving Base Early & Youth Dead-Ball Rulings",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = if (st.sport == "softball") {
                    "• Look-Back Rule: Once pitcher controls ball inside the 16-ft circle and isn't making a play, any runner off base must immediately commit one direction without stopping/reversing -> Dead ball, runner OUT.\n• Leaving Early: Runner must stay in contact with base until pitch release -> Dead ball, no pitch, runner OUT.\n• Illegal Pitch: USA/NFHS awards +1 Ball to batter; NCAA/Travel advancing variant awards +1 Ball & advances runners 1 base."
                } else {
                    "• Leaving Base Early (46/60 Little League / Ripken): Runners may not leave contact with the base until pitch reaches the batter (LL) or leaves pitcher's hand."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (st.sport == "softball" && !st.rules.coachPitch) {
                    SmallActionPill(
                        text = "Illegal Pitch (+Ball & Adv)",
                        containerColor = StrikeAmber.copy(alpha = 0.25f),
                        onClick = {
                            onDispatchRuleEvent(
                                GameEvent(
                                    type = "PRO_EVENT",
                                    action = "ILLEGAL_PITCH",
                                    mode = "BALL_AND_ADVANCE",
                                )
                            )
                        },
                    )
                    SmallActionPill(
                        text = "Illegal Pitch (Ball Only)",
                        onClick = {
                            onDispatchRuleEvent(
                                GameEvent(
                                    type = "PRO_EVENT",
                                    action = "ILLEGAL_PITCH",
                                    mode = "BALL_ONLY",
                                )
                            )
                        },
                    )
                }
                listOf(1, 2, 3).forEach { bNum ->
                    if (st.bases[bNum] != null) {
                        if (st.sport == "softball") {
                            SmallActionPill(
                                text = "Look-Back Out (${bNum}B)",
                                containerColor = OutCrimson.copy(alpha = 0.20f),
                                onClick = {
                                    onDispatchRuleEvent(
                                        GameEvent(
                                            type = "RUNNER_EVENT",
                                            action = "LOOK_BACK_OUT",
                                            base = bNum,
                                            runnerMoves = listOf(RunnerMove(bNum, bNum, out = true)),
                                        )
                                    )
                                },
                            )
                        }
                        SmallActionPill(
                            text = "Left Early Out (${bNum}B)",
                            containerColor = OutCrimson.copy(alpha = 0.18f),
                            onClick = {
                                onDispatchRuleEvent(
                                    GameEvent(
                                        type = "RUNNER_EVENT",
                                        action = "LEAVING_EARLY_OUT",
                                        base = bNum,
                                        runnerMoves = listOf(RunnerMove(bNum, bNum, out = true)),
                                    )
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveGamedayCastSheet(
    game: GameModel,
    st: DerivedGameState,
    liveCastEnabled: Boolean,
    broadcastSkin: String = BroadcastScorebugSkin.EMERALD_CLASSIC,
    onSelectBroadcastSkin: (String) -> Unit = {},
    coPilotHostCode: String = "",
    coPilotStatusNote: String = "",
    localTvServerPort: Int = 0,
    localTvServerUrls: List<String> = emptyList(),
    onToggleLiveCast: () -> Unit,
    onStartCoPilotHost: () -> Unit = {},
    onStopCoPilotHost: () -> Unit = {},
    onToggleLocalTvServer: () -> Unit = {},
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var qrMode by remember { mutableStateOf(if (localTvServerPort > 0) "tv" else "cast") } // "cast" | "tv" | "dugout" | "fencecam" | "copilot"
    val primaryTvUrl = localTvServerUrls.firstOrNull() ?: "http://192.168.43.1:${if (localTvServerPort > 0) localTvServerPort else 8088}"
    val activeUrl = remember(game.events.size, st.liveCastId, qrMode, primaryTvUrl) {
        when (qrMode) {
            "tv" -> primaryTvUrl
            "dugout" -> GamedayCastPublisher.buildDugoutCoachUrl(game, st)
            "fencecam" -> GamedayCastPublisher.buildFenceCamUrl(game, st)
            else -> GamedayCastPublisher.buildShareableCastUrl(game, st)
        }
    }
    val qrBitmap = remember(activeUrl) {
        GamedayCastPublisher.generateQrBitmap(activeUrl, 520)
    }

    LaunchedEffect(Unit) {
        GamedayCastPublisher.publishSnapshotAsync(game, st)
    }

    val sheetTitle = when (qrMode) {
        "tv" -> "Offline Local Wi-Fi / Hotspot Stadium TV"
        "copilot" -> "Live Dugout Co-Pilot (6-Digit Sync)"
        "dugout" -> "Dugout Coach Second-Screen QR"
        "fencecam" -> "Two-Phone Backstop Fence Cam QR"
        else -> "Spectator Animated FieldCast QR"
    }
    val sheetSub = when (qrMode) {
        "tv" -> "Serve a 1080p/4K LED Stadium Scoreboard directly from this Pixel over Hotspot/Wi-Fi — zero internet needed!"
        "copilot" -> "Real-time native Android-to-Android scorebook, spray-chart & Pitch Smart sync."
        "dugout" -> "Channel ${st.liveCastId.uppercase()} • Due Up 1-2-3, Next-Inning Gloves & Bullpen."
        "fencecam" -> "Channel ${st.liveCastId.uppercase()} • Mount spare phone on fence for live Scorebug video."
        else -> "Channel ${st.liveCastId.uppercase()} • Animated FieldCast & pitch-by-pitch scoreboard."
    }

    ProBottomSheet(
        title = sheetTitle,
        subtitle = sheetSub,
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "cast" to "Cast",
                "tv" to "Wi-Fi TV",
                "dugout" to "Dugout",
                "copilot" to "Co-Pilot",
                "fencecam" to "Fence",
            ),
            selected = qrMode,
            onSelect = { qrMode = it },
        )

        if (qrMode == "tv" || qrMode == "fencecam") {
            TonalListTile {
                Text(
                    text = "Broadcast Scorebug Visual Theme (CameraX, Fence Cam & Wi-Fi TV)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BroadcastScorebugSkin.ALL_SKINS.forEach { (code, title, _) ->
                        FilterChip(
                            selected = BroadcastScorebugSkin.normalize(broadcastSkin) == code,
                            onClick = { onSelectBroadcastSkin(code) },
                            label = { Text(title) },
                        )
                    }
                }
            }
        }

        if (qrMode == "tv") {
            val tvRunning = localTvServerPort > 0
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Pixel Local Stadium TV Server",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        StatusCapsule(
                            text = if (tvRunning) "LIVE ON :$localTvServerPort" else "STOPPED",
                            containerColor = if (tvRunning) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (tvRunning) Turf950 else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "Connect any Smart TV, iPad, Chromebook, or press-box laptop to the same Wi-Fi or your Pixel 10 Pro XL Mobile Hotspot and scan or open the address below — updates every 1.2s offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (tvRunning) {
                        localTvServerUrls.forEach { url ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Turf950,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Stadium TV URL", url))
                                        onToast("Copied $url")
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(url, color = Gold400, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                    Text("Tap to Copy", color = Turf100, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = Color.White,
                                shadowElevation = 4.dp,
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Local Wi-Fi Stadium TV QR",
                                    modifier = Modifier
                                        .size(210.dp)
                                        .padding(12.dp),
                                )
                            }
                        }
                    }
                    ExpressivePrimaryButton(
                        text = if (tvRunning) "Stop Local Wi-Fi Stadium TV Server" else "Start Offline Wi-Fi Stadium TV Server (:8088)",
                        containerColor = if (tvRunning) OutCrimson else BallEmerald,
                        contentColor = if (tvRunning) Color.White else Turf950,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onToggleLocalTvServer,
                    )
                }
            }
            return@ProBottomSheet
        }

        if (qrMode == "copilot") {
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "6-Digit Dugout Room Code",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        StatusCapsule(
                            text = if (coPilotHostCode.length == 6) "LIVE HOSTING" else "OFF",
                            containerColor = if (coPilotHostCode.length == 6) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (coPilotHostCode.length == 6) Turf950 else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (coPilotHostCode.length == 6) {
                        val formatted = "${coPilotHostCode.take(3)} - ${coPilotHostCode.takeLast(3)}"
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Turf950,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = formatted,
                                    color = Gold400,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    text = "Assistant coach opens Games -> Join Co-Pilot -> enters these 6 digits",
                                    color = Turf100,
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        if (coPilotStatusNote.isNotBlank()) {
                            Text(
                                text = coPilotStatusNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ExpressivePrimaryButton(
                                text = "Copy Room Code",
                                icon = Icons.Rounded.ContentCopy,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Dugout Co-Pilot Code", coPilotHostCode))
                                    onToast("Copied Co-Pilot Room $coPilotHostCode!")
                                },
                            )
                            SmallActionPill(
                                text = "Stop Hosting",
                                containerColor = OutCrimson.copy(alpha = 0.2f),
                                contentColor = OutCrimson,
                                onClick = onStopCoPilotHost,
                            )
                        }
                    } else {
                        Text(
                            text = "Host a live 6-digit Dugout Co-Pilot code so your assistant coach gets full native spray charts, pitch counts, Catcher stats, and Pitch Smart alerts automatically on their phone as you score.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ExpressivePrimaryButton(
                            text = "Start 6-Digit Dugout Co-Pilot Room",
                            icon = Icons.Rounded.CloudSync,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onStartCoPilotHost,
                        )
                    }
                }
            }
            return@ProBottomSheet
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Live Pitch Stream", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Switch(checked = liveCastEnabled, onCheckedChange = { onToggleLiveCast() })
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 4.dp,
            ) {
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "Live Gameday QR Code",
                    modifier = Modifier
                        .size(230.dp)
                        .padding(12.dp),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ExpressivePrimaryButton(
                text = when (qrMode) {
                    "dugout" -> "Share Dugout QR"
                    "fencecam" -> "Share Fence Cam QR"
                    else -> "Share Backstop QR"
                },
                icon = Icons.Rounded.Share,
                modifier = Modifier.weight(1f),
                onClick = {
                    GamedayCastPublisher.publishSnapshotAsync(game, st)
                    GamedayCastPublisher.shareBackstopQrPoster(
                        context = context,
                        game = game,
                        st = st,
                        modeOverride = qrMode,
                    ).onFailure { onToast("Share error: ${it.message}") }
                },
            )
            SmallActionPill(
                text = "Copy URL",
                icon = Icons.Rounded.ContentCopy,
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Diamond Live Cast", activeUrl))
                    onToast("Live link copied!")
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BallparkDjSheet(
    st: DerivedGameState,
    autoWalkupEnabled: Boolean,
    walkupFadeIntoPaEnabled: Boolean = false,
    inningBreakEnabled: Boolean = false,
    onToggleAutoWalkup: () -> Unit,
    onToggleWalkupFadeIntoPa: () -> Unit = {},
    onToggleInningBreak: () -> Unit = {},
    onAttachBatterWalkupUri: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isPlaying by BallparkDjController.isPlaying.collectAsState()
    val nowPlaying by BallparkDjController.nowPlaying.collectAsState()

    val mp3Launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            BallparkDjController.takePersistableReadPermission(context, uri)
            onAttachBatterWalkupUri(uri.toString())
        }
    }

    ProBottomSheet(
        title = "Ballpark DJ & Stadium Organ",
        subtitle = "Synthesized Hammond ballpark organ stingers & custom .MP3/.M4A player walk-ups.",
        onDismiss = onDismiss,
    ) {
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Auto Walk-Up Songs & HR Horn", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Plays assigned batter walk-ups (auto-fades on 1st pitch) and fires the foghorn on Home Runs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = autoWalkupEnabled, onCheckedChange = { onToggleAutoWalkup() })
            }
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Crossfade Walk-Up Into PA Intro", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "ON = Fades walk-up song smoothly into PA voice intro. OFF = Ducks music to 22% behind PA voice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = walkupFadeIntoPaEnabled, onCheckedChange = { onToggleWalkupFadeIntoPa() })
            }
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Auto Between-Innings Dugout Bumper", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Plays an upbeat organ warmup groove when the 3rd out is recorded and auto-fades on the 1st pitch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = inningBreakEnabled, onCheckedChange = { onToggleInningBreak() })
            }
        }

        if (isPlaying) {
            ExpressivePrimaryButton(
                text = "Fade Out Stop ($nowPlaying)",
                icon = Icons.Rounded.Stop,
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.fillMaxWidth(),
                onClick = { BallparkDjController.fadeOutAndStop() },
            )
        }

        st.currentBatter?.let { batter ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("At Bat: #${batter.number} ${batter.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Assigned: ${BallparkDjController.labelForWalkup(batter.walkupTheme)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallActionPill(
                            text = "🎵 .MP3",
                            icon = Icons.Rounded.MusicNote,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = { mp3Launcher.launch(arrayOf("audio/*")) },
                        )
                        SmallActionPill(
                            text = "▶ Play",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = {
                                if (batter.walkupTheme.isNotBlank()) {
                                    BallparkDjController.playFullWalkupWithPaIntro(
                                        context = context,
                                        teamName = st.offense.name,
                                        batter = batter,
                                        fadeThenPa = walkupFadeIntoPaEnabled,
                                    )
                                } else {
                                    BallparkDjController.playStinger(context, "hype_beat", "Walk-Up: #${batter.number} ${batter.name}")
                                }
                            },
                        )
                    }
                }
            }
        }

        Text("1-Tap Stadium Organ & Horn Soundboard", style = MaterialTheme.typography.labelMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BallparkDjController.STADIUM_SOUNDBOARD.forEach { (key, title, _) ->
                SmallActionPill(
                    text = title,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { BallparkDjController.playStinger(context, key) },
                )
            }
        }
    }
}

@Composable
private fun DugoutScoutSheet(
    st: DerivedGameState,
    allGames: List<GameModel> = emptyList(),
    onOpenRematchCard: () -> Unit = {},
    onOpenShiftCard: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val scout = st.pitcherScouting
    val tunnelRows = remember(scout?.pitcherId, allGames) {
        if (scout != null && allGames.isNotEmpty()) {
            ScoreEngine.computePitchTunnelMatrix(scout.pitcherId, allGames)
        } else emptyList()
    }
    ProBottomSheet(
        title = "Dugout Scout — Pitcher & Tunnel Lab",
        subtitle = scout?.let { "${it.pitcherName} • ${it.totalPitches} Pitches Charted" } ?: "Live Opposing Pitcher & Lineup Tendencies",
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SmallActionPill(
                text = "📋 1-Page Rematch Card (.PNG)",
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.weight(1f),
                onClick = onOpenRematchCard,
            )
            SmallActionPill(
                text = "🛡 Shift & Depth",
                containerColor = BallEmerald,
                contentColor = Turf950,
                onClick = onOpenShiftCard,
            )
        }
        if (scout == null) {
            Text("No active pitcher selected yet.")
        } else {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (scout.isFatiguing) StrikeAmber.copy(alpha = 0.25f) else BallEmerald.copy(alpha = 0.18f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (scout.isFatiguing) "⚠ FATIGUE / COMMAND EARLY WARNING" else "✓ LIVE COMMAND & VELOCITY REPORT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (scout.isFatiguing) OutCrimson else MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = scout.fatigueHeadline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf(
                        "Overall S%" to "${scout.overallStrikePct}%",
                        "Last ${scout.last15Count}P" to "${scout.last15StrikePct}%",
                        "0-0 FPS%" to "${scout.firstPitchStrikePct}%",
                        "Out Pitch" to scout.topPutAwayPitch,
                    ).forEach { (lbl, v) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(v, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            // Wave 6: 1st-Inning vs Recent Velocity Strip ("—" when untracked)
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf(
                        "1st-Inn Velo" to scout.firstInningAvgMphText,
                        "Recent Velo" to scout.recentAvgMphText,
                        "Velo Trend" to scout.velocityDeltaMphText,
                    ).forEach { (lbl, v) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = v,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (lbl == "Velo Trend" && scout.isVelocityDropping) OutCrimson else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }

            // Wave 6: Two-Pitch Sequencing & Tunnel Effectiveness Matrix
            TonalListTile {
                Text("2-Pitch Sequence & Tunnel Effectiveness", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                if (tunnelRows.isEmpty()) {
                    Text(
                        text = "Chart pitch types (e.g. 4SFB, CH, SL, CB) during plate appearances to unlock real 2-pitch tunnel Whiff% & Weak-Contact%.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    tunnelRows.take(6).forEach { tr ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${tr.sequenceLabel} (${tr.sampleCount}x)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "Whiff ${tr.whiffPctText} • CSW ${tr.cswPctText} • Weak/Out ${tr.weakOutPctText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // 2-Strike Put-Away Zone Heatmap
            TonalListTile {
                Text("2-Strike Put-Away Zone Heatmap", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "Highlights where ${scout.pitcherName} attacks when ahead with 2 strikes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val maxCnt = (scout.twoStrikeZoneCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in 0..2) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (c in 1..3) {
                                    val zId = r * 3 + c
                                    val cnt = scout.twoStrikeZoneCounts[zId] ?: 0
                                    val intensity = (cnt.toFloat() / maxCnt).coerceIn(0f, 1f)
                                    val cellBg = if (cnt > 0) {
                                        OutCrimson.copy(alpha = 0.25f + 0.65f * intensity)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(cellBg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (cnt > 0) "${cnt}x" else "·",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (cnt > 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            10 to "High Chase",
                            11 to "Low Dirt",
                            12 to "Inside",
                            13 to "Outside",
                        ).forEach { (zId, lbl) ->
                            val cnt = scout.twoStrikeZoneCounts[zId] ?: 0
                            StatusCapsule(
                                text = "$lbl: ${cnt}x",
                                containerColor = if (cnt > 0) Gold400.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                        }
                    }
                }
            }

            TonalListTile {
                Text("Platoon Splits Today", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("vs Left-Handed Batters: ${scout.vsLeftLine}", style = MaterialTheme.typography.bodySmall)
                Text("vs Right-Handed Batters: ${scout.vsRightLine}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/**
 * v22.0.0 Wave 5: Press-Box Cockpit Telemetry Console (Right Pane in Two-Pane Landscape / Tablet Mode).
 * Displays the live Inning-by-Inning Line Score, Current PA Pitch Tunnel Strike-Zone Plot, and Live Box Score.
 */
@Composable
private fun PressBoxMiniBoxAndTunnelCard(st: DerivedGameState) {
    var boxTab by remember { mutableStateOf("tunnel") } // "tunnel" | "box"

    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Press-Box Telemetry",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            StatusCapsule(
                text = "2-PANE COCKPIT",
                containerColor = Gold400,
                contentColor = Turf950,
            )
        }

        // Live Inning-by-Inning Line Score (1..maxInning | R H E)
        val totalCols = max(st.regInnings, st.maxInning)
        TonalListTile {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("CLUB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(st.away.shortName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    Text(st.home.shortName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                }
                for (inn in 1..totalCols) {
                    val awayPlayed = inn < st.inning || (inn == st.inning)
                    val homePlayed = inn < st.inning || (inn == st.inning && st.half == "bottom")
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("$inn", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (awayPlayed) "${st.away.inningRuns[inn] ?: 0}" else "·",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (inn == st.inning && st.half == "top") FontWeight.ExtraBold else FontWeight.Normal,
                            color = if (inn == st.inning && st.half == "top") Gold400 else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (homePlayed) "${st.home.inningRuns[inn] ?: 0}" else "·",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (inn == st.inning && st.half == "bottom") FontWeight.ExtraBold else FontWeight.Normal,
                            color = if (inn == st.inning && st.half == "bottom") Gold400 else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                listOf(
                    Triple("R", st.away.runs, st.home.runs),
                    Triple("H", st.away.hits, st.home.hits),
                    Triple("E", st.away.errors, st.home.errors),
                ).forEach { (hdr, av, hv) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(hdr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                        Text("$av", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                        Text("$hv", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        SegmentedPillRow(
            options = listOf(
                "tunnel" to "🎯 Pitch Tunnel (${st.currentPaPitches.size})",
                "box" to "📊 Live Box Score",
            ),
            selected = boxTab,
            onSelect = { boxTab = it },
        )

        if (boxTab == "tunnel") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 3x3 Strike Zone + Outer Shadow Frame Canvas
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Turf950),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val zLeft = w * 0.20f
                        val zTop = h * 0.16f
                        val zW = w * 0.60f
                        val zH = h * 0.68f

                        drawRect(
                            color = Color.White.copy(alpha = 0.72f),
                            topLeft = Offset(zLeft, zTop),
                            size = Size(zW, zH),
                            style = Stroke(width = 2.2f),
                        )
                        for (i in 1..2) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.25f),
                                start = Offset(zLeft + (zW / 3f) * i, zTop),
                                end = Offset(zLeft + (zW / 3f) * i, zTop + zH),
                                strokeWidth = 1.2f,
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.25f),
                                start = Offset(zLeft, zTop + (zH / 3f) * i),
                                end = Offset(zLeft + zW, zTop + (zH / 3f) * i),
                                strokeWidth = 1.2f,
                            )
                        }

                        fun centerForZone(zone: Int, idx: Int): Offset {
                            return when (zone) {
                                in 1..9 -> {
                                    val r = (zone - 1) / 3
                                    val c = (zone - 1) % 3
                                    Offset(
                                        zLeft + (c + 0.5f) * (zW / 3f),
                                        zTop + (r + 0.5f) * (zH / 3f),
                                    )
                                }
                                10 -> Offset(w * 0.50f, h * 0.08f) // High Chase
                                11 -> Offset(w * 0.50f, h * 0.92f) // Low Dirt
                                12 -> Offset(w * 0.10f, h * 0.50f) // Inside
                                13 -> Offset(w * 0.90f, h * 0.50f) // Outside
                                else -> {
                                    val spread = ((idx % 3) - 1) * 0.14f
                                    Offset(w * (0.50f + spread), h * 0.50f)
                                }
                            }
                        }

                        var prevPt: Offset? = null
                        st.currentPaPitches.forEachIndexed { idx, dot ->
                            val pt = centerForZone(dot.zone, idx)
                            prevPt?.let { p0 ->
                                drawLine(
                                    color = Color.White.copy(alpha = 0.30f),
                                    start = p0,
                                    end = pt,
                                    strokeWidth = 2f,
                                )
                            }
                            prevPt = pt
                            val dotCol = when (dot.call) {
                                "BALL" -> BallEmerald
                                "SWINGING_STRIKE" -> OutCrimson
                                else -> Gold400
                            }
                            drawCircle(color = dotCol, radius = 10f, center = pt)
                            drawContext.canvas.nativeCanvas.drawText(
                                "${dot.seqNum}",
                                pt.x,
                                pt.y + 4f,
                                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.BLACK
                                    textSize = 18f
                                    typeface = Typeface.DEFAULT_BOLD
                                    textAlign = Paint.Align.CENTER
                                },
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (st.currentPaPitches.isEmpty()) {
                        Text(
                            text = "Current PA Tunnel Ready",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Tap zones on the Pitch pad to plot live pitch sequencing & velocity.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        st.currentPaPitches.takeLast(5).forEach { dot ->
                            val callShort = when (dot.call) {
                                "BALL" -> "Ball"
                                "SWINGING_STRIKE" -> "Swing"
                                "FOUL" -> "Foul"
                                else -> "Called K"
                            }
                            val meta = buildList {
                                add("#${dot.seqNum} $callShort")
                                if (dot.pitchType.isNotBlank()) add(dot.pitchType)
                                if (dot.velocityMph > 0) add("${dot.velocityMph} mph")
                            }.joinToString(" • ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        } else {
            // Live Batting & Pitching Box-Score Console
            st.currentPitcherStats?.let { ps ->
                val ipStr = "${ps.outsRecorded / 3}.${ps.outsRecorded % 3}"
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "P: #${ps.number} ${ps.name}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${ipStr}IP • ${ps.h}H • ${ps.r}R • ${ps.k}K • ${ps.bb}BB • ${ps.pitches}P",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                st.offense.lineup.forEachIndexed { idx, slot ->
                    val bs = st.offense.batterStats[slot.playerId]
                    val isUp = slot.playerId == st.currentBatter?.playerId
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isUp) Gold400.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${if (isUp) "▶ " else ""}${idx + 1}. #${slot.number} ${slot.name}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isUp) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            val h = bs?.h ?: 0
                            val ab = bs?.ab ?: 0
                            val rbi = bs?.rbi ?: 0
                            val bb = (bs?.bb ?: 0) + (bs?.ibb ?: 0)
                            Text(
                                text = "$h-$ab${if (rbi > 0) " • ${rbi}RBI" else ""}${if (bb > 0) " • ${bb}BB" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
