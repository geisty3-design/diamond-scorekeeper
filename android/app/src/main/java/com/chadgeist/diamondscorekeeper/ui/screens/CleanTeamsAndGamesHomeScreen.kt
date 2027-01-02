package com.chadgeist.diamondscorekeeper.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScheduledTeamEvent
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.DiamondTab
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.AnimatedScoreNumber
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.DoubleheaderGame2FlipSheet
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.FieldOpsToolkitSheet
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.PlayerPortraitAvatar
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamColorSwatchPicker
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.rememberHapticTap
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter

/**
 * v30.0.0 Clean Modern Pro-Sports Home Screen:
 * Unifies My Teams, Recent/Live Games, Schedule, and Pitch Smart Arm Availability
 * with crisp whitespace / carbon-dark contrast and zero horizontal pill clutter.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CleanTeamsAndGamesHomeScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    val context = LocalContext.current
    val tap = rememberHapticTap()

    var sectionTab by remember { mutableStateOf("teams") } // "teams" | "games" | "schedule"
    var showProSyncedClubs by remember { mutableStateOf(false) }

    // Clean modals
    var editingTeam by remember { mutableStateOf<TeamModel?>(null) }
    var isNewTeam by remember { mutableStateOf(false) }
    var rosterDrawerTeam by remember { mutableStateOf<TeamModel?>(null) }
    var actionSheetGame by remember { mutableStateOf<GameModel?>(null) }
    var deleteConfirmGame by remember { mutableStateOf<GameModel?>(null) }
    var doubleheaderSourceGame by remember { mutableStateOf<GameModel?>(null) }
    var editingScheduleEvent by remember { mutableStateOf<ScheduledTeamEvent?>(null) }
    var rsvpScheduleEvent by remember { mutableStateOf<ScheduledTeamEvent?>(null) }
    var showPitchRulesSheet by remember { mutableStateOf(false) }
    var showRulebookSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.requestOpenRulebookSheet) {
        if (state.requestOpenRulebookSheet) {
            showRulebookSheet = true
            vm.consumeRulebookRequest()
        }
    }

    val myClubs = remember(state.teams) {
        state.teams.filter { it.mlbId == 0 && it.proLevel.isBlank() }
    }
    val syncedProClubs = remember(state.teams) {
        state.teams.filter { it.mlbId > 0 || it.proLevel.isNotBlank() }
    }

    val liveGames = remember(state.games) {
        state.games.filter { g -> g.status == "live" && !ScoreEngine.deriveGameState(g).isOver }
    }
    val restRows = remember(state.games, state.pitchRules) {
        ScoreEngine.buildPitcherRestBoard(state.games, state.pitchRules)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Clean Top Action Row: Title + Primary "+ Start Game" CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "My Teams & Games",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${myClubs.size} Teams • ${state.games.size} Games Scored",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpressivePrimaryButton(
                text = "Start Game",
                icon = Icons.Rounded.Add,
                onClick = { vm.selectTab(DiamondTab.NEW_GAME) },
            )
        }

        // 2. Prominent Live Game Card (Shown only when an active game is live right now)
        liveGames.firstOrNull()?.let { liveGame ->
            val st = remember(liveGame) { ScoreEngine.deriveGameState(liveGame) }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        width = 1.5.dp,
                        color = BallEmerald.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(20.dp),
                    )
                    .clickable {
                        tap()
                        vm.selectGame(liveGame.id, DiamondTab.LIVE)
                    },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(BallEmerald),
                            )
                            Text(
                                text = "LIVE • ${if (st.half == "top") "TOP" else "BOT"} ${st.inning} • ${st.outs} OUT",
                                style = MaterialTheme.typography.labelMedium,
                                color = BallEmerald,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Text(
                            text = "Resume Scoring →",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    CleanTeamScoreRow(
                        abbr = st.away.shortName,
                        name = st.away.name,
                        colorHex = st.away.colorHex,
                        subText = "${st.away.hits} H • ${st.away.errors} E",
                        score = st.away.runs,
                        isLeading = st.away.runs > st.home.runs,
                    )
                    CleanTeamScoreRow(
                        abbr = st.home.shortName,
                        name = st.home.name,
                        colorHex = st.home.colorHex,
                        subText = "${st.home.hits} H • ${st.home.errors} E",
                        score = st.home.runs,
                        isLeading = st.home.runs > st.away.runs,
                    )
                }
            }
        }

        // 3. Clean 3-Way Section Switcher (Zero Pill Clutter!)
        SegmentedPillRow(
            options = listOf(
                "teams" to "My Teams",
                "games" to "Games (${state.games.size})",
                "schedule" to "Schedule & Arms",
            ),
            selected = sectionTab,
            onSelect = { sectionTab = it },
        )

        when (sectionTab) {
            "teams" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Your Clubs",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallActionPill(
                            text = "Full Roster Studio",
                            icon = Icons.Rounded.Groups,
                            onClick = { vm.selectTab(DiamondTab.TEAMS) },
                        )
                        SmallActionPill(
                            text = "+ New Team",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = {
                                isNewTeam = true
                                editingTeam = TeamModel(
                                    id = "tm_${System.currentTimeMillis()}",
                                    name = "",
                                    shortName = "",
                                    sport = "baseball",
                                    division = "12U",
                                    colorHex = "#1D4ED8",
                                )
                            },
                        )
                    }
                }

                if (myClubs.isEmpty()) {
                    BentoCard {
                        Text(
                            text = "No Youth or Local Teams Yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Create your baseball or fastpitch softball team to manage your roster, track Pitch Smart rest, and score games.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ExpressivePrimaryButton(
                            text = "Create My First Team",
                            icon = Icons.Rounded.Add,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                isNewTeam = true
                                editingTeam = TeamModel(
                                    id = "tm_${System.currentTimeMillis()}",
                                    name = "",
                                    shortName = "",
                                    sport = "baseball",
                                    division = "12U",
                                    colorHex = "#1D4ED8",
                                )
                            },
                        )
                    }
                } else {
                    myClubs.forEach { team ->
                        val record = remember(team.id, state.games) {
                            computeTeamRecord(team.id, state.games)
                        }
                        CleanClubCard(
                            team = team,
                            recordLabel = record,
                            onOpenRoster = { rosterDrawerTeam = team },
                            onEditTeam = {
                                isNewTeam = false
                                editingTeam = team
                            },
                            onStartGame = { vm.selectTab(DiamondTab.NEW_GAME) },
                        )
                    }
                }

                // Tucked-away collapsible section for synced MLB/MiLB pro rosters so they never clutter youth teams
                if (syncedProClubs.isNotEmpty()) {
                    BentoCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showProSyncedClubs = !showProSyncedClubs },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Synced MLB & MiLB Rosters (${syncedProClubs.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Saved offline for score-along games",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = if (showProSyncedClubs) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle Synced Pro Rosters",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AnimatedVisibility(visible = showProSyncedClubs) {
                            Column(
                                modifier = Modifier.padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                syncedProClubs.take(20).forEach { proTm ->
                                    TonalListTile(onClick = { rosterDrawerTeam = proTm }) {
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
                                                TeamCrestBadge(shortName = proTm.shortName, colorHex = proTm.colorHex, size = 34.dp)
                                                Column {
                                                    Text(proTm.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${proTm.proLevel.ifBlank { "PRO" }} • ${proTm.players.size} Players", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Text("Roster →", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "games" -> {
                if (state.games.isEmpty()) {
                    BentoCard {
                        Text("No Games Scored Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Tap Start Game to score a live baseball or fastpitch softball game with 1-thumb pitch tracking and automatic box scores.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ExpressivePrimaryButton(
                            text = "Start First Game",
                            icon = Icons.Rounded.PlayArrow,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { vm.selectTab(DiamondTab.NEW_GAME) },
                        )
                    }
                } else {
                    state.games.forEach { game ->
                        val st = remember(game) { ScoreEngine.deriveGameState(game) }
                        val isOver = game.status == "final" || st.isOver
                        BentoCard(
                            modifier = Modifier.clickable {
                                tap()
                                vm.selectGame(game.id, if (isOver) DiamondTab.SCOREBOOK else DiamondTab.LIVE)
                            },
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatusCapsule(
                                        text = if (isOver) "FINAL" else "LIVE • ${if (st.half == "top") "▲" else "▼"}${st.inning}",
                                        containerColor = if (isOver) MaterialTheme.colorScheme.surfaceContainerHigh else BallEmerald.copy(alpha = 0.18f),
                                        contentColor = if (isOver) MaterialTheme.colorScheme.onSurfaceVariant else BallEmerald,
                                    )
                                    Text(
                                        text = listOf(game.date, game.location).filter { it.isNotBlank() }.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { actionSheetGame = game },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = "Game Options",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            CleanTeamScoreRow(
                                abbr = st.away.shortName,
                                name = st.away.name,
                                colorHex = st.away.colorHex,
                                subText = "${st.away.hits} H • ${st.away.errors} E",
                                score = st.away.runs,
                                isLeading = st.away.runs > st.home.runs,
                            )
                            CleanTeamScoreRow(
                                abbr = st.home.shortName,
                                name = st.home.name,
                                colorHex = st.home.colorHex,
                                subText = "${st.home.hits} H • ${st.home.errors} E",
                                score = st.home.runs,
                                isLeading = st.home.runs > st.away.runs,
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (game.sport == "softball") "Fastpitch Softball" else "Baseball",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (isOver) "Box Score & Scorebook →" else "Continue Scoring →",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            "schedule" -> {
                // Clean Upcoming Schedule Card (100% Local SQLite — Zero Google Calendar Writes!)
                BentoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Team Schedule",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Private in-app schedule (never writes to Google Calendar)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SmallActionPill(
                            text = "+ Add Event",
                            icon = Icons.Rounded.CalendarMonth,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = {
                                val defTm = myClubs.firstOrNull() ?: state.teams.firstOrNull()
                                editingScheduleEvent = ScheduledTeamEvent(
                                    id = "sched_${System.currentTimeMillis()}",
                                    kind = "game",
                                    title = "League Game",
                                    date = ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso()),
                                    timeLabel = "6:00 PM",
                                    location = "Field 1",
                                    myTeamId = defTm?.id.orEmpty(),
                                    opponentName = "Opponent",
                                    presetId = if (defTm?.sport == "softball") "sb-12u-plus" else "bb-ll-majors",
                                )
                            },
                        )
                    }

                    if (state.scheduledTeamEvents.isEmpty()) {
                        Text(
                            text = "No upcoming games or practices scheduled yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.scheduledTeamEvents.forEach { ev ->
                            val tm = state.teams.find { it.id == ev.myTeamId }
                            TonalListTile(onClick = { editingScheduleEvent = ev }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (ev.kind == "practice") {
                                                "${tm?.shortName ?: "Team"} • ${ev.title}"
                                            } else {
                                                "${tm?.shortName ?: "Team"} vs. ${ev.opponentName.ifBlank { "Opponent" }}"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = listOf(ev.date, ev.timeLabel, ev.location).filter { it.isNotBlank() }.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (tm != null && tm.players.isNotEmpty()) {
                                            SmallActionPill(
                                                text = "RSVP",
                                                onClick = { rsvpScheduleEvent = ev },
                                            )
                                        }
                                        if (ev.kind == "game") {
                                            SmallActionPill(
                                                text = "Score",
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                                onClick = { vm.launchScheduledEventGame(ev) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Clean Pitch Smart Arm-Rest Availability Card
                BentoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pitch Smart Arm Availability",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Automatic rest-day tracking from scored games",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SmallActionPill(
                            text = "Limits",
                            icon = Icons.Rounded.Tune,
                            onClick = { showPitchRulesSheet = true },
                        )
                    }

                    if (restRows.isEmpty()) {
                        Text(
                            text = "Pitch counts and required rest days appear here automatically once pitchers throw in a scored game.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val today = ScoreEngine.todayIso()
                        restRows.take(12).forEach { row ->
                            val isEligibleNow = row.eligibleDate <= today
                            TonalListTile {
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
                                        PlayerPortraitAvatar(
                                            playerId = row.pitcherId,
                                            number = row.number,
                                            size = 40.dp,
                                            cornerRadius = 11.dp,
                                        )
                                        Column {
                                            Text(
                                                text = "#${row.number} ${row.name}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = "${row.teamName} • ${row.actualPitches} pitches (${row.gameDate})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    StatusCapsule(
                                        text = if (isEligibleNow) "Available" else "Rest → ${row.eligibleDate.takeLast(5)}",
                                        containerColor = if (isEligibleNow) BallEmerald.copy(alpha = 0.18f) else StrikeAmber.copy(alpha = 0.22f),
                                        contentColor = if (isEligibleNow) BallEmerald else StrikeAmber,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(92.dp))
    }

    // ---- Clean Team Create / Edit Sheet ----
    editingTeam?.let { initialTeam ->
        CleanTeamEditorSheet(
            initial = initialTeam,
            isNew = isNewTeam,
            onDismiss = { editingTeam = null },
            onDelete = if (!isNewTeam) ({
                vm.deleteTeam(initialTeam.id)
                editingTeam = null
            }) else null,
            onSave = { saved ->
                vm.saveTeam(saved)
                editingTeam = null
            },
        )
    }

    // ---- Clean Roster & Quick Player Sheet ----
    rosterDrawerTeam?.let { liveTeamRef ->
        val freshTeam = state.teams.find { it.id == liveTeamRef.id } ?: liveTeamRef
        CleanRosterQuickSheet(
            team = freshTeam,
            onSaveTeam = { vm.saveTeam(it) },
            onOpenFullStudio = {
                rosterDrawerTeam = null
                vm.selectTab(DiamondTab.TEAMS)
            },
            onDismiss = { rosterDrawerTeam = null },
        )
    }

    // ---- Clean Game Actions Sheet ----
    actionSheetGame?.let { game ->
        val st = remember(game) { ScoreEngine.deriveGameState(game) }
        val isOver = game.status == "final" || st.isOver
        ProBottomSheet(
            title = "${game.away.shortName} @ ${game.home.shortName}",
            subtitle = "${st.away.runs} — ${st.home.runs} • ${game.date}",
            onDismiss = { actionSheetGame = null },
        ) {
            ExpressivePrimaryButton(
                text = if (isOver) "Open Box Score & Scorebook" else "Resume Live Scoring",
                icon = Icons.Rounded.SportsBaseball,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    actionSheetGame = null
                    vm.selectGame(game.id, if (isOver) DiamondTab.SCOREBOOK else DiamondTab.LIVE)
                },
            )
            if (isOver) {
                OutlinedButton(
                    onClick = {
                        actionSheetGame = null
                        vm.reopenGame(game.id)
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reopen Game in Live Scorekeeper")
                }
            }
            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    PdfScorebookExporter.generateAndSharePdf(context, game)
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Export Printable Scorebook (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            TonalListTile(
                onClick = {
                    val recap = ScoreEngine.formatBandRecap(game, st)
                    actionSheetGame = null
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, recap)
                    }
                    context.startActivity(Intent.createChooser(send, "Share Game Recap"))
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Share Game Recap", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    SmallActionPill(
                        text = "Copy",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = {
                            val recap = ScoreEngine.formatBandRecap(game, st)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Game Recap", recap))
                            vm.showToast("Game recap copied!")
                            actionSheetGame = null
                        },
                    )
                }
            }
            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    doubleheaderSourceGame = game
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Start Doubleheader Game 2 (Swap Home/Away)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    deleteConfirmGame = game
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = OutCrimson)
                    Text("Delete Game", style = MaterialTheme.typography.titleSmall, color = OutCrimson, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    deleteConfirmGame?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmGame = null },
            title = { Text("Delete Game?") },
            text = { Text("Remove ${target.away.name} at ${target.home.name} (${target.date})? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteGame(target.id)
                        deleteConfirmGame = null
                    },
                ) {
                    Text("Delete", color = OutCrimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmGame = null }) { Text("Cancel") }
            },
        )
    }

    doubleheaderSourceGame?.let { srcGame ->
        DoubleheaderGame2FlipSheet(
            game1 = srcGame,
            pitchRules = state.pitchRules,
            onLaunchGame2 = { g2 ->
                doubleheaderSourceGame = null
                vm.launchDoubleheaderGame2(g2)
            },
            onDismiss = { doubleheaderSourceGame = null },
        )
    }

    editingScheduleEvent?.let { ev ->
        ScheduleEventEditorSheet(
            initial = ev,
            teams = state.teams,
            onDismiss = { editingScheduleEvent = null },
            onDelete = {
                vm.deleteScheduledTeamEvent(ev.id)
                editingScheduleEvent = null
            },
            onSave = { saved ->
                vm.saveScheduledTeamEvent(saved)
                editingScheduleEvent = null
            },
        )
    }

    rsvpScheduleEvent?.let { ev ->
        val freshEv = state.scheduledTeamEvents.find { it.id == ev.id } ?: ev
        val tm = state.teams.find { it.id == freshEv.myTeamId }
        if (tm != null) {
            AttendanceRsvpSheet(
                event = freshEv,
                team = tm,
                onTogglePlayer = { pid -> vm.toggleScheduledPlayerAbsence(freshEv.id, pid) },
                onDismiss = { rsvpScheduleEvent = null },
            )
        } else {
            rsvpScheduleEvent = null
        }
    }

    if (showPitchRulesSheet) {
        PitchRulesEditorSheet(
            initial = state.pitchRules,
            onDismiss = { showPitchRulesSheet = false },
            onResetDefaults = {
                vm.resetPitchRules()
                showPitchRulesSheet = false
            },
            onSave = { cfg ->
                vm.savePitchRules(cfg)
                showPitchRulesSheet = false
            },
        )
    }

    if (showRulebookSheet) {
        FieldOpsToolkitSheet(
            initialTab = "rules",
            activeGame = state.activeGame,
            activeDerived = state.activeDerived,
            onDismiss = { showRulebookSheet = false },
        )
    }
}

@Composable
private fun CleanTeamScoreRow(
    abbr: String,
    name: String,
    colorHex: String,
    subText: String,
    score: Int,
    isLeading: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            TeamCrestBadge(shortName = abbr, colorHex = colorHex, size = 38.dp)
            Column {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isLeading) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AnimatedScoreNumber(
            score = score,
            style = MaterialTheme.typography.headlineMedium,
            color = if (isLeading) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CleanClubCard(
    team: TeamModel,
    recordLabel: String,
    onOpenRoster: () -> Unit,
    onEditTeam: () -> Unit,
    onStartGame: () -> Unit,
) {
    val accent = parseHexColor(if (team.colorHex.equals("#183829", true)) "#1D4ED8" else team.colorHex)
    BentoCard(
        modifier = Modifier.clickable(onClick = onOpenRoster),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                TeamCrestBadge(shortName = team.shortName, colorHex = team.colorHex, size = 42.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = team.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildList {
                            add(if (team.sport == "softball") "Fastpitch" else "Baseball")
                            if (team.division.isNotBlank()) add(team.division)
                            add("${team.players.size} Players")
                            if (recordLabel.isNotBlank()) add(recordLabel)
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onEditTeam, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit Team", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onOpenRoster,
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Text("Roster (${team.players.size})", fontWeight = FontWeight.SemiBold)
            }
            ExpressivePrimaryButton(
                text = "Start Game",
                icon = Icons.Rounded.PlayArrow,
                modifier = Modifier.weight(1f),
                onClick = onStartGame,
            )
        }
    }
}

@Composable
private fun CleanTeamEditorSheet(
    initial: TeamModel,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (TeamModel) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var shortName by remember { mutableStateOf(initial.shortName) }
    var sport by remember { mutableStateOf(initial.sport) }
    var division by remember { mutableStateOf(initial.division) }
    var colorHex by remember {
        mutableStateOf(if (initial.colorHex.equals("#183829", true)) "#1D4ED8" else initial.colorHex)
    }

    ProBottomSheet(
        title = if (isNew) "Create Team" else "Edit Team",
        onDismiss = onDismiss,
        trailingHeader = if (onDelete != null) ({
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete Team", tint = OutCrimson, modifier = Modifier.size(18.dp))
            }
        }) else null,
    ) {
        SegmentedPillRow(
            options = listOf(
                "baseball" to "Baseball",
                "softball" to "Fastpitch Softball",
            ),
            selected = sport,
            onSelect = { sport = it },
        )
        ModernTextField(
            value = name,
            onValueChange = {
                name = it
                if (isNew && shortName.length <= 4) {
                    shortName = it.trim().split(" ").lastOrNull()?.filter(Char::isLetterOrDigit)?.take(4)?.uppercase().orEmpty()
                }
            },
            label = "Team Name (e.g. Frontier Eagles)",
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModernTextField(
                value = shortName,
                onValueChange = { shortName = it.uppercase().take(4) },
                label = "Abbrev (3–4 letters)",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = division,
                onValueChange = { division = it },
                label = "Division (e.g. 12U)",
                modifier = Modifier.weight(1f),
            )
        }
        TeamColorSwatchPicker(
            selectedHex = colorHex,
            onSelectHex = { colorHex = it },
        )
        ExpressivePrimaryButton(
            text = if (isNew) "Create Team" else "Save Changes",
            icon = Icons.Rounded.CheckCircle,
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val cleanName = name.trim()
                val cleanShort = shortName.trim().ifBlank {
                    cleanName.filter(Char::isLetterOrDigit).take(4).uppercase().ifBlank { "TM" }
                }
                onSave(
                    initial.copy(
                        name = cleanName,
                        shortName = cleanShort,
                        sport = sport,
                        division = division.trim(),
                        colorHex = colorHex,
                    )
                )
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CleanRosterQuickSheet(
    team: TeamModel,
    onSaveTeam: (TeamModel) -> Unit,
    onOpenFullStudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    var numInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var posInput by remember { mutableStateOf("SS") }

    ProBottomSheet(
        title = team.name,
        subtitle = "${team.players.size} Players • ${team.division.ifBlank { if (team.sport == "softball") "Fastpitch" else "Baseball" }}",
        onDismiss = onDismiss,
        trailingHeader = {
            SmallActionPill(text = "Stats & Studio", onClick = onOpenFullStudio)
        },
    ) {
        // Quick 1-row player adder
        TonalListTile {
            Text("Quick Add Player", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModernTextField(
                    value = numInput,
                    onValueChange = { numInput = it.filter(Char::isDigit).take(3) },
                    label = "#",
                    modifier = Modifier.width(72.dp),
                )
                ModernTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = "Player Name",
                    modifier = Modifier.weight(1f),
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF").forEach { pos ->
                    FilterChip(
                        selected = posInput == pos,
                        onClick = { posInput = pos },
                        label = { Text(pos, fontSize = 12.sp) },
                    )
                }
            }
            ExpressivePrimaryButton(
                text = "Add to Roster",
                icon = Icons.Rounded.PersonAdd,
                enabled = nameInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val newPl = PlayerModel(
                        id = "pl_${System.currentTimeMillis()}",
                        number = numInput.ifBlank { "${team.players.size + 1}" },
                        name = nameInput.trim(),
                        age = 12,
                        bats = "R",
                        throwsHand = "R",
                        primaryPos = posInput,
                    )
                    onSaveTeam(team.copy(players = team.players + newPl))
                    numInput = ""
                    nameInput = ""
                },
            )
        }

        if (team.players.isEmpty()) {
            Text(
                text = "No players on this roster yet — add players above.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            team.players.forEach { pl ->
                TonalListTile {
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
                            PlayerPortraitAvatar(
                                playerId = pl.id,
                                number = pl.number,
                                teamColorHex = team.colorHex,
                                photoUri = pl.photoUri,
                                size = 40.dp,
                                cornerRadius = 11.dp,
                            )
                            Column {
                                Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "#${pl.number} • ${pl.primaryPos} • Bats ${pl.bats} / Throws ${pl.throwsHand}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (team.mlbId == 0) {
                            IconButton(
                                onClick = {
                                    onSaveTeam(team.copy(players = team.players.filterNot { it.id == pl.id }))
                                },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove Player", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun computeTeamRecord(teamId: String, games: List<GameModel>): String {
    var wins = 0
    var losses = 0
    var ties = 0
    games.forEach { g ->
        if (g.away.teamId != teamId && g.home.teamId != teamId) return@forEach
        val st = ScoreEngine.deriveGameState(g)
        if (g.status != "final" && !st.isOver) return@forEach
        val myRuns = if (g.away.teamId == teamId) st.away.runs else st.home.runs
        val oppRuns = if (g.away.teamId == teamId) st.home.runs else st.away.runs
        when {
            myRuns > oppRuns -> wins++
            myRuns < oppRuns -> losses++
            else -> ties++
        }
    }
    if (wins == 0 && losses == 0 && ties == 0) return ""
    return if (ties > 0) "$wins-$losses-$ties" else "$wins-$losses"
}
