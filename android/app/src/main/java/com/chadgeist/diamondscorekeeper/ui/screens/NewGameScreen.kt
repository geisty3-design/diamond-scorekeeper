package com.chadgeist.diamondscorekeeper.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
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
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.DiamondTab
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.DatePickerPillField
import com.chadgeist.diamondscorekeeper.ui.components.DefensiveRotationSheet
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveHeroCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.LineupOptimizerSheet
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.NfcLineupExchangeSheet
import com.chadgeist.diamondscorekeeper.ui.components.PlayerPortraitAvatar
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamColorSwatchPicker
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.LineupCardOcrScanner
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewGameScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    var sport by remember { mutableStateOf("baseball") }
    val presetsForSport = remember(sport) { Presets.RULE_PRESETS.filter { it.sport == sport } }
    var presetId by remember { mutableStateOf("bb-ll-majors") }
    var rules by remember {
        mutableStateOf(Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules)
    }
    var showRuleOverrides by remember { mutableStateOf(false) }
    var showOcrScannerSheet by remember { mutableStateOf(false) }
    var showNfcTapSheet by remember { mutableStateOf(false) }
    var tappedAwayOverride by remember { mutableStateOf<Pair<String, GameSideSetup>?>(null) }
    var tappedHomeOverride by remember { mutableStateOf<Pair<String, GameSideSetup>?>(null) }
    var showDefenseRotationSheet by remember { mutableStateOf(false) }
    var showLineupOptimizerSheet by remember { mutableStateOf(false) }

    var dateStr by remember { mutableStateOf(ScoreEngine.todayIso()) }
    var location by remember { mutableStateOf("Field 1") }

    val sportTeams = remember(state.teams, sport) {
        state.teams.filter { it.sport == sport }.ifEmpty { state.teams }
    }

    var awayTeamId by remember(sportTeams) {
        mutableStateOf(sportTeams.getOrNull(0)?.id ?: "")
    }
    var homeTeamId by remember(sportTeams) {
        mutableStateOf(sportTeams.getOrNull(1)?.id ?: sportTeams.getOrNull(0)?.id ?: "")
    }

    val awayTeam = sportTeams.find { it.id == awayTeamId }
    val homeTeam = sportTeams.find { it.id == homeTeamId }

    var awaySpId by remember(awayTeam) {
        mutableStateOf(
            awayTeam?.players?.firstOrNull { it.primaryPos == "P" }?.id
                ?: awayTeam?.players?.firstOrNull()?.id
                ?: ""
        )
    }
    var homeSpId by remember(homeTeam) {
        mutableStateOf(
            homeTeam?.players?.firstOrNull { it.primaryPos == "P" }?.id
                ?: homeTeam?.players?.firstOrNull()?.id
                ?: ""
        )
    }

    var awaySetup by remember { mutableStateOf<GameSideSetup?>(null) }
    var homeSetup by remember { mutableStateOf<GameSideSetup?>(null) }
    var editingLineupSide by remember { mutableStateOf("away") }
    var slateDateInput by remember(state.scheduleDate) { mutableStateOf(state.scheduleDate) }

    LaunchedEffect(Unit) {
        if (state.scheduledProGames.isEmpty() && state.scheduleStatusNote.isBlank()) {
            vm.loadProSchedule(dateStr)
        }
    }

    LaunchedEffect(awayTeam, rules.lineupMode, rules.fourOutfielders, rules.twoWayDH, awaySpId) {
        if (awayTeam != null) {
            val tapped = tappedAwayOverride
            awaySetup = if (tapped != null && tapped.first == awayTeam.id) {
                tapped.second
            } else {
                vm.buildDefaultSideSetup(awayTeam, rules, awaySpId)
            }
        }
    }

    LaunchedEffect(homeTeam, rules.lineupMode, rules.fourOutfielders, rules.twoWayDH, homeSpId) {
        if (homeTeam != null) {
            val tapped = tappedHomeOverride
            homeSetup = if (tapped != null && tapped.first == homeTeam.id) {
                tapped.second
            } else {
                vm.buildDefaultSideSetup(homeTeam, rules, homeSpId)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Photographic Stadium Matchup Header Banner (Zero Instructional Clutter!)
        ExpressiveHeroCard(contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallActionPill(
                        text = "Games",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                        onClick = { vm.selectTab(DiamondTab.GAMES) },
                    )
                    StatusCapsule(text = "NEW MATCHUP", containerColor = Gold400, contentColor = Turf950)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SmallActionPill(
                        text = "NFC Tap",
                        icon = Icons.Rounded.Nfc,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = { showNfcTapSheet = true },
                    )
                    SmallActionPill(
                        text = "Scan Card",
                        icon = Icons.Rounded.DocumentScanner,
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                        onClick = { showOcrScannerSheet = true },
                    )
                }
            }

            if (awayTeam != null && homeTeam != null) {
                val awayAce = awayTeam.players.find { it.id == awaySpId } ?: awayTeam.players.firstOrNull()
                val homeAce = homeTeam.players.find { it.id == homeSpId } ?: homeTeam.players.firstOrNull()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerPortraitAvatar(
                            playerId = awayAce?.id ?: "",
                            number = awayAce?.number ?: "",
                            teamColorHex = awayTeam.colorHex,
                            photoUri = awayAce?.photoUri ?: "",
                            size = 54.dp,
                        )
                        Column {
                            Text(awayTeam.shortName, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text(awayAce?.name ?: "TBD", style = MaterialTheme.typography.labelSmall, color = Turf100, maxLines = 1)
                        }
                    }
                    Text("AT", style = MaterialTheme.typography.labelLarge, color = Gold400, fontWeight = FontWeight.ExtraBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(homeTeam.shortName, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text(homeAce?.name ?: "TBD", style = MaterialTheme.typography.labelSmall, color = Turf100, maxLines = 1)
                        }
                        PlayerPortraitAvatar(
                            playerId = homeAce?.id ?: "",
                            number = homeAce?.number ?: "",
                            teamColorHex = homeTeam.colorHex,
                            photoUri = homeAce?.photoUri ?: "",
                            size = 54.dp,
                        )
                    }
                }
            }
        }

        // 2. Live MLB & MiLB Daily Slate
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Live Pro Slate", style = MaterialTheme.typography.titleMedium)
                if (state.isLoadingSchedule || state.isAutoLaunchingProGame) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DatePickerPillField(
                    label = "Slate",
                    dateIso = slateDateInput,
                    onDateSelected = { picked ->
                        slateDateInput = picked
                        vm.loadProSchedule(picked)
                    },
                    modifier = Modifier.weight(1f),
                )
                SmallActionPill(
                    text = "Refresh",
                    icon = Icons.Rounded.Bolt,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { vm.loadProSchedule(slateDateInput) },
                )
                SmallActionPill(
                    text = "Jul 4",
                    onClick = {
                        slateDateInput = "2026-07-04"
                        vm.loadProSchedule("2026-07-04")
                    },
                )
            }

            state.scheduledProGames.take(10).forEach { sched ->
                val isFav = sched.awayMlbId in state.favoriteMlbIds || sched.homeMlbId in state.favoriteMlbIds
                TonalListTile(
                    onClick = { if (!state.isAutoLaunchingProGame) vm.autoSetupAndLaunchProGame(sched) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusCapsule(
                                    text = sched.levelCode,
                                    containerColor = if (isFav) Gold400 else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (isFav) Turf950 else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = "${sched.awayAbbr} @ ${sched.homeAbbr}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                if (sched.venueName.isNotBlank()) {
                                    Text(
                                        text = "• ${sched.venueName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (sched.awayProbablePitcherName.isNotBlank() || sched.homeProbablePitcherName.isNotBlank()) {
                                Text(
                                    text = "${sched.awayProbablePitcherName.ifBlank { "TBD" }} vs ${sched.homeProbablePitcherName.ifBlank { "TBD" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Launch", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // 3. League Preset, Date, Ballpark Weather & Time Cutoff
        BentoCard {
            SegmentedPillRow(
                options = listOf("baseball" to "Baseball", "softball" to "Fastpitch"),
                selected = sport,
                onSelect = { nextSport ->
                    sport = nextSport
                    val defaultPreset = Presets.RULE_PRESETS.first { it.sport == nextSport }
                    presetId = defaultPreset.id
                    rules = defaultPreset.rules
                },
            )

            val groupedByBody = remember(presetsForSport) {
                presetsForSport.groupBy { it.governingBody.ifBlank { "Standard Rulesets" } }
            }
            var selectedBodyFilter by remember(sport) { mutableStateOf("ALL") }
            val activePreset = remember(presetsForSport, presetId) {
                presetsForSport.find { it.id == presetId }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = selectedBodyFilter == "ALL",
                    onClick = { selectedBodyFilter = "ALL" },
                    label = { Text("All Organizations (${presetsForSport.size})") },
                )
                groupedByBody.keys.forEach { body ->
                    FilterChip(
                        selected = selectedBodyFilter == body,
                        onClick = { selectedBodyFilter = body },
                        label = { Text(body) },
                    )
                }
            }

            groupedByBody
                .filter { (body, _) -> selectedBodyFilter == "ALL" || selectedBodyFilter == body }
                .forEach { (bodyName, bodyPresets) ->
                    Text(
                        text = bodyName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        bodyPresets.forEach { preset ->
                            FilterChip(
                                selected = preset.id == presetId,
                                onClick = {
                                    presetId = preset.id
                                    rules = preset.rules
                                },
                                label = { Text(preset.badge, fontWeight = FontWeight.SemiBold) },
                            )
                        }
                    }
                }

            if (activePreset != null) {
                Text(
                    text = "${activePreset.name}${if (rules.coachPitch) " • ${rules.coachPitchMaxPitches}-Pitch Cap (Zero Kid Pitch Pollution)" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DatePickerPillField(
                    label = "Date",
                    dateIso = dateStr,
                    onDateSelected = { dateStr = it },
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = "Ballpark",
                    modifier = Modifier.weight(1f),
                )
            }

            // Live Ballpark Weather Stamp + Season/Tournament Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallActionPill(
                    text = if (rules.weatherSummary.isBlank()) "Stamp Weather"
                    else "${rules.weatherSummary}${if (rules.windMph > 0) " • ${rules.windMph}mph ${rules.windDirLabel}" else ""}",
                    icon = Icons.Rounded.WbSunny,
                    containerColor = if (rules.weatherSummary.isNotBlank()) Gold400.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = {
                        vm.fetchBallparkWeather(location) { snap ->
                            rules = rules.copy(
                                weatherSummary = snap.summaryStamp,
                                windMph = snap.windMph,
                                windDirLabel = snap.windDirLabel,
                                windAngleDeg = snap.windAngleDeg,
                            )
                        }
                    },
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("Spring Rec", "Weekend Tourney", "Playoffs", "MLB 2026").forEach { presetTag ->
                    FilterChip(
                        selected = rules.seasonTag == presetTag,
                        onClick = {
                            rules = rules.copy(seasonTag = if (rules.seasonTag == presetTag) "" else presetTag)
                        },
                        label = { Text(presetTag) },
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple("Untimed", 0, 0),
                    Triple("1:30 Clock", 90, 0),
                    Triple("1:45 No-New", 105, 0),
                    Triple("1:45 / 2:00 Drop", 105, 120),
                    Triple("2:00 No-New", 120, 0),
                ).forEach { (lbl, noNew, drop) ->
                    FilterChip(
                        selected = rules.noNewInningMin == noNew && rules.dropDeadMin == drop,
                        onClick = { rules = rules.copy(noNewInningMin = noNew, dropDeadMin = drop) },
                        label = { Text(lbl) },
                    )
                }
            }

            // Collapsible Rule Summary Bar
            val ruleSummary = remember(rules) {
                buildString {
                    append("${rules.innings} Inn • ${rules.lineupMode.uppercase()}")
                    if (rules.coachPitch) append(" • Coach Pitch (${rules.coachPitchMaxPitches}P Cap)")
                    if (rules.noNewInningMin > 0) append(" • ${rules.noNewInningMin}m")
                    if (rules.runCapPerInning > 0) append(" • ${rules.runCapPerInning}R Cap")
                    if (rules.proRules) append(" • Pro Clock/ABS")
                    if (rules.trackPitchLimits && !rules.coachPitch) append(" • Pitch Smart")
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showRuleOverrides = !showRuleOverrides },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(ruleSummary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    Icon(
                        imageVector = if (showRuleOverrides) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Customize Rules",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            AnimatedVisibility(visible = showRuleOverrides) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SegmentedPillRow(
                        options = listOf(
                            "continuous" to "Continuous",
                            "dh" to "Pro DH",
                            "standard9" to "Bat 9",
                            "dpflex" to "DP/FLEX",
                        ),
                        selected = rules.lineupMode,
                        onSelect = { rules = rules.copy(lineupMode = it) },
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModernTextField(
                            value = rules.innings.toString(),
                            onValueChange = { v ->
                                v.filter(Char::isDigit).toIntOrNull()?.let { inn ->
                                    rules = rules.copy(innings = inn.coerceIn(1, 15))
                                }
                            },
                            label = "Innings",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = rules.runCapPerInning.toString(),
                            onValueChange = { v ->
                                val cap = v.filter(Char::isDigit).toIntOrNull() ?: 0
                                rules = rules.copy(runCapPerInning = cap.coerceIn(0, 20))
                            },
                            label = "Run Cap / Inn",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    RuleSwitchRow(
                        title = "Pro Pitch Clock, Disengagements & ABS",
                        checked = rules.proRules,
                        onCheckedChange = { on ->
                            rules = rules.copy(
                                proRules = on,
                                threeBatterMinimum = on,
                                disengagementLimit = if (on) 2 else 0,
                                moundVisitLimit = if (on) 4 else 0,
                                absChallengeLimit = if (on) 2 else 0,
                                replayChallengeLimit = if (on) 1 else 0,
                            )
                        },
                    )
                    RuleSwitchRow(
                        title = "Pitch Smart Rest Alerts",
                        checked = rules.trackPitchLimits,
                        onCheckedChange = { rules = rules.copy(trackPitchLimits = it) },
                    )
                    RuleSwitchRow(
                        title = "Extra-Inning Runner on 2B",
                        checked = rules.tiebreakerRunnerOn2nd,
                        onCheckedChange = { rules = rules.copy(tiebreakerRunnerOn2nd = it) },
                    )
                    RuleSwitchRow(
                        title = "Dropped 3rd Strike",
                        checked = rules.droppedThirdStrike,
                        onCheckedChange = { rules = rules.copy(droppedThirdStrike = it) },
                    )
                    RuleSwitchRow(
                        title = "8U Coach / Machine Pitch (No Walks, 0 Kid Pitch Stats)",
                        checked = rules.coachPitch,
                        onCheckedChange = { on ->
                            rules = rules.copy(
                                coachPitch = on,
                                allowWalks = if (on) false else true,
                                trackPitchLimits = if (on) false else rules.trackPitchLimits,
                            )
                        },
                    )
                    if (rules.coachPitch) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Coach Pitch Max Cap:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            listOf(5, 6, 7).forEach { capOpt ->
                                FilterChip(
                                    selected = rules.coachPitchMaxPitches == capOpt,
                                    onClick = { rules = rules.copy(coachPitchMaxPitches = capOpt) },
                                    label = { Text("$capOpt Pitches") },
                                )
                            }
                        }
                    }
                    RuleSwitchRow(
                        title = "4 Outfielders",
                        checked = rules.fourOutfielders,
                        onCheckedChange = { rules = rules.copy(fourOutfielders = it) },
                    )
                }
            }
        }

        // 4. Photographic Club & Starting Pitcher Selector
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Clubs & Probable Starters", style = MaterialTheme.typography.titleMedium)
                SmallActionPill(
                    text = "Scan Card",
                    icon = Icons.Rounded.DocumentScanner,
                    onClick = { showOcrScannerSheet = true },
                )
            }

            TeamAndPitcherSelector(
                label = "VISITOR",
                teams = sportTeams,
                favoriteMlbIds = state.favoriteMlbIds,
                selectedTeam = awayTeam,
                onSelectTeam = { awayTeamId = it.id },
                selectedPitcherId = awaySpId,
                onSelectPitcher = { awaySpId = it },
            )

            Spacer(Modifier.height(4.dp))

            TeamAndPitcherSelector(
                label = "HOME",
                teams = sportTeams,
                favoriteMlbIds = state.favoriteMlbIds,
                selectedTeam = homeTeam,
                onSelectTeam = { homeTeamId = it.id },
                selectedPitcherId = homeSpId,
                onSelectPitcher = { homeSpId = it },
            )
        }

        // 5. Photographic Starting Lineup Cards
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Lineups", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallActionPill(
                        text = "Smart Order",
                        icon = Icons.Rounded.Bolt,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { showLineupOptimizerSheet = true },
                    )
                    if (rules.lineupMode == "continuous") {
                        SmallActionPill(
                            text = "Fair-Play",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = {
                                if (awayTeam != null) awaySetup = vm.buildDefaultSideSetup(awayTeam, rules, awaySpId, useSeasonFairPlay = true)
                                if (homeTeam != null) homeSetup = vm.buildDefaultSideSetup(homeTeam, rules, homeSpId, useSeasonFairPlay = true)
                                vm.showToast("Balanced Fair-Play defense")
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SegmentedPillRow(
                    options = listOf(
                        "away" to (awaySetup?.shortName ?: "AWAY"),
                        "home" to (homeSetup?.shortName ?: "HOME"),
                    ),
                    selected = editingLineupSide,
                    onSelect = { editingLineupSide = it },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                SmallActionPill(
                    text = "6-Inn + Fence PDF",
                    icon = Icons.Rounded.PictureAsPdf,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = { showDefenseRotationSheet = true },
                )
            }

            val activeSetup = if (editingLineupSide == "away") awaySetup else homeSetup
            val activeTeamColor = if (editingLineupSide == "away") {
                awayTeam?.colorHex ?: "#183829"
            } else {
                homeTeam?.colorHex ?: "#183829"
            }

            if (activeSetup != null) {
                if (rules.lineupMode == "dpflex") {
                    val dpSlot = activeSetup.lineup.firstOrNull { !it.isFlexOnly && it.startPos == "DP" }
                    val flexSlot = activeSetup.lineup.firstOrNull { it.isFlexOnly }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Gold400.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "10-Slot Fastpitch DP ↔ FLEX Linkage Active",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "DP: ${dpSlot?.let { "#${it.number} ${it.name} (Bats Only)" } ?: "Tap a slot pill → DP"}  ↔  FLEX (#10): ${flexSlot?.let { "#${it.number} ${it.name} (${it.startPos.ifBlank { "P" }} Defense Only)" } ?: "Auto-assigned Starter"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val posChoices = remember(rules.fourOutfielders, rules.lineupMode) {
                    buildList {
                        addAll(listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF"))
                        if (rules.fourOutfielders) add("SF")
                        if (rules.lineupMode == "dh") add("DH")
                        if (rules.lineupMode == "dpflex") add("DP")
                        add("BN")
                    }
                }

                activeSetup.lineup.forEachIndexed { idx, slot ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PlayerPortraitAvatar(
                                    playerId = slot.playerId,
                                    number = slot.number,
                                    teamColorHex = activeTeamColor,
                                    photoUri = slot.photoUri,
                                    size = 44.dp,
                                    cornerRadius = 13.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (slot.isFlexOnly) "FLEX • ${slot.name}" else "${idx + 1}. ${slot.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${slot.bats}/${slot.throwsHand} • Age ${slot.age}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SmallActionPill(
                                    text = slot.startPos.ifBlank { "BN" },
                                    onClick = {
                                        val nextIdx = (posChoices.indexOf(slot.startPos) + 1) % posChoices.size
                                        val nextPos = posChoices[nextIdx]
                                        val updated = updateSlotPosition(activeSetup, idx, nextPos)
                                        if (editingLineupSide == "away") awaySetup = updated else homeSetup = updated
                                    },
                                )
                                IconButton(
                                    enabled = idx > 0,
                                    onClick = {
                                        val updated = swapLineupOrder(activeSetup, idx, idx - 1)
                                        if (editingLineupSide == "away") awaySetup = updated else homeSetup = updated
                                    },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Up", modifier = Modifier.size(17.dp))
                                }
                                IconButton(
                                    enabled = idx < activeSetup.lineup.lastIndex,
                                    onClick = {
                                        val updated = swapLineupOrder(activeSetup, idx, idx + 1)
                                        if (editingLineupSide == "away") awaySetup = updated else homeSetup = updated
                                    },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Down", modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        ExpressivePrimaryButton(
            text = "Play Ball",
            icon = Icons.Rounded.PlayArrow,
            modifier = Modifier.fillMaxWidth(),
            enabled = awaySetup != null && homeSetup != null,
            onClick = {
                val a = awaySetup ?: return@ExpressivePrimaryButton
                val h = homeSetup ?: return@ExpressivePrimaryButton
                vm.createAndStartGame(
                    sport = sport,
                    presetId = presetId,
                    rules = rules,
                    date = dateStr,
                    location = location,
                    awaySetup = a,
                    homeSetup = h,
                )
            },
        )

        Spacer(Modifier.height(86.dp))
    }

    if (showDefenseRotationSheet) {
        val rotTeam = if (editingLineupSide == "away") awayTeam else homeTeam
        val rotSp = if (editingLineupSide == "away") awaySpId else homeSpId
        if (rotTeam != null) {
            DefensiveRotationSheet(
                team = rotTeam,
                initialInnings = rules.innings.coerceIn(4, 9),
                initialFourOutfielders = rules.fourOutfielders,
                startingPitcherId = rotSp,
                gameMetaLabel = "$dateStr • $location",
                onApplyInningOneDefense = { posToPlayerId ->
                    val targetSetup = if (editingLineupSide == "away") awaySetup else homeSetup
                    if (targetSetup != null) {
                        val playerToPos = posToPlayerId.entries.associate { (pos, pid) -> pid to pos }
                        val newLineup = targetSetup.lineup.map { sl ->
                            sl.copy(startPos = playerToPos[sl.playerId] ?: "BN")
                        }
                        val updated = targetSetup.copy(
                            lineup = newLineup,
                            defense = posToPlayerId,
                        )
                        if (editingLineupSide == "away") awaySetup = updated else homeSetup = updated
                    }
                },
                onDismiss = { showDefenseRotationSheet = false },
            )
        }
    }

    if (showNfcTapSheet) {
        val beamTeam = if (editingLineupSide == "home") homeTeam else awayTeam
        val beamSetup = if (editingLineupSide == "home") homeSetup else awaySetup
        val beamSp = if (editingLineupSide == "home") homeSpId else awaySpId
        NfcLineupExchangeSheet(
            title = "NFC Plate-Meeting Lineup Tap",
            outboundTeam = beamTeam,
            outboundSetup = beamSetup,
            outboundSpId = beamSp,
            allowTargetSidePick = true,
            initialTargetSide = if (editingLineupSide == "away") "home" else "away",
            onLineupReceived = { packet, assignSide ->
                vm.saveTeam(packet.team)
                sport = packet.team.sport
                if (assignSide == "away") {
                    tappedAwayOverride = packet.team.id to packet.setup
                    awayTeamId = packet.team.id
                    if (packet.startingPitcherId.isNotBlank()) awaySpId = packet.startingPitcherId
                    awaySetup = packet.setup
                } else {
                    tappedHomeOverride = packet.team.id to packet.setup
                    homeTeamId = packet.team.id
                    if (packet.startingPitcherId.isNotBlank()) homeSpId = packet.startingPitcherId
                    homeSetup = packet.setup
                }
                vm.showToast("Loaded ${packet.team.shortName} starting lineup into ${if (assignSide == "away") "Visitor" else "Home"}!")
            },
            onHandoffReceived = { rawJson ->
                vm.importOrMergeGameHandoff(rawJson)
            },
            onToast = { vm.showToast(it) },
            onDismiss = { showNfcTapSheet = false },
        )
    }

    if (showOcrScannerSheet) {
        PaperLineupOcrSheet(
            sport = sport,
            onDismiss = { showOcrScannerSheet = false },
            onImported = { assignSide, createdTeam ->
                showOcrScannerSheet = false
                if (assignSide == "away") {
                    awayTeamId = createdTeam.id
                } else {
                    homeTeamId = createdTeam.id
                }
            },
            vm = vm,
        )
    }

    if (showLineupOptimizerSheet) {
        val optTeam = if (editingLineupSide == "away") awayTeam else homeTeam
        val optSp = if (editingLineupSide == "away") awaySpId else homeSpId
        if (optTeam != null) {
            LineupOptimizerSheet(
                team = optTeam,
                allGames = state.games,
                applyButtonLabel = "Apply Optimized Order to ${optTeam.shortName} Lineup",
                onApplyOrder = { orderedPlayers ->
                    val nextSetup = vm.buildDefaultSideSetup(
                        team = optTeam.copy(players = orderedPlayers),
                        rules = rules,
                        selectedPitcherId = optSp,
                        useSeasonFairPlay = false,
                    )
                    if (editingLineupSide == "away") awaySetup = nextSetup else homeSetup = nextSetup
                    showLineupOptimizerSheet = false
                    vm.showToast("Applied real-stats batting order for ${optTeam.shortName}!")
                },
                onDismiss = { showLineupOptimizerSheet = false },
            )
        }
    }
}

@Composable
fun PaperLineupOcrSheet(
    sport: String,
    vm: DiamondViewModel,
    onDismiss: () -> Unit,
    onImported: (String, TeamModel) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var teamName by remember { mutableStateOf("Opposing Club") }
    var targetSide by remember { mutableStateOf("away") }
    var colorHex by remember { mutableStateOf("#1E3A8A") }
    var isScanning by remember { mutableStateOf(false) }
    var scannedPlayers by remember { mutableStateOf<List<PlayerModel>>(emptyList()) }

    val cameraSnapLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            isScanning = true
            scope.launch {
                LineupCardOcrScanner.scanBitmap(bmp)
                    .onSuccess { list ->
                        scannedPlayers = list
                        if (list.isEmpty()) vm.showToast("No names detected — try closer framing")
                    }
                    .onFailure { vm.showToast("Scan error: ${it.message}") }
                isScanning = false
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            isScanning = true
            scope.launch {
                LineupCardOcrScanner.scanUri(context, uri)
                    .onSuccess { list ->
                        scannedPlayers = list
                        if (list.isEmpty()) vm.showToast("No names detected in image")
                    }
                    .onFailure { vm.showToast("Scan error: ${it.message}") }
                isScanning = false
            }
        }
    }

    ProBottomSheet(
        title = "Scan Paper Lineup Card",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf("away" to "Assign Visitor", "home" to "Assign Home"),
            selected = targetSide,
            onSelect = { targetSide = it },
        )

        ModernTextField(
            value = teamName,
            onValueChange = { teamName = it },
            label = "Opposing Team Name",
            modifier = Modifier.fillMaxWidth(),
        )

        TeamColorSwatchPicker(selectedHex = colorHex, onSelectHex = { colorHex = it })

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ExpressivePrimaryButton(
                text = "Snap Card Photo",
                icon = Icons.Rounded.PhotoCamera,
                modifier = Modifier.weight(1f),
                onClick = { cameraSnapLauncher.launch(null) },
            )
            SmallActionPill(
                text = "Gallery",
                icon = Icons.Rounded.PhotoLibrary,
                onClick = { galleryLauncher.launch("image/*") },
            )
        }

        if (isScanning) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Reading lineup card on-device...", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (scannedPlayers.isNotEmpty()) {
            Text("${scannedPlayers.size} Players Recognized", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
            scannedPlayers.forEachIndexed { idx, pl ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${idx + 1}. #${pl.number} ${pl.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusCapsule(text = pl.primaryPos)
                    }
                }
            }
            ExpressivePrimaryButton(
                text = "Import ${scannedPlayers.size} Players & Set Lineup",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    vm.saveScannedOpposingTeam(
                        teamName = teamName,
                        sport = sport,
                        colorHex = colorHex,
                        players = scannedPlayers,
                        onCreated = { tm -> onImported(targetSide, tm) },
                    )
                },
            )
        }
    }
}

