package com.chadgeist.diamondscorekeeper.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.sp
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub
import com.chadgeist.diamondscorekeeper.ui.DiamondTab
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.BullpenAndPracticeLabSheet
import com.chadgeist.diamondscorekeeper.ui.components.DatePickerPillField
import com.chadgeist.diamondscorekeeper.ui.components.DefensiveRotationSheet
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveHeroCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.FieldOpsToolkitSheet
import com.chadgeist.diamondscorekeeper.ui.components.HitterApproachLabSheet
import com.chadgeist.diamondscorekeeper.ui.components.LineupOptimizerSheet
import com.chadgeist.diamondscorekeeper.ui.components.LocalDivisionStandingsSheet
import com.chadgeist.diamondscorekeeper.ui.components.MechanicsTelestratorSheet
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.MultiTeamArmLoadSheet
import com.chadgeist.diamondscorekeeper.ui.components.OpponentScoutingCardSheet
import com.chadgeist.diamondscorekeeper.ui.components.PlayerPortraitAvatar
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.ProClubRosterStatusSheet
import com.chadgeist.diamondscorekeeper.ui.components.RadialStatGauge
import com.chadgeist.diamondscorekeeper.ui.components.TradingCardStudioSheet
import com.chadgeist.diamondscorekeeper.ui.components.SavantZoneHeatmapCard
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamColorSwatchPicker
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.TrophyMilestoneVaultSheet
import com.chadgeist.diamondscorekeeper.ui.components.TryoutAndDraftSheet
import com.chadgeist.diamondscorekeeper.ui.components.VolunteerAndGearInventorySheet
import com.chadgeist.diamondscorekeeper.ui.components.Wave4WristbandAndFirstAidSheet
import com.chadgeist.diamondscorekeeper.ui.components.YouthDiamondClinicSheet
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.ClayDirt
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor
import com.chadgeist.diamondscorekeeper.util.AllStarNominationExporter
import com.chadgeist.diamondscorekeeper.util.BallparkDjController
import com.chadgeist.diamondscorekeeper.util.CsvStatsExporter
import com.chadgeist.diamondscorekeeper.util.OpponentPositioningExporter
import com.chadgeist.diamondscorekeeper.util.PlayerPhotoManager
import com.chadgeist.diamondscorekeeper.util.SeasonYearbookExporter
import com.chadgeist.diamondscorekeeper.util.ShowcaseProfileExporter
import com.chadgeist.diamondscorekeeper.util.TeamSprayPacketExporter
import com.chadgeist.diamondscorekeeper.util.VideoHighlightReelExtractor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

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
    var showOcrRosterSheet by remember { mutableStateOf(false) }
    var editingTeam by remember { mutableStateOf<TeamModel?>(null) }
    var isCreatingNewTeam by remember { mutableStateOf(false) }
    var confirmDeleteTeam by remember { mutableStateOf<TeamModel?>(null) }
    var profilePlayerId by remember { mutableStateOf<String?>(null) }
    var editingPlayer by remember { mutableStateOf<PlayerModel?>(null) }
    var isAddingPlayer by remember { mutableStateOf(false) }
    var mechanicsLabTarget by remember { mutableStateOf<Pair<String, String>?>(null) } // (playerLabel, initialClipUri)
    var showDefenseOptimizer by remember { mutableStateOf(false) }
    var showBullpenPracticeLab by remember { mutableStateOf(false) }
    var bullpenInitialTab by remember { mutableStateOf("bullpen") }
    var showLineupOptimizer by remember { mutableStateOf(false) }
    var showTryoutAndDraft by remember { mutableStateOf(false) }
    var tryoutInitialTab by remember { mutableStateOf("tryout") }
    var showClubToolsDrawer by remember { mutableStateOf(false) }
    var showYouthClinic by remember { mutableStateOf(false) }
    var showRematchScoutCard by remember { mutableStateOf(false) }
    var showMultiTeamArmMonitor by remember { mutableStateOf(false) }
    var showDivisionStandingsLedger by remember { mutableStateOf(false) }
    var showCutoffsChalkboard by remember { mutableStateOf(false) }
    var showVolunteerAndGearSheet by remember { mutableStateOf(false) }
    var volunteerAndGearInitialTab by remember { mutableStateOf("volunteers") }
    var tradingCardInitialPlayerId by remember { mutableStateOf("") }
    var showTradingCardStudio by remember { mutableStateOf(false) }
    var showTrophyVaultSheet by remember { mutableStateOf(false) }
    var trophyVaultInitialSearch by remember { mutableStateOf("") }
    var showHitterApproachLab by remember { mutableStateOf(false) }
    var hitterLabInitialPlayerId by remember { mutableStateOf("") }
    var showWave4SuiteSheet by remember { mutableStateOf(false) }
    var wave4InitialTab by remember { mutableStateOf("wristband") }

    val orgSections = remember(filteredTeams, state.favoriteMlbIds) {
        ScoreEngine.groupTeamsByOrganization(filteredTeams, state.favoriteMlbIds)
    }
    val selectedOrgKey = remember(selectedTeam, orgSections) {
        orgSections.firstOrNull { sec -> sec.teams.any { it.id == selectedTeam?.id } }?.orgKey.orEmpty()
    }
    var expandedOrgKeys by remember(selectedOrgKey, orgSections.size) {
        val defaults = buildSet {
            if (selectedOrgKey.isNotBlank()) add(selectedOrgKey)
            if (orgSections.size <= 3) addAll(orgSections.map { it.orgKey })
        }
        mutableStateOf(defaults)
    }

    val context = LocalContext.current
    val profilePlayer = selectedTeam?.players?.find { it.id == profilePlayerId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Clean 3-Button Clubhouse Header (Zero 12-Pill Tool Soup!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressivePrimaryButton(
                text = "30 MLB Orgs Sync",
                icon = Icons.Rounded.CloudDownload,
                onClick = {
                    vm.loadMlbDirectory()
                    showMlbSyncHub = true
                },
            )
            SmallActionPill(
                text = "Coach & Club Hub",
                icon = Icons.Rounded.AutoAwesome,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = { showClubToolsDrawer = true },
            )
            SmallActionPill(
                text = "+ Club",
                icon = Icons.Rounded.Add,
                containerColor = BallEmerald,
                contentColor = Turf950,
                onClick = { isCreatingNewTeam = true },
            )
        }

        // 2. Dedicated Per-Organization Sections (Zero Flat-List Clutter!)
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Organizations (${orgSections.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (orgSections.size > 1) {
                    val allExpanded = expandedOrgKeys.size >= orgSections.size
                    SmallActionPill(
                        text = if (allExpanded) "Collapse Orgs" else "Expand All",
                        onClick = {
                            expandedOrgKeys = if (allExpanded) {
                                setOfNotNull(selectedOrgKey.takeIf { it.isNotBlank() })
                            } else {
                                orgSections.map { it.orgKey }.toSet()
                            }
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "all" to "All (${state.teams.size})",
                    "pro" to "MLB & MiLB",
                    "youth_bb" to "Youth BB",
                    "softball" to "Fastpitch",
                ).forEach { (key, lbl) ->
                    FilterChip(
                        selected = filterMode == key,
                        onClick = { filterMode = key },
                        label = { Text(lbl) },
                    )
                }
            }

            orgSections.forEach { section ->
                val isOpen = section.orgKey in expandedOrgKeys
                val containsSelected = section.teams.any { it.id == selectedTeam?.id }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (containsSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (section.isStarred) {
                                Modifier.border(1.dp, Gold400.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                            } else Modifier
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    expandedOrgKeys = if (isOpen) {
                                        expandedOrgKeys - section.orgKey
                                    } else {
                                        expandedOrgKeys + section.orgKey
                                    }
                                }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TeamCrestBadge(
                                    shortName = section.shortBadge,
                                    colorHex = section.colorHex,
                                    size = 32.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${if (section.isStarred) "★ " else ""}${section.orgTitle}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val tiers = section.teams.map {
                                        it.proLevel.ifBlank { if (it.sport == "softball") "Fastpitch" else "Club" }
                                    }.distinct().joinToString(" • ")
                                    Text(
                                        text = "${section.teams.size} ${if (section.teams.size == 1) "Club" else "Clubs"}  •  $tiers",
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
                                section.teams.forEach { tm ->
                                    val isSel = tm.id == selectedTeam?.id
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { selectedTeamId = tm.id },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                            ) {
                                                TeamCrestBadge(
                                                    shortName = tm.shortName,
                                                    colorHex = tm.colorHex,
                                                    size = 28.dp,
                                                )
                                                if (tm.proLevel.isNotBlank()) {
                                                    StatusCapsule(
                                                        text = tm.proLevel,
                                                        containerColor = if (isSel) Gold400 else parseHexColor(tm.colorHex),
                                                        contentColor = if (isSel) Turf950 else Color.White,
                                                    )
                                                }
                                                Text(
                                                    text = tm.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = "${tm.players.size}P",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.Bold,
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

        // 3. Photographic Club Banner + Roster Portrait Cards
        if (selectedTeam != null) {
            ExpressiveHeroCard(useMacroBaseballPhoto = true, contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        TeamCrestBadge(
                            shortName = selectedTeam.shortName,
                            colorHex = selectedTeam.colorHex,
                            size = 54.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedTeam.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${selectedTeam.division.ifBlank { selectedTeam.sport.uppercase() }} • ${selectedTeam.players.size} Active",
                                style = MaterialTheme.typography.labelMedium,
                                color = Turf100,
                            )
                        }
                    }
                    Row {
                        if (selectedTeam.mlbId > 0) {
                            val isFav = selectedTeam.mlbId in state.favoriteMlbIds
                            IconButton(onClick = { vm.toggleFavoriteMlbClub(selectedTeam.mlbId) }) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Star",
                                    tint = if (isFav) Gold400 else Color.White,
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
                                Icon(Icons.Rounded.Sync, contentDescription = "Sync Roster", tint = Color.White)
                            }
                        }
                        IconButton(onClick = { editingTeam = selectedTeam }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = Color.White)
                        }
                        IconButton(onClick = { confirmDeleteTeam = selectedTeam }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = OutCrimson)
                        }
                    }
                }
            }

            BentoCard {
                SegmentedPillRow(
                    options = listOf(
                        "roster" to "Roster (${selectedTeam.players.size})",
                        "stats" to "Telemetry & Spray",
                        "tourney" to "Arm Budget",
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
                            Text("Clubhouse Portraits", style = MaterialTheme.typography.titleMedium)
                            SmallActionPill(
                                text = "+ Player",
                                icon = Icons.Rounded.PersonAdd,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = { isAddingPlayer = true },
                            )
                        }

                        // 2-Column Photographic Trading-Card Roster Grid!
                        selectedTeam.players.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { pl ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable { profilePlayerId = pl.id },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            PlayerPortraitAvatar(
                                                playerId = pl.id,
                                                number = pl.number,
                                                teamColorHex = selectedTeam.colorHex,
                                                photoUri = pl.photoUri,
                                                size = 54.dp,
                                                cornerRadius = 15.dp,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = pl.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${pl.primaryPos}${if (pl.secondaryPos.isNotBlank()) "/${pl.secondaryPos}" else ""} • ${pl.bats}/${pl.throwsHand}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                val splitNote = when {
                                                    pl.bestHomeToFirstSec > 0.0 -> "H→1B %.2fs".format(Locale.US, pl.bestHomeToFirstSec)
                                                    pl.bestFirstToThirdSec > 0.0 -> "1B→3B %.2fs".format(Locale.US, pl.bestFirstToThirdSec)
                                                    pl.bestHomeToHomeSec > 0.0 -> "H→H %.2fs".format(Locale.US, pl.bestHomeToHomeSec)
                                                    pl.bestPopTimeSec > 0.0 -> "Pop %.2fs".format(Locale.US, pl.bestPopTimeSec)
                                                    pl.walkupTheme.isNotBlank() -> "Walk-Up Set"
                                                    else -> "Age ${pl.age}"
                                                }
                                                Text(
                                                    text = splitNote,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    "tourney" -> TournamentPitchPlannerBody(
                        team = selectedTeam,
                        state = state,
                        onOpenMultiTeamArmMonitor = { showMultiTeamArmMonitor = true },
                    )
                    else -> TeamSeasonStatsBody(team = selectedTeam, state = state, vm = vm)
                }
            }
        }

        Spacer(Modifier.height(86.dp))
    }

    if (showMlbSyncHub) {
        MlbSyncHubSheet(state = state, vm = vm, onDismiss = { showMlbSyncHub = false })
    }

    if (showOcrRosterSheet) {
        PaperLineupOcrSheet(
            sport = selectedTeam?.sport ?: "baseball",
            vm = vm,
            onDismiss = { showOcrRosterSheet = false },
            onImported = { _, createdTeam ->
                showOcrRosterSheet = false
                selectedTeamId = createdTeam.id
            },
        )
    }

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

    // Photographic Topps/Stadium-Club Player Career Card + Combine Stopwatch
    if (profilePlayer != null && selectedTeam != null) {
        PlayerCareerCardSheet(
            player = profilePlayer,
            team = selectedTeam,
            games = state.games,
            onDismiss = { profilePlayerId = null },
            onUpdatePlayer = { updatedPl ->
                val nextList = selectedTeam.players.map { if (it.id == updatedPl.id) updatedPl else it }
                vm.saveTeam(selectedTeam.copy(players = nextList))
            },
            onDeletePlayer = {
                val nextList = selectedTeam.players.filterNot { it.id == profilePlayer.id }
                vm.saveTeam(selectedTeam.copy(players = nextList))
                profilePlayerId = null
            },
            onEditPlayer = {
                val target = profilePlayer
                profilePlayerId = null
                editingPlayer = target
            },
            onOpenMechanicsLab = { clipUri ->
                val label = "#${profilePlayer.number} ${profilePlayer.name}"
                profilePlayerId = null
                mechanicsLabTarget = label to clipUri
            },
            onOpenTradingCard = {
                val pid = profilePlayer.id
                profilePlayerId = null
                tradingCardInitialPlayerId = pid
                showTradingCardStudio = true
            },
            onOpenTrophyMilestones = {
                val nameFilter = profilePlayer.name
                profilePlayerId = null
                trophyVaultInitialSearch = nameFilter
                showTrophyVaultSheet = true
            },
            onOpenHitterApproachLab = {
                val pid = profilePlayer.id
                profilePlayerId = null
                hitterLabInitialPlayerId = pid
                showHitterApproachLab = true
            },
        )
    }

    if (showTradingCardStudio && selectedTeam != null) {
        TradingCardStudioSheet(
            team = selectedTeam,
            allGames = state.games,
            initialPlayerId = tradingCardInitialPlayerId,
            onToast = { vm.showToast(it) },
            onDismiss = { showTradingCardStudio = false },
        )
    }

    mechanicsLabTarget?.let { (lbl, clipUri) ->
        MechanicsTelestratorSheet(
            playerLabel = lbl,
            initialClipUri = clipUri,
            onDismiss = { mechanicsLabTarget = null },
        )
    }

    if (showDefenseOptimizer && selectedTeam != null) {
        DefensiveRotationSheet(
            team = selectedTeam,
            initialInnings = 6,
            gameMetaLabel = selectedTeam.division.ifBlank { "Dugout Fence Lineup Card" },
            onDismiss = { showDefenseOptimizer = false },
        )
    }

    if (showClubToolsDrawer) {
        ProBottomSheet(
            title = "Coach & Club Hub",
            subtitle = selectedTeam?.let { "Active Club: ${it.name} (${it.players.size} Players)" }
                ?: "Select or create a club to run team-specific lineup & card tools.",
            onDismiss = { showClubToolsDrawer = false },
        ) {
            // 1. LINEUPS & OPPONENT SCOUTING
            BentoCard(contentPadding = PaddingValues(12.dp)) {
                Text(
                    text = "1. Lineups & Opponent Scouting",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (selectedTeam != null) {
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            showLineupOptimizer = true
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Gold400)
                            Column {
                                Text("Smart Lineup Optimizer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Builds balanced batting order from real OBP, speed & contact data.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            showDefenseOptimizer = true
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.SportsBaseball, contentDescription = null, tint = BallEmerald)
                            Column {
                                Text("6-Inning Fair-Play Defense Matrix (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Balances infield/outfield/bench innings & prints a dugout fence card.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            showRematchScoutCard = true
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Gold400)
                            Column {
                                Text("1-Page Opponent Rematch Card (.PNG)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Spray shade cues, pitcher tendencies & bunting/steal threats.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            OpponentPositioningExporter.generateAndSharePositioningPdf(
                                context = context,
                                opponent = selectedTeam,
                                allGames = state.games,
                            ).onFailure { vm.showToast("Scouting PDF error: ${it.message}") }
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Opponent Positioning Scouting Packet (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Full defensive alignment & pitch-attack packet for ${selectedTeam.shortName}.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        showOcrRosterSheet = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Scan Paper Lineup / Roster Card (OCR)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Snap a photo of a handwritten lineup sheet to import players fast.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // 2. PRACTICE, VIDEO LAB & YOUTH CLINIC
            BentoCard(contentPadding = PaddingValues(12.dp)) {
                Text(
                    text = "2. Practice, Video Lab & Youth Clinic",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        bullpenInitialTab = "bullpen"
                        showBullpenPracticeLab = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = BallEmerald)
                        Column {
                            Text("Target-Spot Bullpen Grader & Practice Planner", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Call target spots (Hit/Miss %) and build protected-day-aware practice blocks.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        bullpenInitialTab = "poptime"
                        showBullpenPracticeLab = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = Gold400)
                        Column {
                            Text("Catcher Pop-Time Dual-Tap Stopwatch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Time Mitt-Pop → 2B/3B Tag splits and save directly to catcher profiles.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        bullpenInitialTab = "speed"
                        showBullpenPracticeLab = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = BallEmerald)
                        Column {
                            Text("Base-Running Split Stopwatch Lab (H→1B • 1B→3B • H→H)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Log real sprint personal bests onto player cards & Merit Badge logs.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        showCutoffsChalkboard = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.SportsBaseball, contentDescription = null, tint = Gold400)
                        Column {
                            Text("Animated 9-Position Cutoffs, Relays & Bunt Chalkboard", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Animate where all 9 defenders sprint & back up + draw finger chalk.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        hitterLabInitialPlayerId = ""
                        showHitterApproachLab = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Gold400)
                        Column {
                            Text("Hitter Approach, QAB & 9-Zone Damage Lab (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Granular QAB reasons, count splits, GB/LD/FB %, 9-zone grid & 1-page player card.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        bullpenInitialTab = "cage"
                        showBullpenPracticeLab = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.SportsBaseball, contentDescription = null, tint = Gold400)
                        Column {
                            Text("9-Zone Batting Cage Tee/Toss & Barrel Logger", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Log 9-zone tee/front-toss rounds, hard-hit rate & open-day cage work.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        mechanicsLabTarget = (selectedTeam?.name ?: "Swing & Bullpen Lab") to ""
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Dual-Video Mechanics Telestrator Lab", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Side-by-side Baseline vs. Today frame sync & angle drawing.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        showYouthClinic = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Gold400)
                        Column {
                            Text("Scouting America Sports & Athletics Merit Workbook (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Counselor requirement tracker, Scout Law code & real open-day skill log.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        vm.openEpoch2Sheet("recruiting")
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Gold400)
                        Column {
                            Text("Showcase Recruiting Dossier (.PDF), Combine Curves & Record Book", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("1-page college/HS dossier + QR, all-time club records, streaks & 2-strike toughness.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        vm.openEpoch2Sheet("academy")
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = BallEmerald)
                        Column {
                            Text("50-Rule Quiz Academy, Cutoff Drag Lab & 3B Sign Flashcards", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Interactive OBR/LL/NFHS/USA quiz, stolen-base attribution & Dugout IQ chart .PDF.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        vm.openFastpitchSuiteSheet("slap")
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Gold400)
                        Column {
                            Text("Fastpitch Championship Lab: Slap Triangle, Spin & Fence Banner (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("DP/FLEX wizard, 5-zone short-game heat triangle, 35'/40'/43' equiv MPH & PGF banner.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        vm.openWave10StudioSheet("bicyfl")
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = BallEmerald)
                        Column {
                            Text("BICYFL Football Arm-Care Bridge, Paper OCR & 25-Yr HTML5 Time Capsule", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Dual-overhead QB/pitcher rest planner, handwritten scorebook OCR & 1,000-game SHA-256 audit.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // 3. TRADING CARDS, BOOKS & PRINTABLES
            if (selectedTeam != null) {
                BentoCard(contentPadding = PaddingValues(12.dp)) {
                    Text(
                        text = "3. Trading Cards, Books & Printables",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            wave4InitialTab = "wristband"
                            showWave4SuiteSheet = true
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Gold400)
                            Column {
                                Text("3-Window Catcher & Dugout Forearm Wristbands (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Cut-ready Youth (3.25\"×2.0\") & Varsity (4.75\"×2.75\") pitch/bunt/1st-3rd inserts.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            wave4InitialTab = "bleacher"
                            showWave4SuiteSheet = true
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = BallEmerald)
                            Column {
                                Text("Grandparent & Family Bleacher Spotter Card (.PNG / .PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Privacy-safe jersey numbers & First Name + Last Initial for family in the stands.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            tradingCardInitialPlayerId = ""
                            showTradingCardStudio = true
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Gold400)
                            Column {
                                Text("Collector 2.5\"×3.5\" Trading Cards (.PNG & .PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Front & back cards or 9-up printable card stock sheet for ${selectedTeam.shortName}.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            TeamSprayPacketExporter.generateAndShareTeamSprayPacketPdf(
                                context = context,
                                team = selectedTeam,
                                allGames = state.games,
                            ).onFailure { vm.showToast("Spray PDF error: ${it.message}") }
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Team Spray-Chart Booklet (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Printable per-hitter spray diagrams & directional tendencies.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            trophyVaultInitialSearch = ""
                            showTrophyVaultSheet = true
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Gold400)
                            Column {
                                Text("Multi-Year Family & Club Trophy Milestone Vault", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("100% real career plaques (1st Hit, 25th RBI, 50th K, 100th Game) — zero fake badges.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            SeasonYearbookExporter.generateAndShareYearbookPdf(
                                context = context,
                                team = selectedTeam,
                                allGames = state.games,
                            ).onFailure { vm.showToast("Yearbook PDF error: ${it.message}") }
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = BallEmerald)
                            Column {
                                Text("Season Yearbook & Record Book (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("End-of-season awards, box-score log & team leaders keepsake.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            AllStarNominationExporter.generateAndShareNominationPacketPdf(
                                context = context,
                                team = selectedTeam,
                                allGames = state.games,
                            ).onFailure { vm.showToast("Nomination PDF error: ${it.message}") }
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Gold400)
                            Column {
                                Text("Verified All-Star Nomination Packet (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("1-page verified PA, AVG/OBP/OPS, FPCT, ERA & Fair-Play sheets.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TonalListTile(
                        onClick = {
                            showClubToolsDrawer = false
                            CsvStatsExporter.exportAndShareTeamSeasonCsv(
                                context = context,
                                team = selectedTeam,
                                allGames = state.games,
                            ).onFailure { vm.showToast("CSV export error: ${it.message}") }
                        },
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
                                Icon(Icons.Rounded.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("League Season Stats (.CSV & .TSV)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Spreadsheet-ready batting, pitching, fielding & catcher tables.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            SmallActionPill(
                                text = ".TSV",
                                containerColor = Gold400,
                                contentColor = Turf950,
                                onClick = {
                                    showClubToolsDrawer = false
                                    CsvStatsExporter.exportAndShareTeamSeasonTsv(
                                        context = context,
                                        team = selectedTeam,
                                        allGames = state.games,
                                    ).onFailure { vm.showToast("TSV export error: ${it.message}") }
                                },
                            )
                        }
                    }
                }
            }

            // 4. CLUB ADMIN, TRYOUTS & FEE LEDGER
            BentoCard(contentPadding = PaddingValues(12.dp)) {
                Text(
                    text = "4. Club Admin, Tryouts & Fee Ledger",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        wave4InitialTab = "firstaid"
                        showWave4SuiteSheet = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.SportsBaseball, contentDescription = null, tint = OutCrimson)
                        Column {
                            val activeHolds = state.privateFirstAidLogs.count { it.isActiveHold }
                            val holdTag = if (activeHolds > 0) " ($activeHolds Active Hold)" else ""
                            Text("Private CCMA First-Aid, Hydration & Return-to-Play Log$holdTag", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("100% on-device HBP ice, heat breaks & concussion holds (zero cloud sync).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        tryoutInitialTab = "tryout"
                        showTryoutAndDraft = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = BallEmerald)
                        Column {
                            Text("Tryout Evaluator & Snake-Draft Balancer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("5-tool tryout grading and automatic balanced team draft generator.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        tryoutInitialTab = "expenses"
                        showTryoutAndDraft = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, tint = Gold400)
                        Column {
                            Text("Umpire Pay & Tournament Fee Ledger", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Track umpire cash, game balls, tournament entry fees & receipts.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        volunteerAndGearInitialTab = "volunteers"
                        showVolunteerAndGearSheet = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = Gold400)
                        Column {
                            Text("Gameday Volunteer Crew Roster (BAND / SMS • Zero Calendar)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Assign Pitch Counter, Scoreboard, Base Coaches & share plain text.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        volunteerAndGearInitialTab = "gear"
                        showVolunteerAndGearSheet = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.SportsBaseball, contentDescription = null, tint = BallEmerald)
                        Column {
                            Text("Uniform Number, Helmet & Catcher's Gear Check-Out", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Track issued jerseys and loaner catcher gear through return day.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        showDivisionStandingsLedger = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Gold400)
                        Column {
                            Text("Offline Division Standings & Score Ledger", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Track around-the-league scores offline with W-L-T, PCT, GB & H2H.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TonalListTile(
                    onClick = {
                        showClubToolsDrawer = false
                        showMultiTeamArmMonitor = true
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.SportsBaseball, contentDescription = null, tint = BallEmerald)
                        Column {
                            Text("Multi-Team 7-Day Arm-Load Safety (Rec + Travel)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Combine 7-day pitch counts across clubs for unified Pitch Smart safety.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showMultiTeamArmMonitor) {
        MultiTeamArmLoadSheet(
            teams = state.teams,
            games = state.games,
            bullpenLogs = state.bullpenLogs,
            manualLinks = state.crossTeamAthleteLinks,
            pitchRules = state.pitchRules,
            onLinkPlayers = { idA, idB -> vm.linkAthletesAcrossTeams(idA, idB) },
            onUnlinkGroup = { grp -> vm.unlinkCrossTeamAthleteGroup(grp) },
            onDismiss = { showMultiTeamArmMonitor = false },
        )
    }

    if (showDivisionStandingsLedger) {
        LocalDivisionStandingsSheet(
            games = state.games,
            teams = state.teams,
            reportedResults = state.localDivisionResults,
            initialDivisionFilter = selectedTeam?.division.orEmpty(),
            onSaveDivisionResult = { vm.saveLocalDivisionResult(it) },
            onDeleteDivisionResult = { vm.deleteLocalDivisionResult(it) },
            onDismiss = { showDivisionStandingsLedger = false },
        )
    }

    if (showBullpenPracticeLab) {
        BullpenAndPracticeLabSheet(
            teams = state.teams,
            games = state.games,
            bullpenLogs = state.bullpenLogs,
            cageLogs = state.cageLogs,
            practicePlans = state.practicePlans,
            initialTeamId = selectedTeam?.id.orEmpty(),
            initialTab = bullpenInitialTab,
            onSaveBullpen = { vm.saveBullpenSession(it) },
            onDeleteBullpen = { vm.deleteBullpenSession(it) },
            onSaveCage = { vm.saveCageSession(it) },
            onDeleteCage = { vm.deleteCageSession(it) },
            onRecordPlayerPopTime = { tmId, plId, sec -> vm.recordPlayerPopTime(tmId, plId, sec) },
            onRecordPlayerSlideStep = { tmId, plId, sec -> vm.recordPlayerSlideStepTime(tmId, plId, sec) },
            onRecordPlayerBaseRunningSplit = { tmId, plId, kind, sec, logClinic ->
                vm.recordPlayerBaseRunningSplit(tmId, plId, kind, sec, logClinic)
            },
            onSavePracticePlan = { vm.savePracticePlan(it) },
            onDeletePracticePlan = { vm.deletePracticePlan(it) },
            onDismiss = { showBullpenPracticeLab = false },
        )
    }

    if (showCutoffsChalkboard) {
        FieldOpsToolkitSheet(
            initialTab = "whiteboard",
            onDismiss = { showCutoffsChalkboard = false },
        )
    }

    if (showVolunteerAndGearSheet) {
        VolunteerAndGearInventorySheet(
            teams = state.teams,
            initialTeamId = selectedTeam?.id.orEmpty(),
            initialTab = volunteerAndGearInitialTab,
            volunteerRosters = state.volunteerRosters,
            equipmentItems = state.equipmentItems,
            onSaveVolunteerRoster = { vm.saveVolunteerRoster(it) },
            onDeleteVolunteerRoster = { vm.deleteVolunteerRoster(it) },
            onSaveEquipmentItem = { vm.saveEquipmentItem(it) },
            onToggleEquipmentReturned = { vm.toggleEquipmentReturned(it) },
            onDeleteEquipmentItem = { vm.deleteEquipmentItem(it) },
            onToast = { vm.showToast(it) },
            onDismiss = { showVolunteerAndGearSheet = false },
        )
    }

    if (showTrophyVaultSheet) {
        TrophyMilestoneVaultSheet(
            games = state.games,
            teams = state.teams,
            crossTeamLinks = state.crossTeamAthleteLinks,
            initialSearchFilter = trophyVaultInitialSearch,
            onOpenGameScorebook = { gid ->
                showTrophyVaultSheet = false
                vm.selectGame(gid, DiamondTab.SCOREBOOK)
            },
            onToast = { vm.showToast(it) },
            onDismiss = { showTrophyVaultSheet = false },
        )
    }

    if (showHitterApproachLab) {
        HitterApproachLabSheet(
            teams = state.teams,
            allGames = state.games,
            cageLogs = state.cageLogs,
            initialTeamId = selectedTeam?.id.orEmpty(),
            initialPlayerId = hitterLabInitialPlayerId,
            onOpen9ZoneCageScorer = {
                showHitterApproachLab = false
                bullpenInitialTab = "cage"
                showBullpenPracticeLab = true
            },
            onToast = { vm.showToast(it) },
            onDismiss = { showHitterApproachLab = false },
        )
    }

    if (showWave4SuiteSheet) {
        Wave4WristbandAndFirstAidSheet(
            teams = state.teams,
            initialTeamId = selectedTeam?.id.orEmpty(),
            initialTab = wave4InitialTab,
            firstAidLogs = state.privateFirstAidLogs,
            onSaveFirstAid = { vm.savePrivateFirstAidLog(it) },
            onMarkFirstAidCleared = { id, dt -> vm.markPrivateFirstAidCleared(id, dt) },
            onDeleteFirstAid = { vm.deletePrivateFirstAidLog(it) },
            onToast = { vm.showToast(it) },
            onDismiss = { showWave4SuiteSheet = false },
        )
    }

    if (showLineupOptimizer && selectedTeam != null) {
        LineupOptimizerSheet(
            team = selectedTeam,
            allGames = state.games,
            applyButtonLabel = "Save Optimized Order to ${selectedTeam.shortName} Roster",
            onApplyOrder = { orderedPlayers ->
                vm.saveTeam(selectedTeam.copy(players = orderedPlayers))
                showLineupOptimizer = false
            },
            onDismiss = { showLineupOptimizer = false },
        )
    }

    if (showTryoutAndDraft) {
        TryoutAndDraftSheet(
            candidates = state.tryoutCandidates,
            expenses = state.teamExpenses,
            teams = state.teams,
            games = state.games,
            initialTab = tryoutInitialTab,
            onSaveCandidate = { vm.saveTryoutCandidate(it) },
            onDeleteCandidate = { vm.deleteTryoutCandidate(it) },
            onCommitDraftedTeams = { buckets, sport ->
                vm.commitDraftedTeamsToRosters(buckets, sport)
                showTryoutAndDraft = false
            },
            onSaveExpense = { vm.saveTeamExpense(it) },
            onDeleteExpense = { vm.deleteTeamExpense(it) },
            onToast = { vm.showToast(it) },
            onDismiss = { showTryoutAndDraft = false },
        )
    }

    if (showYouthClinic) {
        YouthDiamondClinicSheet(
            progressLogs = state.youthSkillProgressLogs,
            meritRecords = state.meritBadgeRecords,
            onSaveProgress = { vm.saveYouthSkillProgress(it) },
            onDeleteProgress = { vm.deleteYouthSkillProgress(it) },
            onSaveMeritRecord = { vm.saveMeritBadgeRecord(it) },
            onDeleteMeritRecord = { vm.deleteMeritBadgeRecord(it) },
            onToast = { vm.showToast(it) },
            onDismiss = { showYouthClinic = false },
        )
    }

    if (showRematchScoutCard) {
        OpponentScoutingCardSheet(
            teams = state.teams,
            allGames = state.games,
            favoriteMlbIds = state.favoriteMlbIds,
            initialTeamId = selectedTeam?.id.orEmpty(),
            onToast = { vm.showToast(it) },
            onDismiss = { showRematchScoutCard = false },
        )
    }

    state.activeClubRosterStatus?.let { report ->
        ProClubRosterStatusSheet(
            report = report,
            onTapPlayer = { pid -> vm.openProPlayerProfile(pid) },
            onDismiss = { vm.closeClubRosterStatus() },
        )
    }

    if ((isAddingPlayer || editingPlayer != null) && selectedTeam != null) {
        PlayerEditorSheet(
            initial = editingPlayer,
            teamName = selectedTeam.name,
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

    confirmDeleteTeam?.let { doomed ->
        AlertDialog(
            onDismissRequest = { confirmDeleteTeam = null },
            title = { Text("Delete ${doomed.name}?") },
            text = { Text("Removes ${doomed.name} (${doomed.players.size} players) from local clubs.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteTeam(doomed.id)
                        confirmDeleteTeam = null
                    },
                ) {
                    Text("Delete", color = OutCrimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteTeam = null }) { Text("Cancel") }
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
    onUpdatePlayer: (PlayerModel) -> Unit,
    onDeletePlayer: () -> Unit,
    onEditPlayer: () -> Unit,
    onOpenMechanicsLab: (String) -> Unit,
    onOpenTradingCard: () -> Unit = {},
    onOpenTrophyMilestones: () -> Unit = {},
    onOpenHitterApproachLab: () -> Unit = {},
) {
    val context = LocalContext.current
    val card = remember(player, team, games) {
        ScoreEngine.buildPlayerCareerCard(player, team, games)
    }

    val snapPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            PlayerPhotoManager.persistCameraBitmap(context, player.id, bmp)?.let { path ->
                onUpdatePlayer(player.copy(photoUri = path))
            }
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            PlayerPhotoManager.persistGalleryPhoto(context, player.id, uri)?.let { path ->
                onUpdatePlayer(player.copy(photoUri = path))
            }
        }
    }

    ProBottomSheet(
        title = card.name,
        subtitle = "${card.teamName} • ${card.posSummary} • ${card.batsThrows}",
        onDismiss = onDismiss,
        trailingHeader = {
            IconButton(onClick = onDeletePlayer, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete Player", tint = OutCrimson, modifier = Modifier.size(18.dp))
            }
        },
    ) {
        // 1. Photographic Stadium Floodlights Trading-Card Portrait Header
        ExpressiveHeroCard(contentPadding = PaddingValues(16.dp)) {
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
                        playerId = player.id,
                        number = player.number,
                        teamColorHex = card.colorHex,
                        photoUri = player.photoUri,
                        size = 82.dp,
                        cornerRadius = 22.dp,
                        modifier = Modifier.clickable { snapPhotoLauncher.launch(null) },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusCapsule(text = card.streakBadge, containerColor = Gold400, contentColor = Turf950)
                        Text(
                            text = "#${card.number} ${card.name}",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallActionPill(
                                text = "Photo",
                                icon = Icons.Rounded.PhotoCamera,
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White,
                                onClick = { snapPhotoLauncher.launch(null) },
                            )
                            SmallActionPill(
                                text = "Album",
                                icon = Icons.Rounded.PhotoLibrary,
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White,
                                onClick = { pickPhotoLauncher.launch("image/*") },
                            )
                            SmallActionPill(
                                text = "🏆 Milestones",
                                containerColor = Gold400,
                                contentColor = Turf950,
                                onClick = onOpenTrophyMilestones,
                            )
                        }
                    }
                }
            }

            // Slash Line Bar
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

        // 2. Counting Stats + Pro Sabermetrics (wOBA / BABIP / RISP / FIP / Catcher CS%)
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf(
                    "GP" to "${card.gp}",
                    "H" to "${card.hits}",
                    "HR" to "${card.hr}",
                    "RBI" to "${card.rbi}",
                    "R" to "${card.runs}",
                    "SB" to "${card.sb}",
                ).forEach { (lbl, v) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val cs = card.catcherStats
                val ds = card.defensiveStats
                val advCols = buildList {
                    add("wOBA" to card.woba)
                    add("BABIP" to card.babip)
                    add("HARD%" to card.hardHitPct)
                    add("LD%" to card.lineDrivePct)
                    add("RISP" to card.rispAvg)
                    add("FIP" to card.fip)
                    if (ds != null && ds.totalChances > 0) {
                        add("FPCT" to ds.fpct)
                    }
                    if (cs != null) {
                        add("CS%" to cs.csPct)
                    }
                }
                advCols.forEach { (lbl, v) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(v, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // 2B. v16.0.0: 100% Real-Data Platoon Splits (vs. RHP / vs. LHP), Venue Splits, Last 5 & Multi-Season Progression
        val splitsAndProg = remember(player, team, games) {
            ScoreEngine.buildPlayerSplitsAndProgression(player, team, games)
        }
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Platoon Splits & Career Progression",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                StatusCapsule(
                    text = "100% REAL PA",
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SeasonTableRow(
                    playerCol = "SPLIT",
                    cols = listOf("PA", "AB", "H", "HR", "RBI", "BB", "K", "AVG", "OBP", "SLG", "OPS"),
                    isHeader = true,
                )
                listOf(
                    splitsAndProg.vsRhp,
                    splitsAndProg.vsLhp,
                    splitsAndProg.homeSplit,
                    splitsAndProg.awaySplit,
                    splitsAndProg.last5GamesSplit,
                ).forEach { sp ->
                    SeasonTableRow(
                        playerCol = sp.label,
                        cols = listOf(
                            "${sp.pa}", "${sp.ab}", "${sp.hits}", "${sp.hr}",
                            "${sp.rbi}", "${sp.bb}", "${sp.k}",
                            sp.avg, sp.obp, sp.slg, sp.ops,
                        ),
                    )
                }
            }

            if (splitsAndProg.seasonProgression.isNotEmpty()) {
                Text(
                    text = "Season-by-Season Progression",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SeasonTableRow(
                        playerCol = "SEASON",
                        cols = listOf("GP", "PA", "H", "HR", "RBI", "SB", "AVG", "OBP", "SLG", "OPS"),
                        isHeader = true,
                    )
                    splitsAndProg.seasonProgression.forEach { sr ->
                        SeasonTableRow(
                            playerCol = sr.label,
                            cols = listOf(
                                "${sr.gp}", "${sr.pa}", "${sr.hits}", "${sr.hr}",
                                "${sr.rbi}", "${sr.sb}",
                                sr.avg, sr.obp, sr.slg, sr.ops,
                            ),
                        )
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

        // 3. Combine & Showcase Split Stopwatch (Home->1B, Catcher 2B Pop Time, 60-Yd!)
        CombineStopwatchCard(
            player = player,
            onSaveBest = { updated -> onUpdatePlayer(updated) },
        )

        // 3B. v11.0.0: Baseball Savant–Style 9-Zone + Shadow Hot/Cold Heatmap (Batting / Pitching)
        var zoneMode by remember(player.id) {
            mutableStateOf(if (player.primaryPos == "P" && !player.isTwoWay) "pitching" else "batting")
        }
        val playerHeatmap = remember(player, team, games, zoneMode) {
            ScoreEngine.buildYouthPlayerZoneHeatmap(player, team, games, zoneMode)
        }
        SegmentedPillRow(
            options = listOf(
                "batting" to "9-Zone Hitting",
                "pitching" to "9-Zone Pitching",
            ),
            selected = zoneMode,
            onSelect = { zoneMode = it },
        )
        SavantZoneHeatmapCard(heatmap = playerHeatmap)

        // 4. Career Spray Chart Canvas
        TonalListTile {
            Text(card.spray.shadeAdvice, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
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

        // 4B. Auto-Tagged Per-Play Video Clips & 1-Tap Personal Highlight Reel (.MP4)
        val reelScope = rememberCoroutineScope()
        if (card.highlightClips.isNotEmpty()) {
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Highlight Clips (${card.highlightClips.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    }
                    SmallActionPill(
                        text = "Export Reel (.MP4)",
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = {
                            reelScope.launch {
                                VideoHighlightReelExtractor.buildPlayerHighlightReelFile(context, card.name, card.highlightClips)
                                    .onSuccess { file ->
                                        VideoHighlightReelExtractor.shareClipFile(context, file, "#${card.number} ${card.name} Highlight Reel")
                                    }
                                    .onFailure {
                                        val first = card.highlightClips.first()
                                        VideoHighlightReelExtractor.shareRawUriFallback(context, first.videoUri, first.summary)
                                    }
                            }
                        },
                    )
                }
                card.highlightClips.take(5).forEach { cl ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${cl.gameDate} • ${cl.summary}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        SmallActionPill(
                            text = "▶ Clip",
                            onClick = {
                                reelScope.launch {
                                    VideoHighlightReelExtractor.extractSingleClipFile(
                                        context = context,
                                        videoUriStr = cl.videoUri,
                                        startMs = cl.startMs,
                                        endMs = cl.endMs,
                                        fileBaseName = "${card.name}_${cl.playCode}",
                                    ).onSuccess { file ->
                                        VideoHighlightReelExtractor.shareClipFile(context, file, cl.summary)
                                    }.onFailure {
                                        VideoHighlightReelExtractor.shareRawUriFallback(context, cl.videoUri, cl.summary)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        // 5. Slow-Mo Mechanics Lab + Hitter Approach Lab + Full PA Walk-Up Row
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SmallActionPill(
                text = "Hitter Lab & .PDF",
                icon = Icons.Rounded.AutoAwesome,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = onOpenHitterApproachLab,
            )
            SmallActionPill(
                text = "Mechanics Lab",
                icon = Icons.Rounded.Videocam,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = {
                    val latestClip = card.highlightClips.firstOrNull()?.videoUri.orEmpty()
                    onOpenMechanicsLab(latestClip)
                },
            )
            SmallActionPill(
                text = "PA + Walk-Up",
                icon = Icons.Rounded.MusicNote,
                containerColor = BallEmerald,
                contentColor = Turf950,
                onClick = {
                    BallparkDjController.playFullWalkupWithPaIntro(
                        context = context,
                        teamName = team.name,
                        batter = LineupSlot.fromPlayer(player),
                    )
                },
            )
        }

        ExpressivePrimaryButton(
            text = "Collector Trading Card (.PNG & Printable .PDF)",
            icon = Icons.Rounded.PictureAsPdf,
            containerColor = BallEmerald,
            contentColor = Turf950,
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenTradingCard,
        )

        ExpressivePrimaryButton(
            text = "Export Showcase & Recruiting PDF",
            icon = Icons.Rounded.PictureAsPdf,
            containerColor = Gold400,
            contentColor = Turf950,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                reelScope.launch {
                    ShowcaseProfileExporter.generateAndShareShowcasePdf(context, card)
                }
            },
        )

        ExpressivePrimaryButton(
            text = "Edit Profile & Walk-Up Song",
            icon = Icons.Rounded.Edit,
            modifier = Modifier.fillMaxWidth(),
            onClick = onEditPlayer,
        )
    }
}

/**
 * Interactive Showcase & Combine Split Stopwatch (Home-to-1B, Catcher 2B Pop Time, 60-Yd Dash).
 */
@Composable
private fun CombineStopwatchCard(
    player: PlayerModel,
    onSaveBest: (PlayerModel) -> Unit,
) {
    var splitType by remember { mutableStateOf("h2f") } // "h2f" | "pop" | "sixty"
    var running by remember { mutableStateOf(false) }
    var startNano by remember { mutableLongStateOf(0L) }
    var elapsedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(running) {
        if (running) {
            while (running) {
                elapsedMs = (System.nanoTime() - startNano) / 1_000_000L
                delay(25L)
            }
        }
    }

    val curSec = elapsedMs / 1000.0
    val savedBest = when (splitType) {
        "pop" -> player.bestPopTimeSec
        "sixty" -> player.bestSixtyYdSec
        else -> player.bestHomeToFirstSec
    }

    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("Combine Stopwatch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            }
            if (savedBest > 0.0) {
                StatusCapsule(
                    text = "PB %.2fs".format(Locale.US, savedBest),
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                )
            }
        }

        SegmentedPillRow(
            options = listOf(
                "h2f" to "Home → 1B",
                "pop" to "2B Pop Time",
                "sixty" to "60-Yd Dash",
            ),
            selected = splitType,
            onSelect = {
                running = false
                elapsedMs = 0L
                splitType = it
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "%.2fs".format(Locale.US, curSec),
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (running) Gold400 else MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallActionPill(
                    text = if (running) "STOP" else "START",
                    containerColor = if (running) OutCrimson else BallEmerald,
                    contentColor = if (running) Color.White else Turf950,
                    onClick = {
                        if (!running) {
                            startNano = System.nanoTime()
                            elapsedMs = 0L
                            running = true
                        } else {
                            elapsedMs = (System.nanoTime() - startNano) / 1_000_000L
                            running = false
                        }
                    },
                )
                if (!running && curSec >= 1.10) {
                    SmallActionPill(
                        text = "Save PB",
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = {
                            val rounded = (curSec * 100.0).toInt() / 100.0
                            val updated = when (splitType) {
                                "pop" -> player.copy(bestPopTimeSec = rounded)
                                "sixty" -> player.copy(bestSixtyYdSec = rounded)
                                else -> player.copy(bestHomeToFirstSec = rounded)
                            }
                            onSaveBest(updated)
                        },
                    )
                }
            }
        }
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
                        text = "${summary.record} (${summary.gamesCount} GP)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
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

        // Spray Chart Viewer with Portrait Selector
        TonalListTile {
            Text(
                text = spraySummary.shadeAdvice,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = selectedSprayPlayerId == null,
                    onClick = { selectedSprayPlayerId = null },
                    label = { Text("Club") },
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SeasonTableRow(
                playerCol = "BATTER",
                cols = listOf("GP", "AB", "R", "H", "HR", "RBI", "BB", "K", "SB", "QAB%", "AVG", "OBP", "OPS", "wOBA", "BABIP", "HARD%", "LD%", "RISP", "SLAP/BUNT", "H→1B"),
                isHeader = true,
            )
            summary.battingRows.forEach { b ->
                SeasonTableRow(
                    playerCol = "#${b.number} ${b.name}",
                    cols = listOf(
                        "${b.gp}", "${b.ab}", "${b.r}", "${b.h}", "${b.hr}",
                        "${b.rbi}", "${b.bb}", "${b.k}", "${b.sb}", b.qabPct, b.avg, b.obp, b.ops, b.woba, b.babip, b.hardHitPct, b.lineDrivePct, b.rispAvg, b.shortGameSummary, b.avgHomeToFirstText,
                    ),
                )
            }
        }

        if (summary.pitchingRows.isNotEmpty()) {
            val teamTunnelRows = remember(team.id, state.games) {
                val staffIds = summary.pitchingRows.map { it.playerId }.toSet()
                val clubGames = state.games.filter { it.away.teamId == team.id || it.home.teamId == team.id }
                staffIds.flatMap { pid -> ScoreEngine.computePitchTunnelMatrix(pid, clubGames) }
                    .groupBy { it.sequenceLabel }
                    .map { (seq, list) ->
                        val tot = list.sumOf { it.sampleCount }.coerceAtLeast(1)
                        val wh = list.sumOf { it.whiffs }
                        val csw = list.sumOf { it.cswCount }
                        val bip = list.sumOf { it.bipCount }
                        val wk = list.sumOf { it.weakOrOutBipCount }
                        Triple(
                            "$seq (${tot}x)",
                            "Whiff ${((wh * 100.0) / tot).toInt()}% • CSW ${((csw * 100.0) / tot).toInt()}%",
                            if (bip > 0) "Weak/Out ${((wk * 100.0) / bip).toInt()}%" else "—",
                        )
                    }
                    .take(6)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SeasonTableRow(
                    playerCol = "PITCHER",
                    cols = listOf("APP", "IP", "P", "S%", "FPS%", "MPH", "H", "ER", "BB", "K", "ERA", "WHIP", "FIP", "BABIP", "HARD%", "SOFT%"),
                    isHeader = true,
                )
                summary.pitchingRows.forEach { p ->
                    SeasonTableRow(
                        playerCol = "#${p.number} ${p.name}",
                        cols = listOf(
                            "${p.app}", p.ip, "${p.pitches}", p.strikePct, p.fpsPct,
                            if (p.maxMph > 0) "${p.maxMph}" else "—",
                            "${p.h}", "${p.er}", "${p.bb}", "${p.k}", p.era, p.whip, p.fip, p.babipAgainst, p.hardHitAgainstPct, p.softContactPct,
                        ),
                    )
                }
            }

            if (teamTunnelRows.isNotEmpty()) {
                TonalListTile {
                    Text("Staff 2-Pitch Tunnel Effectiveness", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    teamTunnelRows.forEach { (seqLbl, cswLbl, weakLbl) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(seqLbl, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("$cswLbl • $weakLbl", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (summary.catcherRows.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SeasonTableRow(
                    playerCol = "CATCHER",
                    cols = listOf("INN", "CS", "SB", "CS%", "PB", "PB-FREE", "FRAME%", "POP PB"),
                    isHeader = true,
                )
                summary.catcherRows.forEach { c ->
                    SeasonTableRow(
                        playerCol = "#${c.number} ${c.name}",
                        cols = listOf(
                            "${c.inningsCaught}",
                            "${c.csRecorded}",
                            "${c.sbAllowed}",
                            c.csPct,
                            "${c.passedBalls}",
                            c.pbFreePct,
                            c.framingPct,
                            if (c.bestPopTimeSec > 0.0) "%.2fs".format(java.util.Locale.US, c.bestPopTimeSec) else "—",
                        ),
                    )
                }
            }
        }

        val activeDefenders = summary.defensiveRows.filter { it.totalChances > 0 || it.doublePlays > 0 }
        if (activeDefenders.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SeasonTableRow(
                    playerCol = "FIELDING",
                    cols = listOf("POS", "TC", "PO", "A", "E", "DP", "FPCT"),
                    isHeader = true,
                )
                activeDefenders.forEach { d ->
                    SeasonTableRow(
                        playerCol = "#${d.number} ${d.name}",
                        cols = listOf(
                            d.primaryPos,
                            "${d.totalChances}",
                            "${d.po}",
                            "${d.assists}",
                            "${d.errors}",
                            "${d.doublePlays}",
                            d.fpct,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun TournamentPitchPlannerBody(
    team: TeamModel,
    state: DiamondUiState,
    onOpenMultiTeamArmMonitor: () -> Unit = {},
) {
    var targetDate by remember { mutableStateOf(ScoreEngine.todayIso()) }
    val rows = remember(team, state.games, state.pitchRules, targetDate) {
        ScoreEngine.buildTournamentPitchBudget(team, state.games, state.pitchRules, targetDate)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Combined Rec + Travel + School Safety",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            SmallActionPill(
                text = "7d Multi-Club Monitor",
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = onOpenMultiTeamArmMonitor,
            )
        }
        DatePickerPillField(
            label = "Tournament Date",
            dateIso = targetDate,
            onDateSelected = { targetDate = it },
            modifier = Modifier.fillMaxWidth(),
        )

        rows.forEach { r ->
            val pl = team.players.find { it.id == r.playerId }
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
                            playerId = r.playerId,
                            number = r.number,
                            teamColorHex = team.colorHex,
                            photoUri = pl?.photoUri ?: "",
                            size = 44.dp,
                            cornerRadius = 12.dp,
                        )
                        Column {
                            Text(r.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(r.lastOutingSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    StatusCapsule(
                        text = if (r.eligibleToday) "READY" else "REST",
                        containerColor = if (r.eligibleToday) BallEmerald else OutCrimson,
                        contentColor = if (r.eligibleToday) Turf950 else Color.White,
                    )
                }
                if (r.eligibleToday) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("0d Rest: ≤${r.zeroDayRestBudget}P", style = MaterialTheme.typography.labelMedium, color = BallEmerald, fontWeight = FontWeight.Bold)
                        Text("1d Rest: ≤${r.oneDayRestBudget}P", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        Text("Max: ${r.dailyMaxBudget}P", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
    var levelFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var rosterDepth by remember { mutableStateOf("active") }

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
    val orgSections = remember(filteredClubs, state.favoriteMlbIds, state.mlbDirectory) {
        com.chadgeist.diamondscorekeeper.network.MlbStatsClient.groupDirectoryByOrganization(
            clubs = filteredClubs,
            favoriteMlbIds = state.favoriteMlbIds,
            fullDirectory = state.mlbDirectory,
        )
    }
    var expandedOrgIds by remember(orgSections.size) {
        val defaultStarred = orgSections.filter { it.isStarred }.map { it.parentOrgId }.toSet()
        mutableStateOf(defaultStarred.ifEmpty { setOfNotNull(orgSections.firstOrNull()?.parentOrgId) })
    }

    ProBottomSheet(
        title = "30 MLB Organizations & 120 Affiliates",
        subtitle = "Each MLB organization is grouped in its own section (MLB → AAA → AA → A+ → A).",
        onDismiss = onDismiss,
    ) {
        state.syncStatusMessage?.let { msg ->
            Text(msg, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }

        ModernTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Search Organization or Affiliate (e.g. Phillies, Pirates, IronPigs)",
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("ALL", "MLB", "AAA", "AA", "A+", "A").forEach { lvl ->
                FilterChip(selected = levelFilter == lvl, onClick = { levelFilter = lvl }, label = { Text(lvl) })
            }
        }

        SegmentedPillRow(
            options = listOf(
                "active" to "Active",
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
                text = "${orgSections.size} Organizations • ${filteredClubs.size} Clubs",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val allOpen = expandedOrgIds.size >= orgSections.size
                SmallActionPill(
                    text = if (allOpen) "Collapse" else "Expand All",
                    onClick = {
                        expandedOrgIds = if (allOpen) emptySet() else orgSections.map { it.parentOrgId }.toSet()
                    },
                )
                SmallActionPill(
                    text = "Sync Starred",
                    icon = Icons.Rounded.CloudDownload,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    enabled = filteredClubs.isNotEmpty() && state.syncingClubIds.isEmpty(),
                    onClick = {
                        val starredTargets = orgSections.filter { it.isStarred }.flatMap { it.clubs }.ifEmpty { filteredClubs.take(10) }
                        vm.syncBulkMlbClubs(starredTargets, rosterDepth)
                    },
                )
            }
        }

        if (state.isLoadingDirectory) {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        val forceAutoExpand = searchQuery.isNotBlank() || levelFilter != "ALL"

        orgSections.forEach { org ->
            val isOpen = forceAutoExpand || org.parentOrgId in expandedOrgIds
            val savedCount = org.clubs.count { it.mlbId in savedMlbIds }
            val anySyncing = org.clubs.any { it.mlbId in state.syncingClubIds }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (org.isStarred) Modifier.border(1.2.dp, Gold400.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                        else Modifier
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Organization Header Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                expandedOrgIds = if (org.parentOrgId in expandedOrgIds) {
                                    expandedOrgIds - org.parentOrgId
                                } else {
                                    expandedOrgIds + org.parentOrgId
                                }
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TeamCrestBadge(shortName = org.orgAbbr, colorHex = org.colorHex, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (org.isStarred) "★ " else ""}${org.orgName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val subParts = buildList {
                                    if (org.divisionName.isNotBlank()) add(org.divisionName)
                                    add("${org.clubs.size} Clubs")
                                    if (savedCount > 0) add("$savedCount/${org.clubs.size} Saved")
                                }
                                Text(
                                    text = subParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SmallActionPill(
                                text = if (anySyncing) "Syncing..." else "Sync Org",
                                containerColor = if (savedCount == org.clubs.size) BallEmerald.copy(alpha = 0.24f) else Gold400,
                                contentColor = Turf950,
                                enabled = !anySyncing,
                                onClick = { vm.syncBulkMlbClubs(org.clubs, rosterDepth) },
                            )
                            Icon(
                                imageVector = if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (isOpen) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    // Indented MLB -> AAA -> AA -> A+ -> A Affiliate Rows inside this Organization
                    AnimatedVisibility(visible = isOpen) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            org.clubs.forEach { club ->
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
                                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        ) {
                                            StatusCapsule(
                                                text = club.levelCode,
                                                containerColor = parseHexColor(club.colorHex),
                                                contentColor = Color.White,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${club.name} (${club.abbreviation})",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (club.divisionName.isNotBlank()) {
                                                    Text(
                                                        text = club.divisionName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            SmallActionPill(
                                                text = "IL/40",
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                onClick = { vm.openClubRosterStatus(club) },
                                            )
                                            IconButton(onClick = { vm.toggleFavoriteMlbClub(club.mlbId) }, modifier = Modifier.size(30.dp)) {
                                                Icon(
                                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                    contentDescription = "Star",
                                                    tint = if (isFav) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            SmallActionPill(
                                                text = when {
                                                    isSyncing -> "..."
                                                    isSaved -> "Update"
                                                    else -> "Sync"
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
    var division by remember { mutableStateOf(initial?.division ?: "Travel / League") }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: "#183829") }

    ProBottomSheet(
        title = if (initial == null) "New Club" else "Edit Club",
        onDismiss = onDismiss,
    ) {
        ExpressiveHeroCard(useMacroBaseballPhoto = true, contentPadding = PaddingValues(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TeamCrestBadge(
                    shortName = shortName.ifBlank { name.take(4).ifBlank { "CLB" } },
                    colorHex = colorHex,
                    size = 48.dp,
                )
                Column {
                    Text(name.ifBlank { "Ballclub Name" }, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    Text(division.ifBlank { sport.uppercase() }, style = MaterialTheme.typography.labelSmall, color = Turf100)
                }
            }
        }

        SegmentedPillRow(
            options = listOf("baseball" to "Baseball", "softball" to "Fastpitch"),
            selected = sport,
            onSelect = { sport = it },
        )
        ModernTextField(value = name, onValueChange = { name = it }, label = "Club Name", modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModernTextField(
                value = shortName,
                onValueChange = { shortName = it.take(4).uppercase() },
                label = "Code",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = division,
                onValueChange = { division = it },
                label = "Division",
                modifier = Modifier.weight(1.4f),
            )
        }

        TeamColorSwatchPicker(selectedHex = colorHex, onSelectHex = { colorHex = it })

        ExpressivePrimaryButton(
            text = "Save Club",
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

@Composable
private fun PlayerEditorSheet(
    initial: PlayerModel?,
    teamName: String,
    teamColorHex: String,
    onDismiss: () -> Unit,
    onSave: (PlayerModel) -> Unit,
) {
    val context = LocalContext.current
    val tempId = remember { initial?.id ?: "pl_${System.currentTimeMillis()}" }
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
    var walkupStartSec by remember { mutableStateOf(initial?.walkupStartSec ?: 0) }
    var walkupDurationSec by remember { mutableStateOf(initial?.walkupDurationSec ?: 12) }
    var photoUri by remember { mutableStateOf(initial?.photoUri ?: "") }

    val snapPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            PlayerPhotoManager.persistCameraBitmap(context, tempId, bmp)?.let { photoUri = it }
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            PlayerPhotoManager.persistGalleryPhoto(context, tempId, uri)?.let { photoUri = it }
        }
    }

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
        title = if (initial == null) "Add Player" else "Edit Player",
        onDismiss = {
            BallparkDjController.stopImmediate()
            onDismiss()
        },
    ) {
        // Portrait Headshot Picker Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlayerPortraitAvatar(
                playerId = tempId,
                number = number.ifBlank { "0" },
                teamColorHex = teamColorHex,
                photoUri = photoUri,
                size = 68.dp,
                cornerRadius = 18.dp,
                modifier = Modifier.clickable { snapPhotoLauncher.launch(null) },
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallActionPill(
                        text = "Camera",
                        icon = Icons.Rounded.PhotoCamera,
                        onClick = { snapPhotoLauncher.launch(null) },
                    )
                    SmallActionPill(
                        text = "Gallery",
                        icon = Icons.Rounded.PhotoLibrary,
                        onClick = { pickPhotoLauncher.launch("image/*") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(
                        value = number,
                        onValueChange = { number = it.take(3) },
                        label = "#",
                        modifier = Modifier.width(74.dp),
                    )
                    ModernTextField(
                        value = age,
                        onValueChange = { age = it.filter(Char::isDigit) },
                        label = "Age",
                        modifier = Modifier.width(82.dp),
                    )
                }
            }
        }

        ModernTextField(
            value = name,
            onValueChange = { name = it },
            label = "Player Name",
            modifier = Modifier.fillMaxWidth(),
        )

        SegmentedPillRow(
            options = listOf("R" to "Bats R", "L" to "Bats L", "S" to "Switch"),
            selected = bats,
            onSelect = { bats = it },
        )
        SegmentedPillRow(
            options = listOf("R" to "Throws R", "L" to "Throws L"),
            selected = throwsHand,
            onSelect = { throwsHand = it },
        )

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
            label = "Secondary Pos",
            modifier = Modifier.fillMaxWidth(),
        )

        Text("Walk-Up Song & Bluetooth PA Intro (BallparkDJ Studio)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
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

        if (walkupTheme == "custom") {
            val friendlyTrackName = remember(walkupUri) {
                if (walkupUri.isBlank()) "No MP3/M4A file selected yet"
                else runCatching {
                    val u = Uri.parse(walkupUri)
                    var display = ""
                    context.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) display = c.getString(0).orEmpty()
                    }
                    display.ifBlank { u.lastPathSegment?.substringAfterLast('/') ?: "Custom Walk-Up Track" }
                }.getOrDefault("Custom Walk-Up Track")
            }

            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SELECTED TRACK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                        Text(friendlyTrackName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SmallActionPill(
                        text = "Change MP3",
                        icon = Icons.Rounded.MusicNote,
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Chorus Drop Start: %d:%02d".format(walkupStartSec / 60, walkupStartSec % 60),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallActionPill(text = "-5s", onClick = { walkupStartSec = (walkupStartSec - 5).coerceAtLeast(0) })
                        SmallActionPill(text = "-1s", onClick = { walkupStartSec = (walkupStartSec - 1).coerceAtLeast(0) })
                        SmallActionPill(text = "+1s", onClick = { walkupStartSec = (walkupStartSec + 1).coerceAtMost(240) })
                        SmallActionPill(text = "+5s", onClick = { walkupStartSec = (walkupStartSec + 5).coerceAtMost(240) })
                    }
                }
                Slider(
                    value = walkupStartSec.toFloat().coerceIn(0f, 180f),
                    onValueChange = { walkupStartSec = it.toInt() },
                    valueRange = 0f..180f,
                )

                Text(
                    text = "Play Duration (Auto 2.2s Smooth Fade-Out)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(8, 12, 15, 20).forEach { sec ->
                        FilterChip(
                            selected = walkupDurationSec == sec,
                            onClick = { walkupDurationSec = sec },
                            label = { Text("${sec}s") },
                        )
                    }
                }
            }
        }

        if (walkupTheme.isNotBlank()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallActionPill(
                    text = "Preview Music",
                    icon = Icons.Rounded.PlayArrow,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = {
                        if (walkupTheme == "custom" && walkupUri.isNotBlank()) {
                            BallparkDjController.playCustomUriClip(
                                context = context,
                                uriStr = walkupUri,
                                label = "Preview: $name",
                                startSec = walkupStartSec,
                                maxSeconds = walkupDurationSec,
                            )
                        } else {
                            BallparkDjController.playStinger(context, walkupTheme.ifBlank { "charge" })
                        }
                    },
                )
                SmallActionPill(
                    text = "🎤 Test PA + Auto-Duck",
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    onClick = {
                        val previewSlot = LineupSlot(
                            playerId = tempId,
                            number = number.ifBlank { "7" },
                            name = name.ifBlank { "Batter" },
                            primaryPos = primaryPos,
                            startPos = primaryPos,
                            walkupTheme = walkupTheme,
                            walkupUri = walkupUri,
                            walkupStartSec = walkupStartSec,
                            walkupDurationSec = walkupDurationSec,
                        )
                        BallparkDjController.playFullWalkupWithPaIntro(context, teamName, previewSlot)
                    },
                )
                SmallActionPill(
                    text = "🎤 Fade → PA",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = {
                        val previewSlot = LineupSlot(
                            playerId = tempId,
                            number = number.ifBlank { "7" },
                            name = name.ifBlank { "Batter" },
                            primaryPos = primaryPos,
                            startPos = primaryPos,
                            walkupTheme = walkupTheme,
                            walkupUri = walkupUri,
                            walkupStartSec = walkupStartSec,
                            walkupDurationSec = walkupDurationSec,
                        )
                        BallparkDjController.playFullWalkupWithPaIntro(context, teamName, previewSlot, fadeThenPa = true)
                    },
                )
                SmallActionPill(
                    text = "Fade Stop",
                    icon = Icons.Rounded.Stop,
                    onClick = { BallparkDjController.fadeOutAndStop() },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Two-Way Pitcher / DH", style = MaterialTheme.typography.bodyMedium)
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
                        id = tempId,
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
                        walkupStartSec = if (walkupTheme == "custom") walkupStartSec else 0,
                        walkupDurationSec = walkupDurationSec.coerceIn(6, 25),
                        photoUri = photoUri,
                        bestHomeToFirstSec = initial?.bestHomeToFirstSec ?: 0.0,
                        bestPopTimeSec = initial?.bestPopTimeSec ?: 0.0,
                        bestSixtyYdSec = initial?.bestSixtyYdSec ?: 0.0,
                    )
                )
            },
        )
    }
}
