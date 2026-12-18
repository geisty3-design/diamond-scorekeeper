package com.chadgeist.diamondscorekeeper.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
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
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveHeroCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Gold500
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor
import com.chadgeist.diamondscorekeeper.util.HighlightCardExporter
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

    var recapGame by remember { mutableStateOf<GameModel?>(null) }
    var deleteConfirmGame by remember { mutableStateOf<GameModel?>(null) }
    var showPitchRulesEditor by remember { mutableStateOf(false) }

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
        // Hero Banner
        ExpressiveHeroCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusCapsule(
                    text = "NATIVE KOTLIN • OFFLINE SQLITE",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                Text(
                    text = "${state.teams.size} Teams • ${state.games.size} Games",
                    style = MaterialTheme.typography.labelMedium,
                    color = Turf100,
                )
            }
            Text(
                text = "Diamond Scorekeeper",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
            )
            Text(
                text = "Baseball, Fastpitch Softball, MiLB & MLB scorebook, Pitch Smart rest tracker, and 150-club live roster sync.",
                style = MaterialTheme.typography.bodyMedium,
                color = Turf100.copy(alpha = 0.92f),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePrimaryButton(
                    text = "Score New Game",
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
                        onClick = { vm.selectGame(liveGame.id, DiamondTab.LIVE) },
                    )
                }
                SmallActionPill(
                    text = "Autopilot (${state.autopilot.activeCount}/6)",
                    icon = Icons.Rounded.AutoAwesome,
                    containerColor = BallEmerald.copy(alpha = 0.26f),
                    contentColor = Color.White,
                    onClick = onOpenAutopilot,
                )
                SmallActionPill(
                    text = "150 MLB/MiLB Clubs",
                    icon = Icons.Rounded.Sync,
                    containerColor = Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White,
                    onClick = { vm.selectTab(DiamondTab.TEAMS) },
                )
                SmallActionPill(
                    text = if (state.updateState.latestInfo?.isNewer == true) {
                        "Install ${state.updateState.latestInfo.tagName}"
                    } else {
                        "OTA Auto-Update"
                    },
                    icon = Icons.Rounded.SystemUpdate,
                    containerColor = if (state.updateState.latestInfo?.isNewer == true) Gold500 else Color.White.copy(alpha = 0.14f),
                    contentColor = if (state.updateState.latestInfo?.isNewer == true) Turf950 else Color.White,
                    onClick = onOpenUpdater,
                )
            }
        }

        // 1-Tap Autopilot Quick-Launch Card (Zero Manual Setup!)
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("1-Tap Autopilot Game Launch", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Skip manual setup — auto-builds lineups, starting pitchers, rules, and fair-play defense in one tap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SmallActionPill(
                    text = "Live Slate",
                    icon = Icons.Rounded.Bolt,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        vm.loadProSchedule()
                        vm.selectTab(DiamondTab.NEW_GAME)
                    },
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val quickPairs = listOf(
                    Triple("Phillies @ Pirates (MLB)", "mlb_143", "mlb_134"),
                    Triple("IronPigs @ Curve (MiLB)", "mlb_1410", "mlb_452"),
                    Triple("Hawks @ Ridge (11U LL)", "tm_hawks_11u", "tm_ridge_11u"),
                    Triple("Storm @ Blazers (12U SB)", "tm_storm_12u", "tm_blazers_12u"),
                )
                quickPairs.forEach { (label, awayId, homeId) ->
                    if (state.teams.any { it.id == awayId } && state.teams.any { it.id == homeId }) {
                        SmallActionPill(
                            text = "⚡ $label",
                            onClick = { vm.quickLaunchStarredMatchup(awayId, homeId) },
                        )
                    }
                }
            }
        }

        // Games List Card
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Ballpark Scoreboard & Games",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = if (state.games.isEmpty()) "Start your first game to track pitches, box scores, and paper scorebooks."
                        else "Tap any game to jump straight into Live Scoring or view its Paper Scorebook.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.games.isEmpty()) {
                TonalListTile(
                    onClick = { vm.selectTab(DiamondTab.NEW_GAME) },
                ) {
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
                                Icon(
                                    Icons.Rounded.SportsBaseball,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No games scored yet — Tap to set your lineup",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Pre-loaded with Phillies, Pirates, IronPigs, Curve, Valley Hawks 11U, and Keystone Storm 12U.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                state.games.forEach { game ->
                    val derived = remember(game) { ScoreEngine.deriveGameState(game) }
                    val presetBadge = Presets.RULE_PRESETS.find { it.id == game.presetId }?.badge
                        ?: if (game.sport == "softball") "Softball" else "Baseball"
                    val isLive = !derived.isOver && game.status == "live"

                    TonalListTile(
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
                                        "LIVE • ${if (derived.half == "top") "▲" else "▼"} ${derived.inning}"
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
                            }
                            Text(
                                text = "${game.date}${if (game.location.isNotBlank()) " • ${game.location}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        // Away & Home score rows
                        listOf(derived.away, derived.home).forEach { side ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(parseHexColor(side.colorHex)),
                                    )
                                    Text(
                                        text = side.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${side.hits}H  ${side.errors}E",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = side.runs.toString(),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmallActionPill(
                                    text = if (isLive) "Score Live" else "Review",
                                    icon = Icons.Rounded.PlayArrow,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    onClick = { vm.selectGame(game.id, DiamondTab.LIVE) },
                                )
                                SmallActionPill(
                                    text = "Paper Book",
                                    icon = Icons.Rounded.MenuBook,
                                    onClick = { vm.selectGame(game.id, DiamondTab.SCOREBOOK) },
                                )
                                SmallActionPill(
                                    text = "MVP Card",
                                    icon = Icons.Rounded.PhotoCamera,
                                    onClick = {
                                        HighlightCardExporter.generateAndShareHighlightPng(context, game)
                                            .onFailure { vm.showToast("Card error: ${it.message}") }
                                    },
                                )
                                SmallActionPill(
                                    text = "BAND",
                                    icon = Icons.Rounded.Share,
                                    onClick = { recapGame = game },
                                )
                            }
                            IconButton(
                                onClick = { deleteConfirmGame = game },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete game",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pitch Smart & Little League Pitcher Rest-Day Board
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pitch Smart & Rest-Day Tracker",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Automatic Little League / Pitch Smart eligibility across your scored games.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SmallActionPill(
                    text = "Pitch Table",
                    icon = Icons.Rounded.Edit,
                    onClick = { showPitchRulesEditor = true },
                )
            }

            if (restRows.isEmpty()) {
                Text(
                    text = "Pitcher counts and mandatory rest days appear automatically once pitches are logged in a baseball game.",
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${row.number} ${row.name} (Age ${row.age})",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "${row.teamName} • Pitched ${row.gameDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusCapsule(
                                text = if (row.isEligibleToday) "ELIGIBLE NOW" else "REST TIL ${row.eligibleDate}",
                                containerColor = if (row.isEligibleToday) BallEmerald else OutCrimson,
                                contentColor = Color.White,
                            )
                        }
                        val lockNote = if (row.officialPitches != row.actualPitches) {
                            " (Threshold locked at ${row.officialPitches} P)"
                        } else ""
                        Text(
                            text = "${row.actualPitches} pitches$lockNote • ${row.restDays} calendar rest day${if (row.restDays == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Offline Backup, Restore & Pixel Home-Screen Widget Tip Card
        BentoCard {
            Text(
                text = "Pixel Widget & Season JSON Backup",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Tip: Long-press your Pixel 10 Pro XL home screen -> Widgets -> Diamond Scorekeeper to pin the live Ballpark Scoreboard next to Geist Command Center!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "All rosters and pitch-by-pitch game logs live in local Room SQLite. Export a snapshot anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallActionPill(
                    text = "Export Backup JSON",
                    icon = Icons.Rounded.Download,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        exportBackupLauncher.launch("diamond-scorekeeper-backup-${ScoreEngine.todayIso()}.json")
                    },
                )
                SmallActionPill(
                    text = "Import JSON",
                    icon = Icons.Rounded.Upload,
                    onClick = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                )
            }
        }

        Spacer(Modifier.height(84.dp))
    }

    // BAND Recap Dialog
    recapGame?.let { g ->
        val recapText = remember(g) { ScoreEngine.formatBandRecap(g) }
        AlertDialog(
            onDismissRequest = { recapGame = null },
            title = { Text("BAND & Team Chat Recap") },
            text = {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        text = recapText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }
            },
            confirmButton = {
                ExpressivePrimaryButton(
                    text = "Share Recap",
                    icon = Icons.Rounded.Share,
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, recapText)
                        }
                        context.startActivity(Intent.createChooser(send, "Share Game Recap"))
                        recapGame = null
                    },
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Game Recap", recapText))
                        vm.showToast("Copied recap to clipboard!")
                        recapGame = null
                    },
                ) {
                    Text("Copy Text")
                }
            },
        )
    }

    // Delete confirmation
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

    // Editable Pitch Rules Dialog
    if (showPitchRulesEditor) {
        PitchRulesEditorDialog(
            initial = state.pitchRules,
            onDismiss = { showPitchRulesEditor = false },
            onSave = {
                vm.savePitchRules(it)
                showPitchRulesEditor = false
            },
            onReset = {
                vm.resetPitchRules()
                showPitchRulesEditor = false
            },
        )
    }
}

@Composable
private fun PitchRulesEditorDialog(
    initial: PitchRulesConfig,
    onDismiss: () -> Unit,
    onSave: (PitchRulesConfig) -> Unit,
    onReset: () -> Unit,
) {
    var warnBuf by remember { mutableStateOf(initial.warnBuffer.toString()) }
    var ageMaxValues by remember {
        mutableStateOf(initial.ageMaxes.map { it.maxPitches.toString() })
    }
    var tierMaxValues by remember {
        mutableStateOf(initial.restTiers.map { it.max.toString() })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pitch Smart & League Limits") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ModernTextField(
                    value = warnBuf,
                    onValueChange = { warnBuf = it.filter(Char::isDigit) },
                    label = "Warning Buffer (Pitches before tier)",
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
                        )
                    }
                }
            }
        },
        confirmButton = {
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
        },
        dismissButton = {
            Row {
                TextButton(onClick = onReset) { Text("Reset Defaults") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
