package com.chadgeist.diamondscorekeeper.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.domain.BallparkDimensionsCatalog
import com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit
import com.chadgeist.diamondscorekeeper.domain.PaPitchDot
import com.chadgeist.diamondscorekeeper.domain.ProAlertPrefs
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub
import com.chadgeist.diamondscorekeeper.network.MlbSpringCountdown
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.network.ProDivisionStandings
import com.chadgeist.diamondscorekeeper.network.ProFarmStandoutPlayer
import com.chadgeist.diamondscorekeeper.network.ProGameCenterDetail
import com.chadgeist.diamondscorekeeper.network.ProPlayerProfileDetail
import com.chadgeist.diamondscorekeeper.network.ProStandingTeamRow
import com.chadgeist.diamondscorekeeper.network.ProStatLeaderCategory
import com.chadgeist.diamondscorekeeper.network.ProTransactionItem
import com.chadgeist.diamondscorekeeper.network.ProUmpireAccuracyReport
import com.chadgeist.diamondscorekeeper.network.ProVideoHighlight
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.AnimatedScoreNumber
import com.chadgeist.diamondscorekeeper.ui.components.BallparkPassportSheet
import com.chadgeist.diamondscorekeeper.ui.components.BallparkWallOverlayCard
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.ClassicMlbGameReplayerSheet
import com.chadgeist.diamondscorekeeper.ui.components.DatePickerPillField
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveHeroCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.PlayerPortraitAvatar
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.ProClubRosterStatusSheet
import com.chadgeist.diamondscorekeeper.ui.components.ProPostseasonBracketPanel
import com.chadgeist.diamondscorekeeper.ui.components.ProProbableMatchupSheet
import com.chadgeist.diamondscorekeeper.ui.components.ProQuadBoxScoreboardCard
import com.chadgeist.diamondscorekeeper.ui.components.ProStatcastPhysicsPanel
import com.chadgeist.diamondscorekeeper.ui.components.ProWinProbLeverageStrip
import com.chadgeist.diamondscorekeeper.ui.components.RadialStatGauge
import com.chadgeist.diamondscorekeeper.ui.components.SavantZoneHeatmapCard
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.ProSapphire
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf800
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor
import kotlinx.coroutines.delay

