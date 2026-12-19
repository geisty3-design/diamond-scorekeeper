package com.chadgeist.diamondscorekeeper.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.DatePickerPillField
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveHeroCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveScreenHeader
import com.chadgeist.diamondscorekeeper.ui.components.JerseyAvatarBadge
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamColorSwatchPicker
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.ClayDirt
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor
import com.chadgeist.diamondscorekeeper.util.BallparkDjController
import com.chadgeist.diamondscorekeeper.util.CsvStatsExporter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamsScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    var filterMode by remember { mutableStateOf("all") } // "all" | "pro" | "youth_bb" | "softball"
    val filteredTeams = remember(state.teams, filterMode) {
        state.teams.filter { tm ->
            when (filterMode) {
                "pro" -> tm.mlbId > 0 || tm.proLevel.isNotBlank()
                "youth_bb" -> tm.sport == "baseball" && tm.mlbId == 0 && tm.proLevel.isBlank()
                "softball" -> tm.sport == "softball"
                else -> true
            }
        }
    }

    var selectedTeamId by remember(filteredTeams) {
        mutableStateOf(filteredTeams.firstOrNull()?.id ?: state.teams.firstOrNull()?.id ?: "")
    }
    val selectedTeam = state.teams.find { it.id == selectedTeamId } ?: filteredTeams.firstOrNull()
    var detailTab by remember { mutableStateOf("roster") } // "roster" | "stats" | "tourney"

    var showMlbSyncHub by remember { mutableStateOf(false) }
    var editingTeam by remember { mutableStateOf<TeamModel?>(null) }
    var isCreatingNewTeam by remember { mutableStateOf(false) }
    var confirmDeleteTeam by remember { mutableStateOf<TeamModel?>(null) }
    var profilePlayer by remember { mutableStateOf<PlayerModel?>(null) }
    var editingPlayer by remember { mutableStateOf<PlayerModel?>(null) }
    var isAddingPlayer by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ExpressiveScreenHeader(
            eyebrow = "ROSTERS & SEASON STATS",
            title = "Teams & 150-Club Hub",
            subtitle = "Manage Youth Baseball, Fastpitch Softball, MiLB, and MLB rosters offline in SQLite.",
        )

        // Top Actions: 150-Club MLB/MiLB Sync + New Team
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpressivePrimaryButton(
                text = "150 MLB & MiLB Roster Sync",
                icon = Icons.Rounded.CloudDownload,
                onClick = {
                    vm.loadMlbDirectory()
                    showMlbSyncHub = true
                },
            )
            SmallActionPill(
                text = "+ Custom Team",
                icon = Icons.Rounded.Add,
                onClick = { isCreatingNewTeam = true },
            )
        }

        // Team Filter Chips & Team Crest Selector
        BentoCard {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "all" to "All (${state.teams.size})",
                    "pro" to "MLB & MiLB",
                    "youth_bb" to "Youth Baseball",
                    "softball" to "Fastpitch Softball",
                ).forEach { (key, lbl) ->
                    FilterChip(
                        selected = filterMode == key,
                        onClick = { filterMode = key },
                        label = { Text(lbl) },
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filteredTeams.forEach { tm ->
                    FilterChip(
                        selected = tm.id == selectedTeam?.id,
                        onClick = { selectedTeamId = tm.id },
                        leadingIcon = {
                            TeamCrestBadge(
                                shortName = tm.shortName,
                                colorHex = tm.colorHex,
                                size = 22.dp,
                            )
                        },
                        label = { Text(tm.name) },
                    )
                }
            }
        }

        // Selected Team Detail
        if (selectedTeam != null) {
            BentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TeamCrestBadge(
                            shortName = selectedTeam.shortName,
                            colorHex = selectedTeam.colorHex,
                            size = 46.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedTeam.name,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${selectedTeam.division.ifBlank { selectedTeam.sport.uppercase() }} • ${selectedTeam.players.size} Players",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row {
                        if (selectedTeam.mlbId > 0) {
                            val isFav = selectedTeam.mlbId in state.favoriteMlbIds
                            IconButton(onClick = { vm.toggleFavoriteMlbClub(selectedTeam.mlbId) }) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Star for Wi-Fi Autopilot Sync",
                                    tint = if (isFav) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    val club = state.mlbDirectory.find { it.mlbId == selectedTeam.mlbId }
                                        ?: MlbDirectoryClub(
                                            mlbId = selectedTeam.mlbId,
                                            sportId = selectedTeam.sportId.takeIf { it > 0 } ?: 1,
                                            levelCode = selectedTeam.proLevel.ifBlank { "MLB" },
                                            name = selectedTeam.name,
                                            abbreviation = selectedTeam.shortName,
                                            divisionName = selectedTeam.division,
                                            parentOrgId = selectedTeam.mlbId,
                                            parentOrgName = selectedTeam.parentOrgName,
                                            colorHex = selectedTeam.colorHex,
                                        )
                                    vm.syncMlbClub(club, "active")
                                },
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = "Refresh Live Roster")
                            }
                        }
                        IconButton(onClick = { editingTeam = selectedTeam }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Team")
                        }
                        IconButton(onClick = { confirmDeleteTeam = selectedTeam }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Team")
                        }
                    }
                }

                SegmentedPillRow(
                    options = listOf(
                        "roster" to "Roster (${selectedTeam.players.size})",
                        "stats" to "Stats & Spray",
                        "tourney" to "Tourney Pitch",
                    ),
                    selected = detailTab,
                    onSelect = { detailTab = it },
                )

                when (detailTab) {
                    "roster" -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Active Players", style = MaterialTheme.typography.titleSmall)
                            SmallActionPill(
                                text = "+ Add Player",
                                icon = Icons.Rounded.PersonAdd,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = { isAddingPlayer = true },
                            )
                        }

                        selectedTeam.players.forEach { pl ->
                            TonalListTile(
                                onClick = { profilePlayer = pl },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        JerseyAvatarBadge(
                                            number = pl.number,
                                            teamColorHex = selectedTeam.colorHex,
                                            size = 38.dp,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = pl.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (pl.isTwoWay) {
                                                    StatusCapsule(text = "TWO-WAY")
                                                }
                                                if (pl.walkupTheme.isNotBlank()) {
                                                    StatusCapsule(
                                                        text = "🎵 DJ",
                                                        containerColor = Gold400.copy(alpha = 0.25f),
                                                    )
                                                }
                                            }
                                            val posLine = buildString {
                                                append(pl.primaryPos)
                                                if (pl.secondaryPos.isNotBlank()) append(" / ${pl.secondaryPos}")
                                                append(" • Bats ${pl.bats} / Throws ${pl.throwsHand} • Age ${pl.age}")
                                            }
                                            Text(
                                                text = posLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { editingPlayer = pl },
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = "Edit player",
                                                modifier = Modifier.size(17.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val updated = selectedTeam.copy(
                                                    players = selectedTeam.players.filterNot { it.id == pl.id }
                                                )
                                                vm.saveTeam(updated)
                                            },
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Remove player",
                                                modifier = Modifier.size(17.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "tourney" -> TournamentPitchPlannerBody(team = selectedTeam, state = state)
                    else -> TeamSeasonStatsBody(team = selectedTeam, state = state, vm = vm)
                }
            }
        }

        Spacer(Modifier.height(86.dp))
    }

    // 150-Club MLB & MiLB Live Roster Sync Hub Sheet
    if (showMlbSyncHub) {
        MlbSyncHubSheet(
            state = state,
            vm = vm,
            onDismiss = { showMlbSyncHub = false },
        )
    }

    // Create / Edit Team Bottom Sheet (with Visual Color Swatch Picker & Live Crest Preview)
    if (isCreatingNewTeam || editingTeam != null) {
        TeamEditorSheet(
            initial = editingTeam,
            onDismiss = {
                isCreatingNewTeam = false
                editingTeam = null
            },
            onSave = { saved ->
                vm.saveTeam(saved)
                selectedTeamId = saved.id
                isCreatingNewTeam = false
                editingTeam = null
            },
        )
    }

    // Baseball-Card Player Career Profile Sheet
    if (profilePlayer != null && selectedTeam != null) {
        PlayerCareerCardSheet(
            player = profilePlayer!!,
            team = selectedTeam,
            games = state.games,
            onDismiss = { profilePlayer = null },
            onEditPlayer = {
                val target = profilePlayer
                profilePlayer = null
                editingPlayer = target
            },
        )
    }

    // Add / Edit Player Bottom Sheet (with Walk-Up Music Picker!)
    if ((isAddingPlayer || editingPlayer != null) && selectedTeam != null) {
        PlayerEditorSheet(
            initial = editingPlayer,
            teamColorHex = selectedTeam.colorHex,
            onDismiss = {
                isAddingPlayer = false
                editingPlayer = null
            },
            onSave = { savedPl ->
                val exists = selectedTeam.players.any { it.id == savedPl.id }
                val nextPlayers = if (exists) {
                    selectedTeam.players.map { if (it.id == savedPl.id) savedPl else it }
                } else {
                    selectedTeam.players + savedPl
                }
                vm.saveTeam(selectedTeam.copy(players = nextPlayers))
                isAddingPlayer = false
                editingPlayer = null
            },
        )
    }

    // Minimal Destructive Delete Confirmation
    confirmDeleteTeam?.let { doomed ->
        AlertDialog(
            onDismissRequest = { confirmDeleteTeam = null },
            title = { Text("Delete ${doomed.name}?") },
            text = { Text("This removes ${doomed.name} (${doomed.players.size} players) from local rosters. Existing scored games stay intact.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteTeam(doomed.id)
                        confirmDeleteTeam = null
                    },
                ) {
                    Text("Delete Team", color = OutCrimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteTeam = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun TeamSeasonStatsBody(
    team: TeamModel,
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    val context = LocalContext.current
    val summary = remember(team, state.games) {
        ScoreEngine.aggregateTeamSeasonStats(team, state.games)
    }
    var selectedSprayPlayerId by remember(team) {
        mutableStateOf(team.players.firstOrNull()?.id)
    }
    val spraySummary = remember(selectedSprayPlayerId, state.games) {
        ScoreEngine.collectBatterSprayTendency(selectedSprayPlayerId, state.games)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Record: ${summary.record} (${summary.gamesCount} GP)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "RF ${summary.runsFor} • RA ${summary.runsAgainst}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                SmallActionPill(
                    text = "Export CSV",
                    icon = Icons.Rounded.TableChart,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        CsvStatsExporter.exportAndShareTeamSeasonCsv(context, team, state.games)
                            .onFailure { vm.showToast("CSV export error: ${it.message}") }
                    },
                )
            }
        }

        // Season Spray Chart & Scouting Tendency Viewer
        TonalListTile {
            val activePl = team.players.find { it.id == selectedSprayPlayerId }
            Text(
                text = "Batter Season Spray Chart: ${activePl?.let { "#${it.number} ${it.name}" } ?: "Team"}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = spraySummary.shadeAdvice,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = selectedSprayPlayerId == null,
                    onClick = { selectedSprayPlayerId = null },
                    label = { Text("Whole Team") },
                )
                team.players.take(15).forEach { pl ->
                    FilterChip(
                        selected = selectedSprayPlayerId == pl.id,
                        onClick = { selectedSprayPlayerId = pl.id },
                        label = { Text("#${pl.number} ${pl.name.substringAfterLast(' ')}") },
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Turf900),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val home = Offset(w * 0.5f, h * 0.88f)
                    drawLine(Color.White.copy(alpha = 0.4f), home, Offset(w * 0.08f, h * 0.30f), strokeWidth = 2f)
                    drawLine(Color.White.copy(alpha = 0.4f), home, Offset(w * 0.92f, h * 0.30f), strokeWidth = 2f)
                    val infield = Path().apply {
                        moveTo(home.x, home.y)
                        lineTo(w * 0.70f, h * 0.56f)
                        lineTo(w * 0.50f, h * 0.28f)
                        lineTo(w * 0.30f, h * 0.56f)
                        close()
                    }
                    drawPath(infield, color = ClayDirt.copy(alpha = 0.55f))
                    drawPath(infield, color = Color.White.copy(alpha = 0.5f), style = Stroke(width = 1.6f))

                    spraySummary.points.forEach { pt ->
                        val dst = Offset(w * pt.x, h * pt.y)
                        val col = when {
                            pt.isExtraBase -> Gold400
                            pt.isHit -> BallEmerald
                            else -> OutCrimson.copy(alpha = 0.75f)
                        }
                        drawLine(col.copy(alpha = 0.72f), home, dst, strokeWidth = if (pt.isExtraBase) 4f else 2.6f)
                        drawCircle(col, radius = if (pt.isExtraBase) 7f else 5f, center = dst)
                    }
                }
            }
        }

        // Batting Table (with QAB%)
        Text("Season Batting (Tap Export CSV for full spreadsheet)", style = MaterialTheme.typography.labelMedium)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SeasonTableRow(
                playerCol = "PLAYER",
                cols = listOf("GP", "AB", "R", "H", "HR", "RBI", "BB", "K", "SB", "QAB%", "AVG", "OBP", "OPS"),
                isHeader = true,
            )
            summary.battingRows.forEach { b ->
                SeasonTableRow(
                    playerCol = "#${b.number} ${b.name}",
                    cols = listOf(
                        "${b.gp}", "${b.ab}", "${b.r}", "${b.h}", "${b.hr}",
                        "${b.rbi}", "${b.bb}", "${b.k}", "${b.sb}", b.qabPct, b.avg, b.obp, b.ops,
                    ),
                )
            }
        }

        // Pitching Table (with FPS% & Max MPH)
        if (summary.pitchingRows.isNotEmpty()) {
            Text("Season Pitching (ERA/${summary.eraBaseInnings} Inn)", style = MaterialTheme.typography.labelMedium)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SeasonTableRow(
                    playerCol = "PITCHER",
                    cols = listOf("APP", "IP", "P", "S%", "FPS%", "MPH", "H", "ER", "BB", "K", "ERA", "WHIP"),
                    isHeader = true,
                )
                summary.pitchingRows.forEach { p ->
                    SeasonTableRow(
                        playerCol = "#${p.number} ${p.name}",
                        cols = listOf(
                            "${p.app}", p.ip, "${p.pitches}", p.strikePct, p.fpsPct,
                            if (p.maxMph > 0) "${p.maxMph}" else "—",
                            "${p.h}", "${p.er}", "${p.bb}", "${p.k}", p.era, p.whip,
                        ),
                    )
                }
            }
        }

        // Fair-Play Defensive Rotation Table
        Text("Fair-Play Defensive Innings", style = MaterialTheme.typography.labelMedium)
        summary.fairPlayRows.forEach { fp ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("#${fp.number} ${fp.name}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "IF: ${fp.infieldInnings} • OF: ${fp.outfieldInnings} • Bench: ${fp.benchInnings}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = "Positions: ${fp.breakdown}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TournamentPitchPlannerBody(
    team: TeamModel,
    state: DiamondUiState,
) {
    var targetDate by remember { mutableStateOf(ScoreEngine.todayIso()) }
    val rows = remember(team, state.games, state.pitchRules, targetDate) {
        ScoreEngine.buildTournamentPitchBudget(team, state.games, state.pitchRules, targetDate)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Weekend Tournament Pitch-Budget Planner",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Plan multi-game rotations: see each arm's pitch ceiling on the selected date to stay eligible for tomorrow (0-Day Rest) vs. 2 days out (1-Day Rest).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DatePickerPillField(
            label = "Tournament Date to Plan",
            dateIso = targetDate,
            onDateSelected = { targetDate = it },
            modifier = Modifier.fillMaxWidth(),
        )

        rows.forEach { r ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        JerseyAvatarBadge(
                            number = r.number,
                            teamColorHex = team.colorHex,
                            size = 34.dp,
                        )
                        Text(
                            text = "${r.name} (Age ${r.age})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    StatusCapsule(
                        text = if (r.eligibleToday) "AVAILABLE" else "REST TIL ${r.eligibleDate}",
                        containerColor = if (r.eligibleToday) BallEmerald else OutCrimson,
                        contentColor = if (r.eligibleToday) Turf950 else Color.White,
                    )
                }
                Text(
                    text = r.lastOutingSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (r.eligibleToday) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Pitch Tomorrow (0d): ≤${r.zeroDayRestBudget}P",
                            style = MaterialTheme.typography.labelMedium,
                            color = BallEmerald,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "1d Rest: ≤${r.oneDayRestBudget}P",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Max: ${r.dailyMaxBudget}P",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonTableRow(
    playerCol: String,
    cols: List<String>,
    isHeader: Boolean = false,
) {
    Row(
        modifier = Modifier
            .background(
                if (isHeader) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                RoundedCornerShape(8.dp),
            )
            .padding(vertical = 4.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = playerCol,
            style = if (isHeader) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (isHeader) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(130.dp),
        )
        cols.forEach { c ->
            Text(
                text = c,
                style = if (isHeader) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                fontWeight = if (isHeader) FontWeight.ExtraBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(38.dp),
            )
        }
    }
}

@Composable
private fun MlbSyncHubSheet(
    state: DiamondUiState,
    vm: DiamondViewModel,
    onDismiss: () -> Unit,
) {
    var levelFilter by remember { mutableStateOf("ALL") } // ALL | MLB | AAA | AA | A+ | A
    var searchQuery by remember { mutableStateOf("") }
    var rosterDepth by remember { mutableStateOf("active") } // active | 40Man | fullRoster

    LaunchedEffect(Unit) {
        if (state.mlbDirectory.size <= 30) {
            vm.loadMlbDirectory()
        }
    }

    val filteredClubs = remember(state.mlbDirectory, levelFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.mlbDirectory.filter { c ->
            val levelOk = levelFilter == "ALL" || c.levelCode == levelFilter
            val searchOk = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.abbreviation.lowercase().contains(q) ||
                c.parentOrgName.lowercase().contains(q) ||
                c.divisionName.lowercase().contains(q)
            levelOk && searchOk
        }
    }

    val savedMlbIds = remember(state.teams) { state.teams.mapNotNull { it.mlbId.takeIf { id -> id > 0 } }.toSet() }

    ProBottomSheet(
        title = "150-Club MLB & MiLB Live Sync",
        subtitle = "Import official rosters to local SQLite or star clubs for background Wi-Fi Autopilot sync.",
        onDismiss = onDismiss,
    ) {
        state.syncStatusMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }

        ModernTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Search Club or Parent Org (e.g. Phillies, Pirates, IronPigs)",
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("ALL", "MLB", "AAA", "AA", "A+", "A").forEach { lvl ->
                FilterChip(
                    selected = levelFilter == lvl,
                    onClick = { levelFilter = lvl },
                    label = { Text(lvl) },
                )
            }
        }

        SegmentedPillRow(
            options = listOf(
                "active" to "Active (26/28)",
                "40Man" to "40-Man",
                "fullRoster" to "Full Org",
            ),
            selected = rosterDepth,
            onSelect = { rosterDepth = it },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Showing ${filteredClubs.size} clubs",
                style = MaterialTheme.typography.labelMedium,
            )
            SmallActionPill(
                text = "Sync Shown (up to 30)",
                icon = Icons.Rounded.CloudDownload,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                enabled = filteredClubs.isNotEmpty() && state.syncingClubIds.isEmpty(),
                onClick = { vm.syncBulkMlbClubs(filteredClubs, rosterDepth) },
            )
        }

        if (state.isLoadingDirectory) {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        filteredClubs.take(60).forEach { club ->
            val isSyncing = state.syncingClubIds.contains(club.mlbId)
            val isSaved = savedMlbIds.contains(club.mlbId)
            val isFav = club.mlbId in state.favoriteMlbIds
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
                        TeamCrestBadge(
                            shortName = club.abbreviation,
                            colorHex = club.colorHex,
                            size = 36.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusCapsule(
                                    text = club.levelCode,
                                    containerColor = parseHexColor(club.colorHex),
                                    contentColor = Color.White,
                                )
                                Text(
                                    text = club.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val sub = if (club.levelCode == "MLB") club.divisionName
                            else "${club.parentOrgName} Affiliate • ${club.divisionName}"
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { vm.toggleFavoriteMlbClub(club.mlbId) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Star for Wi-Fi Auto-Sync",
                                tint = if (isFav) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        SmallActionPill(
                            text = when {
                                isSyncing -> "Syncing..."
                                isSaved -> "Refresh"
                                else -> "Import"
                            },
                            containerColor = if (isSaved) BallEmerald.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (isSaved) Turf950 else MaterialTheme.colorScheme.onPrimaryContainer,
                            enabled = !isSyncing,
                            onClick = { vm.syncMlbClub(club, rosterDepth) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamEditorSheet(
    initial: TeamModel?,
    onDismiss: () -> Unit,
    onSave: (TeamModel) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var shortName by remember { mutableStateOf(initial?.shortName ?: "") }
    var sport by remember { mutableStateOf(initial?.sport ?: "baseball") }
    var division by remember { mutableStateOf(initial?.division ?: "Little League / Travel") }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: "#183829") }

    ProBottomSheet(
        title = if (initial == null) "Create Custom Team" else "Edit Team",
        subtitle = "Customize team crest, abbreviation, league, and ballpark colors.",
        onDismiss = onDismiss,
    ) {
        // Live Crest Preview Card
        TonalListTile {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TeamCrestBadge(
                    shortName = shortName.ifBlank { name.take(4).ifBlank { "TM" } },
                    colorHex = colorHex,
                    size = 48.dp,
                )
                Column {
                    Text(
                        text = name.ifBlank { "New Ballclub" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = division.ifBlank { sport.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SegmentedPillRow(
            options = listOf("baseball" to "Baseball", "softball" to "Fastpitch Softball"),
            selected = sport,
            onSelect = { sport = it },
        )
        ModernTextField(
            value = name,
            onValueChange = { name = it },
            label = "Team Name",
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModernTextField(
                value = shortName,
                onValueChange = { shortName = it.take(4).uppercase() },
                label = "Crest Code (3-4 chars)",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = division,
                onValueChange = { division = it },
                label = "League / Division",
                modifier = Modifier.weight(1.3f),
            )
        }

        TeamColorSwatchPicker(
            selectedHex = colorHex,
            onSelectHex = { colorHex = it },
        )

        ExpressivePrimaryButton(
            text = "Save Team",
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val cleanName = name.trim()
                val cleanShort = shortName.trim().ifBlank { cleanName.take(4).uppercase() }
                onSave(
                    TeamModel(
                        id = initial?.id ?: "tm_${System.currentTimeMillis()}",
                        mlbId = initial?.mlbId ?: 0,
                        sportId = initial?.sportId ?: 0,
                        proLevel = initial?.proLevel ?: "",
                        parentOrgName = initial?.parentOrgName ?: "",
                        name = cleanName,
                        shortName = cleanShort,
                        sport = sport,
                        division = division.trim(),
                        colorHex = colorHex.trim().ifBlank { "#183829" },
                        players = initial?.players ?: emptyList(),
                    )
                )
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerCareerCardSheet(
    player: PlayerModel,
    team: TeamModel,
    games: List<com.chadgeist.diamondscorekeeper.domain.GameModel>,
    onDismiss: () -> Unit,
    onEditPlayer: () -> Unit,
) {
    val context = LocalContext.current
    val card = remember(player, team, games) {
        ScoreEngine.buildPlayerCareerCard(player, team, games)
    }

    ProBottomSheet(
        title = "Player Career Baseball Card",
        subtitle = "${card.teamName} • ${card.posSummary} • ${card.batsThrows}",
        onDismiss = onDismiss,
    ) {
        ExpressiveHeroCard {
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
                    JerseyAvatarBadge(
                        number = card.number,
                        teamColorHex = card.colorHex,
                        size = 54.dp,
                    )
                    Column {
                        Text(
                            text = card.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${card.posSummary} • Age ${card.age} • ${card.gp} GP",
                            style = MaterialTheme.typography.bodySmall,
                            color = Turf100,
                        )
                    }
                }
                TeamCrestBadge(shortName = card.teamShort, colorHex = card.colorHex, size = 40.dp)
            }

            StatusCapsule(
                text = card.streakBadge,
                containerColor = Gold400,
                contentColor = Turf950,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf(
                    "AVG" to card.avg,
                    "OBP" to card.obp,
                    "SLG" to card.slg,
                    "OPS" to card.ops,
                    "QAB%" to card.qabPct,
                ).forEach { (lbl, v) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = Turf100)
                        Text(v, style = MaterialTheme.typography.titleMedium, color = Gold400, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Counting Stats Strip
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf(
                    "H" to "${card.hits}",
                    "HR" to "${card.hr}",
                    "RBI" to "${card.rbi}",
                    "R" to "${card.runs}",
                    "BB" to "${card.bb}",
                    "SB" to "${card.sb}",
                ).forEach { (lbl, v) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        if (card.milestones.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                card.milestones.forEach { badge ->
                    StatusCapsule(
                        text = badge,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }

        if (card.pitchApp > 0) {
            TonalListTile {
                Text("Career Pitching Arsenal", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${card.pitchApp} APP • ${card.ip} IP • ${card.era} ERA • ${card.whip} WHIP • ${card.pitchK} K${if (card.maxMph > 0) " • Peak ${card.maxMph} MPH" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // Career Spray Chart
        TonalListTile {
            Text("Career Spray Chart • ${card.spray.shadeAdvice}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Turf900),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val home = Offset(w * 0.5f, h * 0.88f)
                    drawLine(Color.White.copy(alpha = 0.4f), home, Offset(w * 0.08f, h * 0.30f), strokeWidth = 2f)
                    drawLine(Color.White.copy(alpha = 0.4f), home, Offset(w * 0.92f, h * 0.30f), strokeWidth = 2f)
                    val infield = Path().apply {
                        moveTo(home.x, home.y)
                        lineTo(w * 0.70f, h * 0.56f)
                        lineTo(w * 0.50f, h * 0.28f)
                        lineTo(w * 0.30f, h * 0.56f)
                        close()
                    }
                    drawPath(infield, color = ClayDirt.copy(alpha = 0.55f))
                    drawPath(infield, color = Color.White.copy(alpha = 0.5f), style = Stroke(width = 1.6f))
                    card.spray.points.forEach { pt ->
                        val dst = Offset(w * pt.x, h * pt.y)
                        val col = when {
                            pt.isExtraBase -> Gold400
                            pt.isHit -> BallEmerald
                            else -> OutCrimson.copy(alpha = 0.75f)
                        }
                        drawLine(col.copy(alpha = 0.72f), home, dst, strokeWidth = if (pt.isExtraBase) 4f else 2.6f)
                        drawCircle(col, radius = if (pt.isExtraBase) 7f else 5f, center = dst)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (player.walkupTheme.isNotBlank()) {
                SmallActionPill(
                    text = "▶ Play Walk-Up",
                    icon = Icons.Rounded.MusicNote,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = {
                        BallparkDjController.playBatterWalkup(context, LineupSlot.fromPlayer(player))
                    },
                )
            }
            ExpressivePrimaryButton(
                text = "Edit Player & Walk-Up",
                icon = Icons.Rounded.Edit,
                modifier = Modifier.weight(1f),
                onClick = onEditPlayer,
            )
        }
    }
}

@Composable
private fun PlayerEditorSheet(
    initial: PlayerModel?,
    teamColorHex: String,
    onDismiss: () -> Unit,
    onSave: (PlayerModel) -> Unit,
) {
    val context = LocalContext.current
    var number by remember { mutableStateOf(initial?.number ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var age by remember { mutableStateOf((initial?.age ?: 11).toString()) }
    var bats by remember { mutableStateOf(initial?.bats ?: "R") }
    var throwsHand by remember { mutableStateOf(initial?.throwsHand ?: "R") }
    var primaryPos by remember { mutableStateOf(initial?.primaryPos ?: "SS") }
    var secondaryPos by remember { mutableStateOf(initial?.secondaryPos ?: "") }
    var isTwoWay by remember { mutableStateOf(initial?.isTwoWay ?: false) }
    var walkupTheme by remember { mutableStateOf(initial?.walkupTheme ?: "") }
    var walkupUri by remember { mutableStateOf(initial?.walkupUri ?: "") }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            walkupTheme = "custom"
            walkupUri = uri.toString()
        }
    }

    val posCodes = remember { Presets.POSITIONS.map { it.code } + listOf("DH", "DP") }

    ProBottomSheet(
        title = if (initial == null) "Add Roster Player" else "Edit Player & Walk-Up",
        subtitle = "Set jersey number, league age, positions, and Ballpark DJ walk-up music.",
        onDismiss = {
            BallparkDjController.stopImmediate()
            onDismiss()
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            JerseyAvatarBadge(
                number = number.ifBlank { "0" },
                teamColorHex = teamColorHex,
                size = 46.dp,
            )
            ModernTextField(
                value = number,
                onValueChange = { number = it.take(3) },
                label = "Jersey #",
                modifier = Modifier.width(96.dp),
            )
            ModernTextField(
                value = name,
                onValueChange = { name = it },
                label = "Full Name",
                modifier = Modifier.weight(1f),
            )
        }
        ModernTextField(
            value = age,
            onValueChange = { age = it.filter(Char::isDigit) },
            label = "League Age (for Pitch Smart Limits)",
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Bats:", style = MaterialTheme.typography.labelMedium)
        SegmentedPillRow(
            options = listOf("R" to "Right", "L" to "Left", "S" to "Switch"),
            selected = bats,
            onSelect = { bats = it },
        )
        Text("Throws:", style = MaterialTheme.typography.labelMedium)
        SegmentedPillRow(
            options = listOf("R" to "Right", "L" to "Left"),
            selected = throwsHand,
            onSelect = { throwsHand = it },
        )
        Text("Primary Position:", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            posCodes.forEach { pos ->
                FilterChip(selected = primaryPos == pos, onClick = { primaryPos = pos }, label = { Text(pos) })
            }
        }
        ModernTextField(
            value = secondaryPos,
            onValueChange = { secondaryPos = it.uppercase() },
            label = "Secondary Position (Optional, e.g. P)",
            modifier = Modifier.fillMaxWidth(),
        )

        // Ballpark DJ Walk-Up Music Selector
        Text("Ballpark DJ Walk-Up Song (10s Auto-Fade):", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BallparkDjController.WALKUP_OPTIONS.forEach { (themeKey, label) ->
                FilterChip(
                    selected = walkupTheme == themeKey,
                    onClick = {
                        if (themeKey == "custom") {
                            audioPickerLauncher.launch(arrayOf("audio/*"))
                        } else {
                            walkupTheme = themeKey
                        }
                    },
                    label = { Text(label) },
                )
            }
        }
        if (walkupTheme.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallActionPill(
                    text = "▶ Preview Walk-Up",
                    icon = Icons.Rounded.PlayArrow,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = {
                        if (walkupTheme == "custom" && walkupUri.isNotBlank()) {
                            BallparkDjController.playCustomUriClip(context, walkupUri, "Preview: $name")
                        } else {
                            BallparkDjController.playStinger(context, walkupTheme.ifBlank { "charge" })
                        }
                    },
                )
                SmallActionPill(
                    text = "Fade Stop",
                    icon = Icons.Rounded.Stop,
                    onClick = { BallparkDjController.fadeOutAndStop() },
                )
                if (walkupTheme == "custom") {
                    SmallActionPill(
                        text = "Change MP3",
                        icon = Icons.Rounded.MusicNote,
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Ohtani Two-Way Pitcher / DH", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = isTwoWay, onCheckedChange = { isTwoWay = it })
        }

        ExpressivePrimaryButton(
            text = "Save Player",
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                BallparkDjController.stopImmediate()
                onSave(
                    PlayerModel(
                        id = initial?.id ?: "pl_${System.currentTimeMillis()}",
                        number = number.trim().ifBlank { "0" },
                        name = name.trim(),
                        age = (age.toIntOrNull() ?: 11).coerceIn(5, 60),
                        bats = bats,
                        throwsHand = throwsHand,
                        primaryPos = primaryPos,
                        secondaryPos = secondaryPos.trim(),
                        isTwoWay = isTwoWay,
                        walkupTheme = walkupTheme,
                        walkupUri = if (walkupTheme == "custom") walkupUri else "",
                    )
                )
            },
        )
    }
}
