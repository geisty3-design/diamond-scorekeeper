package com.chadgeist.diamondscorekeeper.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.TableChart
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.AgePitchMax
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRestTier
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.DiamondTab
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.AnimatedScoreNumber
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveHeroCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.JerseyAvatarBadge
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.CommandCenterBridge
import com.chadgeist.diamondscorekeeper.util.CsvStatsExporter
import com.chadgeist.diamondscorekeeper.util.GamedayCastPublisher
import com.chadgeist.diamondscorekeeper.util.HighlightCardExporter
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter
import kotlinx.coroutines.launch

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
    var selectedSeasonTag by remember { mutableStateOf("") }
    var showStandingsCard by remember { mutableStateOf(false) }

    val seasonTags = remember(state.games) {
        state.games.mapNotNull { it.rules.seasonTag.trim().takeIf { t -> t.isNotEmpty() } }.distinct()
    }
    val visibleGames = remember(state.games, selectedSeasonTag) {
        if (selectedSeasonTag.isBlank()) state.games
        else state.games.filter { it.rules.seasonTag.equals(selectedSeasonTag, ignoreCase = true) }
    }
    val standingsRows = remember(state.games, selectedSeasonTag, showStandingsCard) {
        if (showStandingsCard || selectedSeasonTag.isNotBlank()) {
            ScoreEngine.buildTournamentStandings(state.games, selectedSeasonTag)
        } else emptyList()
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = vm.exportBackupJson()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    vm.showToast("Season backup exported!")
                }.onFailure { err ->
                    vm.showToast("Export failed: ${err.message}")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                if (raw.isNotBlank()) vm.importBackupJson(raw)
            }.onFailure { err ->
                vm.showToast("Import failed: ${err.message}")
            }
        }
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
        // 1. Clean Flagship Hero Card (Zero Button Soup — 1 Primary Action + Contextual Resume)
        ExpressiveHeroCard {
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
                Text(
                    text = "${state.teams.size} Clubs • ${state.games.size} Games",
                    style = MaterialTheme.typography.labelMedium,
                    color = Turf100,
                )
            }

            Text(
                text = "Ballpark Command",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
            )
            Text(
                text = "MLB, MiLB, Little League & Fastpitch scorekeeping synced across Pixel 10 Pro XL and Pixel Watch 4.",
                style = MaterialTheme.typography.bodyMedium,
                color = Turf100.copy(alpha = 0.90f),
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
                        text = "Resume ${liveGame.away.shortName}@${liveGame.home.shortName}",
                        icon = Icons.Rounded.PlayArrow,
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.selectGame(liveGame.id, DiamondTab.LIVE) },
                    )
                }
            }
        }

        // 2. Horizontal Broadcast Quick-Launch Matchup Carousel
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "1-Tap Quick Matchups",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                SmallActionPill(
                    text = "Today's Pro Slate →",
                    icon = Icons.Rounded.Bolt,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        vm.loadProSchedule()
                        vm.selectTab(DiamondTab.NEW_GAME)
                    },
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val quickPairs = listOf(
                    Triple("MLB", "mlb_143", "mlb_134"),
                    Triple("MiLB", "mlb_1410", "mlb_452"),
                    Triple("11U LL", "tm_hawks_11u", "tm_ridge_11u"),
                    Triple("12U SB", "tm_storm_12u", "tm_blazers_12u"),
                )
                quickPairs.forEach { (tag, awayId, homeId) ->
                    val awayTm = state.teams.find { it.id == awayId }
                    val homeTm = state.teams.find { it.id == homeId }
                    if (awayTm != null && homeTm != null) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .width(166.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { vm.quickLaunchStarredMatchup(awayId, homeId) },
                        ) {
                            Column(
                                modifier = Modifier.padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusCapsule(
                                        text = tag,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = "⚡ Play",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TeamCrestBadge(awayTm.shortName, awayTm.colorHex, size = 34.dp)
                                    Text("at", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    TeamCrestBadge(homeTm.shortName, homeTm.colorHex, size = 34.dp)
                                }
                                Text(
                                    text = "${awayTm.shortName} @ ${homeTm.shortName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Season / Tournament Filter & Pool-Play Standings + Apple Sports Scoreboard Cards
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (selectedSeasonTag.isBlank()) "Recent & Live Games" else selectedSeasonTag,
                    style = MaterialTheme.typography.titleLarge,
                )
                if (state.games.isNotEmpty()) {
                    SmallActionPill(
                        text = if (showStandingsCard || selectedSeasonTag.isNotBlank()) "Standings ▲" else "Standings",
                        icon = Icons.Rounded.EmojiEvents,
                        containerColor = if (showStandingsCard || selectedSeasonTag.isNotBlank()) Gold400 else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (showStandingsCard || selectedSeasonTag.isNotBlank()) Turf950 else MaterialTheme.colorScheme.onSurface,
                        onClick = { showStandingsCard = !showStandingsCard },
                    )
                }
            }

            if (seasonTags.isNotEmpty()) {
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
                                showStandingsCard = true
                            },
                            label = { Text(tag) },
                        )
                    }
                }
            }

            // Pool-Play / Season Standings Table (W-L-T, Runs Allowed Tiebreaker, Run Differential)
            if ((showStandingsCard || selectedSeasonTag.isNotBlank()) && standingsRows.isNotEmpty()) {
                TonalListTile {
                    Text(
                        text = if (selectedSeasonTag.isBlank()) "Overall Club Standings (Tiebreaker: Win% • RA • Diff)"
                        else "$selectedSeasonTag Pool Standings (Tiebreaker: Win% • RA • Diff)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    standingsRows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                TeamCrestBadge(row.shortName, row.colorHex, size = 26.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.teamName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "RF ${row.runsFor} • RA ${row.runsAgainst} (${row.raPerGame}/G)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val diffTxt = if (row.runDiff >= 0) "+${row.runDiff}" else "${row.runDiff}"
                                Text(
                                    text = "${row.wins}-${row.losses}${if (row.ties > 0) "-${row.ties}" else ""}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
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

            if (visibleGames.isEmpty()) {
                TonalListTile(onClick = { vm.selectTab(DiamondTab.NEW_GAME) }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.SportsBaseball,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ready for Opening Pitch",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Tap a 1-Tap Matchup above or build a custom lineup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                visibleGames.forEach { game ->
                    val derived = remember(game) { ScoreEngine.deriveGameState(game) }
                    val presetBadge = Presets.RULE_PRESETS.find { it.id == game.presetId }?.badge
                        ?: if (game.sport == "softball") "Softball" else "Baseball"
                    val isLive = !derived.isOver && game.status == "live"

                    TonalListTile(
                        cornerRadius = 22.dp,
                        onClick = { vm.selectGame(game.id, DiamondTab.LIVE) },
                    ) {
                        // Top Status & Overflow Menu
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
                                        "● LIVE • ${if (derived.half == "top") "▲" else "▼"} ${derived.inning}"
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
                                if (game.rules.seasonTag.isNotBlank()) {
                                    StatusCapsule(text = game.rules.seasonTag)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = game.date,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                IconButton(
                                    onClick = { actionSheetGame = game },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = "More Game Options",
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        // Visitor & Home Broadcast Crest Rows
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

                        Spacer(Modifier.height(6.dp))

                        // Clean 2-Button Footer (No Clutter!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SmallActionPill(
                                text = if (isLive) "Live Scorepad" else "Review Pad",
                                icon = Icons.Rounded.PlayArrow,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = { vm.selectGame(game.id, DiamondTab.LIVE) },
                            )
                            SmallActionPill(
                                text = "Scorebook & PDF",
                                icon = Icons.Rounded.MenuBook,
                                onClick = { vm.selectGame(game.id, DiamondTab.SCOREBOOK) },
                            )
                        }
                    }
                }
            }
        }

        // 4. Pitch Smart & Rest-Day Tracker
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pitch Smart Rest Tracker", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Automatic Little League & Pitch Smart arm eligibility.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SmallActionPill(
                    text = "Rules",
                    icon = Icons.Rounded.Tune,
                    onClick = { showPitchRulesSheet = true },
                )
            }

            if (restRows.isEmpty()) {
                Text(
                    text = "Pitcher counts and mandatory rest days appear automatically as pitches are logged.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                restRows.forEach { row ->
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
                                JerseyAvatarBadge(number = row.number, size = 38.dp)
                                Column {
                                    Text(
                                        text = "${row.name} (Age ${row.age})",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "${row.teamName} • ${row.actualPitches}P (${row.restDays}d rest)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            StatusCapsule(
                                text = if (row.isEligibleToday) "ELIGIBLE" else "TIL ${row.eligibleDate.takeLast(5)}",
                                containerColor = if (row.isEligibleToday) BallEmerald else OutCrimson,
                                contentColor = if (row.isEligibleToday) Turf950 else Color.White,
                            )
                        }
                    }
                }
            }
        }

        // 5. Geist Command Center Bridge, Pixel Widget & Season JSON Backup
        BentoCard {
            Text("Command Center Sync, Widget & Backup", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Beam tournament standings & Pitch Smart rest dates straight into Geist Command Center, pin the Pixel home-screen widget, or export an offline JSON backup.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallActionPill(
                    text = "Sync Command Center",
                    icon = Icons.Rounded.Explore,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = {
                        CommandCenterBridge.syncToGeistCommandCenter(
                            context = context,
                            games = state.games,
                            pitchRules = state.pitchRules,
                            seasonFilter = selectedSeasonTag,
                            onToast = { vm.showToast(it) },
                        )
                    },
                )
                SmallActionPill(
                    text = "Export Backup",
                    icon = Icons.Rounded.Download,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        exportBackupLauncher.launch("diamond-scorekeeper-backup-${ScoreEngine.todayIso()}.json")
                    },
                )
                SmallActionPill(
                    text = "Import Backup",
                    icon = Icons.Rounded.Upload,
                    onClick = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                )
            }
        }

        Spacer(Modifier.height(84.dp))
    }

    // Smooth Thumb-Zone Game Actions Bottom Sheet (Replaces Button Clutter!)
    actionSheetGame?.let { g ->
        ProBottomSheet(
            title = "${g.away.shortName} at ${g.home.shortName}",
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
                    Column {
                        Text("Backstop QR & Live Parent Cast Link", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Share scannable QR poster & live pitch-by-pitch spectator URL", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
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
                    Column {
                        Text("Share Stadium MVP Graphic (.PNG)", style = MaterialTheme.typography.titleSmall)
                        Text("High-res scoreboard & Player of the Game card for BAND or texts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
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
                    Column {
                        Text("BAND & Parent Chat Text Recap", style = MaterialTheme.typography.titleSmall)
                        Text("Copy or share formatted batting & pitching highlights", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    PdfScorebookExporter.generateAndSharePdf(context, g)
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Print / Share Paper Scorebook (.PDF)", style = MaterialTheme.typography.titleSmall)
                        Text("Landscape traditional diamond scorebook sheets", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    PdfScorebookExporter.generateAndShareLineupCardPdf(context, g, "home")
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Official 4-Copy Umpire Lineup Card (.PDF)", style = MaterialTheme.typography.titleSmall)
                        Text("Plate Umpire, Opposing Coach, Scorekeeper & Bench copies", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    CsvStatsExporter.exportAndShareGameBoxCsv(context, g)
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Export Box Score (.CSV)", style = MaterialTheme.typography.titleSmall)
                        Text("Open straight in Google Sheets or Excel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    actionSheetGame = null
                    deleteConfirmGame = g
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text("Delete Game", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    // BAND Recap Bottom Sheet
    recapSheetGame?.let { g ->
        val recapText = remember(g) { ScoreEngine.formatBandRecap(g) }
        ProBottomSheet(
            title = "BAND & Team Chat Recap",
            onDismiss = { recapSheetGame = null },
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = recapText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressivePrimaryButton(
                    text = "Share Recap",
                    icon = Icons.Rounded.Share,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, recapText)
                        }
                        context.startActivity(Intent.createChooser(send, "Share Game Recap"))
                        recapSheetGame = null
                    },
                )
                SmallActionPill(
                    text = "Copy Text",
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Game Recap", recapText))
                        vm.showToast("Copied recap to clipboard!")
                        recapSheetGame = null
                    },
                )
            }
        }
    }

    // Destructive Delete Confirmation (Standard minimal safety dialog)
    deleteConfirmGame?.let { g ->
        AlertDialog(
            onDismissRequest = { deleteConfirmGame = null },
            title = { Text("Delete Game?") },
            text = { Text("Remove ${g.away.name} at ${g.home.name} (${g.date}) from your scorebook?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteGame(g.id)
                        deleteConfirmGame = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmGame = null }) { Text("Cancel") }
            },
        )
    }

    // Pitch Smart Rules Bottom Sheet
    if (showPitchRulesSheet) {
        PitchRulesEditorSheet(
            initial = state.pitchRules,
            onDismiss = { showPitchRulesSheet = false },
            onSave = {
                vm.savePitchRules(it)
                showPitchRulesSheet = false
            },
            onReset = {
                vm.resetPitchRules()
                showPitchRulesSheet = false
            },
        )
    }
}

@Composable
private fun PitchRulesEditorSheet(
    initial: PitchRulesConfig,
    onDismiss: () -> Unit,
    onSave: (PitchRulesConfig) -> Unit,
    onReset: () -> Unit,
) {
    var warnBuf by remember { mutableStateOf(initial.warnBuffer.toString()) }
    var ageMaxValues by remember { mutableStateOf(initial.ageMaxes.map { it.maxPitches.toString() }) }
    var tierMaxValues by remember { mutableStateOf(initial.restTiers.map { it.max.toString() }) }

    ProBottomSheet(
        title = "Pitch Smart & League Limits",
        subtitle = "Customize daily age maximums and mandatory calendar rest tiers.",
        onDismiss = onDismiss,
    ) {
        ModernTextField(
            value = warnBuf,
            onValueChange = { warnBuf = it.filter(Char::isDigit) },
            label = "Warning Buffer (Pitches before threshold)",
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Daily Max Pitches by Age", style = MaterialTheme.typography.titleSmall)
        initial.ageMaxes.forEachIndexed { idx, row ->
            ModernTextField(
                value = ageMaxValues.getOrElse(idx) { row.maxPitches.toString() },
                onValueChange = { v ->
                    val clean = v.filter(Char::isDigit)
                    ageMaxValues = ageMaxValues.toMutableList().also { it[idx] = clean }
                },
                label = "${row.label} (Max Pitches)",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text("Mandatory Rest-Day Thresholds", style = MaterialTheme.typography.titleSmall)
        initial.restTiers.forEachIndexed { idx, tier ->
            if (idx < initial.restTiers.lastIndex) {
                ModernTextField(
                    value = tierMaxValues.getOrElse(idx) { tier.max.toString() },
                    onValueChange = { v ->
                        val clean = v.filter(Char::isDigit)
                        tierMaxValues = tierMaxValues.toMutableList().also { it[idx] = clean }
                    },
                    label = "${tier.restDays} Days Rest — Max Pitches",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onReset) { Text("Reset Official Defaults") }
            ExpressivePrimaryButton(
                text = "Save Rules",
                onClick = {
                    val updatedAges = initial.ageMaxes.mapIndexed { idx, a ->
                        val parsed = ageMaxValues.getOrNull(idx)?.toIntOrNull() ?: a.maxPitches
                        AgePitchMax(a.minAge, a.maxAge, parsed.coerceIn(15, 200), a.label)
                    }
                    val updatedTiers = mutableListOf<PitchRestTier>()
                    var prevMax = 0
                    initial.restTiers.forEachIndexed { idx, t ->
                        val minP = prevMax + 1
                        val maxP = if (idx == initial.restTiers.lastIndex) 999 else {
                            (tierMaxValues.getOrNull(idx)?.toIntOrNull() ?: t.max).coerceAtLeast(minP)
                        }
                        updatedTiers.add(PitchRestTier(minP, maxP, t.restDays))
                        prevMax = maxP
                    }
                    onSave(
                        PitchRulesConfig(
                            ageMaxes = updatedAges,
                            restTiers = updatedTiers,
                            warnBuffer = (warnBuf.toIntOrNull() ?: 5).coerceIn(1, 20),
                        )
                    )
                },
            )
        }
    }
}
