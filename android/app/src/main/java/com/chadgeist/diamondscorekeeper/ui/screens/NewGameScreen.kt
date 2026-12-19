package com.chadgeist.diamondscorekeeper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.DatePickerPillField
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveScreenHeader
import com.chadgeist.diamondscorekeeper.ui.components.JerseyAvatarBadge
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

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
            awaySetup = vm.buildDefaultSideSetup(awayTeam, rules, awaySpId)
        }
    }

    LaunchedEffect(homeTeam, rules.lineupMode, rules.fourOutfielders, rules.twoWayDH, homeSpId) {
        if (homeTeam != null) {
            homeSetup = vm.buildDefaultSideSetup(homeTeam, rules, homeSpId)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ExpressiveScreenHeader(
            eyebrow = "GAME SETUP & AUTOPILOT",
            title = "Start New Game",
            subtitle = "1-tap a live MLB/MiLB game from the calendar slate, or build a custom Baseball / Fastpitch matchup.",
        )

        // Pre-Game Autopilot: Live MLB & MiLB Daily Slate (1-Tap Probable Pitchers + Posted Lineups)
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live MLB & MiLB Autopilot Slate", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Auto-loads real matchups, ballpark, probable pitchers, and posted starting 9.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.isLoadingSchedule || state.isAutoLaunchingProGame) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DatePickerPillField(
                    label = "Slate Date",
                    dateIso = slateDateInput,
                    onDateSelected = { picked ->
                        slateDateInput = picked
                        vm.loadProSchedule(picked)
                    },
                    modifier = Modifier.weight(1f),
                )
                SmallActionPill(
                    text = "Load",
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

            if (state.scheduleStatusNote.isNotBlank()) {
                Text(
                    text = state.scheduleStatusNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            state.scheduledProGames.take(12).forEach { sched ->
                val isFav = sched.awayMlbId in state.favoriteMlbIds || sched.homeMlbId in state.favoriteMlbIds
                TonalListTile {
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
                                    text = if (isFav) "★ ${sched.levelCode}" else sched.levelCode,
                                    containerColor = if (isFav) Gold400 else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (isFav) Turf950 else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = "${sched.awayAbbr} @ ${sched.homeAbbr} • ${sched.awayName} at ${sched.homeName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val spInfo = buildString {
                                if (sched.awayProbablePitcherName.isNotBlank() || sched.homeProbablePitcherName.isNotBlank()) {
                                    append("SP: ${sched.awayProbablePitcherName.ifBlank { "TBD" }} vs ${sched.homeProbablePitcherName.ifBlank { "TBD" }}")
                                } else {
                                    append(sched.statusText)
                                }
                                if (sched.venueName.isNotBlank()) append(" • ${sched.venueName}")
                                if (sched.awayPostedLineup.size >= 9) append(" • Lineups Posted ✓")
                            }
                            Text(
                                text = spInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SmallActionPill(
                            text = "⚡ Score",
                            containerColor = BallEmerald.copy(alpha = 0.25f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            enabled = !state.isAutoLaunchingProGame,
                            onClick = { vm.autoSetupAndLaunchProGame(sched) },
                        )
                    }
                }
            }
        }

        // Sport & Rule Preset Card
        BentoCard {
            SegmentedPillRow(
                options = listOf("baseball" to "Baseball (MLB/MiLB/Youth)", "softball" to "Fastpitch Softball"),
                selected = sport,
                onSelect = { nextSport ->
                    sport = nextSport
                    val defaultPreset = Presets.RULE_PRESETS.first { it.sport == nextSport }
                    presetId = defaultPreset.id
                    rules = defaultPreset.rules
                },
            )

            Text(
                text = "League & Rule Preset",
                style = MaterialTheme.typography.titleSmall,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presetsForSport.forEach { preset ->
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

            val selectedPresetName = presetsForSport.find { it.id == presetId }?.name ?: ""
            Text(
                text = selectedPresetName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DatePickerPillField(
                    label = "Game Date",
                    dateIso = dateStr,
                    onDateSelected = { dateStr = it },
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = "Field / Ballpark",
                    modifier = Modifier.weight(1f),
                )
            }

            // Season / Tournament Grouping & Travel Tournament Time-Limit Presets
            ModernTextField(
                value = rules.seasonTag,
                onValueChange = { rules = rules.copy(seasonTag = it) },
                label = "Season or Tournament Name (Optional, e.g. Memorial Day Classic)",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("Spring Rec", "Weekend Tourney", "District Playoffs", "MLB 2026").forEach { presetTag ->
                    FilterChip(
                        selected = rules.seasonTag == presetTag,
                        onClick = {
                            rules = rules.copy(seasonTag = if (rules.seasonTag == presetTag) "" else presetTag)
                        },
                        label = { Text(presetTag) },
                    )
                }
            }

            Text(
                text = "Tournament Game-Clock Cutoff",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple("Untimed", 0, 0),
                    Triple("1:30 No-New", 90, 0),
                    Triple("1:45 No-New", 105, 0),
                    Triple("1:45 + 2:00 Drop", 105, 120),
                    Triple("2:00 No-New", 120, 0),
                ).forEach { (lbl, noNew, drop) ->
                    FilterChip(
                        selected = rules.noNewInningMin == noNew && rules.dropDeadMin == drop,
                        onClick = { rules = rules.copy(noNewInningMin = noNew, dropDeadMin = drop) },
                        label = { Text(lbl) },
                    )
                }
            }

            // Collapsible Rule Overrides Summary & Accordion
            val ruleSummary = remember(rules) {
                buildString {
                    append("${rules.innings} Inn • ${rules.lineupMode.uppercase()}")
                    if (rules.noNewInningMin > 0) append(" • ${rules.noNewInningMin}m Clock")
                    if (rules.runCapPerInning > 0) append(" • ${rules.runCapPerInning}R Cap")
                    if (rules.proRules) append(" • Pro Clock/ABS")
                    if (rules.trackPitchLimits) append(" • Pitch Smart")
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
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = "Active Rules",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = ruleSummary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (showRuleOverrides) "Hide" else "Customize",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Icon(
                            imageVector = if (showRuleOverrides) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle Rule Overrides",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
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
                            label = "Regulation Innings",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = rules.runCapPerInning.toString(),
                            onValueChange = { v ->
                                val cap = v.filter(Char::isDigit).toIntOrNull() ?: 0
                                rules = rules.copy(runCapPerInning = cap.coerceIn(0, 20))
                            },
                            label = "Run Cap / Inn (0=Off)",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    RuleSwitchRow(
                        title = "Pro MLB / MiLB Rules Bar (Pitch Clock, Disengage, Mound Visits, ABS)",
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
                        title = "Pitch Smart / Little League Pitch-Limit Alerts",
                        checked = rules.trackPitchLimits,
                        onCheckedChange = { rules = rules.copy(trackPitchLimits = it) },
                    )
                    RuleSwitchRow(
                        title = "Extra-Inning Tiebreaker Runner on 2nd Base",
                        checked = rules.tiebreakerRunnerOn2nd,
                        onCheckedChange = { rules = rules.copy(tiebreakerRunnerOn2nd = it) },
                    )
                    RuleSwitchRow(
                        title = "Dropped 3rd Strike Active",
                        checked = rules.droppedThirdStrike,
                        onCheckedChange = { rules = rules.copy(droppedThirdStrike = it) },
                    )
                    RuleSwitchRow(
                        title = "4 Outfielders (10 Defenders)",
                        checked = rules.fourOutfielders,
                        onCheckedChange = { rules = rules.copy(fourOutfielders = it) },
                    )
                }
            }
        }

        // Matchup & Starting Pitchers Card
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Matchup & Starting Pitchers", style = MaterialTheme.typography.titleMedium)
                if (awayTeam != null && homeTeam != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TeamCrestBadge(shortName = awayTeam.shortName, colorHex = awayTeam.colorHex, size = 28.dp)
                        Text("@", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        TeamCrestBadge(shortName = homeTeam.shortName, colorHex = homeTeam.colorHex, size = 28.dp)
                    }
                }
            }

            TeamAndPitcherSelector(
                label = "Visitor (Bats Top)",
                teams = sportTeams,
                selectedTeam = awayTeam,
                onSelectTeam = { awayTeamId = it.id },
                selectedPitcherId = awaySpId,
                onSelectPitcher = { awaySpId = it },
            )

            Spacer(Modifier.height(4.dp))

            TeamAndPitcherSelector(
                label = "Home (Bats Bottom)",
                teams = sportTeams,
                selectedTeam = homeTeam,
                onSelectTeam = { homeTeamId = it.id },
                selectedPitcherId = homeSpId,
                onSelectPitcher = { homeSpId = it },
            )
        }

        // Interactive Lineup & Defensive Positions Builder
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Starting Lineup & Defense", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallActionPill(
                        text = "⚡ Smart Order",
                        icon = Icons.Rounded.Bolt,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = {
                            if (awayTeam != null) awaySetup = vm.buildSmartOptimizedSideSetup(awayTeam, rules, awaySpId)
                            if (homeTeam != null) homeSetup = vm.buildSmartOptimizedSideSetup(homeTeam, rules, homeSpId)
                            vm.showToast("Ordered 1-9 lineups by season OBP, QAB%, OPS & SLG!")
                        },
                    )
                    if (rules.lineupMode == "continuous") {
                        SmallActionPill(
                            text = "Fair-Play",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = {
                                if (awayTeam != null) awaySetup = vm.buildDefaultSideSetup(awayTeam, rules, awaySpId, useSeasonFairPlay = true)
                                if (homeTeam != null) homeSetup = vm.buildDefaultSideSetup(homeTeam, rules, homeSpId, useSeasonFairPlay = true)
                                vm.showToast("Auto-balanced lineups & defense from season Fair-Play stats!")
                            },
                        )
                    }
                }
            }

            SegmentedPillRow(
                options = listOf(
                    "away" to "Visitor (${awaySetup?.shortName ?: "AWAY"})",
                    "home" to "Home (${homeSetup?.shortName ?: "HOME"})",
                ),
                selected = editingLineupSide,
                onSelect = { editingLineupSide = it },
            )

            val activeSetup = if (editingLineupSide == "away") awaySetup else homeSetup
            val activeTeamColor = if (editingLineupSide == "away") {
                awayTeam?.colorHex ?: "#183829"
            } else {
                homeTeam?.colorHex ?: "#183829"
            }

            if (activeSetup != null) {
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
                                JerseyAvatarBadge(
                                    number = slot.number,
                                    teamColorHex = activeTeamColor,
                                    size = 36.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (slot.isFlexOnly) "FLEX • ${slot.name}"
                                        else "${idx + 1}. ${slot.name} (${slot.bats}/${slot.throwsHand})",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Defense: ${slot.startPos.ifBlank { "BN" }} • Age ${slot.age}",
                                        style = MaterialTheme.typography.bodySmall,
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
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    enabled = idx < activeSetup.lineup.lastIndex,
                                    onClick = {
                                        val updated = swapLineupOrder(activeSetup, idx, idx + 1)
                                        if (editingLineupSide == "away") awaySetup = updated else homeSetup = updated
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        ExpressivePrimaryButton(
            text = "Play Ball — Launch Live Scorekeeper",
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
}

@Composable
private fun TeamAndPitcherSelector(
    label: String,
    teams: List<TeamModel>,
    selectedTeam: TeamModel?,
    onSelectTeam: (TeamModel) -> Unit,
    selectedPitcherId: String,
    onSelectPitcher: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            teams.forEach { tm ->
                FilterChip(
                    selected = tm.id == selectedTeam?.id,
                    onClick = { onSelectTeam(tm) },
                    leadingIcon = {
                        TeamCrestBadge(shortName = tm.shortName, colorHex = tm.colorHex, size = 22.dp)
                    },
                    label = { Text(tm.name) },
                )
            }
        }
        if (selectedTeam != null && selectedTeam.players.isNotEmpty()) {
            val pitchersFirst = remember(selectedTeam) {
                selectedTeam.players.sortedBy { if (it.primaryPos == "P" || it.secondaryPos == "P") 0 else 1 }
            }
            Text(
                text = "Starting Pitcher (${selectedTeam.shortName}):",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pitchersFirst.forEach { pl ->
                    FilterChip(
                        selected = pl.id == selectedPitcherId,
                        onClick = { onSelectPitcher(pl.id) },
                        leadingIcon = {
                            JerseyAvatarBadge(
                                number = pl.number,
                                teamColorHex = selectedTeam.colorHex,
                                size = 22.dp,
                            )
                        },
                        label = { Text("${pl.name} (${pl.primaryPos})") },
                    )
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
