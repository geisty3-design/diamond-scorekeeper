package com.chadgeist.diamondscorekeeper.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.DiamondTab
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.AnimatedScoreNumber
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.BullpenWarmupHorizonSheet
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.rememberHapticTap
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.ClayDirt
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.util.BallparkAudioController
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter
import com.chadgeist.diamondscorekeeper.util.VoiceScoreAction
import kotlin.math.hypot

/**
 * v30.0.0 Clean 1-Thumb Scorekeeper:
 * Designed for fast, effortless real-life field scoring without button clutter.
 * Includes 1-tap toggle to Box Score & Scorebook, tappable base runners, tappable
 * Batter/Pitcher substitution tiles, and big thumb-zone pitch/play buttons.
 */
@Composable
fun CleanLiveScorekeeperScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    // Optional escape hatch for power users wanting the multi-pane press-box desk
    if (state.useAdvancedScorekeeperDesk) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.setAdvancedScorekeeperDesk(false) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Advanced Press-Box View",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Switch to Simple 1-Thumb View →",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                LiveScoringScreen(state = state, vm = vm)
            }
        }
        return
    }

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
                Text(
                    text = "Ready to Score a Game",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Start a new Baseball or Fastpitch Softball game, or open a saved game to view its live scoreboard and box score.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExpressivePrimaryButton(
                    text = "Start New Game",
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

    DisposableEffect(st.isOver) {
        val window = (context as? Activity)?.window
        if (!st.isOver) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var showInPlayPicker by remember { mutableStateOf(false) }
    var pendingPlayCode by remember { mutableStateOf<String?>(null) }
    var selectedRunnerBase by remember { mutableStateOf<Int?>(null) }
    var subsSheetTab by remember { mutableStateOf<String?>(null) } // null | "defense" | "lineup"
    var initialDefPos by remember { mutableStateOf("P") }
    var showBullpenHorizonSheet by remember { mutableStateOf(false) }
    var showMoreActionsSheet by remember { mutableStateOf(false) }
    var isVoiceListening by remember { mutableStateOf(false) }

    fun triggerPlayCode(code: String) {
        if (state.autopilot.oneTapRoutinePlays && ScoreEngine.isRoutineOneTapPlay(code, st)) {
            tap()
            vm.pushEvent(ScoreEngine.buildAutoPlayEvent(code, st, fromQuickMode = false))
        } else {
            pendingPlayCode = code
        }
    }

    fun startOneTapVoice() {
        BallparkAudioController.listenOnce(
            context = context,
            onListeningState = { isVoiceListening = it },
            onResult = { _, action ->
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
                    }
                    is VoiceScoreAction.Play -> {
                        vm.pushEvent(ScoreEngine.buildAutoPlayEvent(action.code, st, fromQuickMode = false))
                    }
                    is VoiceScoreAction.Runner -> {
                        BallparkAudioController.resolveRunnerVoiceEvent(action, st)?.let { vm.pushEvent(it) }
                    }
                    VoiceScoreAction.Undo -> vm.undo()
                    VoiceScoreAction.EndHalf -> vm.pushEvent(GameEvent(type = "END_HALF"))
                    is VoiceScoreAction.Unrecognized -> {
                        vm.showToast("Try 'Ball', 'Strike', 'Foul', or 'Single'")
                    }
                }
            },
            onError = { vm.showToast(it) },
        )
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startOneTapVoice() else vm.showToast("Microphone permission needed for voice scoring")
    }

    val pitcherId = st.currentPitcher?.playerId.orEmpty()
    val pitcherPitches = st.defense.pitcherStats[pitcherId]?.pitches ?: 0
    val pitcherStrikes = st.defense.pitcherStats[pitcherId]?.strikes ?: 0
    val batterId = st.currentBatter?.playerId.orEmpty()
    val batterLine = remember(batterId, st.offense.batterStats) {
        val bs = st.offense.batterStats[batterId]
        if (bs == null || bs.pa == 0) "0-0"
        else buildString {
            append("${bs.h}-${bs.ab}")
            if (bs.hr > 0) append(", ${bs.hr} HR")
            else if (bs.rbi > 0) append(", ${bs.rbi} RBI")
            if (bs.bb > 0) append(", ${bs.bb} BB")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Minimalist Top Control Bar: Undo | Box & Book | More
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallActionPill(
                    text = "Undo",
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    enabled = game.events.isNotEmpty(),
                    onClick = { vm.undo() },
                )
                if (game.redoStack.isNotEmpty()) {
                    SmallActionPill(
                        text = "Redo",
                        icon = Icons.AutoMirrored.Rounded.Redo,
                        onClick = { vm.redo() },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallActionPill(
                    text = "Box & Book",
                    icon = Icons.Rounded.MenuBook,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { vm.selectTab(DiamondTab.SCOREBOOK) },
                )
                SmallActionPill(
                    text = "More",
                    icon = Icons.Rounded.MoreHoriz,
                    onClick = { showMoreActionsSheet = true },
                )
            }
        }

        // 2. Clean Broadcast Scoreboard Card
        BentoCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Away Side
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    TeamCrestBadge(shortName = st.away.shortName, colorHex = st.away.colorHex, size = 40.dp)
                    Column {
                        Text(
                            text = st.away.shortName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${st.away.hits}H ${st.away.errors}E",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    AnimatedScoreNumber(
                        score = st.away.runs,
                        style = MaterialTheme.typography.displaySmall,
                        color = if (st.offenseKey == "away" && !st.isOver) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }

                // Center Inning & B-S-O Dots
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (st.isOver) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = if (st.isOver) "FINAL" else "${if (st.half == "top") "▲" else "▼"} ${st.inning}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (st.isOver) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CountDotsGroup(label = "B", filled = st.balls, total = 3, activeColor = BallEmerald)
                        CountDotsGroup(label = "S", filled = st.strikes, total = 2, activeColor = StrikeAmber)
                        CountDotsGroup(label = "O", filled = st.outs, total = 2, activeColor = OutCrimson)
                    }
                }

                // Home Side
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.weight(1f),
                ) {
                    AnimatedScoreNumber(
                        score = st.home.runs,
                        style = MaterialTheme.typography.displaySmall,
                        color = if (st.offenseKey == "home" && !st.isOver) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = st.home.shortName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${st.home.hits}H ${st.home.errors}E",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    TeamCrestBadge(shortName = st.home.shortName, colorHex = st.home.colorHex, size = 40.dp)
                }
            }

            // Latest play ticker line (clean 1-line context)
            st.playLog.lastOrNull()?.let { latest ->
                Text(
                    text = "Last: ${latest.summary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 3. Tappable Batter vs. Pitcher Matchup Row (1-Tap Pinch Hit or Pitching Change!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TonalListTile(
                modifier = Modifier.weight(1f),
                onClick = {
                    subsSheetTab = "lineup"
                },
            ) {
                Text(
                    text = "AT BAT (${st.offense.shortName})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = st.currentBatter?.let { "#${it.number} ${it.name}" } ?: "Batter",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$batterLine • Tap to sub",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            TonalListTile(
                modifier = Modifier.weight(1f),
                onClick = {
                    initialDefPos = "P"
                    subsSheetTab = "defense"
                },
            ) {
                Text(
                    text = "PITCHING (${st.defense.shortName})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = st.currentPitcher?.let { "#${it.number} ${it.name}" } ?: "Pitcher",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${pitcherPitches}P (${pitcherStrikes}S) • Tap to change",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        // 4. Clean Interactive Field Diamond (Tap any occupied base for Steal / CS / WP / PB / Sub!)
        CleanInteractiveDiamondCard(
            st = st,
            onTapOccupiedBase = { baseNum ->
                tap()
                selectedRunnerBase = baseNum
            },
        )

        // 5. Big Ergonomic 1-Thumb Action Pad (Impossible to mis-tap at the field!)
        if (!st.isOver) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThumbPitchButton(
                        label = "BALL",
                        sub = "${st.balls}/4",
                        containerColor = BallEmerald,
                        contentColor = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            tap()
                            vm.pushEvent(GameEvent(type = "PITCH", call = "BALL"))
                        },
                    )
                    ThumbPitchButton(
                        label = "STRIKE",
                        sub = "Called",
                        containerColor = StrikeAmber,
                        contentColor = Color(0xFF0A0F1A),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            tap()
                            vm.pushEvent(GameEvent(type = "PITCH", call = "CALLED_STRIKE"))
                        },
                    )
                    ThumbPitchButton(
                        label = "SWING",
                        sub = "Whiff",
                        containerColor = OutCrimson,
                        contentColor = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            tap()
                            vm.pushEvent(GameEvent(type = "PITCH", call = "SWINGING_STRIKE"))
                        },
                    )
                    ThumbPitchButton(
                        label = "FOUL",
                        sub = "${st.strikes}S",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(0.9f),
                        onClick = {
                            tap()
                            vm.pushEvent(GameEvent(type = "PITCH", call = "FOUL"))
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            tap()
                            showInPlayPicker = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                    ) {
                        Icon(Icons.Rounded.SportsBaseball, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "BALL IN PLAY / OUTCOME",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            tap()
                            triggerPlayCode("HBP")
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(58.dp),
                    ) {
                        Text("HBP", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        } else {
            BentoCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = BallEmerald)
                    Text(
                        text = "Game Final — ${st.away.shortName} ${st.away.runs}, ${st.home.shortName} ${st.home.runs}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ExpressivePrimaryButton(
                        text = "Box Score & Book",
                        icon = Icons.Rounded.MenuBook,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.selectTab(DiamondTab.SCOREBOOK) },
                    )
                    OutlinedButton(
                        onClick = { vm.reopenGame(game.id) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reopen")
                    }
                }
            }
        }

        Spacer(Modifier.height(88.dp))
    }

    // ---- Modals & Action Sheets ----
    if (showInPlayPicker) {
        InPlayOutcomePickerSheet(
            st = st,
            onDismiss = { showInPlayPicker = false },
            onPick = { code ->
                showInPlayPicker = false
                triggerPlayCode(code)
            },
        )
    }

    pendingPlayCode?.let { code ->
        PlayConfirmationSheet(
            code = code,
            st = st,
            fromQuickMode = false,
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

    subsSheetTab?.let { tab ->
        SubstitutionsSheet(
            game = game,
            st = st,
            initialTab = tab,
            initialDefPos = initialDefPos,
            onOpenBullpenWarmup = {
                subsSheetTab = null
                showBullpenHorizonSheet = true
            },
            onDismiss = { subsSheetTab = null },
            onApplyDefense = { sideKey, nextDef, note ->
                subsSheetTab = null
                vm.pushEvent(
                    GameEvent(
                        type = "DEF_SUB",
                        side = sideKey,
                        defenseMap = nextDef,
                        note = note,
                    )
                )
            },
            onApplyLineup = { ev ->
                subsSheetTab = null
                vm.pushEvent(ev)
            },
        )
    }

    if (showBullpenHorizonSheet) {
        BullpenWarmupHorizonSheet(
            game = game,
            st = st,
            teams = state.teams,
            allGames = state.games,
            pitchRules = state.pitchRules,
            onSendPitcherToMound = { sideKey, pitcherPlayerId, pitcherName ->
                val curDef = if (sideKey == "away") st.away.defense else st.home.defense
                val nextDef = curDef.toMutableMap().apply { put("P", pitcherPlayerId) }
                showBullpenHorizonSheet = false
                vm.pushEvent(
                    GameEvent(
                        type = "DEF_SUB",
                        side = sideKey,
                        defenseMap = nextDef,
                        note = "P -> $pitcherName",
                    )
                )
            },
            onDismiss = { showBullpenHorizonSheet = false },
        )
    }

    if (showMoreActionsSheet) {
        ProBottomSheet(
            title = "Game Options",
            subtitle = "${st.away.name} at ${st.home.name}",
            onDismiss = { showMoreActionsSheet = false },
        ) {
            TonalListTile(
                onClick = {
                    showMoreActionsSheet = false
                    initialDefPos = "P"
                    subsSheetTab = "defense"
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Substitutions & Pitching Change", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Change pitcher, swap defensive positions, or pinch-hit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            TonalListTile(
                onClick = {
                    showMoreActionsSheet = false
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startOneTapVoice()
                    } else {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(if (isVoiceListening) "Listening..." else "Voice Score Command", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Say 'Ball', 'Strike', 'Single', or 'Runner steals second'", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            TonalListTile(
                onClick = {
                    showMoreActionsSheet = false
                    PdfScorebookExporter.generateAndSharePdf(context, game)
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Share Printable Paper Scorebook (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            TonalListTile(
                onClick = {
                    showMoreActionsSheet = false
                    val recap = ScoreEngine.formatBandRecap(game, st)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, recap)
                    }
                    context.startActivity(Intent.createChooser(send, "Share Live Score Update"))
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Share Score Update / BAND Recap", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            TonalListTile(
                onClick = {
                    showMoreActionsSheet = false
                    vm.setAdvancedScorekeeperDesk(true)
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Switch to Advanced Press-Box View", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Full 3-pane desk, Scorebug camera, DJ & spray radar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (!st.isOver) {
                    OutlinedButton(
                        onClick = {
                            showMoreActionsSheet = false
                            vm.pushEvent(GameEvent(type = "END_HALF"))
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("End Half-Inning")
                    }
                    ExpressivePrimaryButton(
                        text = "End Game",
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showMoreActionsSheet = false
                            vm.markGameFinal("Final")
                        },
                    )
                } else {
                    ExpressivePrimaryButton(
                        text = "Reopen Game",
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showMoreActionsSheet = false
                            vm.reopenGame(game.id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CountDotsGroup(
    label: String,
    filled: Int,
    total: Int,
    activeColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
        )
        for (i in 1..total) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (i <= filled) activeColor
                        else MaterialTheme.colorScheme.outline,
                    ),
            )
        }
    }
}

@Composable
private fun ThumbPitchButton(
    label: String,
    sub: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.82f),
            )
        }
    }
}

@Composable
private fun CleanInteractiveDiamondCard(
    st: DerivedGameState,
    onTapOccupiedBase: (Int) -> Unit,
) {
    val runner1 = st.bases[1]?.let { st.offense.findPlayer(it.playerId) }
    val runner2 = st.bases[2]?.let { st.offense.findPlayer(it.playerId) }
    val runner3 = st.bases[3]?.let { st.offense.findPlayer(it.playerId) }
    val hasAnyRunner = runner1 != null || runner2 != null || runner3 != null

    val outlineCol = MaterialTheme.colorScheme.outline
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val primaryCol = MaterialTheme.colorScheme.primary
    val textCol = MaterialTheme.colorScheme.onSurface

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 26f
        }
    }

    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "DIAMOND",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = if (hasAnyRunner) "Tap any runner to steal, advance, or sub" else "Bases empty",
                style = MaterialTheme.typography.labelSmall,
                color = if (hasAnyRunner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (hasAnyRunner) FontWeight.Bold else FontWeight.Normal,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(runner1, runner2, runner3) {
                        detectTapGestures { tapPt ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val b1 = Offset(w * 0.76f, h * 0.54f)
                            val b2 = Offset(w * 0.50f, h * 0.22f)
                            val b3 = Offset(w * 0.24f, h * 0.54f)
                            val hitRadius = 64.dp.toPx()
                            when {
                                runner1 != null && hypot(tapPt.x - b1.x, tapPt.y - b1.y) <= hitRadius -> onTapOccupiedBase(1)
                                runner2 != null && hypot(tapPt.x - b2.x, tapPt.y - b2.y) <= hitRadius -> onTapOccupiedBase(2)
                                runner3 != null && hypot(tapPt.x - b3.x, tapPt.y - b3.y) <= hitRadius -> onTapOccupiedBase(3)
                            }
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val home = Offset(w * 0.50f, h * 0.86f)
                val first = Offset(w * 0.76f, h * 0.54f)
                val second = Offset(w * 0.50f, h * 0.22f)
                val third = Offset(w * 0.24f, h * 0.54f)

                // Outfield foul lines
                drawLine(outlineCol, home, Offset(w * 0.08f, h * 0.34f), strokeWidth = 2f)
                drawLine(outlineCol, home, Offset(w * 0.92f, h * 0.34f), strokeWidth = 2f)

                // Infield diamond path
                val diamondPath = Path().apply {
                    moveTo(home.x, home.y)
                    lineTo(first.x, first.y)
                    lineTo(second.x, second.y)
                    lineTo(third.x, third.y)
                    close()
                }
                drawPath(diamondPath, color = ClayDirt.copy(alpha = 0.14f))
                drawPath(diamondPath, color = primaryCol.copy(alpha = 0.45f), style = Stroke(width = 3f))

                // Pitcher's rubber
                val mound = Offset(w * 0.50f, h * 0.55f)
                drawCircle(color = ClayDirt.copy(alpha = 0.32f), radius = 14.dp.toPx(), center = mound)

                // Base bags (1B, 2B, 3B)
                val bagSize = 18.dp.toPx()
                listOf(
                    Triple(1, first, runner1),
                    Triple(2, second, runner2),
                    Triple(3, third, runner3),
                ).forEach { (_, pt, runner) ->
                    val occupied = runner != null
                    rotate(45f, pt) {
                        drawRect(
                            color = if (occupied) BallEmerald else surfaceHigh,
                            topLeft = Offset(pt.x - bagSize / 2f, pt.y - bagSize / 2f),
                            size = Size(bagSize, bagSize),
                        )
                        drawRect(
                            color = if (occupied) Color.White else outlineCol,
                            topLeft = Offset(pt.x - bagSize / 2f, pt.y - bagSize / 2f),
                            size = Size(bagSize, bagSize),
                            style = Stroke(width = 2.5f),
                        )
                    }
                    if (runner != null) {
                        labelPaint.color = textCol.toArgb()
                        val tag = "#${runner.number} ${runner.name.substringAfterLast(' ')}"
                        val labelY = if (pt == second) pt.y - bagSize * 0.9f else pt.y + bagSize * 1.45f
                        drawContext.canvas.nativeCanvas.drawText(tag, pt.x, labelY, labelPaint)
                    }
                }

                // Home plate pentagon
                val hp = 8.dp.toPx()
                val plate = Path().apply {
                    moveTo(home.x - hp, home.y - hp)
                    lineTo(home.x + hp, home.y - hp)
                    lineTo(home.x + hp, home.y)
                    lineTo(home.x, home.y + hp)
                    lineTo(home.x - hp, home.y)
                    close()
                }
                drawPath(plate, color = Color.White)
                drawPath(plate, color = outlineCol, style = Stroke(width = 2f))
            }
        }
    }
}
