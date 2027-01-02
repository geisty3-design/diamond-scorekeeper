package com.chadgeist.diamondscorekeeper.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.AnimatedScoreNumber
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.ClassicMlbGameReplayerSheet
import com.chadgeist.diamondscorekeeper.ui.components.DatePickerPillField
import com.chadgeist.diamondscorekeeper.ui.components.ProClubRosterStatusSheet
import com.chadgeist.diamondscorekeeper.ui.components.ProProbableMatchupSheet
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.rememberHapticTap
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import kotlinx.coroutines.delay

/**
 * v30.0.0 Apple Sports / MLB App-Style Clean Pro Scores Screen:
 * Crisp whitespace in Light mode, clean Carbon-Dark at night, zero stock-photo hero banners,
 * and effortless MLB + MiLB live scores, Standings, Leaders & Roster Wire.
 */
@Composable
fun CleanProScoresScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    val tap = rememberHapticTap()
    var proTab by remember { mutableStateOf("scores") } // "scores" | "standings" | "leaders" | "wire"
    var levelFilter by remember { mutableStateOf("ALL") } // "ALL" | "STAR" | "MLB" | "PA" | "MILB"
    var standingsFilter by remember { mutableStateOf("ALL") }
    var selectedLeaderCode by remember { mutableStateOf("homeRuns") }
    var wireStarredOnly by remember { mutableStateOf(false) }
    var showTimeMachineSheet by remember { mutableStateOf(false) }
    var showFavoritesPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.scheduledProGames.isEmpty() && !state.isLoadingSchedule) {
            vm.loadProSchedule(state.scheduleDate)
        }
        vm.loadProHubStandingsLeadersAndWire(force = false)
    }

    val hasLiveGame = remember(state.scheduledProGames) { state.scheduledProGames.any { it.isLive } }
    LaunchedEffect(hasLiveGame, state.scheduleDate, proTab, state.batterySaverMode) {
        if (hasLiveGame && proTab == "scores") {
            while (true) {
                delay(if (state.batterySaverMode) 75_000L else 18_000L)
                vm.loadProSchedule(state.scheduleDate)
            }
        }
    }

    val springCountdown = remember { MlbStatsClient.computeSpringTrainingCountdown() }

    val filteredGames = remember(state.scheduledProGames, levelFilter, state.favoriteMlbIds, state.mlbDirectory) {
        val clubById = state.mlbDirectory.associateBy { it.mlbId }
        val starredRootOrgs = state.favoriteMlbIds.map { id ->
            val c = clubById[id]
            if (c != null && c.levelCode != "MLB" && c.parentOrgId > 0) c.parentOrgId else id
        }.toSet()

        state.scheduledProGames
            .filter { g ->
                when (levelFilter) {
                    "STAR" -> {
                        val awayOrg = clubById[g.awayMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.awayMlbId
                        val homeOrg = clubById[g.homeMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.homeMlbId
                        g.awayMlbId in state.favoriteMlbIds || g.homeMlbId in state.favoriteMlbIds ||
                            awayOrg in starredRootOrgs || homeOrg in starredRootOrgs
                    }
                    "MLB" -> g.levelCode == "MLB"
                    "PA" -> MlbStatsClient.isKeystoneStateProGame(g)
                    "MILB" -> g.levelCode != "MLB"
                    else -> true
                }
            }
            .sortedWith(
                compareByDescending<ScheduledProGame> { g ->
                    g.awayMlbId in state.favoriteMlbIds || g.homeMlbId in state.favoriteMlbIds
                }.thenByDescending { it.isLive }
                    .thenBy { if (it.levelCode == "MLB") 0 else 1 }
            )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Clean Pro Scores Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pro Scores",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Live MLB & MiLB • Ad-Free Box Scores & Standings",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallActionPill(
                    text = "★ Teams",
                    onClick = {
                        if (state.mlbDirectory.size <= 30) vm.loadMlbDirectory()
                        showFavoritesPicker = true
                    },
                )
                IconButton(
                    onClick = { showTimeMachineSheet = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Icon(Icons.Rounded.History, contentDescription = "Historical Dates & Classics", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = {
                        vm.loadProSchedule(state.scheduleDate)
                        vm.loadProHubStandingsLeadersAndWire(force = true)
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Scores", modifier = Modifier.size(18.dp))
                }
            }
        }

        // 2. Clean 4-Way Navigation Bar
        SegmentedPillRow(
            options = listOf(
                "scores" to "Scores",
                "standings" to "Standings",
                "leaders" to "Leaders",
                "wire" to "Wire",
            ),
            selected = proTab,
            onSelect = { selected ->
                proTab = selected
                if (selected != "scores") {
                    vm.loadProHubStandingsLeadersAndWire(force = false)
                }
            },
        )

        when (proTab) {
            "scores" -> {
                // Clean Apple Sports Date Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        label = "Date",
                        dateIso = state.scheduleDate,
                        onDateSelected = { vm.loadProSchedule(it) },
                        modifier = Modifier.weight(1f),
                    )

                    if (state.scheduleDate != ScoreEngine.todayIso()) {
                        SmallActionPill(
                            text = "Today",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = { vm.loadProSchedule(ScoreEngine.todayIso()) },
                        )
                    }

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

                // Clean Filter Chips
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "ALL" to "All (${state.scheduledProGames.size})",
                        "STAR" to "★ My Teams",
                        "MLB" to "MLB",
                        "PA" to "PA Clubs",
                        "MILB" to "MiLB",
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = levelFilter == code,
                            onClick = { levelFilter = code },
                            label = { Text(label) },
                        )
                    }
                }

                if (state.isLoadingSchedule && state.scheduledProGames.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (filteredGames.isEmpty()) {
                    BentoCard {
                        Text(
                            text = if (state.scheduledProGames.isEmpty()) {
                                "No Pro Games Scheduled (${state.scheduleDate})"
                            } else {
                                "No Games Match This Filter"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (springCountdown.isOffseason && state.scheduledProGames.isEmpty()) {
                            Text(
                                text = "MLB Offseason • Pitchers & Catchers report in ${springCountdown.daysToPitchersAndCatchers} days (${springCountdown.pitchersAndCatchersDate}) • Opening Day in ${springCountdown.daysToOpeningDay} days.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = "Step to another date above, switch filters, or browse historical MLB box scores.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (levelFilter != "ALL" && state.scheduledProGames.isNotEmpty()) {
                                SmallActionPill(
                                    text = "Show All (${state.scheduledProGames.size})",
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    onClick = { levelFilter = "ALL" },
                                )
                            }
                            SmallActionPill(
                                text = "Browse Classic Box Scores",
                                icon = Icons.Rounded.History,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = { showTimeMachineSheet = true },
                            )
                        }
                    }
                } else {
                    filteredGames.forEach { g ->
                        val isStarred = g.awayMlbId in state.favoriteMlbIds || g.homeMlbId in state.favoriteMlbIds
                        val isPinned = state.pinnedProGamePk == g.gamePk
                        CleanAppleSportsGameCard(
                            game = g,
                            isStarred = isStarred,
                            isPinned = isPinned,
                            onOpenGameCenter = {
                                tap()
                                vm.openProGameCenter(g.gamePk)
                            },
                            onOpenProbablePitchers = { vm.openProbablePitcherMatchup(g) },
                            onTogglePin = { vm.togglePinProGameToLockScreen(g) },
                            onScoreAlong = { vm.autoSetupAndLaunchProGame(g) },
                        )
                    }
                }
            }

            "standings" -> {
                ProStandingsTabBody(
                    standings = state.proStandings,
                    milbStandingsByLevel = state.milbStandingsByLevel,
                    postseasonBracket = state.proPostseasonBracket,
                    isLoadingBracket = state.isLoadingPostseasonBracket,
                    favoriteIds = state.favoriteMlbIds,
                    isLoading = state.isLoadingProHubExtras || state.isLoadingMiLbStandings,
                    filter = standingsFilter,
                    onSelectFilter = { picked ->
                        standingsFilter = picked
                        if (picked in setOf("AAA", "AA", "A+")) {
                            vm.loadMiLbStandingsForLevel(picked)
                        } else if (picked == "BRACKET") {
                            vm.loadPostseasonBracket(force = false)
                        }
                    },
                    onRefreshBracket = { vm.loadPostseasonBracket(force = true) },
                    onOpenSeriesGamePk = { pk -> vm.openProGameCenter(pk) },
                )
            }

            "leaders" -> {
                ProLeadersTabBody(
                    categories = state.proStatLeaders,
                    selectedCode = selectedLeaderCode,
                    onSelectCode = { selectedLeaderCode = it },
                    isLoading = state.isLoadingProHubExtras,
                    onTapPlayer = { pid -> vm.openProPlayerProfile(pid) },
                )
            }

            "wire" -> {
                ProTransactionsWireBody(
                    items = state.proTransactions,
                    favoriteIds = state.favoriteMlbIds,
                    starredOnly = wireStarredOnly,
                    onToggleStarredOnly = { wireStarredOnly = !wireStarredOnly },
                    springCountdown = springCountdown,
                    isLoading = state.isLoadingProHubExtras,
                    onTapPlayer = { pid -> vm.openProPlayerProfile(pid) },
                )
            }
        }

        Spacer(Modifier.height(92.dp))
    }

    // ---- Detail Bottom Sheets ----
    state.activeProGameCenter?.let { detail ->
        val isPinnedForever = state.pinnedOfflineProBoxes.any { it.gamePk == detail.gamePk }
        ProGameCenterSheet(
            detail = detail,
            isRefreshing = state.isLoadingProGameCenter,
            isPinnedOfflineForever = isPinnedForever,
            onRefresh = { vm.openProGameCenter(detail.gamePk) },
            onTogglePinOfflineForever = { vm.pinProGameBoxScoreOfflineForever(detail) },
            onScoreAlong = {
                val sched = state.scheduledProGames.find { it.gamePk == detail.gamePk }
                vm.closeProGameCenter()
                if (sched != null) vm.autoSetupAndLaunchProGame(sched)
            },
            onOpenPlayByPlayReplayer = { vm.openHistoricalMlbReplayByGamePk(detail.gamePk) },
            onTapPlayer = { pid -> vm.openProPlayerProfile(pid) },
            onDismiss = { vm.closeProGameCenter() },
        )
    }

    state.activeProPlayerProfile?.let { profile ->
        ProPlayerProfileSheet(
            profile = profile,
            onDismiss = { vm.closeProPlayerProfile() },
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

    if (showTimeMachineSheet) {
        ProHistoricalTimeMachineSheet(
            currentDate = state.scheduleDate,
            passportVisits = state.ballparkPassportVisits,
            onJumpToDate = { targetIso ->
                showTimeMachineSheet = false
                proTab = "scores"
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
                proTab = "scores"
                levelFilter = "ALL"
                vm.loadProSchedule(dateIso)
            },
            onDismiss = { vm.closeClassicMlbReplay() },
        )
    }

    if (showFavoritesPicker) {
        ProBottomSheet(
            title = "My Favorite MLB & MiLB Teams",
            subtitle = "Starred teams float to the top of Pro Scores and Standings.",
            onDismiss = { showFavoritesPicker = false },
        ) {
            state.mlbDirectory.take(60).forEach { club ->
                val isFav = club.mlbId in state.favoriteMlbIds
                TonalListTile(onClick = { vm.toggleFavoriteMlbClub(club.mlbId) }) {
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
                            TeamCrestBadge(shortName = club.abbreviation, colorHex = club.colorHex, size = 34.dp)
                            Column {
                                Text(club.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${club.levelCode} • ${club.divisionName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanAppleSportsGameCard(
    game: ScheduledProGame,
    isStarred: Boolean,
    isPinned: Boolean,
    onOpenGameCenter: () -> Unit,
    onOpenProbablePitchers: () -> Unit,
    onTogglePin: () -> Unit,
    onScoreAlong: () -> Unit,
) {
    val statusText = when {
        game.isLive && game.currentInning > 0 -> "LIVE • ${game.inningHalf.uppercase()} ${game.currentInning}"
        game.isFinal -> "FINAL"
        game.startTimeLocal.isNotBlank() -> game.startTimeLocal
        else -> game.statusText.uppercase()
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = if (isStarred) 1.5.dp else 1.dp,
                color = if (isStarred) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                shape = RoundedCornerShape(20.dp),
            )
            .clickable(onClick = onOpenGameCenter),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (game.isLive) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(BallEmerald),
                        )
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            game.isLive -> BallEmerald
                            game.isFinal -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.primary
                        },
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (game.levelCode != "MLB") {
                        StatusCapsule(text = game.levelCode)
                    }
                    if (game.tvBroadcast.isNotBlank()) {
                        Text(
                            text = "• ${game.tvBroadcast}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                        contentDescription = "Pin Live Score",
                        tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            // Away & Home Matchup + Optional Live Bases Diamond
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProClubScoreLine(
                        abbr = game.awayAbbr,
                        name = game.awayName,
                        colorHex = game.awayColorHex,
                        record = game.awayRecord,
                        score = game.awayScore,
                        showScore = game.isLive || game.isFinal,
                        isWinner = (game.isLive || game.isFinal) && game.awayScore > game.homeScore,
                    )
                    ProClubScoreLine(
                        abbr = game.homeAbbr,
                        name = game.homeName,
                        colorHex = game.homeColorHex,
                        record = game.homeRecord,
                        score = game.homeScore,
                        showScore = game.isLive || game.isFinal,
                        isWinner = (game.isLive || game.isFinal) && game.homeScore > game.awayScore,
                    )
                }

                if (game.isLive) {
                    Spacer(Modifier.width(14.dp))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MiniBasesDiamond(
                            onFirst = game.onFirst,
                            onSecond = game.onSecond,
                            onThird = game.onThird,
                        )
                        Text(
                            text = "${game.balls}-${game.strikes} • ${game.outs} Out",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))

            // Clean Footer: Probable Starters / Decision + Score Along Link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val hasProbables = game.awayProbablePitcherName.isNotBlank() || game.homeProbablePitcherName.isNotBlank()
                if (!game.isLive && !game.isFinal && hasProbables) {
                    Text(
                        text = "${game.awayProbablePitcherName.substringAfterLast(' ').ifBlank { "TBD" }} vs. ${game.homeProbablePitcherName.substringAfterLast(' ').ifBlank { "TBD" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenProbablePitchers),
                    )
                } else {
                    Text(
                        text = game.decisionSummary.ifBlank { game.venueName },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Score Along →",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onScoreAlong),
                )
            }
        }
    }
}

@Composable
private fun ProClubScoreLine(
    abbr: String,
    name: String,
    colorHex: String,
    record: String,
    score: Int,
    showScore: Boolean,
    isWinner: Boolean,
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
            TeamCrestBadge(shortName = abbr, colorHex = colorHex, size = 34.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isWinner || !showScore) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = if (showScore && !isWinner) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (record.isNotBlank()) {
                    Text(
                        text = record,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        if (showScore) {
            AnimatedScoreNumber(
                score = score,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp),
                color = if (isWinner) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
