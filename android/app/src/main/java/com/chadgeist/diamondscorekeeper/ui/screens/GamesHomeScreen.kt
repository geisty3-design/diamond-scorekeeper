package com.chadgeist.diamondscorekeeper.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.domain.AgePitchMax
import com.chadgeist.diamondscorekeeper.domain.BracketMatchupNode
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRestTier
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScheduledTeamEvent
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.DiamondTab
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.AnimatedScoreNumber
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.BoxScorePhotoImporterSheet
import com.chadgeist.diamondscorekeeper.ui.components.BullpenAndPracticeLabSheet
import com.chadgeist.diamondscorekeeper.ui.components.DatePickerPillField
import com.chadgeist.diamondscorekeeper.ui.components.DoubleheaderGame2FlipSheet
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveHeroCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.FieldOpsToolkitSheet
import com.chadgeist.diamondscorekeeper.ui.components.LocalDivisionStandingsSheet
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.MultiTeamArmLoadSheet
import com.chadgeist.diamondscorekeeper.ui.components.OpponentScoutingCardSheet
import com.chadgeist.diamondscorekeeper.ui.components.PlayerPortraitAvatar
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.RadialStatGauge
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.TournamentPoolAndBracketSheet
import com.chadgeist.diamondscorekeeper.ui.components.TryoutAndDraftSheet
import com.chadgeist.diamondscorekeeper.ui.components.VaultBackupSheet
import com.chadgeist.diamondscorekeeper.ui.components.YouthDiamondClinicSheet
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.CommandCenterBridge
import com.chadgeist.diamondscorekeeper.util.CsvStatsExporter
import com.chadgeist.diamondscorekeeper.util.GameHandoffManager
import com.chadgeist.diamondscorekeeper.util.GamedayCastPublisher
import com.chadgeist.diamondscorekeeper.util.HighlightCardExporter
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamesHomeScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
    onOpenUpdater: () -> Unit = {},
    onOpenAutopilot: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var actionSheetGame by remember { mutableStateOf<GameModel?>(null) }
    var recapSheetGame by remember { mutableStateOf<GameModel?>(null) }
    var deleteConfirmGame by remember { mutableStateOf<GameModel?>(null) }
    var showPitchRulesSheet by remember { mutableStateOf(false) }
    var editingScheduleEvent by remember { mutableStateOf<ScheduledTeamEvent?>(null) }
    var rsvpScheduleEvent by remember { mutableStateOf<ScheduledTeamEvent?>(null) }
    var showFieldOpsSheet by remember { mutableStateOf(false) }
    var fieldOpsInitialTab by remember { mutableStateOf("rules") }
    var showCoPilotJoinSheet by remember { mutableStateOf(false) }
    var coPilotCodeInput by remember { mutableStateOf(state.coPilotJoinedCode) }
    var showImportAndLimitsSheet by remember { mutableStateOf(false) }
    var showBoxPhotoImporter by remember { mutableStateOf(false) }
    var showTournamentSheet by remember { mutableStateOf(false) }
    var showMultiTeamArmSheet by remember { mutableStateOf(false) }
    var showDivisionLedgerSheet by remember { mutableStateOf(false) }
    var doubleheaderSourceGame by remember { mutableStateOf<GameModel?>(null) }

    LaunchedEffect(state.requestOpenRulebookSheet) {
        if (state.requestOpenRulebookSheet) {
            fieldOpsInitialTab = "rules"
            showFieldOpsSheet = true
            vm.consumeRulebookRequest()
        }
    }
    var selectedSeasonTag by remember { mutableStateOf("") }
    var hubViewMode by remember { mutableStateOf("games") } // "games" | "standings" | "bracket" | "planner"

    val seasonTags = remember(state.games) {
        state.games.mapNotNull { it.rules.seasonTag.trim().takeIf { t -> t.isNotEmpty() } }.distinct()
    }
    val visibleGames = remember(state.games, selectedSeasonTag) {
        if (selectedSeasonTag.isBlank()) state.games
        else state.games.filter { it.rules.seasonTag.equals(selectedSeasonTag, ignoreCase = true) }
    }
    val standingsRows = remember(state.games, selectedSeasonTag, hubViewMode) {
        if (hubViewMode == "standings" || selectedSeasonTag.isNotBlank()) {
            ScoreEngine.buildTournamentStandings(state.games, selectedSeasonTag)
        } else emptyList()
    }
    val bracketNodes = remember(state.games, state.teams, selectedSeasonTag, hubViewMode) {
        if (hubViewMode == "bracket") {
            ScoreEngine.buildChampionshipBracket(state.games, state.teams, selectedSeasonTag)
        } else emptyList()
    }

    val importHandoffLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                if (raw.isNotBlank()) vm.importOrMergeGameHandoff(raw)
            }.onFailure { err ->
                vm.showToast("Handoff import failed: ${err.message}")
            }
        }
    }

    val restRows = remember(state.games, state.pitchRules) {
        ScoreEngine.buildPitcherRestBoard(state.games, state.pitchRules)
    }
    val combinedArmRows = remember(state.teams, state.games, state.bullpenLogs, state.crossTeamAthleteLinks, state.pitchRules) {
        ScoreEngine.buildCombinedSevenDayArmLoadBoard(
            teams = state.teams,
            games = state.games,
            bullpenLogs = state.bullpenLogs,
            manualLinkGroups = state.crossTeamAthleteLinks,
            config = state.pitchRules,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Cinematic Photographic Stadium Floodlight Hero Banner (Zero Verbose Copy!)
        ExpressiveHeroCard(contentPadding = PaddingValues(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Gold400,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenAutopilot() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Turf950,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "AUTOPILOT ${state.autopilot.activeCount}/6",
                            style = MaterialTheme.typography.labelSmall,
                            color = Turf950,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                StatusCapsule(
                    text = "${state.teams.size} CLUBS • ${state.games.size} GP",
                    containerColor = Color.Black.copy(alpha = 0.45f),
                    contentColor = Turf100,
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = "GAMEDAY BOOTH",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExpressivePrimaryButton(
                    text = "New Game",
                    icon = Icons.Rounded.Add,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = { vm.selectTab(DiamondTab.NEW_GAME) },
                )
                val liveGame = state.games.firstOrNull { it.status == "live" }
                if (liveGame != null) {
                    ExpressivePrimaryButton(
                        text = "${liveGame.away.shortName} @ ${liveGame.home.shortName}",
                        icon = Icons.Rounded.PlayArrow,
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.selectGame(liveGame.id, DiamondTab.LIVE) },
                    )
                }
            }
        }

        // 1b. Clean 4-Action Gameday Bar (Strictly Field Ops, Tournaments, Co-Pilot & Game Import)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallActionPill(
                text = "Field & Rules",
                icon = Icons.Rounded.Gavel,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = {
                    fieldOpsInitialTab = "plate"
                    showFieldOpsSheet = true
                },
            )
            SmallActionPill(
                text = "Tourneys",
                icon = Icons.Rounded.AccountTree,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = { showTournamentSheet = true },
            )
            SmallActionPill(
                text = if (state.coPilotJoinedCode.length == 6) "Co-Pilot ${state.coPilotJoinedCode}" else "Co-Pilot",
                icon = Icons.Rounded.CloudSync,
                containerColor = if (state.coPilotJoinedCode.length == 6) BallEmerald else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (state.coPilotJoinedCode.length == 6) Turf950 else MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = { showCoPilotJoinSheet = true },
            )
            SmallActionPill(
                text = "Import & Limits",
                icon = Icons.Rounded.Upload,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = { showImportAndLimitsSheet = true },
            )
            SmallActionPill(
                text = "Complex & Affidavit",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = { vm.openEpoch2Sheet("tourney") },
            )
            SmallActionPill(
                text = "50-Rule & IQ Lab",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = { vm.openEpoch2Sheet("academy") },
            )
            SmallActionPill(
                text = "v29 Voice & Mesh",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = { vm.openWave10StudioSheet("voice") },
            )
            SmallActionPill(
                text = "Fastpitch Lab",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = { vm.openFastpitchSuiteSheet("dpflex") },
            )
        }

        if (state.coPilotJoinedCode.length == 6 || state.coPilotHostCode.length == 6) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = BallEmerald.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showCoPilotJoinSheet = true },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.coPilotHostCode.length == 6) {
                                "HOSTING DUGOUT CO-PILOT • ROOM ${state.coPilotHostCode}"
                            } else {
                                "JOINED DUGOUT CO-PILOT • ROOM ${state.coPilotJoinedCode}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (state.coPilotLastSyncNote.isNotBlank()) {
                            Text(
                                text = state.coPilotLastSyncNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (state.coPilotJoinedCode.length == 6) {
                        SmallActionPill(
                            text = "Leave",
                            onClick = { vm.leaveCoPilotRoom() },
                        )
                    }
                }
            }
        }

        // 2. Photographic Quick-Launch Matchup Cards (Built Strictly From Real Saved Clubs)
        val featuredPairs = remember(state.teams, state.favoriteMlbIds) {
            buildList {
                val mlbClubs = state.teams
                    .filter { it.proLevel.equals("MLB", ignoreCase = true) || (it.mlbId > 0 && it.proLevel.isBlank()) }
                    .sortedByDescending { it.mlbId in state.favoriteMlbIds }
                if (mlbClubs.size >= 2) {
                    add(Triple("MLB", mlbClubs[0], mlbClubs[1]))
                }
                val milbClubs = state.teams.filter { it.proLevel.isNotBlank() && !it.proLevel.equals("MLB", ignoreCase = true) }
                if (milbClubs.size >= 2) {
                    add(Triple(milbClubs[0].proLevel, milbClubs[0], milbClubs[1]))
                }
                val youthBb = state.teams.filter { it.sport == "baseball" && it.mlbId == 0 && it.proLevel.isBlank() }
                if (youthBb.size >= 2) {
                    add(Triple(youthBb[0].division.ifBlank { "Baseball" }, youthBb[0], youthBb[1]))
                }
                val fastpitch = state.teams.filter { it.sport == "softball" }
                if (fastpitch.size >= 2) {
                    add(Triple(fastpitch[0].division.ifBlank { "Fastpitch" }, fastpitch[0], fastpitch[1]))
                }
            }
        }

        if (featuredPairs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Quick Matchups",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    SmallActionPill(
                        text = "Pro Hub →",
                        icon = Icons.Rounded.Bolt,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = {
                            vm.loadProSchedule()
                            vm.selectTab(DiamondTab.PRO_HUB)
                        },
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    featuredPairs.forEach { (tag, awayTm, homeTm) ->
                        val awayStar = awayTm.players.firstOrNull()
                        val homeStar = homeTm.players.firstOrNull()
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Turf950,
                            shadowElevation = 5.dp,
                            modifier = Modifier
                                .width(204.dp)
                                .height(132.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { vm.quickLaunchStarredMatchup(awayTm.id, homeTm.id) },
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    painter = painterResource(id = R.drawable.bg_baseball_turf),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Turf950.copy(alpha = 0.45f), Turf950.copy(alpha = 0.90f))
                                            )
                                        ),
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        StatusCapsule(text = tag, containerColor = Gold400, contentColor = Turf950)
                                        Icon(
                                            Icons.Rounded.PlayArrow,
                                            contentDescription = "Start",
                                            tint = Gold400,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (awayStar != null) {
                                                PlayerPortraitAvatar(
                                                    playerId = awayStar.id,
                                                    number = awayStar.number,
                                                    teamColorHex = awayTm.colorHex,
                                                    photoUri = awayStar.photoUri,
                                                    size = 42.dp,
                                                    cornerRadius = 12.dp,
                                                    showNumberPill = false,
                                                )
                                            } else {
                                                TeamCrestBadge(awayTm.shortName, awayTm.colorHex, size = 36.dp)
                                            }
                                            Text("VS", color = Gold400, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                                            if (homeStar != null) {
                                                PlayerPortraitAvatar(
                                                    playerId = homeStar.id,
                                                    number = homeStar.number,
                                                    teamColorHex = homeTm.colorHex,
                                                    photoUri = homeStar.photoUri,
                                                    size = 42.dp,
                                                    cornerRadius = 12.dp,
                                                    showNumberPill = false,
                                                )
                                            } else {
                                                TeamCrestBadge(homeTm.shortName, homeTm.colorHex, size = 36.dp)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(awayTm.shortName, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            Text("@ ${homeTm.shortName}", color = Turf100, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Scoreboard, Pool Standings, Bracket & Weekend Arm/RSVP Planner Hub
        BentoCard {
            SegmentedPillRow(
                options = listOf(
                    "games" to "Games",
                    "standings" to "Pool",
                    "bracket" to "Bracket",
                    "planner" to "Planner",
                ),
                selected = hubViewMode,
                onSelect = { hubViewMode = it },
            )

            if (hubViewMode != "planner" && seasonTags.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = selectedSeasonTag.isBlank(),
                        onClick = { selectedSeasonTag = "" },
                        label = { Text("All (${state.games.size})") },
                    )
                    seasonTags.forEach { tag ->
                        FilterChip(
                            selected = selectedSeasonTag.equals(tag, ignoreCase = true),
                            onClick = {
                                selectedSeasonTag = if (selectedSeasonTag.equals(tag, ignoreCase = true)) "" else tag
                            },
                            label = { Text(tag) },
                        )
                    }
                }
            }

            when (hubViewMode) {
                "standings" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Division & Pool Standings",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        SmallActionPill(
                            text = "Division Score Ledger",
                            icon = Icons.Rounded.EmojiEvents,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = { showDivisionLedgerSheet = true },
                        )
                    }
                    if (standingsRows.isEmpty()) {
                        EmptyVisualPlaceholder(
                            icon = Icons.Rounded.EmojiEvents,
                            title = "No Completed Pool Games",
                            onAction = { vm.selectTab(DiamondTab.NEW_GAME) },
                        )
                    } else {
                        standingsRows.forEachIndexed { idx, row ->
                            TonalListTile {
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
                                        Text(
                                            text = "#${idx + 1}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (idx == 0) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        TeamCrestBadge(row.shortName, row.colorHex, size = 34.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(row.teamName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("RF ${row.runsFor} • RA ${row.runsAgainst} (${row.raPerGame}/G)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (row.tiebreakNote.isNotBlank()) {
                                                Text(
                                                    text = "✓ ${row.tiebreakNote}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                            }
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "${row.wins}-${row.losses}${if (row.ties > 0) "-${row.ties}" else ""}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        val diffTxt = if (row.runDiff >= 0) "+${row.runDiff}" else "${row.runDiff}"
                                        StatusCapsule(
                                            text = diffTxt,
                                            containerColor = if (row.runDiff >= 0) BallEmerald.copy(alpha = 0.22f) else OutCrimson.copy(alpha = 0.18f),
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "bracket" -> {
                    ChampionshipBracketView(
                        nodes = bracketNodes,
                        onTapNode = { node -> vm.launchBracketMatchup(node, selectedSeasonTag) },
                    )
                }

                "planner" -> {
                    WeekendScheduleAndArmPlannerView(
                        state = state,
                        onAddEvent = {
                            val defaultTm = state.teams.firstOrNull { it.mlbId == 0 } ?: state.teams.firstOrNull()
                            val defaultArm = defaultTm?.players?.firstOrNull { it.primaryPos == "P" } ?: defaultTm?.players?.firstOrNull()
                            editingScheduleEvent = ScheduledTeamEvent(
                                id = "sched_${System.currentTimeMillis()}",
                                kind = "game",
                                title = "Tournament Game",
                                date = ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso()),
                                timeLabel = "10:00 AM",
                                location = "Field 1",
                                myTeamId = defaultTm?.id.orEmpty(),
                                opponentName = "Opponent",
                                presetId = if (defaultTm?.sport == "softball") "sb-12u-plus" else "bb-ll-majors",
                                plannedPitcherId = defaultArm?.id.orEmpty(),
                                plannedPitchBudget = 35,
                            )
                        },
                        onEditEvent = { editingScheduleEvent = it },
                        onOpenRsvp = { rsvpScheduleEvent = it },
                        onLaunchGame = { vm.launchScheduledEventGame(it) },
                    )
                }

                else -> {
                    if (visibleGames.isEmpty()) {
                        EmptyVisualPlaceholder(
                            icon = Icons.Rounded.SportsBaseball,
                            title = "No Games Logged Yet",
                            onAction = { vm.selectTab(DiamondTab.NEW_GAME) },
                        )
                    } else {
                        val groupedGames = remember(visibleGames, state.teams) {
                            val teamById = state.teams.associateBy { it.id }
                            visibleGames.groupBy { g ->
                                val tag = g.rules.seasonTag.trim()
                                if (tag.isNotBlank()) {
                                    tag
                                } else {
                                    val homeTm = teamById[g.home.teamId]
                                    val awayTm = teamById[g.away.teamId]
                                    when {
                                        homeTm != null && (homeTm.mlbId > 0 || homeTm.proLevel.isNotBlank()) ->
                                            "${homeTm.parentOrgName.ifBlank { homeTm.name }} Organization"
                                        awayTm != null && (awayTm.mlbId > 0 || awayTm.proLevel.isNotBlank()) ->
                                            "${awayTm.parentOrgName.ifBlank { awayTm.name }} Organization"
                                        else -> Presets.RULE_PRESETS.find { it.id == g.presetId }?.badge
                                            ?: if (g.sport == "softball") "Fastpitch Softball" else "Youth & Local Baseball"
                                    }
                                }
                            }
                        }
                        var collapsedGameSections by remember { mutableStateOf(emptySet<String>()) }

                        groupedGames.forEach { (sectionTitle, sectionGames) ->
                            val isOpen = sectionTitle !in collapsedGameSections
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                collapsedGameSections = if (isOpen) {
                                                    collapsedGameSections + sectionTitle
                                                } else {
                                                    collapsedGameSections - sectionTitle
                                                }
                                            }
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sectionTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                            Text(
                                                text = "${sectionGames.size} ${if (sectionGames.size == 1) "Game" else "Games"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = if (isOpen) "Collapse" else "Expand",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }

                                    AnimatedVisibility(visible = isOpen) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            sectionGames.forEach { game ->
                                                val derived = remember(game) { ScoreEngine.deriveGameState(game) }
                                                val presetBadge = Presets.RULE_PRESETS.find { it.id == game.presetId }?.badge
                                                    ?: if (game.sport == "softball") "Softball" else "Baseball"
                                                val isLive = !derived.isOver && game.status == "live"

                                                TonalListTile(
                                                    cornerRadius = 20.dp,
                                                    onClick = { vm.selectGame(game.id, DiamondTab.LIVE) },
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            StatusCapsule(
                                                                text = if (isLive) {
                                                                    "LIVE • ${if (derived.half == "top") "▲" else "▼"}${derived.inning}"
                                                                } else {
                                                                    derived.endReason.ifBlank { "FINAL" }.uppercase()
                                                                },
                                                                containerColor = if (isLive) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                                contentColor = if (isLive) Turf950 else MaterialTheme.colorScheme.onSurface,
                                                            )
                                                            StatusCapsule(
                                                                text = presetBadge,
                                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            )
                                                            if (game.rules.bracketRound.isNotBlank()) {
                                                                StatusCapsule(text = game.rules.bracketRound, containerColor = Gold400, contentColor = Turf950)
                                                            }
                                                        }
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            IconButton(
                                                                onClick = { vm.selectGame(game.id, DiamondTab.SCOREBOOK) },
                                                                modifier = Modifier.size(30.dp),
                                                            ) {
                                                                Icon(Icons.Rounded.MenuBook, contentDescription = "Scorebook", modifier = Modifier.size(18.dp))
                                                            }
                                                            IconButton(
                                                                onClick = { actionSheetGame = game },
                                                                modifier = Modifier.size(30.dp),
                                                            ) {
                                                                Icon(Icons.Rounded.MoreHoriz, contentDescription = "Actions", modifier = Modifier.size(19.dp))
                                                            }
                                                        }
                                                    }

                                                    Spacer(Modifier.height(4.dp))

                                                    listOf(derived.away, derived.home).forEach { side ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 3.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                                modifier = Modifier.weight(1f),
                                                            ) {
                                                                TeamCrestBadge(
                                                                    shortName = side.shortName,
                                                                    colorHex = side.colorHex,
                                                                    size = 36.dp,
                                                                )
                                                                Column {
                                                                    Text(
                                                                        text = side.name,
                                                                        style = MaterialTheme.typography.titleMedium,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                    )
                                                                    Text(
                                                                        text = "${side.hits} H • ${side.errors} E",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    )
                                                                }
                                                            }
                                                            AnimatedScoreNumber(
                                                                score = side.runs,
                                                                style = MaterialTheme.typography.headlineMedium,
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
            }
        }

        // 4. Photographic Pitch Smart & Multi-Team 7-Day Arm-Health Board (Portraits + Radial Load Rings!)
        if (combinedArmRows.isNotEmpty() || restRows.isNotEmpty()) {
            BentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pitch Smart Arm Watch", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallActionPill(
                            text = "7d Multi-Club",
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = { showMultiTeamArmSheet = true },
                        )
                        SmallActionPill(
                            text = "Limits",
                            icon = Icons.Rounded.Tune,
                            onClick = { showPitchRulesSheet = true },
                        )
                    }
                }

                if (combinedArmRows.isNotEmpty()) {
                    combinedArmRows.take(6).forEach { row ->
                        val loadPct = ((row.combinedPitches7d * 100f) / row.sevenDayCap.coerceAtLeast(1)).toInt().coerceIn(0, 100)
                        TonalListTile(onClick = { showMultiTeamArmSheet = true }) {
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
                                    PlayerPortraitAvatar(
                                        playerId = row.athleteKey,
                                        number = row.primaryNumber,
                                        teamColorHex = row.primaryColorHex,
                                        photoUri = row.primaryPhotoUri,
                                        size = 48.dp,
                                        cornerRadius = 14.dp,
                                    )
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = row.athleteName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            if (row.isMultiTeamLinked) {
                                                StatusCapsule(
                                                    text = row.linkedClubShorts.joinToString("+"),
                                                    containerColor = Gold400,
                                                    contentColor = Turf950,
                                                )
                                            }
                                        }
                                        Text(
                                            text = row.clubBreakdownText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        StatusCapsule(
                                            text = if (row.isEligibleToday) "AVAILABLE" else "TIL ${row.eligibleReturnDate.takeLast(5)}",
                                            containerColor = if (row.isEligibleToday && row.alertLevel != "danger") BallEmerald else OutCrimson,
                                            contentColor = if (row.isEligibleToday && row.alertLevel != "danger") Turf950 else Color.White,
                                        )
                                    }
                                }
                                RadialStatGauge(
                                    valuePct = loadPct,
                                    label = "7d/${row.sevenDayCap}",
                                    centerText = "${row.combinedPitches7d}P",
                                    accentColor = when (row.alertLevel) {
                                        "danger" -> OutCrimson
                                        "warn" -> StrikeAmber
                                        else -> BallEmerald
                                    },
                                    size = 56.dp,
                                )
                            }
                        }
                    }
                } else {
                    restRows.forEach { row ->
                        val tm = state.teams.find { it.name == row.teamName }
                        val pl = tm?.players?.find { it.id == row.pitcherId }
                        val ageMax = state.pitchRules.ageMaxes.find { row.age in it.minAge..it.maxAge }?.maxPitches ?: 85
                        val loadPct = ((row.actualPitches * 100f) / ageMax.coerceAtLeast(1)).toInt().coerceIn(0, 100)

                        TonalListTile {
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
                                    PlayerPortraitAvatar(
                                        playerId = row.pitcherId,
                                        number = row.number,
                                        teamColorHex = tm?.colorHex ?: "#183829",
                                        photoUri = pl?.photoUri ?: "",
                                        size = 48.dp,
                                        cornerRadius = 14.dp,
                                    )
                                    Column {
                                        Text(
                                            text = row.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "${row.teamName} • ${row.restDays}d Rest",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        StatusCapsule(
                                            text = if (row.isEligibleToday) "AVAILABLE" else "TIL ${row.eligibleDate.takeLast(5)}",
                                            containerColor = if (row.isEligibleToday) BallEmerald else OutCrimson,
                                            contentColor = if (row.isEligibleToday) Turf950 else Color.White,
                                        )
                                    }
                                }
                                RadialStatGauge(
                                    valuePct = loadPct,
                                    label = "Max $ageMax",
                                    centerText = "${row.actualPitches}P",
                                    accentColor = when {
                                        loadPct >= 90 -> OutCrimson
                                        loadPct >= 70 -> StrikeAmber
                                        else -> BallEmerald
                                    },
                                    size = 56.dp,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(84.dp))
    }

    if (showImportAndLimitsSheet) {
        ProBottomSheet(
            title = "Gameday Import & Pitch Smart Rules",
            subtitle = "Import external box scores, merge a mid-game handoff, or tune Pitch Smart limits.",
            onDismiss = { showImportAndLimitsSheet = false },
        ) {
            TonalListTile(
                onClick = {
                    showImportAndLimitsSheet = false
                    showBoxPhotoImporter = true
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Import Box Score Photo (OCR)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = "Snap a paper book or scoreboard photo to log a completed game.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            TonalListTile(
                onClick = {
                    showImportAndLimitsSheet = false
                    importHandoffLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Merge Mid-Game Handoff (.JSON)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Take over live scoring from another parent or assistant scorekeeper.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            TonalListTile(
                onClick = {
                    showImportAndLimitsSheet = false
                    showPitchRulesSheet = true
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = BallEmerald)
                    Column {
                        Text("Pitch Smart Age & Rest-Day Limits", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Customize daily pitch caps and required rest-day thresholds for your league.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            TonalListTile(
                onClick = {
                    showImportAndLimitsSheet = false
                    showMultiTeamArmSheet = true
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.SportsBaseball, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Multi-Team 7-Day Arm-Load Safety (Rec + Travel)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Combine pitch totals across multiple saved clubs for unified Pitch Smart safety.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showMultiTeamArmSheet) {
        MultiTeamArmLoadSheet(
            teams = state.teams,
            games = state.games,
            bullpenLogs = state.bullpenLogs,
            manualLinks = state.crossTeamAthleteLinks,
            pitchRules = state.pitchRules,
            onLinkPlayers = { idA, idB -> vm.linkAthletesAcrossTeams(idA, idB) },
            onUnlinkGroup = { grp -> vm.unlinkCrossTeamAthleteGroup(grp) },
            onDismiss = { showMultiTeamArmSheet = false },
        )
    }

    // Game Actions Bottom Sheet
    actionSheetGame?.let { g ->
        ProBottomSheet(
            title = "${g.away.shortName} @ ${g.home.shortName}",
            subtitle = "${g.date}${if (g.location.isNotBlank()) " • ${g.location}" else ""}",
            onDismiss = { actionSheetGame = null },
        ) {
            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    val st = ScoreEngine.deriveGameState(g)
                    GamedayCastPublisher.publishSnapshotAsync(g, st)
                    GamedayCastPublisher.shareBackstopQrPoster(context, g, st)
                        .onFailure { vm.showToast("QR Cast error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Backstop QR & Live Spectator Cast", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    HighlightCardExporter.generateAndShareHighlightPng(context, g)
                        .onFailure { vm.showToast("Card error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Stadium MVP Scoreboard Graphic (.PNG)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    PdfScorebookExporter.generateAndSharePdf(context, g)
                        .onFailure { vm.showToast("PDF error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Official Paper Scorebook (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    PdfScorebookExporter.generateAndShareLineupCardPdf(context, g, "away")
                        .onFailure { vm.showToast("Lineup PDF error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("4-Copy Official Umpire Lineup Card (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    CsvStatsExporter.copyAndShareNewspaperBoxScore(context, g)
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = Gold400)
                    Text("Classic Newspaper Box Score (Text)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                }
            }

            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    CsvStatsExporter.exportAndShareGameBoxCsv(context, g)
                        .onFailure { vm.showToast("CSV error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Spreadsheet Box Score (.CSV)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    doubleheaderSourceGame = g
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = BallEmerald)
                    Text("Doubleheader Game 2 Instant Flip", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                }
            }

            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    val awayTm = state.teams.find { it.id == g.away.teamId }
                    val homeTm = state.teams.find { it.id == g.home.teamId }
                    GameHandoffManager.exportAndShareHandoffPacket(context, g, awayTm, homeTm)
                        .onFailure { vm.showToast("Handoff error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Gold400)
                    Text("Beam Mid-Game Handoff (.JSON)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                }
            }

            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    recapSheetGame = g
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("BAND Text Recap", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            TonalListTile(
                containerColor = OutCrimson.copy(alpha = 0.12f),
                onClick = {
                    actionSheetGame = null
                    deleteConfirmGame = g
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = OutCrimson)
                    Text("Delete Game", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = OutCrimson)
                }
            }
        }
    }

    doubleheaderSourceGame?.let { g1 ->
        DoubleheaderGame2FlipSheet(
            game1 = g1,
            pitchRules = state.pitchRules,
            onLaunchGame2 = { g2 ->
                doubleheaderSourceGame = null
                vm.launchDoubleheaderGame2(g2)
            },
            onDismiss = { doubleheaderSourceGame = null },
        )
    }

    recapSheetGame?.let { g ->
        val recapText = remember(g) { ScoreEngine.formatBandRecap(g) }
        ProBottomSheet(
            title = "BAND Recap",
            onDismiss = { recapSheetGame = null },
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Text(
                    text = recapText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp),
                )
            }
            ExpressivePrimaryButton(
                text = "Share Recap",
                icon = Icons.Rounded.Share,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, recapText)
                    }
                    context.startActivity(Intent.createChooser(send, "Share Game Recap"))
                },
            )
        }
    }

    deleteConfirmGame?.let { g ->
        AlertDialog(
            onDismissRequest = { deleteConfirmGame = null },
            title = { Text("Delete ${g.away.shortName} @ ${g.home.shortName}?") },
            text = { Text("Removes this game from local storage.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteGame(g.id)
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

    if (showPitchRulesSheet) {
        PitchRulesEditorSheet(
            initial = state.pitchRules,
            onDismiss = { showPitchRulesSheet = false },
            onResetDefaults = {
                vm.resetPitchRules()
                showPitchRulesSheet = false
            },
            onSave = { updated ->
                vm.savePitchRules(updated)
                showPitchRulesSheet = false
            },
        )
    }

    if (showDivisionLedgerSheet) {
        LocalDivisionStandingsSheet(
            games = state.games,
            teams = state.teams,
            reportedResults = state.localDivisionResults,
            initialDivisionFilter = selectedSeasonTag,
            onSaveDivisionResult = { vm.saveLocalDivisionResult(it) },
            onDeleteDivisionResult = { vm.deleteLocalDivisionResult(it) },
            onDismiss = { showDivisionLedgerSheet = false },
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
            onSave = { updated ->
                vm.saveScheduledTeamEvent(updated)
                editingScheduleEvent = null
            },
        )
    }

    rsvpScheduleEvent?.let { rawEv ->
        val liveEv = state.scheduledTeamEvents.find { it.id == rawEv.id } ?: rawEv
        val tm = state.teams.find { it.id == liveEv.myTeamId } ?: state.teams.firstOrNull()
        if (tm != null) {
            AttendanceRsvpSheet(
                event = liveEv,
                team = tm,
                onTogglePlayer = { pid -> vm.toggleScheduledPlayerAbsence(liveEv.id, pid) },
                onDismiss = { rsvpScheduleEvent = null },
            )
        }
    }

    if (showFieldOpsSheet) {
        FieldOpsToolkitSheet(
            initialTab = fieldOpsInitialTab,
            onDismiss = { showFieldOpsSheet = false },
        )
    }

    if (showCoPilotJoinSheet) {
        ProBottomSheet(
            title = "Live Dugout Co-Pilot Sync",
            subtitle = "Enter the primary scorekeeper's 6-digit Dugout Room Code for live native sync.",
            onDismiss = { showCoPilotJoinSheet = false },
        ) {
            ModernTextField(
                value = coPilotCodeInput,
                onValueChange = { coPilotCodeInput = it.filter(Char::isDigit).take(6) },
                label = "6-Digit Dugout Room Code (e.g. 482917)",
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.coPilotLastSyncNote.isNotBlank()) {
                Text(
                    text = state.coPilotLastSyncNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ExpressivePrimaryButton(
                    text = "Join Live Dugout Feed",
                    icon = Icons.Rounded.CloudSync,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        vm.joinCoPilotRoom(coPilotCodeInput)
                        showCoPilotJoinSheet = false
                    },
                )
                if (state.coPilotJoinedCode.length == 6) {
                    SmallActionPill(
                        text = "Disconnect",
                        containerColor = OutCrimson.copy(alpha = 0.2f),
                        contentColor = OutCrimson,
                        onClick = {
                            vm.leaveCoPilotRoom()
                            showCoPilotJoinSheet = false
                        },
                    )
                }
            }
        }
    }

    if (showBoxPhotoImporter) {
        BoxScorePhotoImporterSheet(
            teams = state.teams,
            favoriteMlbIds = state.favoriteMlbIds,
            onImportGame = { imported ->
                vm.saveImportedBoxScoreGame(imported)
                showBoxPhotoImporter = false
            },
            onToast = { vm.showToast(it) },
            onDismiss = { showBoxPhotoImporter = false },
        )
    }

    if (showTournamentSheet) {
        TournamentPoolAndBracketSheet(
            games = state.games,
            teams = state.teams,
            initialSeasonTag = selectedSeasonTag,
            onAssignGameTournamentTag = { gId, tag, rnd -> vm.assignGameTournamentTag(gId, tag, rnd) },
            onLaunchBracketMatchup = { node, tag ->
                showTournamentSheet = false
                vm.launchBracketMatchup(node, tag)
            },
            onOpenExistingGame = { gId ->
                showTournamentSheet = false
                vm.selectGame(gId, DiamondTab.LIVE)
            },
            onDismiss = { showTournamentSheet = false },
        )
    }
}

@Composable
private fun ChampionshipBracketView(
    nodes: List<BracketMatchupNode>,
    onTapNode: (BracketMatchupNode) -> Unit,
) {
    if (nodes.isEmpty()) {
        EmptyVisualPlaceholder(icon = Icons.Rounded.AccountTree, title = "Add at least 2 clubs to seed bracket", onAction = {})
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val champNode = nodes.find { it.roundCode == "CHAMP" }
        if (champNode?.winner != null) {
            ExpressiveHeroCard(useMacroBaseballPhoto = true, contentPadding = PaddingValues(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Gold400, modifier = Modifier.size(34.dp))
                    TeamCrestBadge(champNode.winner.shortName, champNode.winner.colorHex, size = 40.dp)
                    Column {
                        Text("TOURNAMENT CHAMPIONS", style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.ExtraBold)
                        Text(champNode.winner.name, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        nodes.forEach { node ->
            val isChamp = node.roundCode == "CHAMP"
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isChamp) Turf950 else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isChamp) Modifier.border(1.5.dp, Gold400.copy(alpha = 0.7f), RoundedCornerShape(20.dp)) else Modifier
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onTapNode(node) },
            ) {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusCapsule(
                            text = node.roundTitle,
                            containerColor = if (isChamp) Gold400 else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (isChamp) Turf950 else MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        val actionTxt = when {
                            node.isFinal -> "FINAL"
                            node.isLive -> "LIVE →"
                            node.topSeed != null && node.bottomSeed != null -> "Play Matchup →"
                            else -> "Awaiting Winner"
                        }
                        Text(
                            text = actionTxt,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isChamp) Gold400 else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    listOf(
                        node.topSeed to node.topScore,
                        node.bottomSeed to node.bottomScore,
                    ).forEach { (seedClub, score) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (seedClub != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "#${seedClub.seed}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isChamp) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    TeamCrestBadge(seedClub.shortName, seedClub.colorHex, size = 26.dp)
                                    Text(
                                        text = seedClub.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isChamp) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = score?.toString() ?: "—",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isChamp) Gold400 else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            } else {
                                Text(
                                    text = "TBD (Semifinal Winner)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isChamp) Turf100 else MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun EmptyVisualPlaceholder(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onAction: () -> Unit,
) {
    TonalListTile(onClick = onAction) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun PitchRulesEditorSheet(
    initial: PitchRulesConfig,
    onDismiss: () -> Unit,
    onResetDefaults: () -> Unit,
    onSave: (PitchRulesConfig) -> Unit,
) {
    var ageMaxes by remember { mutableStateOf(initial.ageMaxes) }
    var restTiers by remember { mutableStateOf(initial.restTiers) }
    var warnBuffer by remember { mutableStateOf(initial.warnBuffer.toString()) }

    ProBottomSheet(
        title = "Pitch Smart Limits",
        onDismiss = onDismiss,
        trailingHeader = {
            SmallActionPill(text = "Defaults", onClick = onResetDefaults)
        },
    ) {
        ageMaxes.forEachIndexed { idx, row ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(row.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                ModernTextField(
                    value = row.maxPitches.toString(),
                    onValueChange = { v ->
                        val num = v.filter(Char::isDigit).toIntOrNull() ?: row.maxPitches
                        ageMaxes = ageMaxes.toMutableList().also { it[idx] = row.copy(maxPitches = num) }
                    },
                    label = "Max",
                    modifier = Modifier.width(96.dp),
                )
            }
        }

        restTiers.forEachIndexed { idx, tier ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ModernTextField(
                    value = tier.min.toString(),
                    onValueChange = { v ->
                        val num = v.filter(Char::isDigit).toIntOrNull() ?: tier.min
                        restTiers = restTiers.toMutableList().also { it[idx] = tier.copy(min = num) }
                    },
                    label = "Min",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = tier.max.toString(),
                    onValueChange = { v ->
                        val num = v.filter(Char::isDigit).toIntOrNull() ?: tier.max
                        restTiers = restTiers.toMutableList().also { it[idx] = tier.copy(max = num) }
                    },
                    label = "Max",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = tier.restDays.toString(),
                    onValueChange = { v ->
                        val num = v.filter(Char::isDigit).toIntOrNull() ?: tier.restDays
                        restTiers = restTiers.toMutableList().also { it[idx] = tier.copy(restDays = num) }
                    },
                    label = "Days",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        ModernTextField(
            value = warnBuffer,
            onValueChange = { warnBuffer = it.filter(Char::isDigit) },
            label = "Warning Buffer",
            modifier = Modifier.fillMaxWidth(),
        )

        ExpressivePrimaryButton(
            text = "Save Rules",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onSave(
                    PitchRulesConfig(
                        ageMaxes = ageMaxes,
                        restTiers = restTiers,
                        warnBuffer = warnBuffer.toIntOrNull() ?: 5,
                    )
                )
            },
        )
    }
}

@Composable
private fun WeekendScheduleAndArmPlannerView(
    state: DiamondUiState,
    onAddEvent: () -> Unit,
    onEditEvent: (ScheduledTeamEvent) -> Unit,
    onOpenRsvp: (ScheduledTeamEvent) -> Unit,
    onLaunchGame: (ScheduledTeamEvent) -> Unit,
) {
    val projections = remember(state.scheduledTeamEvents, state.teams, state.games, state.pitchRules) {
        ScoreEngine.projectWeekendArmPlan(
            scheduledEvents = state.scheduledTeamEvents,
            teams = state.teams,
            allGames = state.games,
            config = state.pitchRules,
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Schedule, RSVP & Arm Matrix", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            SmallActionPill(
                text = "+ Event",
                icon = Icons.Rounded.Add,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = onAddEvent,
            )
        }

        if (projections.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Turf950,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "WEEKEND TOURNAMENT ARM MATRIX",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    projections.forEach { proj ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PlayerPortraitAvatar(
                                    playerId = proj.pitcherId,
                                    number = "",
                                    size = 34.dp,
                                    cornerRadius = 10.dp,
                                    showNumberPill = false,
                                )
                                Column {
                                    Text(
                                        text = "${proj.gameLabel} (${proj.date})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Turf100,
                                    )
                                    Text(
                                        text = "${proj.pitcherName} • ${proj.plannedPitches}P (${proj.restDaysTriggered}d rest)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            if (proj.conflictWarning.isNotBlank()) {
                                StatusCapsule(
                                    text = proj.conflictWarning,
                                    containerColor = OutCrimson,
                                    contentColor = Color.White,
                                )
                            } else {
                                StatusCapsule(
                                    text = "Next ${proj.nextEligibleDate.takeLast(5)}",
                                    containerColor = BallEmerald,
                                    contentColor = Turf950,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.scheduledTeamEvents.isEmpty()) {
            TonalListTile {
                Text(
                    text = "No games or practices scheduled yet.",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Tap '+ Event' above whenever you want to add your own games, practices, or tournament pitch plans manually.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        state.scheduledTeamEvents.forEach { ev ->
            val myTm = state.teams.find { it.id == ev.myTeamId }
            val rosterTotal = myTm?.players?.size ?: 0
            val activeCnt = (rosterTotal - ev.absentPlayerIds.size).coerceAtLeast(0)
            val protectedWarning = if (ev.kind == "practice") ScoreEngine.isProtectedScheduleDay(ev.date) else null

            TonalListTile(onClick = { onEditEvent(ev) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusCapsule(
                            text = if (ev.kind == "practice") "PRACTICE" else "GAME",
                            containerColor = if (ev.kind == "practice") MaterialTheme.colorScheme.secondaryContainer else Gold400,
                            contentColor = if (ev.kind == "practice") MaterialTheme.colorScheme.onSecondaryContainer else Turf950,
                        )
                        Text(
                            text = "${ev.date} • ${ev.timeLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (rosterTotal > 0) {
                        SmallActionPill(
                            text = "RSVP $activeCnt/$rosterTotal",
                            containerColor = if (ev.absentPlayerIds.isEmpty()) BallEmerald.copy(alpha = 0.2f) else StrikeAmber.copy(alpha = 0.28f),
                            onClick = { onOpenRsvp(ev) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (ev.kind == "game" && ev.opponentName.isNotBlank()) "${ev.title} vs ${ev.opponentName}" else ev.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${myTm?.shortName ?: "Club"} • ${ev.location}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (protectedWarning != null) {
                            Text(
                                text = "Protected: $protectedWarning",
                                style = MaterialTheme.typography.labelSmall,
                                color = OutCrimson,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (ev.kind == "game") {
                        SmallActionPill(
                            text = "Score →",
                            icon = Icons.Rounded.PlayArrow,
                            containerColor = BallEmerald,
                            contentColor = Turf950,
                            onClick = { onLaunchGame(ev) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleEventEditorSheet(
    initial: ScheduledTeamEvent,
    teams: List<TeamModel>,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (ScheduledTeamEvent) -> Unit,
) {
    var kind by remember { mutableStateOf(initial.kind) }
    var title by remember { mutableStateOf(initial.title) }
    var date by remember { mutableStateOf(initial.date) }
    var timeLabel by remember { mutableStateOf(initial.timeLabel) }
    var location by remember { mutableStateOf(initial.location) }
    var myTeamId by remember { mutableStateOf(initial.myTeamId.ifBlank { teams.firstOrNull()?.id.orEmpty() }) }
    var opponentName by remember { mutableStateOf(initial.opponentName) }
    var plannedPitcherId by remember { mutableStateOf(initial.plannedPitcherId) }
    var plannedBudget by remember { mutableStateOf(initial.plannedPitchBudget) }

    val selectedTeam = teams.find { it.id == myTeamId } ?: teams.firstOrNull()
    val protectedHit = ScoreEngine.isProtectedScheduleDay(date)

    ProBottomSheet(
        title = "Schedule & Arm Plan",
        subtitle = "${selectedTeam?.name ?: "Club"} • $date",
        onDismiss = onDismiss,
        trailingHeader = {
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = OutCrimson, modifier = Modifier.size(18.dp))
            }
        },
    ) {
        SegmentedPillRow(
            options = listOf("game" to "Game", "practice" to "Practice / Bullpen"),
            selected = kind,
            onSelect = { kind = it },
        )

        DatePickerPillField(
            label = "Event Date",
            dateIso = date,
            onDateSelected = { date = it },
            modifier = Modifier.fillMaxWidth(),
        )

        if (protectedHit != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StrikeAmber.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Protected Day: $protectedHit",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    SmallActionPill(
                        text = "Shift Open Day",
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = { date = ScoreEngine.nextOpenPracticeDate(date) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            teams.filter { it.mlbId == 0 }.ifEmpty { teams.take(6) }.forEach { tm ->
                FilterChip(
                    selected = myTeamId == tm.id,
                    onClick = {
                        myTeamId = tm.id
                        plannedPitcherId = tm.players.firstOrNull { it.primaryPos == "P" }?.id.orEmpty()
                    },
                    label = { Text(tm.shortName) },
                )
            }
        }

        ModernTextField(value = title, onValueChange = { title = it }, label = "Round / Title", modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(value = timeLabel, onValueChange = { timeLabel = it }, label = "Time", modifier = Modifier.weight(1f))
            ModernTextField(value = location, onValueChange = { location = it }, label = "Field", modifier = Modifier.weight(1f))
        }

        if (kind == "game") {
            ModernTextField(value = opponentName, onValueChange = { opponentName = it }, label = "Opponent", modifier = Modifier.fillMaxWidth())
            if (selectedTeam != null && selectedTeam.players.isNotEmpty()) {
                Text("Planned Starting Pitcher & Budget", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    selectedTeam.players.forEach { pl ->
                        FilterChip(
                            selected = plannedPitcherId == pl.id,
                            onClick = { plannedPitcherId = pl.id },
                            label = { Text("#${pl.number} ${pl.name.substringAfterLast(' ')}") },
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(20 to "20P (0d)", 35 to "35P (1d)", 50 to "50P (2d)", 65 to "65P (3d)", 85 to "85P Max").forEach { (pCnt, lbl) ->
                        SmallActionPill(
                            text = lbl,
                            containerColor = if (plannedBudget == pCnt) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (plannedBudget == pCnt) Turf950 else MaterialTheme.colorScheme.onSurface,
                            onClick = { plannedBudget = pCnt },
                        )
                    }
                }
            }
        }

        ExpressivePrimaryButton(
            text = "Save Event",
            icon = Icons.Rounded.CheckCircle,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onSave(
                    initial.copy(
                        kind = kind,
                        title = title.ifBlank { if (kind == "practice") "Practice" else "Game" },
                        date = date,
                        timeLabel = timeLabel,
                        location = location,
                        myTeamId = myTeamId,
                        opponentName = opponentName,
                        presetId = if (selectedTeam?.sport == "softball") "sb-12u-plus" else "bb-ll-majors",
                        plannedPitcherId = if (kind == "game") plannedPitcherId else "",
                        plannedPitchBudget = plannedBudget,
                    )
                )
            },
        )
    }
}

@Composable
internal fun AttendanceRsvpSheet(
    event: ScheduledTeamEvent,
    team: TeamModel,
    onTogglePlayer: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeCnt = team.players.size - event.absentPlayerIds.size
    ProBottomSheet(
        title = "Roster RSVP — ${event.title}",
        subtitle = "$activeCnt/${team.players.size} Available • Absent players auto-skip lineup.",
        onDismiss = onDismiss,
    ) {
        team.players.forEach { pl ->
            val isOut = pl.id in event.absentPlayerIds
            TonalListTile(onClick = { onTogglePlayer(pl.id) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerPortraitAvatar(
                            playerId = pl.id,
                            number = pl.number,
                            teamColorHex = team.colorHex,
                            photoUri = pl.photoUri,
                            size = 42.dp,
                            cornerRadius = 12.dp,
                        )
                        Column {
                            Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(pl.primaryPos, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    StatusCapsule(
                        text = if (isOut) "OUT" else "IN ✓",
                        containerColor = if (isOut) OutCrimson else BallEmerald,
                        contentColor = if (isOut) Color.White else Turf950,
                    )
                }
            }
        }
    }
}
