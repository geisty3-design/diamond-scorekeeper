package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Intent
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.ArmchairGmPlayerSlot
import com.chadgeist.diamondscorekeeper.domain.BallparkMapPin
import com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ProReliever3DayFatigueRow
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.Wave9ProArmchairAndMapEngine
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.network.ProGameCenterDetail
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.BallparkAudioController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot

/**
 * v28.4.0 Wave 9: Pro Hub "Armchair GM" Sandbox, 3-Day Bullpen Fatigue Matrix,
 * Interactive Scratch-Off US & Keystone Pennsylvania Ballpark Map, Daily Statcast Physics
 * Leaderboard, Franchise Postseason/Rivalry History (1903–Present), and Morning Coffee Briefing.
 */
@Composable
fun Wave9ProArmchairGmAndMapSheet(
    state: DiamondUiState,
    vm: DiamondViewModel,
    initialTab: String = "armchair", // "armchair" | "bullpen" | "map" | "statcast" | "history" | "coffee"
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(initialTab) }

    var selectedOrgMlbId by remember { mutableIntStateOf(state.selectedFarmOrgId.takeIf { it > 0 } ?: 143) }
    val selectedClubInfo = remember(selectedOrgMlbId) {
        Presets.OFFLINE_MLB_30.firstOrNull { it.mlbId == selectedOrgMlbId }
            ?: Presets.OFFLINE_MLB_30.first { it.mlbId == 143 }
    }

    // Armchair GM state (isolated from youth Clubhouse!)
    val armchairLineup = remember { mutableStateListOf<ArmchairGmPlayerSlot>() }
    val armchairBench = remember { mutableStateListOf<ArmchairGmPlayerSlot>() }

    fun rebuildArmchairFromCurrentState(orgId: Int) {
        val syncedTeam = state.teams.firstOrNull { it.mlbId == orgId }
        val (l9, bench) = Wave9ProArmchairAndMapEngine.buildInitialArmchairPool(
            orgMlbId = orgId,
            rosterReport = state.activeClubRosterStatus,
            farmStandouts = state.farmStandouts,
            syncedProTeam = syncedTeam,
        )
        armchairLineup.clear()
        armchairLineup.addAll(l9)
        armchairBench.clear()
        armchairBench.addAll(bench)
    }

    LaunchedEffect(selectedOrgMlbId, state.activeClubRosterStatus?.mlbTeamId, state.farmStandouts.size) {
        if (state.activeClubRosterStatus?.mlbTeamId != selectedOrgMlbId && !state.isLoadingClubRosterStatus) {
            vm.openProClubRosterStatusById(selectedOrgMlbId)
        }
        if (state.selectedFarmOrgId != selectedOrgMlbId && !state.isLoadingFarmStandouts) {
            vm.loadFarmSystemRadar(selectedOrgMlbId, force = false)
        }
        rebuildArmchairFromCurrentState(selectedOrgMlbId)
    }

    // 3-Day Bullpen Fatigue Matrix state
    var bullpenRows by remember { mutableStateOf<List<ProReliever3DayFatigueRow>>(emptyList()) }
    var isLoadingBullpen by remember { mutableStateOf(false) }

    fun refreshBullpenMatrix(orgId: Int, abbr: String) {
        scope.launch {
            isLoadingBullpen = true
            val rows = withContext(Dispatchers.IO) {
                Wave9ProArmchairAndMapEngine.fetchClubThreeDayBullpenMatrixFromMlbApi(
                    mlbTeamId = orgId,
                    teamAbbr = abbr,
                    referenceDateIso = state.scheduleDate.ifBlank { ScoreEngine.todayIso() },
                    rosterReport = state.activeClubRosterStatus?.takeIf { it.mlbTeamId == orgId },
                )
            }
            bullpenRows = rows
            isLoadingBullpen = false
        }
    }

    LaunchedEffect(activeTab, selectedOrgMlbId) {
        if (activeTab == "bullpen") {
            refreshBullpenMatrix(selectedOrgMlbId, selectedClubInfo.abbr)
        }
    }

    // Daily Statcast Leaderboard extra scanned feeds
    var scannedStatcastFeeds by remember { mutableStateOf<List<ProGameCenterDetail>>(emptyList()) }
    var isScanningStatcast by remember { mutableStateOf(false) }

    // Ballpark Map state
    var mapRegion by remember { mutableStateOf("PA") } // "PA" | "US"
    val allMapPins = remember(state.ballparkPassportVisits) {
        Wave9ProArmchairAndMapEngine.buildScratchOffBallparkMapPins(state.ballparkPassportVisits)
    }
    var selectedPin by remember(allMapPins) {
        mutableStateOf(allMapPins.firstOrNull { it.venueId == "mlb_phi" } ?: allMapPins.firstOrNull())
    }

    // Historical Rivalry & Postseason Lookup state
    var historyQuery by remember { mutableStateOf("") }
    var keystoneHistoryOnly by remember { mutableStateOf(true) }

    ProBottomSheet(
        title = "Pro Hub GM, Bullpen & Stadium Map",
        subtitle = "Wave 9 • Armchair GM, 3-Day Bullpen, PA/US Map, Statcast & Morning Coffee",
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "armchair" to "🧢 Armchair GM",
                "bullpen" to "🔥 3-Day Bullpen",
                "map" to "🗺 PA & US Map",
                "statcast" to "🚀 Statcast Board",
                "history" to "🏆 1903–Now Series",
                "coffee" to "☕ Morning Coffee",
            ).forEach { (key, label) ->
                FilterChip(
                    selected = activeTab == key,
                    onClick = { activeTab = key },
                    label = { Text(label, fontWeight = FontWeight.Bold) },
                )
            }
        }

        // Quick Club Switcher for Armchair GM & 3-Day Bullpen (Phillies 143, Pirates 134, + all 30 MLB)
        if (activeTab == "armchair" || activeTab == "bullpen") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val orderedClubs = remember {
                    val phi = Presets.OFFLINE_MLB_30.filter { it.mlbId == 143 || it.mlbId == 134 }
                    phi + Presets.OFFLINE_MLB_30.filter { it.mlbId != 143 && it.mlbId != 134 }
                }
                orderedClubs.forEach { club ->
                    FilterChip(
                        selected = selectedOrgMlbId == club.mlbId,
                        onClick = { selectedOrgMlbId = club.mlbId },
                        label = {
                            Text(
                                text = if (club.mlbId == 143 || club.mlbId == 134) "★ ${club.abbr}" else club.abbr,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        },
                    )
                }
            }
        }

        when (activeTab) {
            "armchair" -> {
                val eval = remember(selectedOrgMlbId, armchairLineup.toList(), armchairBench.toList()) {
                    Wave9ProArmchairAndMapEngine.evaluateArmchairLineup(
                        orgMlbId = selectedOrgMlbId,
                        clubName = selectedClubInfo.name,
                        clubAbbr = selectedClubInfo.abbr,
                        lineup9 = armchairLineup.toList(),
                        benchPool = armchairBench.toList(),
                    )
                }

                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedClubInfo.name} Lineup Lab",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Gold400,
                            )
                            Text(
                                text = "${eval.platoonBalanceHeadline} • Isolated from Youth Clubhouse",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusCapsule(
                            text = "${eval.leftHandedCount}L/${eval.rightHandedCount}R/${eval.switchHitterCount}S",
                            containerColor = BallEmerald.copy(alpha = 0.2f),
                            contentColor = BallEmerald,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmallActionPill(
                            text = "Auto Zig-Zag L/R",
                            icon = Icons.Rounded.AutoAwesome,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            enabled = armchairLineup.size >= 2,
                            onClick = {
                                val reordered = Wave9ProArmchairAndMapEngine.autoAlternatePlatoonOrder(armchairLineup.toList())
                                armchairLineup.clear()
                                armchairLineup.addAll(reordered)
                            },
                        )
                        SmallActionPill(
                            text = if (state.isLoadingClubRosterStatus) "Syncing 26-Man..." else "Reload Live 26 + AAA",
                            icon = Icons.Rounded.Refresh,
                            onClick = {
                                vm.openProClubRosterStatusById(selectedOrgMlbId)
                                vm.loadFarmSystemRadar(selectedOrgMlbId, force = true)
                                rebuildArmchairFromCurrentState(selectedOrgMlbId)
                            },
                        )
                        SmallActionPill(
                            text = "Share Lineup",
                            icon = Icons.Rounded.Share,
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, eval.shareableLineupCard)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Armchair GM Lineup"))
                            },
                        )
                    }
                }

                if (armchairLineup.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = if (state.isLoadingClubRosterStatus || state.isLoadingFarmStandouts) {
                                "Loading official ${selectedClubInfo.name} 26-man & AAA/AA call-up pool..."
                            } else {
                                "No cached 26-man hitters loaded yet for ${selectedClubInfo.name}. Tap 'Reload Live 26 + AAA' above while online."
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                } else {
                    armchairLineup.forEachIndexed { idx, slot ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. ${slot.fullName} (#${slot.jerseyNumber})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "${slot.pos} • Bats ${slot.bats} • [${slot.levelBadge}] • ${slot.opsOrMetricText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    SmallActionPill(
                                        text = "",
                                        icon = Icons.Rounded.ArrowUpward,
                                        enabled = idx > 0,
                                        onClick = {
                                            val tmp = armchairLineup[idx - 1]
                                            armchairLineup[idx - 1] = armchairLineup[idx]
                                            armchairLineup[idx] = tmp
                                        },
                                    )
                                    SmallActionPill(
                                        text = "",
                                        icon = Icons.Rounded.ArrowDownward,
                                        enabled = idx < armchairLineup.lastIndex,
                                        onClick = {
                                            val tmp = armchairLineup[idx + 1]
                                            armchairLineup[idx + 1] = armchairLineup[idx]
                                            armchairLineup[idx] = tmp
                                        },
                                    )
                                    SmallActionPill(
                                        text = "Bench",
                                        onClick = {
                                            val removed = armchairLineup.removeAt(idx)
                                            armchairBench.add(0, removed)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (armchairBench.isNotEmpty()) {
                    Text(
                        text = "Bench, 40-Man & AAA/AA Call-Up Sandbox (${armchairBench.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    armchairBench.take(14).forEachIndexed { bIdx, benchPlayer ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${benchPlayer.fullName} [${benchPlayer.levelBadge}]",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${benchPlayer.pos} • Bats ${benchPlayer.bats} • ${benchPlayer.opsOrMetricText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                SmallActionPill(
                                    text = if (armchairLineup.size < 9) "+ Start" else "Swap #9",
                                    containerColor = Gold400,
                                    contentColor = Turf950,
                                    onClick = {
                                        val picked = armchairBench.removeAt(bIdx)
                                        if (armchairLineup.size < 9) {
                                            armchairLineup.add(picked)
                                        } else {
                                            val old9 = armchairLineup.removeAt(armchairLineup.lastIndex)
                                            armchairLineup.add(picked)
                                            armchairBench.add(old9)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            "bullpen" -> {
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedClubInfo.name} 3-Day Bullpen Matrix",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Gold400,
                            )
                            Text(
                                text = "Official D-1 / D-2 / D-3 Pitch Counts & Back-to-Back Availability Flags",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SmallActionPill(
                            text = if (isLoadingBullpen) "Loading..." else "Refresh",
                            icon = Icons.Rounded.Refresh,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = { refreshBullpenMatrix(selectedOrgMlbId, selectedClubInfo.abbr) },
                        )
                    }
                }

                if (bullpenRows.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = if (isLoadingBullpen) {
                                "Checking last 3 days of official MLB box scores for ${selectedClubInfo.name}..."
                            } else {
                                "— (No recent 3-day bullpen boxscores returned yet; connect to refresh live D-1 / D-2 / D-3 appearances)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                } else {
                    bullpenRows.forEach { row ->
                        val badgeColor = when (row.availabilityCode) {
                            "REST_NEEDED" -> OutCrimson
                            "CAUTION" -> StrikeAmber
                            else -> BallEmerald
                        }
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${row.jerseyNumber} ${row.fullName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "D-1: ${if (row.pitchesDayMinus1 > 0) "${row.pitchesDayMinus1}P" else "—"}  •  D-2: ${if (row.pitchesDayMinus2 > 0) "${row.pitchesDayMinus2}P" else "—"}  •  D-3: ${if (row.pitchesDayMinus3 > 0) "${row.pitchesDayMinus3}P" else "—"}  (3d: ${row.totalPitches3d}P)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Gold400,
                                    )
                                    Text(
                                        text = row.detailNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusCapsule(
                                    text = row.availabilityBadge,
                                    containerColor = badgeColor.copy(alpha = 0.18f),
                                    contentColor = badgeColor,
                                )
                            }
                        }
                    }
                }
            }

            "map" -> {
                val visiblePins = remember(allMapPins, mapRegion) {
                    if (mapRegion == "PA") allMapPins.filter { it.isKeystonePa } else allMapPins
                }
                val mlbVisited = allMapPins.count { it.levelBadge == "MLB" && it.isVisited }
                val paVisited = allMapPins.count { it.isKeystonePa && it.isVisited }
                val paTotal = allMapPins.count { it.isKeystonePa }

                SegmentedPillRow(
                    options = listOf(
                        "PA" to "🔔 Keystone PA ($paVisited/$paTotal)",
                        "US" to "🇺🇸 All 38 US & PA ($mlbVisited/30 MLB)",
                    ),
                    selected = mapRegion,
                    onSelect = { region ->
                        mapRegion = region
                        selectedPin = if (region == "PA") {
                            allMapPins.firstOrNull { it.isKeystonePa }
                        } else {
                            allMapPins.firstOrNull()
                        }
                    },
                )

                val labelPaint = remember {
                    AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textSize = 24f
                        setShadowLayer(4f, 0f, 1f, android.graphics.Color.BLACK)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(238.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF06150F))
                        .border(1.5.dp, Gold400.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(visiblePins, mapRegion) {
                                detectTapGestures { tap ->
                                    val w = size.width.coerceAtLeast(1).toFloat()
                                    val h = size.height.coerceAtLeast(1).toFloat()
                                    val nearest = visiblePins.minByOrNull { pin ->
                                        val px = (if (mapRegion == "PA") pin.paNormX else pin.usNormX) * w
                                        val py = (if (mapRegion == "PA") pin.paNormY else pin.usNormY) * h
                                        hypot(tap.x - px, tap.y - py)
                                    }
                                    if (nearest != null) selectedPin = nearest
                                }
                            },
                    ) {
                        val w = size.width
                        val h = size.height
                        if (mapRegion == "PA") {
                            // Keystone State (Pennsylvania) Vector Border + Erie Chimney + Delaware River East Edge
                            val paOutline = Path().apply {
                                moveTo(w * 0.08f, h * 0.14f) // Lake Erie shoreline NW
                                lineTo(w * 0.17f, h * 0.08f) // Erie chimney top
                                lineTo(w * 0.17f, h * 0.18f) // NY border 42nd parallel
                                lineTo(w * 0.87f, h * 0.18f) // NE Delaware River bend
                                lineTo(w * 0.93f, h * 0.36f)
                                lineTo(w * 0.89f, h * 0.55f) // Easton / Allentown bend
                                lineTo(w * 0.92f, h * 0.74f) // Philadelphia bend
                                lineTo(w * 0.84f, h * 0.88f) // Mason-Dixon SE
                                lineTo(w * 0.08f, h * 0.88f) // Mason-Dixon SW
                                close()
                            }
                            drawPath(paOutline, color = Color(0xFF0E2B1E))
                            drawPath(paOutline, color = Gold400.copy(alpha = 0.65f), style = Stroke(width = 3.5f))
                            drawContext.canvas.nativeCanvas.drawText("PENNSYLVANIA • KEYSTONE BALLPARK TRAIL", 18f, 32f, labelPaint)
                        } else {
                            // Continental US Stylized Vector Outline
                            val usOutline = Path().apply {
                                moveTo(w * 0.07f, h * 0.16f) // WA NW
                                lineTo(w * 0.38f, h * 0.14f) // Northern Plains
                                lineTo(w * 0.66f, h * 0.22f) // Great Lakes
                                lineTo(w * 0.92f, h * 0.18f) // New England
                                lineTo(w * 0.88f, h * 0.48f) // Mid-Atlantic
                                lineTo(w * 0.81f, h * 0.86f) // Florida
                                lineTo(w * 0.73f, h * 0.74f) // Gulf Coast
                                lineTo(w * 0.50f, h * 0.88f) // South Texas
                                lineTo(w * 0.24f, h * 0.74f) // AZ / Border
                                lineTo(w * 0.08f, h * 0.62f) // SoCal
                                lineTo(w * 0.05f, h * 0.38f) // NorCal / OR
                                close()
                            }
                            drawPath(usOutline, color = Color(0xFF0E2B1E))
                            drawPath(usOutline, color = Turf100.copy(alpha = 0.45f), style = Stroke(width = 3f))
                            drawContext.canvas.nativeCanvas.drawText("US & PA SCRATCH-OFF BALLPARK PASSPORT", 18f, 32f, labelPaint)
                        }

                        visiblePins.forEach { pin ->
                            val px = (if (mapRegion == "PA") pin.paNormX else pin.usNormX) * w
                            val py = (if (mapRegion == "PA") pin.paNormY else pin.usNormY) * h
                            val isSel = selectedPin?.venueId == pin.venueId
                            if (pin.isVisited) {
                                drawCircle(Gold400.copy(alpha = 0.32f), radius = if (isSel) 22f else 16f, center = Offset(px, py))
                                drawCircle(Gold400, radius = if (isSel) 11f else 8.5f, center = Offset(px, py))
                            } else {
                                drawCircle(
                                    color = if (isSel) BallEmerald else Color(0xFF64748B),
                                    radius = if (isSel) 10f else 6.5f,
                                    center = Offset(px, py),
                                )
                            }
                            if (mapRegion == "PA" || isSel) {
                                val shortTag = pin.cityState.substringBefore(",")
                                drawContext.canvas.nativeCanvas.drawText(shortTag, px + 12f, py + 6f, labelPaint)
                            }
                        }
                    }
                }

                selectedPin?.let { pin ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${pin.ballparkName} (${pin.levelBadge})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (pin.isVisited) Gold400 else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${pin.clubName} • ${pin.cityState}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BallEmerald,
                                )
                                Text(
                                    text = pin.dimensionsText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (pin.signatureWallNote.isNotBlank()) {
                                    Text(
                                        text = pin.signatureWallNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (pin.isVisited) {
                                StatusCapsule(
                                    text = "✓ Visited ${pin.visitedDate}",
                                    containerColor = Gold400.copy(alpha = 0.22f),
                                    contentColor = Gold400,
                                )
                            } else {
                                SmallActionPill(
                                    text = "Scratch Off ✓",
                                    icon = Icons.Rounded.CheckCircle,
                                    containerColor = Gold400,
                                    contentColor = Turf950,
                                    onClick = {
                                        vm.saveBallparkPassportVisit(
                                            BallparkPassportVisit(
                                                venueId = pin.venueId,
                                                levelBadge = pin.levelBadge,
                                                clubName = pin.clubName,
                                                ballparkName = pin.ballparkName,
                                                cityState = pin.cityState,
                                                visitedDate = ScoreEngine.todayIso(),
                                                matchupAndScore = "Ballpark Map Stamp",
                                                memoryNotes = "Scratched off on Keystone/US Ballpark Map",
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            "statcast" -> {
                val combinedDetails = remember(
                    state.activeProGameCenter,
                    state.quadBoxLiveDetails,
                    scannedStatcastFeeds,
                ) {
                    buildList {
                        state.activeProGameCenter?.let { add(it) }
                        addAll(state.quadBoxLiveDetails.values)
                        addAll(scannedStatcastFeeds)
                    }
                }
                val board = remember(combinedDetails, state.pinnedOfflineProBoxes) {
                    Wave9ProArmchairAndMapEngine.buildStatcastDailyPhysicsLeaderboard(
                        loadedDetails = combinedDetails,
                        pinnedBoxes = state.pinnedOfflineProBoxes,
                    )
                }

                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily MLB Statcast Physics Leaderboard",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Gold400,
                            )
                            Text(
                                text = "Sampled Official Feeds: ${board.gamesSampledCount} game(s) • 100% real Statcast telemetry",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SmallActionPill(
                            text = if (isScanningStatcast) "Scanning..." else "Scan Today's MLB",
                            icon = Icons.Rounded.Refresh,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            enabled = !isScanningStatcast,
                            onClick = {
                                scope.launch {
                                    isScanningStatcast = true
                                    val targets = state.scheduledProGames
                                        .filter { it.levelCode == "MLB" && (it.isLive || it.isFinal) }
                                        .take(6)
                                    val fetched = withContext(Dispatchers.IO) {
                                        targets.mapNotNull { g ->
                                            runCatching { MlbStatsClient.fetchGameCenterDetail(g.gamePk).getOrNull() }.getOrNull()
                                        }
                                    }
                                    scannedStatcastFeeds = fetched
                                    isScanningStatcast = false
                                }
                            },
                        )
                    }
                }

                if (board.emptyStateNote.isNotBlank()) {
                    TonalListTile {
                        Text(
                            text = board.emptyStateNote,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                } else {
                    if (board.longestHomeRuns.isNotEmpty()) {
                        Text("🚀 Longest Home Runs (ft)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Gold400)
                        board.longestHomeRuns.forEachIndexed { i, hr ->
                            TonalListTile {
                                Text(
                                    text = "${i + 1}. ${hr.batterName} (${hr.teamAbbr}) — ${hr.distanceText} • ${hr.exitVeloText} • ${hr.launchAngleText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    if (board.barrels110Plus.isNotEmpty()) {
                        Text("💥 Hardest Barrels & 110+ mph Lasers", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = BallEmerald)
                        board.barrels110Plus.forEachIndexed { i, bb ->
                            TonalListTile {
                                Text(
                                    text = "${i + 1}. ${bb.batterName} (${bb.teamAbbr}) — ${bb.exitVeloText} (${bb.resultLabel} • ${bb.distanceText})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    if (board.fastestPitches100Plus.isNotEmpty()) {
                        Text("🔥 Fastest Pitch Velocities", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = StrikeAmber)
                        board.fastestPitches100Plus.forEachIndexed { i, fp ->
                            TonalListTile {
                                Text(
                                    text = "${i + 1}. ${fp.pitcherName} (${fp.teamAbbr}) — ${fp.maxMphText} ${fp.pitchTypeName} (Spin ${fp.avgSpinRpmText})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            "history" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModernTextField(
                        value = historyQuery,
                        onValueChange = { historyQuery = it },
                        label = "Search Club, Year or Hero (e.g. Phillies, Clemente, 2008)",
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = keystoneHistoryOnly,
                        onClick = { keystoneHistoryOnly = !keystoneHistoryOnly },
                        label = { Text("PA Focus", fontWeight = FontWeight.Bold) },
                    )
                }

                val matches = remember(historyQuery, keystoneHistoryOnly) {
                    Wave9ProArmchairAndMapEngine.filterHistoricalSeries(historyQuery, keystoneHistoryOnly)
                }

                matches.forEach { s ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${s.year} ${s.roundBadge}: ${s.winnerClub} vs. ${s.loserClub}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (s.isKeystonePaFeatured) Gold400 else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            StatusCapsule(
                                text = s.seriesResult,
                                containerColor = BallEmerald.copy(alpha = 0.2f),
                                contentColor = BallEmerald,
                            )
                        }
                        Text(
                            text = "Hero / MVP: ${s.heroOrMvp}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = BallEmerald,
                        )
                        Text(
                            text = s.iconicMomentNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            "coffee" -> {
                val briefing = remember(
                    state.scheduleDate,
                    state.scheduledProGames,
                    state.favoriteMlbIds,
                    state.farmStandouts,
                    state.prospectWatchLiveLines,
                    state.ballparkPassportVisits,
                ) {
                    Wave9ProArmchairAndMapEngine.buildMorningCoffeeBriefing(
                        dateIso = state.scheduleDate.ifBlank { ScoreEngine.todayIso() },
                        scheduledProGames = state.scheduledProGames,
                        favoriteMlbIds = state.favoriteMlbIds,
                        mlbDirectory = state.mlbDirectory,
                        farmStandouts = state.farmStandouts,
                        prospectWatchLiveLines = state.prospectWatchLiveLines,
                        passportVisits = state.ballparkPassportVisits,
                    )
                }

                TonalListTile {
                    Text(
                        text = "☕ ${briefing.headline}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Text(
                        text = briefing.ballparkPassportSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = BallEmerald,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallActionPill(
                            text = "Read Aloud",
                            icon = Icons.Rounded.VolumeUp,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = {
                                BallparkAudioController.speak(context, briefing.shareableDigestText)
                            },
                        )
                        SmallActionPill(
                            text = "Share Briefing",
                            icon = Icons.Rounded.Share,
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, briefing.shareableDigestText)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Morning Coffee Briefing"))
                            },
                        )
                    }
                }

                TonalListTile {
                    Text(
                        text = briefing.shareableDigestText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