@Composable
private fun TeamAndPitcherSelector(
    label: String,
    teams: List<TeamModel>,
    favoriteMlbIds: Set<Int> = emptySet(),
    selectedTeam: TeamModel?,
    onSelectTeam: (TeamModel) -> Unit,
    selectedPitcherId: String,
    onSelectPitcher: (String) -> Unit,
) {
    val orgSections = remember(teams, favoriteMlbIds) {
        ScoreEngine.groupTeamsByOrganization(teams, favoriteMlbIds)
    }
    val currentOrgKey = remember(selectedTeam, orgSections) {
        orgSections.firstOrNull { sec -> sec.teams.any { it.id == selectedTeam?.id } }?.orgKey
            ?: orgSections.firstOrNull()?.orgKey.orEmpty()
    }
    var activeOrgKey by remember(currentOrgKey) { mutableStateOf(currentOrgKey) }
    val activeOrg = orgSections.find { it.orgKey == activeOrgKey } ?: orgSections.firstOrNull()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)

            if (orgSections.size > 1) {
                Text(
                    text = "Organization",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    orgSections.forEach { sec ->
                        val shortOrgName = sec.orgTitle.removeSuffix(" Organization")
                        FilterChip(
                            selected = sec.orgKey == activeOrg?.orgKey,
                            onClick = {
                                activeOrgKey = sec.orgKey
                                if (sec.teams.none { it.id == selectedTeam?.id }) {
                                    sec.teams.firstOrNull()?.let(onSelectTeam)
                                }
                            },
                            leadingIcon = {
                                TeamCrestBadge(shortName = sec.shortBadge, colorHex = sec.colorHex, size = 20.dp)
                            },
                            label = {
                                Text(
                                    text = "${if (sec.isStarred) "★ " else ""}$shortOrgName",
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                        )
                    }
                }
            }

            val visibleTeams = activeOrg?.teams ?: teams
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                visibleTeams.forEach { tm ->
                    val chipText = if (tm.proLevel.isNotBlank()) "[${tm.proLevel}] ${tm.name}" else tm.name
                    FilterChip(
                        selected = tm.id == selectedTeam?.id,
                        onClick = { onSelectTeam(tm) },
                        leadingIcon = {
                            TeamCrestBadge(shortName = tm.shortName, colorHex = tm.colorHex, size = 22.dp)
                        },
                        label = { Text(chipText) },
                    )
                }
            }
        if (selectedTeam != null && selectedTeam.players.isNotEmpty()) {
            val pitchersFirst = remember(selectedTeam) {
                selectedTeam.players.sortedBy { if (it.primaryPos == "P" || it.secondaryPos == "P") 0 else 1 }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pitchersFirst.take(12).forEach { pl ->
                    val isSel = pl.id == selectedPitcherId
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectPitcher(pl.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlayerPortraitAvatar(
                                playerId = pl.id,
                                number = pl.number,
                                teamColorHex = selectedTeam.colorHex,
                                photoUri = pl.photoUri,
                                size = 34.dp,
                                cornerRadius = 10.dp,
                            )
                            Column {
                                Text(
                                    text = pl.name.substringAfterLast(' '),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${pl.throwsHand}HP • ${pl.primaryPos}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun RuleSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun swapLineupOrder(setup: GameSideSetup, i: Int, j: Int): GameSideSetup {
    val mut = setup.lineup.toMutableList()
    val tmp = mut[i]
    mut[i] = mut[j]
    mut[j] = tmp
    return setup.copy(lineup = mut)
}

private fun updateSlotPosition(setup: GameSideSetup, idx: Int, newPos: String): GameSideSetup {
    val mut = setup.lineup.toMutableList()
    val slot = mut[idx].copy(startPos = newPos)
    mut[idx] = slot
    val nextDef = setup.defense.toMutableMap()
    nextDef.entries.removeAll { it.value == slot.playerId && it.key != "P" }
    if (newPos !in setOf("BN", "DH", "DP", "P/DH")) {
        nextDef[newPos] = slot.playerId
    } else if (newPos == "P/DH") {
        nextDef["P"] = slot.playerId
    }
    return setup.copy(lineup = mut, defense = nextDef)
}