/**
 * Ad-Free Flagship MLB & MiLB Live Broadcast Hub (Replaces ESPN & MLB Gameday):
 * - Live MLB, AAA, AA, A+, and Single-A Scoreboard with 15s auto-refresh & 1-tap Pixel Lock-Screen Pinning
 * - Full Statcast Game Center (Inning Line Score, Live Pitch-Zone Dots, Exit Velo/Spin Rate, Full Box Scores)
 * - Live NL/AL Division & Wild Card Standings
 * - Photographic MLB Headshot Stat Leaderboards & 14-Day Roster Transactions Wire
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProBaseballHubScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    var hubTab by remember { mutableStateOf("scores") } // "scores" | "standings" | "leaders" | "wire"
    var levelFilter by remember { mutableStateOf("ALL") } // "ALL" | "STAR" | "MLB" | "AAA" | "AA" | "A+"
    var standingsFilter by remember { mutableStateOf("ALL") } // "ALL" | "NL" | "AL" | "WC"
    var selectedLeaderCode by remember { mutableStateOf("homeRuns") }
    var wireStarredOnly by remember { mutableStateOf(false) }
    var showProAlertsSheet by remember { mutableStateOf(false) }
    var showBallparkPassport by remember { mutableStateOf(false) }
    var showTimeMachineSheet by remember { mutableStateOf(false) }

    // Initial load of today's slate + Standings/Leaders/Transactions
    LaunchedEffect(Unit) {
        if (state.scheduledProGames.isEmpty() && !state.isLoadingSchedule) {
            vm.loadProSchedule(state.scheduleDate)
        }
        vm.loadProHubStandingsLeadersAndWire(force = false)
    }

    // Automatic live ticker refresh (18s standard; 75s in Wave 10 Triple-Header Battery Saver mode!)
    val hasLiveGame = remember(state.scheduledProGames) { state.scheduledProGames.any { it.isLive } }
    LaunchedEffect(hasLiveGame, state.scheduleDate, hubTab, state.batterySaverMode) {
        if (hasLiveGame && hubTab == "scores") {
            while (true) {
                delay(if (state.batterySaverMode) 75_000L else 18_000L)
                vm.loadProSchedule(state.scheduleDate)
            }
        }
    }

    val starredClubs = remember(state.mlbDirectory, state.favoriteMlbIds) {
        state.mlbDirectory.filter { it.mlbId in state.favoriteMlbIds }
    }
    val springCountdown = remember { MlbStatsClient.computeSpringTrainingCountdown() }

    val filteredGames = remember(state.scheduledProGames, levelFilter, state.favoriteMlbIds, state.mlbDirectory) {
        val clubById = state.mlbDirectory.associateBy { it.mlbId }
        val starredRootOrgs = state.favoriteMlbIds.map { id ->
            val c = clubById[id]
            if (c != null && c.levelCode != "MLB" && c.parentOrgId > 0) c.parentOrgId else id
        }.toSet()
        state.scheduledProGames.filter { g ->
            when (levelFilter) {
                "STAR" -> {
                    val awayOrg = clubById[g.awayMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.awayMlbId
                    val homeOrg = clubById[g.homeMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.homeMlbId
                    g.awayMlbId in state.favoriteMlbIds || g.homeMlbId in state.favoriteMlbIds ||
                        awayOrg in starredRootOrgs || homeOrg in starredRootOrgs
                }
                "PA" -> MlbStatsClient.isKeystoneStateProGame(g)
                "MLB" -> g.levelCode == "MLB"
                "AAA" -> g.levelCode == "AAA"
                "AA" -> g.levelCode == "AA"
                "A+" -> g.levelCode == "A+" || g.levelCode == "A"
                else -> true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Photographic Night-Stadium Broadcast Hero
        ExpressiveHeroCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusCapsule(
                        text = if (hasLiveGame) "● LIVE SLATE" else "PRO BASEBALL HUB",
                        containerColor = if (hasLiveGame) BallEmerald else Gold400,
                        contentColor = Turf950,
                    )
                    StatusCapsule(
                        text = "MLB • AAA • AA • A+",
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallActionPill(
                        text = "GM & Map",
                        icon = Icons.Rounded.GridView,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = { vm.openWave9ProSheet("armchair") },
                    )
                    SmallActionPill(
                        text = "Passport (${state.ballparkPassportVisits.size})",
                        icon = Icons.Rounded.Place,
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                        onClick = { showBallparkPassport = true },
                    )
                    SmallActionPill(
                        text = if (state.proAlertPrefs.enabled) "Alerts ON" else "Alerts",
                        icon = if (state.proAlertPrefs.enabled) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                        containerColor = if (state.proAlertPrefs.enabled) Gold400 else Color.White.copy(alpha = 0.18f),
                        contentColor = if (state.proAlertPrefs.enabled) Turf950 else Color.White,
                        onClick = { showProAlertsSheet = true },
                    )
                    SmallActionPill(
                        text = if (state.isLoadingSchedule || state.isLoadingProHubExtras) "Syncing..." else "Refresh",
                        icon = Icons.Rounded.Refresh,
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                        onClick = {
                            vm.loadProSchedule(state.scheduleDate)
                            vm.loadProHubStandingsLeadersAndWire(force = true)
                        },
                    )
                }
            }

            Text(
                text = "MLB & MiLB LIVE",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )

            // Starred Clubs Quick Strip (Phillies, Pirates, IronPigs, Curve, etc.)
            if (starredClubs.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    starredClubs.forEach { club ->
                        Surface(
                            shape = CircleShape,
                            color = parseHexColor(club.colorHex, Turf800).copy(alpha = 0.90f),
                            modifier = Modifier
                                .border(1.dp, Gold400.copy(alpha = 0.65f), CircleShape)
                                .clip(CircleShape)
                                .clickable {
                                    hubTab = "scores"
                                    levelFilter = if (levelFilter == "STAR") "ALL" else "STAR"
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = Gold400, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "${club.abbreviation} (${club.levelCode})",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }

            SegmentedPillRow(
                options = listOf(
                    "scores" to "Scores",
                    "standings" to "Standings",
                    "farm" to "Farm",
                    "leaders" to "Leaders",
                    "wire" to if (springCountdown.isOffseason) "Hot Stove" else "Wire",
                ),
                selected = hubTab,
                onSelect = {
                    hubTab = it
                    if (it == "farm") {
                        vm.loadFarmSystemRadar(state.selectedFarmOrgId, force = false)
                    }
                },
            )
        }

        // 2. Active Hub Tab Body
        when (hubTab) {
            "scores" -> ProScoresTabBody(
                state = state,
                vm = vm,
                levelFilter = levelFilter,
                onSelectLevel = { levelFilter = it },
                games = filteredGames,
                springCountdown = springCountdown,
                onOpenHotStove = { hubTab = "wire" },
                onOpenFarm = {
                    hubTab = "farm"
                    vm.loadFarmSystemRadar(state.selectedFarmOrgId, force = false)
                },
                onOpenTimeMachine = { showTimeMachineSheet = true },
            )

            "standings" -> ProStandingsTabBody(
                standings = state.proStandings,
                milbStandingsByLevel = state.milbStandingsByLevel,
                postseasonBracket = state.proPostseasonBracket,
                isLoadingBracket = state.isLoadingPostseasonBracket,
                favoriteIds = state.favoriteMlbIds,
                isLoading = state.isLoadingProHubExtras || state.isLoadingMiLbStandings,
                filter = standingsFilter,
                onSelectFilter = { nextFilter ->
                    standingsFilter = nextFilter
                    if (nextFilter == "BRACKET") {
                        vm.loadPostseasonBracket(force = false)
                    } else if (nextFilter in setOf("AAA", "AA", "A+")) {
                        vm.loadMiLbStandingsForLevel(nextFilter, force = false)
                    }
                },
                onRefreshBracket = { vm.loadPostseasonBracket(force = true) },
                onOpenSeriesGamePk = { pk -> vm.openProGameCenter(pk) },
            )

            "farm" -> ProFarmSystemRadarBody(
                state = state,
                vm = vm,
            )

            "leaders" -> ProLeadersTabBody(
                categories = state.proStatLeaders,
                selectedCode = selectedLeaderCode,
                onSelectCode = { selectedLeaderCode = it },
                isLoading = state.isLoadingProHubExtras,
                onTapPlayer = { pid -> vm.openProPlayerProfile(pid) },
            )

            "wire" -> ProTransactionsWireBody(
                items = state.proTransactions,
                favoriteIds = state.favoriteMlbIds,
                starredOnly = wireStarredOnly,
                onToggleStarredOnly = { wireStarredOnly = !wireStarredOnly },
                springCountdown = springCountdown,
                isLoading = state.isLoadingProHubExtras,
                onTapPlayer = { pid -> if (pid > 0) vm.openProPlayerProfile(pid) },
            )
        }

        Spacer(Modifier.height(88.dp))
    }

    // Live Game Center Full-Detail Sheet (Statcast + Box Score + Line Score + Wall Dimensions + Offline Pin)
    state.activeProGameCenter?.let { detail ->
        val isPinnedOffline = state.pinnedOfflineProBoxes.any { it.gamePk == detail.gamePk }
        ProGameCenterSheet(
            detail = detail,
            isRefreshing = state.isLoadingProGameCenter,
            isPinnedOfflineForever = isPinnedOffline,
            onRefresh = { vm.openProGameCenter(detail.gamePk) },
            onTogglePinOfflineForever = { vm.pinProGameBoxScoreOfflineForever(detail, alsoStampPassport = true) },
            onScoreAlong = {
                vm.closeProGameCenter()
                state.scheduledProGames.find { it.gamePk == detail.gamePk }?.let { sched ->
                    vm.autoSetupAndLaunchProGame(sched)
                }
            },
            onOpenPlayByPlayReplayer = { vm.openHistoricalMlbReplayByGamePk(detail.gamePk) },
            onTapPlayer = { pid -> vm.openProPlayerProfile(pid) },
            onDismiss = { vm.closeProGameCenter() },
        )
    }

    // Deep MLB/MiLB Player Season & Career Split Sheet
    state.activeProPlayerProfile?.let { profile ->
        ProPlayerProfileSheet(
            profile = profile,
            onDismiss = { vm.closeProPlayerProfile() },
        )
    }

    if (showProAlertsSheet) {
        ProAlertsConfigSheet(
            prefs = state.proAlertPrefs,
            starredClubs = starredClubs,
            lastWorkerNote = state.lastStarredAlertWorkerNote,
            onUpdate = { vm.updateProAlertPrefs(it) },
            onRunCheckNow = { vm.triggerStarredAlertCheckNow() },
            onDismiss = { showProAlertsSheet = false },
        )
    }

    state.activeClubRosterStatus?.let { report ->
        ProClubRosterStatusSheet(
            report = report,
            onTapPlayer = { pid -> vm.openProPlayerProfile(pid) },
            onDismiss = { vm.closeClubRosterStatus() },
        )
    }

    state.activeProbableMatchup?.let { preview ->
        ProProbableMatchupSheet(
            preview = preview,
            onTapPlayer = { pid -> vm.openProPlayerProfile(pid) },
            onDismiss = { vm.closeProbablePitcherMatchup() },
        )
    }

    if (showBallparkPassport) {
        BallparkPassportSheet(
            visits = state.ballparkPassportVisits,
            pinnedOfflineBoxes = state.pinnedOfflineProBoxes,
            onSaveVisit = { vm.saveBallparkPassportVisit(it) },
            onDeleteVisit = { vm.deleteBallparkPassportVisit(it) },
            onOpenOfficialSlateForDate = { dateIso ->
                showBallparkPassport = false
                hubTab = "scores"
                levelFilter = "ALL"
                vm.loadProSchedule(dateIso)
            },
            onOpenPinnedOfflineBox = { pk ->
                showBallparkPassport = false
                vm.openProGameCenter(pk)
            },
            onDeletePinnedOfflineBox = { pk -> vm.unpinOfflineProBoxScore(pk) },
            onDismiss = { showBallparkPassport = false },
        )
    }

    if (showTimeMachineSheet) {
        ProHistoricalTimeMachineSheet(
            currentDate = state.scheduleDate,
            passportVisits = state.ballparkPassportVisits,
            onJumpToDate = { targetIso ->
                showTimeMachineSheet = false
                hubTab = "scores"
                levelFilter = "ALL"
                vm.loadProSchedule(targetIso)
            },
            onOpenClassicReplayer = { classic ->
                showTimeMachineSheet = false
                vm.openClassicMlbReplay(classic)
            },
            onToast = { vm.showToast(it) },
            onDismiss = { showTimeMachineSheet = false },
        )
    }

    state.activeClassicReplay?.let { replayGame ->
        ClassicMlbGameReplayerSheet(
            initialGame = replayGame,
            onJumpToHistoricalBoxDate = { dateIso ->
                vm.closeClassicMlbReplay()
                hubTab = "scores"
                levelFilter = "ALL"
                vm.loadProSchedule(dateIso)
            },
            onDismiss = { vm.closeClassicMlbReplay() },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProScoresTabBody(
    state: DiamondUiState,
    vm: DiamondViewModel,
    levelFilter: String,
    onSelectLevel: (String) -> Unit,
    games: List<ScheduledProGame>,
    springCountdown: MlbSpringCountdown,
    onOpenHotStove: () -> Unit,
    onOpenFarm: () -> Unit,
    onOpenTimeMachine: () -> Unit = {},
) {
    // Date Stepper & Level Filter Card
    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { vm.stepProScheduleDate(-1) },
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous Day")
            }

            DatePickerPillField(
                label = "Gameday",
                dateIso = state.scheduleDate,
                onDateSelected = { vm.loadProSchedule(it) },
                modifier = Modifier.weight(1f),
            )

            SmallActionPill(
                text = "Today",
                onClick = { vm.loadProSchedule(ScoreEngine.todayIso()) },
            )

            SmallActionPill(
                text = "History",
                icon = Icons.Rounded.History,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = onOpenTimeMachine,
            )

            IconButton(
                onClick = { vm.stepProScheduleDate(1) },
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Day")
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val paCount = remember(state.scheduledProGames) {
                state.scheduledProGames.count { MlbStatsClient.isKeystoneStateProGame(it) }
            }
            listOf(
                "ALL" to "All (${state.scheduledProGames.size})",
                "PA" to "🔔 Keystone PA ($paCount)",
                "STAR" to "★ Starred",
                "BY_ORG" to "30 MLB Orgs",
                "MLB" to "MLB",
                "AAA" to "Triple-A",
                "AA" to "Double-A",
                "A+" to "High-A / A",
            ).forEach { (code, lbl) ->
                FilterChip(
                    selected = levelFilter == code,
                    onClick = { onSelectLevel(code) },
                    label = { Text(lbl) },
                )
            }
        }
    }

    // v27.3.0 Phase II Wave 3: 4-Game "Quad-Box" Simultaneous Live Pro Scoreboard
    if (state.scheduledProGames.isNotEmpty() || state.quadBoxGamePks.isNotEmpty()) {
        ProQuadBoxScoreboardCard(
            pinnedGamePks = state.quadBoxGamePks,
            allScheduledGames = state.scheduledProGames,
            liveDetails = state.quadBoxLiveDetails,
            onAutoFillFour = { vm.autoFillQuadBoxWithBestFour() },
            onRefreshDetails = { vm.refreshQuadBoxLiveDetails() },
            onClearAll = { vm.clearQuadBox() },
            onUnpinGame = { pk -> vm.toggleQuadBoxGame(pk) },
            onOpenGameCenter = { pk -> vm.openProGameCenter(pk) },
        )
    }

    if (state.isLoadingSchedule) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
    } else if (games.isEmpty()) {
        if (springCountdown.isOffseason && state.scheduledProGames.isEmpty()) {
            OffseasonSpringCountdownBanner(
                countdown = springCountdown,
                favoriteIds = state.favoriteMlbIds,
                txCount = state.proTransactions.size,
                onOpenHotStove = onOpenHotStove,
                onOpenFarm = onOpenFarm,
            )
        }
        BentoCard {
            Text(
                text = if (state.scheduledProGames.isEmpty()) "No Pro Games Scheduled on ${state.scheduleDate}" else "No Games in Current Filter",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallActionPill(
                    text = "MLB 15-Game Finale (Sep 28)",
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = {
                        onSelectLevel("ALL")
                        vm.loadProSchedule("2025-09-28")
                    },
                )
                SmallActionPill(
                    text = "July 4th MLB + MiLB Slate",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        onSelectLevel("ALL")
                        vm.loadProSchedule("2025-07-04")
                    },
                )
                SmallActionPill(
                    text = "World Series Slate",
                    onClick = {
                        onSelectLevel("ALL")
                        vm.loadProSchedule("2025-10-25")
                    },
                )
            }
        }
    } else {
        val sections = remember(games, state.mlbDirectory, state.favoriteMlbIds, levelFilter) {
            if (levelFilter == "PA") {
                MlbStatsClient.groupKeystoneStateGames(games)
            } else {
                MlbStatsClient.groupScheduledGamesIntoSections(
                    games = games,
                    directory = state.mlbDirectory,
                    favoriteMlbIds = state.favoriteMlbIds,
                    groupAllByOrg = levelFilter == "BY_ORG" || levelFilter == "STAR",
                )
            }
        }
        var collapsedKeys by remember(state.scheduleDate, levelFilter) {
            mutableStateOf(emptySet<String>())
        }

        sections.forEach { sec ->
            val isOpen = sec.sectionKey !in collapsedKeys
            val liveCount = sec.games.count { it.isLive }
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (sec.isStarredOrg) Modifier.border(1.2.dp, Gold400.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                        else Modifier
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                collapsedKeys = if (isOpen) collapsedKeys + sec.sectionKey else collapsedKeys - sec.sectionKey
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TeamCrestBadge(shortName = sec.badge, colorHex = sec.colorHex, size = 34.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sec.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${sec.games.size} ${if (sec.games.size == 1) "Game" else "Games"}${if (liveCount > 0) "  •  ● $liveCount LIVE" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (liveCount > 0) BallEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (liveCount > 0) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                        Icon(
                            imageVector = if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isOpen) "Collapse Section" else "Expand Section",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    AnimatedVisibility(visible = isOpen) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            sec.games.forEach { g ->
                                val isStarred = g.awayMlbId in state.favoriteMlbIds || g.homeMlbId in state.favoriteMlbIds || sec.isStarredOrg
                                val isPinned = state.pinnedProGamePk == g.gamePk
                                val isInQuadBox = g.gamePk in state.quadBoxGamePks
                                ProScoreboardGameCard(
                                    game = g,
                                    isStarred = isStarred,
                                    isPinned = isPinned,
                                    isInQuadBox = isInQuadBox,
                                    onOpenGameCenter = { vm.openProGameCenter(g.gamePk) },
                                    onOpenProbablePitchers = { vm.openProbablePitcherMatchup(g) },
                                    onToggleQuadBox = { vm.toggleQuadBoxGame(g.gamePk) },
                                    onTogglePin = { vm.togglePinProGameToLockScreen(g) },
                                    onScoreAlong = { vm.autoSetupAndLaunchProGame(g) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProScoreboardGameCard(
    game: ScheduledProGame,
    isStarred: Boolean,
    isPinned: Boolean,
    isInQuadBox: Boolean = false,
    onOpenGameCenter: () -> Unit,
    onOpenProbablePitchers: () -> Unit,
    onToggleQuadBox: () -> Unit = {},
    onTogglePin: () -> Unit,
    onScoreAlong: () -> Unit,
) {
    val winProbSnap = remember(
        game.abstractState,
        game.currentInning,
        game.inningHalf,
        game.awayScore,
        game.homeScore,
        game.outs,
        game.onFirst,
        game.onSecond,
        game.onThird,
    ) {
        MlbStatsClient.computeProGameWinProbAndLeverage(game)
    }
    val statusBadge = when {
        game.isLive && game.currentInning > 0 -> "● ${game.inningHalf.uppercase()} ${game.currentInning}"
        game.isFinal -> "FINAL"
        game.startTimeLocal.isNotBlank() -> game.startTimeLocal
        else -> game.statusText.uppercase()
    }
    val statusBg = when {
        game.isLive -> BallEmerald
        isStarred -> Gold400
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val statusFg = when {
        game.isLive || isStarred -> Turf950
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (isStarred) Turf950 else MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = if (isStarred) 6.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isStarred) Modifier.border(1.3.dp, Gold400.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                else Modifier
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable { onOpenGameCenter() },
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isStarred) {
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
                            Brush.verticalGradient(
                                listOf(Turf950.copy(alpha = 0.80f), Turf950.copy(alpha = 0.93f))
                            )
                        ),
                )
            }

            val primaryTextCol = if (isStarred) Color.White else MaterialTheme.colorScheme.onSurface
            val subTextCol = if (isStarred) Turf100 else MaterialTheme.colorScheme.onSurfaceVariant

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Top Broadcast Bar: Status + Level + TV Network + Lock-Screen Pin
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusCapsule(text = statusBadge, containerColor = statusBg, contentColor = statusFg)
                        StatusCapsule(
                            text = game.levelCode,
                            containerColor = if (isStarred) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (isStarred) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        if (game.tvBroadcast.isNotBlank()) {
                            StatusCapsule(
                                text = "📺 ${game.tvBroadcast}",
                                containerColor = if (isStarred) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = primaryTextCol,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallActionPill(
                            text = if (isInQuadBox) "✓ Quad" else "⊞ Quad",
                            containerColor = if (isInQuadBox) Gold400 else Color.White.copy(alpha = if (isStarred) 0.16f else 0.08f),
                            contentColor = if (isInQuadBox) Turf950 else primaryTextCol,
                            onClick = onToggleQuadBox,
                        )
                        IconButton(
                            onClick = onTogglePin,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                                contentDescription = "Pin Live Score to Lock Screen",
                                tint = if (isPinned) Gold400 else subTextCol,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (game.weatherAndWindBadge.isNotBlank()) {
                    StatusCapsule(
                        text = game.weatherAndWindBadge,
                        containerColor = when {
                            game.isWindBlowingOutStrong -> BallEmerald
                            isStarred -> Color.White.copy(alpha = 0.14f)
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (game.isWindBlowingOutStrong) Turf950 else primaryTextCol,
                    )
                }

                // Team Score Rows + Live Base Diamond
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            Triple(game.awayAbbr, game.awayName, game.awayColorHex) to Triple(game.awayRecord, game.awayScore, game.awayHits to game.awayErrors),
                            Triple(game.homeAbbr, game.homeName, game.homeColorHex) to Triple(game.homeRecord, game.homeScore, game.homeHits to game.homeErrors),
                        ).forEach { (club, stats) ->
                            val (abbr, name, hex) = club
                            val (rec, runs, he) = stats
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
                                    TeamCrestBadge(shortName = abbr, colorHex = hex, size = 34.dp)
                                    Column {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = primaryTextCol,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = buildString {
                                                if (rec.isNotBlank()) append(rec)
                                                if (game.isLive || game.isFinal) {
                                                    if (isNotEmpty()) append(" • ")
                                                    append("${he.first} H • ${he.second} E")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = subTextCol,
                                        )
                                    }
                                }
                                if (game.isLive || game.isFinal) {
                                    AnimatedScoreNumber(
                                        score = runs,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = if (isStarred) Gold400 else primaryTextCol,
                                    )
                                }
                            }
                        }
                    }

                    if (game.isLive) {
                        Spacer(Modifier.width(12.dp))
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            MiniBasesDiamond(
                                onFirst = game.onFirst,
                                onSecond = game.onSecond,
                                onThird = game.onThird,
                            )
                            Text(
                                text = "${game.balls}-${game.strikes} • ${game.outs} Out",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isStarred) Gold400 else primaryTextCol,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (game.isLive && winProbSnap.hasLiveWinProb) {
                    ProWinProbLeverageStrip(
                        snapshot = winProbSnap,
                        awayAbbr = game.awayAbbr,
                        homeAbbr = game.homeAbbr,
                        awayColorHex = game.awayColorHex,
                        homeColorHex = game.homeColorHex,
                        isDarkSurface = isStarred,
                    )
                }

                // Bottom Strip: Probable Pitcher Headshots (Tappable 3-Start Preview!) OR Pitcher Decisions + Score Along CTA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val hasProbables = game.awayProbablePitcherName.isNotBlank() || game.homeProbablePitcherName.isNotBlank()
                    if (!game.isLive && !game.isFinal && hasProbables) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenProbablePitchers() }
                                .padding(vertical = 2.dp, horizontal = 4.dp),
                        ) {
                            if (game.awayProbablePitcherMlbId > 0) {
                                PlayerPortraitAvatar(
                                    playerId = "mlb_pl_${game.awayProbablePitcherMlbId}",
                                    number = "",
                                    teamColorHex = game.awayColorHex,
                                    size = 30.dp,
                                    cornerRadius = 9.dp,
                                    showNumberPill = false,
                                )
                            }
                            Column {
                                Text(
                                    text = "${game.awayProbablePitcherName.substringAfterLast(' ').ifBlank { "TBD" }} vs ${game.homeProbablePitcherName.substringAfterLast(' ').ifBlank { "TBD" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isStarred) Gold400 else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Tap for ERA & Last 3 Starts ▸",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subTextCol,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = game.decisionSummary.ifBlank { game.venueName },
                            style = MaterialTheme.typography.labelSmall,
                            color = subTextCol,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!game.isLive && !game.isFinal && hasProbables) {
                            SmallActionPill(
                                text = "Starters",
                                containerColor = if (isStarred) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (isStarred) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = onOpenProbablePitchers,
                            )
                        }
                        SmallActionPill(
                            text = "Box & Statcast",
                            containerColor = if (isStarred) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = primaryTextCol,
                            onClick = onOpenGameCenter,
                        )
                        SmallActionPill(
                            text = "Score",
                            icon = Icons.Rounded.SportsBaseball,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = onScoreAlong,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MiniBasesDiamond(
    onFirst: Boolean,
    onSecond: Boolean,
    onThird: Boolean,
) {
    Canvas(modifier = Modifier.size(40.dp)) {
        val w = size.width
        val h = size.height
        listOf(
            onFirst to Offset(w * 0.78f, h * 0.55f),
            onSecond to Offset(w * 0.50f, h * 0.24f),
            onThird to Offset(w * 0.22f, h * 0.55f),
        ).forEach { (occ, pt) ->
            rotate(45f, pt) {
                drawRect(
                    color = if (occ) Gold400 else Color.Gray.copy(alpha = 0.35f),
                    topLeft = Offset(pt.x - 6f, pt.y - 6f),
                    size = Size(12f, 12f),
                )
            }
        }
    }
}

@Composable
internal fun ProStandingsTabBody(
    standings: List<ProDivisionStandings>,
    milbStandingsByLevel: Map<String, List<ProDivisionStandings>>,
    postseasonBracket: com.chadgeist.diamondscorekeeper.network.ProPostseasonBracket? = null,
    isLoadingBracket: Boolean = false,
    favoriteIds: Set<Int>,
    isLoading: Boolean,
    filter: String,
    onSelectFilter: (String) -> Unit,
    onRefreshBracket: () -> Unit = {},
    onOpenSeriesGamePk: (Long) -> Unit = {},
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            "ALL" to "MLB Divisions",
            "BRACKET" to "🏆 Postseason Bracket",
            "NL" to "National League",
            "AL" to "American League",
            "WC" to "Wild Card & Magic #",
            "AAA" to "Triple-A (IL / PCL)",
            "AA" to "Double-A (EL / SL / TL)",
            "A+" to "High-A & Single-A",
        ).forEach { (code, lbl) ->
            FilterChip(
                selected = filter == code,
                onClick = { onSelectFilter(code) },
                label = { Text(lbl) },
            )
        }
    }

    if (filter == "BRACKET") {
        ProPostseasonBracketPanel(
            bracket = postseasonBracket,
            favoriteIds = favoriteIds,
            isLoading = isLoadingBracket,
            onRefresh = onRefreshBracket,
            onOpenSeriesGamePk = onOpenSeriesGamePk,
        )
        return
    }

    val activeDivs = when (filter) {
        "AAA", "AA", "A+" -> milbStandingsByLevel[filter].orEmpty()
        else -> standings
    }

    if (isLoading && activeDivs.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (filter == "WC") {
        listOf("NL" to "National League Wild Card Race", "AL" to "American League Wild Card Race").forEach { (lg, title) ->
            val wcTeams = standings
                .filter { it.leagueCode == lg }
                .flatMap { div -> div.teams.drop(1) } // Non-division leaders competing for 3 Wild Card spots
                .sortedByDescending { it.pct.toDoubleOrNull() ?: ("0${it.pct}").toDoubleOrNull() ?: 0.0 }
            if (wcTeams.isNotEmpty()) {
                StandingsTableCard(
                    title = title,
                    rows = wcTeams,
                    favoriteIds = favoriteIds,
                    showWcGb = true,
                    initiallyExpanded = true,
                )
            }
        }
    } else {
        val filteredDivs = if (filter in setOf("NL", "AL")) {
            activeDivs.filter { it.leagueCode == filter }
        } else {
            activeDivs
        }
        // Float divisions containing any ★ Starred club (Phillies, Pirates, IronPigs, Curve) to the top
        val orderedDivs = remember(filteredDivs, favoriteIds) {
            filteredDivs.sortedByDescending { div -> div.teams.any { it.mlbId in favoriteIds } }
        }
        orderedDivs.forEachIndexed { idx, div ->
            val hasStar = div.teams.any { it.mlbId in favoriteIds }
            StandingsTableCard(
                title = div.divisionName,
                rows = div.teams,
                favoriteIds = favoriteIds,
                showWcGb = false,
                initiallyExpanded = hasStar || orderedDivs.size <= 6 || idx < 2,
            )
        }
    }
}

@Composable
private fun ProUmpireAccuracyCard(
    report: ProUmpireAccuracyReport,
) {
    val pctInt = report.accuracyPctText.removeSuffix("%").toDoubleOrNull()?.toInt()?.coerceIn(0, 100) ?: 0
    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusCapsule(text = "STATCAST PLATE UMPIRE AUDIT", containerColor = Gold400, contentColor = Turf950)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = report.plateUmpireName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${report.correctCalls} of ${report.totalCalledPitches} called pitches matched Statcast rulebook zone",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RadialStatGauge(
                valuePct = pctInt,
                label = "Accuracy",
                centerText = report.accuracyPctText,
                accentColor = if (pctInt >= 92) BallEmerald else StrikeAmber,
                size = 68.dp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TonalListTile(modifier = Modifier.weight(1f)) {
                Text("OUTSIDE -> STRIKE", style = MaterialTheme.typography.labelSmall, color = OutCrimson, fontWeight = FontWeight.ExtraBold)
                Text("${report.outsideCalledStrikes}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            }
            TonalListTile(modifier = Modifier.weight(1f)) {
                Text("IN-ZONE -> BALL", style = MaterialTheme.typography.labelSmall, color = StrikeAmber, fontWeight = FontWeight.ExtraBold)
                Text("${report.insideCalledBalls}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            }
        }

        if (report.missedExamples.isEmpty()) {
            TonalListTile {
                Text("Zero missed Statcast calls logged in this game feed so far!", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        } else {
            Text("Missed Call Audit (Real Statcast Zones 1–9 vs 11–14)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
            report.missedExamples.forEach { line ->
                TonalListTile {
                    Text(line, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ProAlertsConfigSheet(
    prefs: ProAlertPrefs,
    starredClubs: List<MlbDirectoryClub>,
    lastWorkerNote: String,
    onUpdate: (ProAlertPrefs) -> Unit,
    onRunCheckNow: () -> Unit,
    onDismiss: () -> Unit,
) {
    ProBottomSheet(
        title = "Zero-Spam Starred Pro Alerts",
        subtitle = "15-min background score & high-leverage monitor strictly for your ★ Starred Orgs",
        onDismiss = onDismiss,
    ) {
        if (starredClubs.isNotEmpty()) {
            Text(
                text = "Active Starred Clubs: ${starredClubs.joinToString(", ") { "${it.abbreviation} (${it.levelCode})" }}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        if (lastWorkerNote.isNotBlank()) {
            Text(
                text = "Last Worker Check: $lastWorkerNote",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Enable Starred Club Alerts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Off by default — zero clickbait, zero trade rumors, zero unstarred spam", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = prefs.enabled,
                    onCheckedChange = { onUpdate(prefs.copy(enabled = it)) },
                )
            }
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Include Starred Org Affiliates (AAA → A)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Automatically cover IronPigs, Reading, Altoona, Indianapolis & Single-A clubs of your starred MLB orgs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = prefs.includeAffiliateOrgs,
                    enabled = prefs.enabled,
                    onCheckedChange = { onUpdate(prefs.copy(includeAffiliateOrgs = it)) },
                )
            }
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("First Pitch & Final Score", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Alerts when a starred MLB or MiLB club starts play or goes Final", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = prefs.firstPitchAndFinal,
                    enabled = prefs.enabled,
                    onCheckedChange = { onUpdate(prefs.copy(firstPitchAndFinal = it)) },
                )
            }
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("🔥 High-Leverage RISP Alert (LI ≥ 1.85)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Tying or go-ahead runner reaches scoring position late in a starred game", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = prefs.highLeverageRispAlert,
                    enabled = prefs.enabled,
                    onCheckedChange = { onUpdate(prefs.copy(highLeverageRispAlert = it)) },
                )
            }
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Close Late-Inning Battle", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("8th inning or later within 2 runs for your starred clubs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = prefs.closeLateGame,
                    enabled = prefs.enabled,
                    onCheckedChange = { onUpdate(prefs.copy(closeLateGame = it)) },
                )
            }
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("League-Wide No-Hitter Watch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("6th inning or later when any live pitcher has allowed 0 hits", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = prefs.noHitterWatch,
                    enabled = prefs.enabled,
                    onCheckedChange = { onUpdate(prefs.copy(noHitterWatch = it)) },
                )
            }
        }

        if (prefs.enabled) {
            ExpressivePrimaryButton(
                text = "Check Live MLB & MiLB Slate Now",
                icon = Icons.Rounded.Refresh,
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.fillMaxWidth(),
                onClick = onRunCheckNow,
            )
        }
    }
}

@Composable
private fun StandingsTableCard(
    title: String,
    rows: List<ProStandingTeamRow>,
    favoriteIds: Set<Int>,
    showWcGb: Boolean,
    initiallyExpanded: Boolean = true,
) {
    val hasStarClub = remember(rows, favoriteIds) { rows.any { it.mlbId in favoriteIds } }
    var expanded by remember(title, initiallyExpanded) { mutableStateOf(initiallyExpanded) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (hasStarClub) Modifier.border(1.2.dp, Gold400.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                else Modifier
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${if (hasStarClub) "★ " else ""}$title",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse Division" else "Expand Division",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("CLUB", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(126.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                listOf("W-L", "PCT", if (showWcGb) "WCGB" else "GB", "MAGIC", "STRK", "L10", "DIFF").forEach { h ->
                                    Text(
                                        text = h,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(50.dp),
                                    )
                                }
                            }

                            rows.forEachIndexed { idx, r ->
                                val isFav = r.mlbId in favoriteIds
                                val magicCell = if (showWcGb) r.wcElimNumber else r.magicNumber
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isFav) Gold400.copy(alpha = 0.18f) else Color.Transparent,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.width(126.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            TeamCrestBadge(shortName = r.abbr, colorHex = r.colorHex, size = 24.dp)
                                            Text(
                                                text = if (showWcGb && idx == 2) "${r.abbr} ★" else r.abbr,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                            if (r.clinchBadge.isNotBlank()) {
                                                StatusCapsule(
                                                    text = r.clinchBadge,
                                                    containerColor = BallEmerald.copy(alpha = 0.25f),
                                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                        Text("${r.wins}-${r.losses}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(50.dp))
                                        Text(r.pct, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.width(50.dp))
                                        Text(if (showWcGb) r.wcGb else r.gb, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.width(50.dp))
                                        Text(
                                            text = magicCell,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = when {
                                                magicCell == "CLINCHED" || magicCell == "IN" -> BallEmerald
                                                magicCell.startsWith("M") -> Gold400
                                                magicCell == "ELIM" -> OutCrimson
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(50.dp),
                                        )
                                        Text(r.streak, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.width(50.dp))
                                        Text(r.last10, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.width(50.dp))
                                        val diffStr = if (r.runDiff >= 0) "+${r.runDiff}" else "${r.runDiff}"
                                        Text(
                                            text = diffStr,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (r.runDiff >= 0) BallEmerald else OutCrimson,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(50.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProLeadersTabBody(
    categories: List<ProStatLeaderCategory>,
    selectedCode: String,
    onSelectCode: (String) -> Unit,
    isLoading: Boolean,
    onTapPlayer: (Int) -> Unit,
) {
    if (isLoading && categories.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (categories.isEmpty()) return

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        categories.forEach { cat ->
            FilterChip(
                selected = selectedCode == cat.code,
                onClick = { onSelectCode(cat.code) },
                label = { Text(cat.title) },
            )
        }
    }

    val activeCat = categories.find { it.code == selectedCode } ?: categories.first()
    val topLeader = activeCat.leaders.firstOrNull()

    // #1 Leader Photographic Stadium Spotlight Poster
    if (topLeader != null) {
        ExpressiveHeroCard(
            useMacroBaseballPhoto = true,
            modifier = Modifier.clickable { onTapPlayer(topLeader.mlbPersonId) },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    PlayerPortraitAvatar(
                        playerId = "mlb_pl_${topLeader.mlbPersonId}",
                        number = "1",
                        teamColorHex = topLeader.colorHex,
                        size = 72.dp,
                        cornerRadius = 20.dp,
                    )
                    Column {
                        StatusCapsule(text = "MLB #1 • ${activeCat.title.uppercase()}", containerColor = Gold400, contentColor = Turf950)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = topLeader.playerName,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = topLeader.teamAbbr,
                            style = MaterialTheme.typography.labelMedium,
                            color = Turf100,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    text = topLeader.value,
                    fontSize = 34.sp,
                    color = Gold400,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }

    BentoCard {
        activeCat.leaders.drop(1).forEach { entry ->
            TonalListTile(onClick = { onTapPlayer(entry.mlbPersonId) }) {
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
                        Text(
                            text = "#${entry.rank}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.width(26.dp),
                        )
                        PlayerPortraitAvatar(
                            playerId = "mlb_pl_${entry.mlbPersonId}",
                            number = "",
                            teamColorHex = entry.colorHex,
                            size = 44.dp,
                            cornerRadius = 13.dp,
                            showNumberPill = false,
                        )
                        Column {
                            Text(entry.playerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(entry.teamAbbr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        text = entry.value,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun OffseasonSpringCountdownBanner(
    countdown: MlbSpringCountdown,
    favoriteIds: Set<Int>,
    txCount: Int,
    onOpenHotStove: () -> Unit,
    onOpenFarm: () -> Unit,
) {
    ExpressiveHeroCard(useMacroBaseballPhoto = true) {
        StatusCapsule(
            text = "🔥 MLB ${countdown.targetSeasonYear} OFFSEASON HOT STOVE & SPRING COUNTDOWN",
            containerColor = Gold400,
            contentColor = Turf950,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${countdown.daysToPitchersAndCatchers}d", fontSize = 28.sp, color = Gold400, fontWeight = FontWeight.Black)
                Text("Pitchers & Catchers", style = MaterialTheme.typography.labelSmall, color = Color.White)
                Text(countdown.pitchersAndCatchersDate.takeLast(5), style = MaterialTheme.typography.labelSmall, color = Turf100)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${countdown.daysToSpringGames}d", fontSize = 28.sp, color = BallEmerald, fontWeight = FontWeight.Black)
                Text("Spring Openers", style = MaterialTheme.typography.labelSmall, color = Color.White)
                Text(countdown.springOpenerDate.takeLast(5), style = MaterialTheme.typography.labelSmall, color = Turf100)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${countdown.daysToOpeningDay}d", fontSize = 28.sp, color = Color.White, fontWeight = FontWeight.Black)
                Text("Opening Day", style = MaterialTheme.typography.labelSmall, color = Color.White)
                Text(countdown.openingDayDate.takeLast(5), style = MaterialTheme.typography.labelSmall, color = Turf100)
            }
        }
        val campNotes = buildList {
            if (143 in favoriteIds) add("PHI Camp: Clearwater, FL (BayCare Ballpark)")
            if (134 in favoriteIds) add("PIT Camp: Bradenton, FL (LECOM Park)")
        }
        if (campNotes.isNotEmpty()) {
            Text(
                text = campNotes.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = Turf100,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallActionPill(
                text = "Hot-Stove Moves ($txCount)",
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = onOpenHotStove,
            )
            SmallActionPill(
                text = "Farm Prospect Radar",
                containerColor = BallEmerald,
                contentColor = Turf950,
                onClick = onOpenFarm,
            )
        }
    }
}

@Composable
internal fun ProTransactionsWireBody(
    items: List<ProTransactionItem>,
    favoriteIds: Set<Int>,
    starredOnly: Boolean,
    onToggleStarredOnly: () -> Unit,
    springCountdown: MlbSpringCountdown,
    isLoading: Boolean,
    onTapPlayer: (Int) -> Unit,
) {
    var categoryFilter by remember { mutableStateOf("ALL") } // "ALL" | "SIGNING" | "TRADE" | "ROSTER_40"
    var searchQuery by remember { mutableStateOf("") }

    if (springCountdown.isOffseason) {
        OffseasonSpringCountdownBanner(
            countdown = springCountdown,
            favoriteIds = favoriteIds,
            txCount = items.size,
            onOpenHotStove = { categoryFilter = "SIGNING" },
            onOpenFarm = { categoryFilter = "TRADE" },
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (springCountdown.isOffseason) "MLB Hot-Stove & 35-Day Wire" else "MLB & Affiliate Roster Wire",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        SmallActionPill(
            text = if (starredOnly) "★ My Clubs" else "All 30 Orgs",
            containerColor = if (starredOnly) Gold400 else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (starredOnly) Turf950 else MaterialTheme.colorScheme.onSurface,
            onClick = onToggleStarredOnly,
        )
    }

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            "ALL" to "All (${items.size})",
            "SIGNING" to "Free-Agent Signings",
            "TRADE" to "Trades",
            "ROSTER_40" to "40-Man / Waivers / Rule 5",
        ).forEach { (code, lbl) ->
            FilterChip(
                selected = categoryFilter == code,
                onClick = { categoryFilter = code },
                label = { Text(lbl) },
            )
        }
    }

    ModernTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = "Filter Hot Stove by club or player (e.g. Phillies, Pirates, pitcher)",
        modifier = Modifier.fillMaxWidth(),
    )

    if (isLoading && items.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val visible = remember(items, starredOnly, favoriteIds, categoryFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        items.filter { tx ->
            val starOk = !starredOnly || tx.teamMlbId in favoriteIds
            val catOk = categoryFilter == "ALL" || tx.hotStoveCategory == categoryFilter
            val qOk = q.isEmpty() ||
                tx.teamName.lowercase().contains(q) ||
                tx.personName.lowercase().contains(q) ||
                tx.description.lowercase().contains(q) ||
                tx.typeDesc.lowercase().contains(q)
            starOk && catOk && qOk
        }
    }

    if (visible.isEmpty()) {
        BentoCard {
            Text("No official MLB transactions matched this filter over the last 35 days.", style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        val txByOrg = remember(visible, favoriteIds) {
            visible.take(90)
                .groupBy { it.teamName.ifBlank { "MLB League Office" } }
                .entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, List<ProTransactionItem>>> { entry ->
                        entry.value.any { it.teamMlbId in favoriteIds }
                    }.thenBy { it.key }
                )
        }
        var expandedTxOrgs by remember(txByOrg.size, starredOnly, categoryFilter) {
            val defaults = txByOrg
                .filter { entry -> entry.value.any { it.teamMlbId in favoriteIds } }
                .map { it.key }
                .toSet()
                .ifEmpty { txByOrg.take(2).map { it.key }.toSet() }
            mutableStateOf(defaults)
        }
        val forceExpandTx = searchQuery.isNotBlank() || starredOnly

        txByOrg.forEach { (orgName, orgMoves) ->
            val isStarOrg = orgMoves.any { it.teamMlbId in favoriteIds }
            val firstTx = orgMoves.first()
            val isOpen = forceExpandTx || orgName in expandedTxOrgs

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isStarOrg) Modifier.border(1.1.dp, Gold400.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                        else Modifier
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                expandedTxOrgs = if (orgName in expandedTxOrgs) expandedTxOrgs - orgName else expandedTxOrgs + orgName
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TeamCrestBadge(
                                shortName = orgName.split(" ").lastOrNull()?.take(3)?.uppercase() ?: "MLB",
                                colorHex = firstTx.colorHex,
                                size = 34.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (isStarOrg) "★ " else ""}$orgName",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "${orgMoves.size} Official ${if (orgMoves.size == 1) "Move" else "Moves"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(
                            imageVector = if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isOpen) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    AnimatedVisibility(visible = isOpen) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            orgMoves.forEach { tx ->
                                TonalListTile(onClick = { onTapPlayer(tx.personMlbId) }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        if (tx.personMlbId > 0) {
                                            PlayerPortraitAvatar(
                                                playerId = "mlb_pl_${tx.personMlbId}",
                                                number = "",
                                                teamColorHex = tx.colorHex,
                                                size = 44.dp,
                                                cornerRadius = 13.dp,
                                                showNumberPill = false,
                                            )
                                        } else {
                                            TeamCrestBadge(shortName = tx.teamName.take(3).uppercase(), colorHex = tx.colorHex, size = 40.dp)
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                StatusCapsule(
                                                    text = tx.typeDesc,
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                )
                                                Text(tx.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text(
                                                text = tx.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProFarmSystemRadarBody(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    LaunchedEffect(state.selectedFarmOrgId) {
        if (state.mlbDirectory.size <= 30 || (state.farmStandouts.isEmpty() && !state.isLoadingFarmStandouts)) {
            vm.loadFarmSystemRadar(state.selectedFarmOrgId, force = false)
        }
        if (state.starredProspectWatchlist.isNotEmpty() && state.prospectWatchLiveLines.isEmpty()) {
            vm.loadStarredProspectWatchlist(force = false)
        }
    }

    // 0. v27.3.0 Phase II Wave 3: Starred Minor-League Prospect Call-Up Watchlist (Bubbles straight to the top!)
    if (state.starredProspectWatchlist.isNotEmpty()) {
        BentoCard(contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "★ STARRED PROSPECT CALL-UP WATCHLIST (${state.starredProspectWatchlist.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Daily affiliate box lines & MLB call-up tracker",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SmallActionPill(
                    text = if (state.isLoadingProspectWatch) "..." else "↻ Daily",
                    onClick = { vm.loadStarredProspectWatchlist(force = true) },
                )
            }

            if (state.isLoadingProspectWatch && state.prospectWatchLiveLines.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val linesById = state.prospectWatchLiveLines.associateBy { it.entry.mlbPersonId }
                state.starredProspectWatchlist.forEach { entry ->
                    val live = linesById[entry.mlbPersonId]
                    TonalListTile(onClick = { vm.openProPlayerProfile(entry.mlbPersonId) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerPortraitAvatar(
                                playerId = "mlb_pl_${entry.mlbPersonId}",
                                number = "",
                                teamColorHex = entry.colorHex,
                                size = 46.dp,
                                cornerRadius = 13.dp,
                                showNumberPill = false,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusCapsule(
                                        text = if (live?.isCalledUpToMlb == true) {
                                            "🚨 CALLED UP • ${live.currentTeamAbbr}"
                                        } else {
                                            "${live?.currentTeamAbbr ?: entry.affiliateAbbr} • ${live?.currentLevelCode ?: entry.levelCode}"
                                        },
                                        containerColor = if (live?.isCalledUpToMlb == true || live?.playedOnTargetDate == true) Gold400 else BallEmerald,
                                        contentColor = Turf950,
                                    )
                                    Text(
                                        text = "${entry.fullName} (${entry.pos})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (live != null && live.latestGameLine != "—") {
                                    val datePrefix = if (live.playedOnTargetDate) "● ${state.scheduleDate}" else live.latestGameDate
                                    Text(
                                        text = "$datePrefix: ${live.latestGameLine}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "Season: ${live?.seasonLine ?: "Tap ↻ Daily when online"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    vm.toggleStarredProspect(
                                        ProFarmStandoutPlayer(
                                            mlbPersonId = entry.mlbPersonId,
                                            fullName = entry.fullName,
                                            pos = entry.pos,
                                            levelCode = entry.levelCode,
                                            affiliateName = entry.affiliateName,
                                            affiliateAbbr = entry.affiliateAbbr,
                                            colorHex = entry.colorHex,
                                            statLine = "",
                                            impactScore = 0.0,
                                        ),
                                        parentOrgId = entry.parentOrgId,
                                    )
                                },
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = "Unstar Prospect", tint = Gold400)
                            }
                        }
                    }
                }
            }
        }
    }

    val mlbParents = remember(state.mlbDirectory, state.favoriteMlbIds) {
        state.mlbDirectory
            .filter { it.levelCode == "MLB" }
            .sortedWith(
                compareByDescending<MlbDirectoryClub> { it.mlbId in state.favoriteMlbIds }
                    .thenBy { it.name }
            )
    }
    val selectedParent = mlbParents.find { it.mlbId == state.selectedFarmOrgId } ?: mlbParents.firstOrNull()

    val levelRank = mapOf("MLB" to 0, "AAA" to 1, "AA" to 2, "A+" to 3, "A" to 4)
    val orgTree = remember(state.mlbDirectory, state.selectedFarmOrgId) {
        state.mlbDirectory
            .filter { it.mlbId == state.selectedFarmOrgId || it.parentOrgId == state.selectedFarmOrgId }
            .sortedBy { levelRank[it.levelCode] ?: 9 }
    }

    // 1. MLB Organization Selector Strip (Starred Orgs pinned first: Phillies, Pirates, etc.)
    Text(
        text = "Select MLB Organization Pyramid",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mlbParents.forEach { org ->
            val selected = org.mlbId == state.selectedFarmOrgId
            val isStar = org.mlbId in state.favoriteMlbIds
            FilterChip(
                selected = selected,
                onClick = { vm.loadFarmSystemRadar(org.mlbId, force = true) },
                label = {
                    Text(
                        text = if (isStar) "★ ${org.abbreviation}" else org.abbreviation,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    )
                },
            )
        }
    }

    // 2. Full 5-Tier MLB -> AAA -> AA -> A+ -> A Affiliate Live Score Pyramid
    ExpressiveHeroCard(useMacroBaseballPhoto = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusCapsule(
                    text = "MLB → AAA → AA → A+ → A RADAR",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = selectedParent?.name ?: "Farm System",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${orgTree.size} active affiliates • Tap any game for Statcast Box Score",
                    style = MaterialTheme.typography.labelSmall,
                    color = Turf100,
                )
            }
            if (selectedParent != null) {
                TeamCrestBadge(
                    shortName = selectedParent.abbreviation,
                    colorHex = selectedParent.colorHex,
                    size = 46.dp,
                )
            }
        }
    }

    BentoCard(contentPadding = PaddingValues(14.dp)) {
        Text(
            text = "ORG AFFILIATE SCOREBOARD (${state.scheduleDate})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.ExtraBold,
        )
        if (orgTree.size <= 1 && state.isLoadingFarmStandouts) {
            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            orgTree.forEach { club ->
                val gameToday = state.scheduledProGames.find {
                    it.awayMlbId == club.mlbId || it.homeMlbId == club.mlbId
                }
                val isFav = club.mlbId in state.favoriteMlbIds
                TonalListTile(
                    onClick = if (gameToday != null) ({ vm.openProGameCenter(gameToday.gamePk) }) else null,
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
                            StatusCapsule(
                                text = club.levelCode,
                                containerColor = when (club.levelCode) {
                                    "MLB" -> Gold400
                                    "AAA" -> BallEmerald
                                    "AA" -> ProSapphire
                                    else -> MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (club.levelCode in listOf("MLB", "AAA")) Turf950 else Color.White,
                            )
                            TeamCrestBadge(shortName = club.abbreviation, colorHex = club.colorHex, size = 30.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = club.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = if (gameToday != null) {
                                    val opp = if (gameToday.awayMlbId == club.mlbId) "@ ${gameToday.homeAbbr}" else "vs ${gameToday.awayAbbr}"
                                    val scoreLine = if (gameToday.isLive || gameToday.isFinal) {
                                        val myR = if (gameToday.awayMlbId == club.mlbId) gameToday.awayScore else gameToday.homeScore
                                        val opR = if (gameToday.awayMlbId == club.mlbId) gameToday.homeScore else gameToday.awayScore
                                        val tag = if (gameToday.isFinal) (if (myR > opR) "W" else if (myR < opR) "L" else "F") else "LIVE"
                                        "$tag $myR-$opR ($opp) • ${gameToday.statusText}"
                                    } else {
                                        "$opp • ${gameToday.startTimeLocal.ifBlank { gameToday.statusText }}"
                                    }
                                    scoreLine
                                } else {
                                    "Off Day / No Game Scheduled on ${state.scheduleDate}"
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (gameToday?.isLive == true) BallEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (gameToday != null) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SmallActionPill(
                                text = if (club.levelCode == "MLB") "26/40 & IL" else "Roster & IL",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = { vm.openClubRosterStatus(club) },
                            )
                            IconButton(onClick = { vm.toggleFavoriteMlbClub(club.mlbId) }) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Star Affiliate",
                                    tint = if (isFav) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 3. v20.0.0 Wave 3: Unified 5-Level System Batting & Pitching Leaders (MLB -> AAA -> AA -> A+ -> A)
    var orgLeaderView by remember { mutableStateOf("hitting") } // "hitting" | "pitching" | "levels"
    val unified = state.unifiedOrgLeaders
    BentoCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "UNIFIED 5-LEVEL SYSTEM LEADERS${unified?.let { " (${it.seasonYear})" }.orEmpty()}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Real live hitting & pitching leaders across MLB → AAA → AA → A+ → A",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SmallActionPill(
                text = if (state.isLoadingFarmStandouts) "..." else "↻ Sync",
                onClick = { vm.loadFarmSystemRadar(state.selectedFarmOrgId, force = true) },
            )
        }

        SegmentedPillRow(
            options = listOf(
                "hitting" to "5-Level Batting",
                "pitching" to "5-Level Pitching",
                "levels" to "By Level",
            ),
            selected = orgLeaderView,
            onSelect = { orgLeaderView = it },
        )

        if (state.isLoadingFarmStandouts && unified == null && state.farmStandouts.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (unified == null && state.farmStandouts.isEmpty()) {
            Text(
                text = "Tap Sync when online to pull live MLB → Single-A organization stat leaders.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (orgLeaderView == "levels" && unified != null && unified.byLevel.isNotEmpty()) {
            val watchedIds = remember(state.starredProspectWatchlist) {
                state.starredProspectWatchlist.map { it.mlbPersonId }.toSet()
            }
            unified.byLevel.forEach { (lvl, rows) ->
                Text(
                    text = "$lvl TOP PERFORMERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                rows.forEach { prospect ->
                    OrgLeaderPlayerRow(
                        prospect = prospect,
                        isStarredProspect = prospect.mlbPersonId in watchedIds,
                        onToggleStar = { vm.toggleStarredProspect(prospect, state.selectedFarmOrgId) },
                        onTap = { vm.openProPlayerProfile(prospect.mlbPersonId) },
                    )
                }
            }
        } else {
            val watchedIds = remember(state.starredProspectWatchlist) {
                state.starredProspectWatchlist.map { it.mlbPersonId }.toSet()
            }
            val activeRows = when {
                orgLeaderView == "pitching" && unified != null -> unified.pitchingLeaders
                unified != null -> unified.battingLeaders
                else -> state.farmStandouts
            }
            activeRows.forEach { prospect ->
                OrgLeaderPlayerRow(
                    prospect = prospect,
                    isStarredProspect = prospect.mlbPersonId in watchedIds,
                    onToggleStar = { vm.toggleStarredProspect(prospect, state.selectedFarmOrgId) },
                    onTap = { vm.openProPlayerProfile(prospect.mlbPersonId) },
                )
            }
        }
    }
}

@Composable
private fun OrgLeaderPlayerRow(
    prospect: ProFarmStandoutPlayer,
    isStarredProspect: Boolean = false,
    onToggleStar: (() -> Unit)? = null,
    onTap: () -> Unit,
) {
    TonalListTile(onClick = onTap) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerPortraitAvatar(
                playerId = "mlb_pl_${prospect.mlbPersonId}",
                number = "",
                teamColorHex = prospect.colorHex,
                size = 48.dp,
                cornerRadius = 14.dp,
                showNumberPill = false,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusCapsule(
                        text = "${prospect.affiliateAbbr} • ${prospect.levelCode}",
                        containerColor = if (prospect.levelCode == "MLB") Gold400 else BallEmerald,
                        contentColor = Turf950,
                    )
                    Text(
                        text = "${prospect.fullName} (${prospect.pos})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = prospect.statLine,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (onToggleStar != null && prospect.levelCode != "MLB") {
                IconButton(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (isStarredProspect) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Star Prospect for Call-Up Watchlist",
                        tint = if (isStarredProspect) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProGameCenterSheet(
    detail: ProGameCenterDetail,
    isRefreshing: Boolean,
    isPinnedOfflineForever: Boolean = false,
    onRefresh: () -> Unit,
    onTogglePinOfflineForever: () -> Unit = {},
    onScoreAlong: () -> Unit,
    onOpenPlayByPlayReplayer: () -> Unit = {},
    onTapPlayer: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var subTab by remember { mutableStateOf("plays") } // "plays" | "park" | "videos" | "zones" | "away" | "home"
    val ballparkDims = remember(detail.venue, detail.homeMlbId) {
        BallparkDimensionsCatalog.lookupByVenueOrClub(detail.venue, detail.homeMlbId)
    }
    var activeVideo by remember(detail.gamePk, detail.highlights) {
        mutableStateOf(detail.highlights.firstOrNull { it.isCondensedOrRecap } ?: detail.highlights.firstOrNull())
    }
    var autoPlayClicked by remember { mutableStateOf(false) }

    ProBottomSheet(
        title = "${detail.awayAbbr} ${detail.awayRuns} — ${detail.homeAbbr} ${detail.homeRuns}",
        subtitle = listOf(detail.statusLabel, detail.venue, detail.weatherLine).filter { it.isNotBlank() }.joinToString(" • "),
        onDismiss = onDismiss,
        trailingHeader = {
            SmallActionPill(
                text = if (isRefreshing) "..." else "↻",
                onClick = onRefresh,
            )
        },
    ) {
        // 1. Photographic Stadium Inning-by-Inning Line Score
        ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("CLUB", style = MaterialTheme.typography.labelSmall, color = Turf100, modifier = Modifier.width(68.dp))
                        detail.innings.forEach { inn ->
                            Text(
                                text = inn.num.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold400,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(22.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        listOf("R", "H", "E").forEach { h ->
                            Text(h, style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                        }
                    }

                    listOf(
                        Triple(detail.awayAbbr, detail.awayColorHex, Triple(detail.awayRuns, detail.awayHits, detail.awayErrors)) to true,
                        Triple(detail.homeAbbr, detail.homeColorHex, Triple(detail.homeRuns, detail.homeHits, detail.homeErrors)) to false,
                    ).forEach { (club, isAway) ->
                        val (abbr, hex, rhe) = club
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(modifier = Modifier.width(68.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TeamCrestBadge(shortName = abbr, colorHex = hex, size = 24.dp)
                                Text(abbr, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            }
                            detail.innings.forEach { inn ->
                                Text(
                                    text = if (isAway) inn.awayRuns else inn.homeRuns,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(22.dp),
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("${rhe.first}", style = MaterialTheme.typography.titleSmall, color = Gold400, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                            Text("${rhe.second}", style = MaterialTheme.typography.bodySmall, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                            Text("${rhe.third}", style = MaterialTheme.typography.bodySmall, color = Turf100, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                        }
                    }
                }
            }
        }

        // 1b. v20.0.0 Wave 3: Live Win-Probability & High-Leverage (`LI`) Split Bar
        detail.winProbSnapshot?.takeIf { it.hasLiveWinProb }?.let { wp ->
            TonalListTile {
                ProWinProbLeverageStrip(
                    snapshot = wp,
                    awayAbbr = detail.awayAbbr,
                    homeAbbr = detail.homeAbbr,
                    awayColorHex = detail.awayColorHex,
                    homeColorHex = detail.homeColorHex,
                )
            }
        }

        // 2. Live Statcast Matchup + Numbered Strike Zone (when game is live or last AB available)
        detail.liveMatchup?.let { lm ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onTapPlayer(lm.batterMlbId) },
                    ) {
                        PlayerPortraitAvatar(
                            playerId = "mlb_pl_${lm.batterMlbId}",
                            number = "",
                            teamColorHex = detail.awayColorHex,
                            size = 46.dp,
                            cornerRadius = 13.dp,
                            showNumberPill = false,
                        )
                        Column {
                            Text("AT BAT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                            Text(lm.batterName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onTapPlayer(lm.pitcherMlbId) },
                    ) {
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("PITCHING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.ExtraBold)
                            Text(lm.pitcherName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        PlayerPortraitAvatar(
                            playerId = "mlb_pl_${lm.pitcherMlbId}",
                            number = "",
                            teamColorHex = detail.homeColorHex,
                            size = 46.dp,
                            cornerRadius = 13.dp,
                            showNumberPill = false,
                        )
                    }
                }

                if (lm.pitchDots.isNotEmpty() || lm.lastPitchSummary.isNotBlank() || lm.lastHitStatcast.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (lm.pitchDots.isNotEmpty()) {
                            ProPitchZoneMiniCanvas(dots = lm.pitchDots)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Count ${lm.balls}-${lm.strikes} • ${lm.outs} Out",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            if (lm.lastPitchSummary.isNotBlank()) {
                                Text(lm.lastPitchSummary, style = MaterialTheme.typography.bodySmall)
                            }
                            if (lm.lastHitStatcast.isNotBlank()) {
                                StatusCapsule(text = lm.lastHitStatcast, containerColor = Gold400, contentColor = Turf950)
                            }
                        }
                    }
                }
            }
        }

        // 2b. Featured Ad-Free MLB HD Highlight / Condensed Game Quick-Launch Banner
        if (detail.highlights.isNotEmpty() && subTab != "videos") {
            val topClip = detail.highlights.firstOrNull { it.isCondensedOrRecap } ?: detail.highlights.first()
            TonalListTile(
                containerColor = Turf900,
                onClick = {
                    activeVideo = topClip
                    autoPlayClicked = true
                    subTab = "videos"
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SmartDisplay,
                        contentDescription = null,
                        tint = Gold400,
                        modifier = Modifier.size(32.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        StatusCapsule(
                            text = "AD-FREE HD VIDEO • ${detail.highlights.size} CLIPS",
                            containerColor = Gold400,
                            contentColor = Turf950,
                        )
                        Text(
                            text = topClip.headline,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    StatusCapsule(
                        text = if (topClip.duration.isNotBlank()) "▶ ${topClip.duration}" else "▶ Watch",
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                    )
                }
            }
        }

        // 3. Scoring Plays vs Full Statcast Physics vs Ad-Free Videos vs Savant 9-Zone vs Away/Home Box
        val tabOptions = buildList {
            add("plays" to "Plays (${detail.scoringPlays.size})")
            add("statcast" to "Statcast (${detail.statcastBattedBalls.size})")
            if (ballparkDims != null) {
                add("park" to "Walls & Park")
            }
            if (detail.highlights.isNotEmpty()) {
                add("videos" to "HD Video (${detail.highlights.size})")
            }
            if (detail.gameZoneHeatmap != null) {
                add("zones" to "9-Zone")
            }
            if (detail.umpireReport != null) {
                add("ump" to "Ump (${detail.umpireReport.accuracyPctText})")
            }
            add("away" to detail.awayAbbr)
            add("home" to detail.homeAbbr)
        }
        SegmentedPillRow(
            options = tabOptions,
            selected = subTab,
            onSelect = { subTab = it },
        )

        when (subTab) {
            "park" -> {
                ballparkDims?.let { dims ->
                    BallparkWallOverlayCard(
                        dims = dims,
                        battedBalls = detail.statcastBattedBalls,
                    )
                }
            }

            "statcast" -> {
                ProStatcastPhysicsPanel(
                    battedBalls = detail.statcastBattedBalls,
                    pitchArsenals = detail.statcastPitchArsenals,
                    onTapPlayer = onTapPlayer,
                )
            }

            "videos" -> {
                val clip = activeVideo ?: detail.highlights.firstOrNull()
                if (clip != null) {
                    ProAdFreeVideoTheaterCard(
                        clip = clip,
                        startImmediately = autoPlayClicked,
                    )
                }
                detail.highlights.forEach { hl ->
                    val isPlayingThis = hl.id == clip?.id
                    TonalListTile(
                        containerColor = if (isPlayingThis) Gold400.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceContainer,
                        onClick = {
                            activeVideo = hl
                            autoPlayClicked = true
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (hl.thumbnailUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(hl.thumbnailUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = hl.headline,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(88.dp)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Turf950),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (hl.isCondensedOrRecap) {
                                        StatusCapsule(text = "RECAP", containerColor = Gold400, contentColor = Turf950)
                                    }
                                    if (hl.duration.isNotBlank()) {
                                        Text(hl.duration, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                                Text(
                                    text = hl.headline,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            "zones" -> {
                detail.gameZoneHeatmap?.let { hm ->
                    SavantZoneHeatmapCard(heatmap = hm)
                }
            }

            "ump" -> {
                detail.umpireReport?.let { ump ->
                    ProUmpireAccuracyCard(report = ump)
                }
            }

            "plays" -> {
                if (detail.scoringPlays.isEmpty()) {
                    Text("No runs scored yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    detail.scoringPlays.forEach { sp ->
                        TonalListTile(onClick = { if (sp.batterMlbId > 0) onTapPlayer(sp.batterMlbId) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                PlayerPortraitAvatar(
                                    playerId = "mlb_pl_${sp.batterMlbId}",
                                    number = "",
                                    teamColorHex = if (sp.isHomeRun) "#B91C1C" else "#183829",
                                    size = 44.dp,
                                    cornerRadius = 12.dp,
                                    showNumberPill = false,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        StatusCapsule(
                                            text = "${sp.inningLabel} • ${sp.scoreAfter}",
                                            containerColor = if (sp.isHomeRun) Gold400 else MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = if (sp.isHomeRun) Turf950 else MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        if (sp.statcastTag.isNotBlank()) {
                                            StatusCapsule(
                                                text = sp.statcastTag,
                                                containerColor = BallEmerald.copy(alpha = 0.22f),
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                    Text(sp.description, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            "away", "home" -> {
                val batters = if (subTab == "away") detail.awayBatters else detail.homeBatters
                val pitchers = if (subTab == "away") detail.awayPitchers else detail.homePitchers
                val hex = if (subTab == "away") detail.awayColorHex else detail.homeColorHex

                Text("BATTING", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                batters.forEach { b ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onTapPlayer(b.mlbPersonId) }
                            .padding(vertical = 5.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerPortraitAvatar(
                            playerId = "mlb_pl_${b.mlbPersonId}",
                            number = "",
                            teamColorHex = hex,
                            size = 28.dp,
                            cornerRadius = 8.dp,
                            showNumberPill = false,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${b.name} (${b.pos})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${b.avg} AVG • ${b.ops} OPS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${b.h}-${b.ab} • ${b.r}R ${b.rbi}RBI${if (b.bb > 0) " ${b.bb}BB" else ""}${if (b.so > 0) " ${b.so}K" else ""}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("PITCHING", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                pitchers.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onTapPlayer(p.mlbPersonId) }
                            .padding(vertical = 5.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerPortraitAvatar(
                            playerId = "mlb_pl_${p.mlbPersonId}",
                            number = "",
                            teamColorHex = hex,
                            size = 28.dp,
                            cornerRadius = 8.dp,
                            showNumberPill = false,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.name} ${p.note}".trim(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${p.pitches}P-${p.strikes}S • ${p.era} ERA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${p.ip} IP • ${p.h}H ${p.er}ER ${p.bb}BB ${p.so}K",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        ExpressivePrimaryButton(
            text = if (isPinnedOfflineForever) {
                "✓ Pinned Offline Forever in Passport (Tap to Unpin)"
            } else {
                "Pin Attended Box Score Offline Forever (+ Stamp Passport)"
            },
            icon = Icons.Rounded.PushPin,
            containerColor = if (isPinnedOfflineForever) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (isPinnedOfflineForever) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth(),
            onClick = onTogglePinOfflineForever,
        )

        ExpressivePrimaryButton(
            text = "Interactive Play-by-Play Diamond Replayer",
            icon = Icons.Rounded.SmartDisplay,
            containerColor = BallEmerald,
            contentColor = Turf950,
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenPlayByPlayReplayer,
        )

        ExpressivePrimaryButton(
            text = "Take Over & Score Along in My Scorebook",
            icon = Icons.Rounded.PlayArrow,
            containerColor = Gold400,
            contentColor = Turf950,
            modifier = Modifier.fillMaxWidth(),
            onClick = onScoreAlong,
        )
    }
}

@Composable
private fun ProPitchZoneMiniCanvas(dots: List<PaPitchDot>) {
    val numPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 18f
        }
    }
    Box(
        modifier = Modifier
            .width(92.dp)
            .height(106.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Turf950),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val boxL = w * 0.22f
            val boxR = w * 0.78f
            val boxT = h * 0.16f
            val boxB = h * 0.76f
            val cellW = (boxR - boxL) / 3f
            val cellH = (boxB - boxT) / 3f

            drawRect(
                color = Color.White.copy(alpha = 0.8f),
                topLeft = Offset(boxL, boxT),
                size = Size(boxR - boxL, boxB - boxT),
                style = Stroke(width = 2f),
            )
            dots.forEachIndexed { idx, dot ->
                val z = if (dot.zone in 1..13) dot.zone else 5
                val pt = when (z) {
                    in 1..9 -> Offset(boxL + ((z - 1) % 3 + 0.5f) * cellW, boxT + ((z - 1) / 3 + 0.5f) * cellH)
                    10 -> Offset(w * 0.5f, h * 0.08f)
                    11 -> Offset(w * 0.5f, h * 0.86f)
                    else -> Offset(w * 0.14f, h * 0.45f)
                }
                val jx = ((idx % 3) - 1) * 4f
                val center = Offset(pt.x + jx, pt.y)
                val (bg, fg) = when (dot.call) {
                    "BALL" -> BallEmerald to Turf950
                    "SWINGING_STRIKE" -> OutCrimson to Color.White
                    else -> StrikeAmber to Turf950
                }
                drawCircle(Color.White, radius = 10.5f, center = center)
                drawCircle(bg, radius = 9f, center = center)
                numPaint.color = fg.toArgb()
                drawContext.canvas.nativeCanvas.drawText(dot.seqNum.toString(), center.x, center.y + 6f, numPaint)
            }
        }
    }
}

@Composable
internal fun ProPlayerProfileSheet(
    profile: ProPlayerProfileDetail,
    onDismiss: () -> Unit,
) {
    ProBottomSheet(
        title = profile.fullName,
        subtitle = "${profile.teamName} • ${profile.pos} • ${profile.batsThrows}",
        onDismiss = onDismiss,
    ) {
        ExpressiveHeroCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PlayerPortraitAvatar(
                    playerId = "mlb_pl_${profile.mlbPersonId}",
                    number = profile.jerseyNumber,
                    teamColorHex = profile.colorHex,
                    size = 84.dp,
                    cornerRadius = 22.dp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusCapsule(text = profile.draftOrDebut, containerColor = Gold400, contentColor = Turf950)
                    Text(
                        text = buildString {
                            if (profile.jerseyNumber.isNotBlank()) append("#${profile.jerseyNumber} ")
                            append(profile.fullName)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Age ${profile.age} • ${profile.heightWeight}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Turf100,
                    )
                }
            }
        }

        if (profile.seasonHittingSummary.isNotBlank() || profile.careerHittingSummary.isNotBlank()) {
            TonalListTile {
                Text("HITTING SPLITS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                if (profile.seasonHittingSummary.isNotBlank()) {
                    Text(profile.seasonHittingSummary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                if (profile.careerHittingSummary.isNotBlank()) {
                    Text(profile.careerHittingSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (profile.seasonPitchingSummary.isNotBlank() || profile.careerPitchingSummary.isNotBlank()) {
            TonalListTile {
                Text("PITCHING SPLITS", style = MaterialTheme.typography.labelMedium, color = ProSapphire, fontWeight = FontWeight.ExtraBold)
                if (profile.seasonPitchingSummary.isNotBlank()) {
                    Text(profile.seasonPitchingSummary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                if (profile.careerPitchingSummary.isNotBlank()) {
                    Text(profile.careerPitchingSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // v11.0.0: Savant 9-Zone + Shadow Hot/Cold Heatmap
        profile.zoneHeatmap?.let { hm ->
            SavantZoneHeatmapCard(heatmap = hm)
        }
    }
}

@Composable
private fun ProAdFreeVideoTheaterCard(
    clip: ProVideoHighlight,
    startImmediately: Boolean,
) {
    var playing by remember(clip.mp4Url) { mutableStateOf(startImmediately) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black)
            .border(1.dp, Gold400.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(212.dp)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (playing) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val mc = MediaController(ctx)
                            mc.setAnchorView(this)
                            setMediaController(mc)
                            setVideoURI(Uri.parse(clip.mp4Url))
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                start()
                            }
                        }
                    },
                    update = { vv ->
                        if (vv.tag != clip.mp4Url) {
                            vv.tag = clip.mp4Url
                            vv.setVideoURI(Uri.parse(clip.mp4Url))
                            vv.start()
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                if (clip.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(clip.thumbnailUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = clip.headline,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Gold400,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { playing = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Turf950)
                        Text(
                            text = "Play Ad-Free HD${if (clip.duration.isNotBlank()) " (${clip.duration})" else ""}",
                            color = Turf950,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Turf950)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusCapsule(text = "ZERO PRE-ROLL ADS", containerColor = BallEmerald, contentColor = Turf950)
                if (clip.isCondensedOrRecap) {
                    StatusCapsule(text = "CONDENSED / RECAP", containerColor = Gold400, contentColor = Turf950)
                }
            }
            Text(
                text = clip.headline,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
            if (clip.blurb.isNotBlank()) {
                Text(
                    text = clip.blurb,
                    style = MaterialTheme.typography.bodySmall,
                    color = Turf100,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private data class HistoricMlbMoment(
    val dateIso: String,
    val badge: String,
    val headline: String,
    val subline: String,
)

private val HISTORIC_MLB_MOMENTS = listOf(
    HistoricMlbMoment("2008-10-29", "PHILLIES WS", "Phillies Win 2008 World Series", "Brad Lidge strikes out Eric Hinske at Citizens Bank Park"),
    HistoricMlbMoment("2010-10-06", "HALLADAY NO-NO", "Roy Halladay Postseason No-Hitter", "NLDS Game 1 vs. Cincinnati Reds at Citizens Bank Park"),
    HistoricMlbMoment("2010-05-29", "PERFECT GAME", "Roy Halladay 20th MLB Perfect Game", "Phillies 1, Marlins 0 (11 K)"),
    HistoricMlbMoment("2022-10-23", "BEDLAM AT BANK", "Bryce Harper 'Swing of His Life' NLCS Clincher", "Phillies clinch 2022 NL Pennant over Padres"),
    HistoricMlbMoment("1980-10-21", "PHILLIES 1980", "Phillies First World Series Championship", "Tug McGraw fans Willie Wilson in Game 6 vs. Royals"),
    HistoricMlbMoment("1979-10-17", "WE ARE FAMILY", "Pirates Win 1979 World Series Game 7", "Willie Stargell 2-run HR leads comeback in Baltimore"),
    HistoricMlbMoment("1971-10-17", "CLEMENTE '71", "Roberto Clemente 1971 World Series Game 7", "Clemente homers as Pirates top Orioles 2-1"),
    HistoricMlbMoment("1960-10-13", "MAZEROSKI HR", "Bill Mazeroski Game 7 Walk-Off HR", "Pirates beat Yankees 10-9 at Forbes Field"),
    HistoricMlbMoment("1995-09-06", "2,131", "Cal Ripken Jr. 2,131st Consecutive Game", "Camden Yards Iron Man record night"),
    HistoricMlbMoment("1956-10-08", "WS PERFECT", "Don Larsen World Series Perfect Game", "Game 5 at Yankee Stadium vs. Brooklyn Dodgers"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProHistoricalTimeMachineSheet(
    currentDate: String,
    passportVisits: List<BallparkPassportVisit>,
    onJumpToDate: (String) -> Unit,
    onOpenClassicReplayer: (com.chadgeist.diamondscorekeeper.domain.ClassicMlbReplayGame) -> Unit = {},
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var dateInput by remember(currentDate) { mutableStateOf(currentDate) }

    ProBottomSheet(
        title = "MLB Historical Box-Score & Play-by-Play Time Machine",
        subtitle = "Pull real official MLB box scores (1901 – Present) or replay Phillies & Pirates classics on the diamond.",
        onDismiss = onDismiss,
    ) {
        ExpressivePrimaryButton(
            text = "Launch Phillies & Pirates Classic Diamond Replayer",
            icon = Icons.Rounded.SmartDisplay,
            containerColor = Gold400,
            contentColor = Turf950,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onOpenClassicReplayer(ScoreEngine.CLASSIC_MLB_REPLAY_CATALOG.first()) },
        )
        TonalListTile {
            Text(
                text = "Jump to Any Historical Date (YYYY-MM-DD)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ModernTextField(
                    value = dateInput,
                    onValueChange = { raw -> dateInput = raw.filter { it.isDigit() || it == '-' }.take(10) },
                    label = "Date (e.g. 2008-10-29 or 1960-10-13)",
                    modifier = Modifier.weight(1.3f),
                )
                ExpressivePrimaryButton(
                    text = "Load Box",
                    icon = Icons.Rounded.History,
                    modifier = Modifier.weight(0.95f),
                    onClick = {
                        val trimmed = dateInput.trim()
                        val valid = runCatching {
                            val parsed = java.time.LocalDate.parse(trimmed)
                            parsed.year in 1901..2100
                        }.getOrDefault(false)
                        if (!valid) {
                            onToast("Enter a valid YYYY-MM-DD date from 1901 onward")
                        } else {
                            onJumpToDate(trimmed)
                        }
                    },
                )
            }
            DatePickerPillField(
                label = "Or Pick on Calendar",
                dateIso = dateInput,
                onDateSelected = { picked ->
                    dateInput = picked
                    onJumpToDate(picked)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val proPassportStamps = remember(passportVisits) {
            passportVisits.filter {
                it.visitedDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) &&
                    it.levelBadge in setOf("MLB", "PA MiLB", "AAA", "AA", "A+")
            }.sortedByDescending { it.visitedDate }
        }
        if (proPassportStamps.isNotEmpty()) {
            Text(
                text = "Your Family Ballpark Passport Visits",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            proPassportStamps.forEach { visit ->
                TonalListTile(onClick = { onJumpToDate(visit.visitedDate) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${visit.ballparkName} (${visit.visitedDate})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = visit.matchupAndScore.ifBlank { visit.clubName },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusCapsule(
                            text = "OPEN BOX →",
                            containerColor = Gold400,
                            contentColor = Turf950,
                        )
                    }
                }
            }
        }

        Text(
            text = "Iconic Phillies, Pirates & MLB Classics",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        HISTORIC_MLB_MOMENTS.forEach { m ->
            val matchedReplay = ScoreEngine.findClassicMlbReplay(m.dateIso)
            TonalListTile(onClick = { onJumpToDate(m.dateIso) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusCapsule(text = m.badge, containerColor = BallEmerald, contentColor = Turf950)
                            Text(
                                text = m.dateIso,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(m.headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text(m.subline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (matchedReplay != null) {
                        SmallActionPill(
                            text = "▶ Replay",
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = { onOpenClassicReplayer(matchedReplay) },
                        )
                    } else {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Open", tint = Gold400)
                    }
                }
            }
        }
    }
}
