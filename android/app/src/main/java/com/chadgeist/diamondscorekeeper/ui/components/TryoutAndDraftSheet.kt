package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chadgeist.diamondscorekeeper.domain.DraftedTeamBucket
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamExpenseEntry
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.TryoutAndExpenseExporter
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TryoutAndDraftSheet(
    candidates: List<TryoutCandidateEntry>,
    expenses: List<TeamExpenseEntry>,
    teams: List<TeamModel>,
    games: List<GameModel>,
    initialTab: String = "tryout", // "tryout" | "draft" | "expenses"
    onSaveCandidate: (TryoutCandidateEntry) -> Unit,
    onDeleteCandidate: (String) -> Unit,
    onCommitDraftedTeams: (List<DraftedTeamBucket>, String) -> Unit,
    onSaveExpense: (TeamExpenseEntry) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    val subtitle = when (activeTab) {
        "draft" -> "Serpentine Snake-Draft Balancer • Balances Pitchers, Catchers & Measured Drills."
        "expenses" -> "100% Real Umpire Cash Envelopes, Tournament Entries & Gear Ledger (Starts at $0.00)."
        else -> "100% Offline Bib Check-In, Sprint Stopwatch & Real Fielding/BP Rep Counters."
    }

    ProBottomSheet(
        title = when (activeTab) {
            "draft" -> "League Snake-Draft Balancer"
            "expenses" -> "Umpire & Tournament Fee Ledger"
            else -> "Offline Tryout Clipboard"
        },
        subtitle = subtitle,
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "tryout" to "Tryouts (${candidates.size})",
                "draft" to "Snake Draft",
                "expenses" to "Fee Ledger",
            ),
            selected = activeTab,
            onSelect = { activeTab = it },
        )

        when (activeTab) {
            "tryout" -> TryoutClipboardTab(
                candidates = candidates,
                onSaveCandidate = onSaveCandidate,
                onDeleteCandidate = onDeleteCandidate,
                onExportCsv = {
                    TryoutAndExpenseExporter.exportAndShareTryoutCsv(context, candidates)
                        .onFailure { onToast("CSV error: ${it.message}") }
                },
                onToast = onToast,
            )
            "draft" -> SnakeDraftBalancerTab(
                candidates = candidates,
                onCommitDraftedTeams = onCommitDraftedTeams,
                onExportPdf = { buckets, divName ->
                    TryoutAndExpenseExporter.exportAndShareTryoutDraftPdf(
                        context = context,
                        candidates = candidates,
                        draftedTeams = buckets,
                        divisionLabel = divName,
                    ).onFailure { onToast("PDF error: ${it.message}") }
                },
                onToast = onToast,
            )
            else -> TeamExpenseLedgerTab(
                expenses = expenses,
                teams = teams,
                games = games,
                onSaveExpense = onSaveExpense,
                onDeleteExpense = onDeleteExpense,
                onExportCsv = { filtered, summary ->
                    TryoutAndExpenseExporter.exportAndShareExpensesCsv(context, filtered, summary)
                        .onFailure { onToast("CSV error: ${it.message}") }
                },
                onToast = onToast,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TryoutClipboardTab(
    candidates: List<TryoutCandidateEntry>,
    onSaveCandidate: (TryoutCandidateEntry) -> Unit,
    onDeleteCandidate: (String) -> Unit,
    onExportCsv: () -> Unit,
    onToast: (String) -> Unit,
) {
    var bibInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var ageInput by remember { mutableStateOf("11") }
    var batsInput by remember { mutableStateOf("R") }
    var throwsInput by remember { mutableStateOf("R") }
    var posInput by remember { mutableStateOf("SS") }
    var pitcherReady by remember { mutableStateOf(false) }
    var catcherReady by remember { mutableStateOf(false) }
    var armMphInput by remember { mutableStateOf("") }
    var selectedCandidateId by remember { mutableStateOf(candidates.firstOrNull()?.id.orEmpty()) }

    // Built-in Live Tryout Stopwatch (Home->1B, 2B Pop, 60-Yd)
    var watchSplit by remember { mutableStateOf("h2f") } // "h2f" | "pop" | "sixty"
    var watchRunning by remember { mutableStateOf(false) }
    var startNano by remember { mutableLongStateOf(0L) }
    var elapsedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(watchRunning) {
        while (watchRunning) {
            elapsedMs = (System.nanoTime() - startNano) / 1_000_000L
            delay(25L)
        }
    }
    val curSec = elapsedMs / 1000.0

    TonalListTile {
        Text("Check In Tryout Player", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(
                value = bibInput,
                onValueChange = { bibInput = it.take(5) },
                label = "Bib #",
                modifier = Modifier.weight(0.75f),
            )
            ModernTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = "Player Name",
                modifier = Modifier.weight(1.75f),
            )
            ModernTextField(
                value = ageInput,
                onValueChange = { ageInput = it.filter(Char::isDigit).take(2) },
                label = "Age",
                modifier = Modifier.weight(0.65f),
            )
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Presets.POSITIONS.take(9).forEach { pos ->
                FilterChip(
                    selected = posInput == pos.code,
                    onClick = { posInput = pos.code },
                    label = { Text(pos.code) },
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("R", "L", "S").forEach { b ->
                SmallActionPill(
                    text = "Bats $b",
                    containerColor = if (batsInput == b) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (batsInput == b) Turf950 else MaterialTheme.colorScheme.onSurface,
                    onClick = { batsInput = b },
                )
            }
            listOf("R", "L").forEach { t ->
                SmallActionPill(
                    text = "Throws $t",
                    containerColor = if (throwsInput == t) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (throwsInput == t) Turf950 else MaterialTheme.colorScheme.onSurface,
                    onClick = { throwsInput = t },
                )
            }
            SmallActionPill(
                text = if (pitcherReady) "✓ Pitcher" else "+ Pitcher",
                containerColor = if (pitcherReady) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (pitcherReady) Turf950 else MaterialTheme.colorScheme.onSurface,
                onClick = { pitcherReady = !pitcherReady },
            )
            SmallActionPill(
                text = if (catcherReady) "✓ Catcher" else "+ Catcher",
                containerColor = if (catcherReady) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (catcherReady) Turf950 else MaterialTheme.colorScheme.onSurface,
                onClick = { catcherReady = !catcherReady },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = armMphInput,
                onValueChange = { armMphInput = it.filter(Char::isDigit).take(3) },
                label = "Radar MPH (Optional)",
                modifier = Modifier.weight(1f),
            )
            ExpressivePrimaryButton(
                text = "Add Bib",
                icon = Icons.Rounded.Add,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (nameInput.isBlank() && bibInput.isBlank()) {
                        onToast("Enter a Bib # or Player Name")
                        return@ExpressivePrimaryButton
                    }
                    val nextBib = bibInput.trim().ifBlank { "${candidates.size + 1}" }
                    val newEntry = TryoutCandidateEntry(
                        id = "try_${System.currentTimeMillis()}",
                        bibNumber = nextBib,
                        name = nameInput.trim().ifBlank { "Bib #$nextBib" },
                        age = ageInput.toIntOrNull()?.coerceIn(5, 22) ?: 11,
                        bats = batsInput,
                        throwsHand = throwsInput,
                        primaryPos = posInput,
                        armVeloMph = armMphInput.toIntOrNull()?.coerceIn(0, 105) ?: 0,
                        pitcherReady = pitcherReady || posInput == "P",
                        catcherReady = catcherReady || posInput == "C",
                        evalDate = ScoreEngine.todayIso(),
                    )
                    onSaveCandidate(newEntry)
                    selectedCandidateId = newEntry.id
                    bibInput = ""
                    nameInput = ""
                    armMphInput = ""
                },
            )
        }
    }

    val activeCand = candidates.find { it.id == selectedCandidateId } ?: candidates.firstOrNull()
    if (activeCand != null) {
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Live Drill Station: #${activeCand.bibNumber} ${activeCand.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            SegmentedPillRow(
                options = listOf(
                    "h2f" to "Home → 1B",
                    "pop" to "2B Pop",
                    "sixty" to "60-Yd",
                ),
                selected = watchSplit,
                onSelect = {
                    watchRunning = false
                    elapsedMs = 0L
                    watchSplit = it
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "%.2fs".format(Locale.US, curSec),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    color = if (watchRunning) Gold400 else MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallActionPill(
                        text = if (watchRunning) "STOP" else "START",
                        containerColor = if (watchRunning) OutCrimson else BallEmerald,
                        contentColor = if (watchRunning) MaterialTheme.colorScheme.onError else Turf950,
                        onClick = {
                            if (!watchRunning) {
                                startNano = System.nanoTime()
                                elapsedMs = 0L
                                watchRunning = true
                            } else {
                                elapsedMs = (System.nanoTime() - startNano) / 1_000_000L
                                watchRunning = false
                            }
                        },
                    )
                    if (!watchRunning && curSec >= 1.10) {
                        SmallActionPill(
                            text = "Stamp Time",
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = {
                                val rounded = (curSec * 100.0).toInt() / 100.0
                                val updated = when (watchSplit) {
                                    "pop" -> activeCand.copy(popTimeSec = rounded)
                                    "sixty" -> activeCand.copy(sixtyYdSec = rounded)
                                    else -> activeCand.copy(homeToFirstSec = rounded)
                                }
                                onSaveCandidate(updated)
                                onToast("Stamped %.2fs for #${activeCand.bibNumber} ${activeCand.name}".format(Locale.US, rounded))
                            },
                        )
                    }
                }
            }

            // Real Measured Rep Counters (Clean/Attempted Fielding & Solid/Swings Hitting)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Fielding: ${activeCand.fieldingPctText}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallActionPill(
                        text = "+ Clean Rep",
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                        onClick = {
                            onSaveCandidate(
                                activeCand.copy(
                                    fieldingClean = activeCand.fieldingClean + 1,
                                    fieldingTotal = activeCand.fieldingTotal + 1,
                                )
                            )
                        },
                    )
                    SmallActionPill(
                        text = "+ Bobble/Err",
                        onClick = {
                            onSaveCandidate(activeCand.copy(fieldingTotal = activeCand.fieldingTotal + 1))
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Cage / BP: ${activeCand.hittingPctText}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallActionPill(
                        text = "+ Solid Hit",
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = {
                            onSaveCandidate(
                                activeCand.copy(
                                    hittingBarrels = activeCand.hittingBarrels + 1,
                                    hittingSwings = activeCand.hittingSwings + 1,
                                )
                            )
                        },
                    )
                    SmallActionPill(
                        text = "+ Miss/Weak",
                        onClick = {
                            onSaveCandidate(activeCand.copy(hittingSwings = activeCand.hittingSwings + 1))
                        },
                    )
                }
            }
        }
    }

    if (candidates.isEmpty()) {
        TonalListTile {
            Text(
                text = "0 tryout players checked in yet — add your first Bib # above to start timing sprints and logging real fielding/BP reps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Evaluated Leaderboard (${candidates.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            SmallActionPill(
                text = "Export .CSV",
                icon = Icons.Rounded.TableChart,
                onClick = onExportCsv,
            )
        }

        val ranked = remember(candidates) {
            candidates.map { it to ScoreEngine.computeTryoutCompositeScore(it) }
                .sortedByDescending { it.second }
        }
        ranked.forEach { (cand, comp) ->
            val isSelected = cand.id == activeCand?.id
            TonalListTile(
                containerColor = if (isSelected) BallEmerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                onClick = { selectedCandidateId = cand.id },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bib #${cand.bibNumber} • ${cand.name} (${cand.primaryPos})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        val drillBits = buildList {
                            if (cand.homeToFirstSec > 0) add(String.format(Locale.US, "H-1B %.2fs", cand.homeToFirstSec))
                            if (cand.sixtyYdSec > 0) add(String.format(Locale.US, "60yd %.2fs", cand.sixtyYdSec))
                            if (cand.popTimeSec > 0) add(String.format(Locale.US, "Pop %.2fs", cand.popTimeSec))
                            if (cand.armVeloMph > 0) add("${cand.armVeloMph} MPH")
                            if (cand.fieldingTotal > 0) add("Fld ${cand.fieldingClean}/${cand.fieldingTotal}")
                            if (cand.hittingSwings > 0) add("BP ${cand.hittingBarrels}/${cand.hittingSwings}")
                        }.joinToString(" • ").ifBlank { "Tap to select & run drills" }
                        Text(
                            text = drillBits,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusCapsule(
                            text = if (comp > 0.0) String.format(Locale.US, "%.1f", comp) else "—",
                            containerColor = if (comp > 0.0) Gold400 else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (comp > 0.0) Turf950 else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        IconButton(onClick = { onDeleteCandidate(cand.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = OutCrimson, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SnakeDraftBalancerTab(
    candidates: List<TryoutCandidateEntry>,
    onCommitDraftedTeams: (List<DraftedTeamBucket>, String) -> Unit,
    onExportPdf: (List<DraftedTeamBucket>, String) -> Unit,
    onToast: (String) -> Unit,
) {
    var teamCount by remember { mutableIntStateOf(4) }
    var sport by remember { mutableStateOf("baseball") }
    var divisionPrefix by remember { mutableStateOf("Frontier Rec") }

    val customNames = remember(teamCount, divisionPrefix) {
        val mascots = listOf("Emerald", "Navy", "Crimson", "Gold", "Royal", "Teal", "Copper", "Slate")
        (0 until teamCount).map { idx -> "${divisionPrefix.trim().ifBlank { "Draft" }} ${mascots[idx]}" }
    }
    val buckets = remember(candidates, teamCount, customNames) {
        ScoreEngine.buildBalancedSnakeDraft(candidates, teamCount, customNames)
    }

    TonalListTile {
        Text("Serpentine Draft Settings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        ModernTextField(
            value = divisionPrefix,
            onValueChange = { divisionPrefix = it },
            label = "League / Division Name Prefix",
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (2..8).forEach { cnt ->
                SmallActionPill(
                    text = "$cnt Teams",
                    containerColor = if (teamCount == cnt) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (teamCount == cnt) Turf950 else MaterialTheme.colorScheme.onSurface,
                    onClick = { teamCount = cnt },
                )
            }
            SmallActionPill(
                text = if (sport == "baseball") "⚾ Baseball" else "🥎 Fastpitch",
                containerColor = BallEmerald,
                contentColor = Turf950,
                onClick = { sport = if (sport == "baseball") "softball" else "baseball" },
            )
        }
    }

    if (candidates.isEmpty()) {
        TonalListTile {
            Text(
                text = "Check in players on the Tryouts tab first — the Serpentine Snake-Draft Balancer will distribute Pitchers, Catchers, and measured composite scores across $teamCount teams automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ExpressivePrimaryButton(
            text = "Save $teamCount Teams to App",
            icon = Icons.Rounded.Groups,
            modifier = Modifier.weight(1f),
            onClick = {
                onCommitDraftedTeams(buckets, sport)
            },
        )
        SmallActionPill(
            text = "Print PDF",
            icon = Icons.Rounded.PictureAsPdf,
            containerColor = Gold400,
            contentColor = Turf950,
            onClick = { onExportPdf(buckets, divisionPrefix) },
        )
    }

    buckets.forEach { b ->
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TeamCrestBadge(
                        shortName = b.teamName.split(" ").lastOrNull()?.take(3)?.uppercase() ?: "TM${b.teamIndex + 1}",
                        colorHex = b.colorHex,
                        size = 30.dp,
                    )
                    Column {
                        Text(b.teamName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = "${b.players.size} Players • P: ${b.pitcherCount} • C: ${b.catcherCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StatusCapsule(
                    text = if (b.avgCompositeScore > 0.0) "AVG ${b.avgCompositeScore}" else "0 DRILLS",
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                )
            }
            b.players.forEachIndexed { idx, pl ->
                val comp = ScoreEngine.computeTryoutCompositeScore(pl)
                Text(
                    text = "${idx + 1}. Bib #${pl.bibNumber} ${pl.name} (${pl.primaryPos}${if (comp > 0) " • $comp" else ""})",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamExpenseLedgerTab(
    expenses: List<TeamExpenseEntry>,
    teams: List<TeamModel>,
    games: List<GameModel>,
    onSaveExpense: (TeamExpenseEntry) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onExportCsv: (List<TeamExpenseEntry>, com.chadgeist.diamondscorekeeper.domain.TeamExpenseSummary) -> Unit,
    onToast: (String) -> Unit,
) {
    val categories = listOf(
        "Umpire Fee",
        "Tournament Entry",
        "Game Balls & Gear",
        "Cage / Field Rental",
        "Team Travel / Other",
    )
    var teamFilterId by remember { mutableStateOf("") }
    var dateInput by remember { mutableStateOf(ScoreEngine.todayIso()) }
    var categoryInput by remember { mutableStateOf(categories.first()) }
    var descInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var paidByInput by remember { mutableStateOf("Team Fund") }
    var selectedClubId by remember {
        mutableStateOf(teams.firstOrNull { it.mlbId == 0 }?.id ?: teams.firstOrNull()?.id.orEmpty())
    }

    val scopedGamesCount = remember(games, teamFilterId) {
        if (teamFilterId.isBlank()) games.size
        else games.count { it.away.teamId == teamFilterId || it.home.teamId == teamFilterId }
    }
    val summary = remember(expenses, scopedGamesCount, teamFilterId) {
        ScoreEngine.summarizeTeamExpenses(expenses, scopedGamesCount, teamFilterId)
    }
    val visibleEntries = remember(expenses, teamFilterId) {
        val base = if (teamFilterId.isBlank()) expenses else expenses.filter { it.teamId == teamFilterId }
        base.sortedByDescending { it.date }
    }

    // Season Summary Card (Starts at $0.00 — 100% Real Logged Receipts Only)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Turf950,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "SEASON TOTAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = ScoreEngine.formatCentsUsd(summary.totalCents),
                        fontSize = 26.sp,
                        color = androidx.compose.ui.graphics.Color.White,
                        fontWeight = FontWeight.Black,
                    )
                }
                if (expenses.isNotEmpty()) {
                    SmallActionPill(
                        text = "Export .CSV",
                        icon = Icons.Rounded.TableChart,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = { onExportCsv(visibleEntries, summary) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Umpires: ${ScoreEngine.formatCentsUsd(summary.umpireCents)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = androidx.compose.ui.graphics.Color.White,
                )
                Text(
                    text = "Tourneys: ${ScoreEngine.formatCentsUsd(summary.tournamentCents)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = androidx.compose.ui.graphics.Color.White,
                )
                Text(
                    text = if (scopedGamesCount > 0) "${ScoreEngine.formatCentsUsd(summary.costPerScoredGameCents)}/GP" else "0 GP",
                    style = MaterialTheme.typography.labelSmall,
                    color = BallEmerald,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (summary.unreimbursedCents > 0L) {
                Text(
                    text = "Unreimbursed Out-of-Pocket: ${ScoreEngine.formatCentsUsd(summary.unreimbursedCents)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold400,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    // Optional Club Filter
    val localClubs = remember(teams) { teams.filter { it.mlbId == 0 }.ifEmpty { teams.take(6) } }
    if (localClubs.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = teamFilterId.isBlank(),
                onClick = { teamFilterId = "" },
                label = { Text("All Clubs") },
            )
            localClubs.forEach { tm ->
                FilterChip(
                    selected = teamFilterId == tm.id,
                    onClick = {
                        teamFilterId = tm.id
                        selectedClubId = tm.id
                    },
                    label = { Text(tm.shortName) },
                )
            }
        }
    }

    // Log Real Expense Form
    TonalListTile {
        Text("Log Real Umpire / Tournament Expense", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        DatePickerPillField(
            label = "Expense Date",
            dateIso = dateInput,
            onDateSelected = { dateInput = it },
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { cat ->
                SmallActionPill(
                    text = cat,
                    containerColor = if (categoryInput == cat) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (categoryInput == cat) Turf950 else MaterialTheme.colorScheme.onSurface,
                    onClick = { categoryInput = cat },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(
                value = amountInput,
                onValueChange = { raw -> amountInput = raw.filter { it.isDigit() || it == '.' }.take(9) },
                label = "Amount ($ USD)",
                modifier = Modifier.weight(0.95f),
            )
            ModernTextField(
                value = paidByInput,
                onValueChange = { paidByInput = it },
                label = "Paid By",
                modifier = Modifier.weight(1.05f),
            )
        }
        ModernTextField(
            value = descInput,
            onValueChange = { descInput = it },
            label = "Note (e.g. Plate + Base Umpire Cash vs. Red Land)",
            modifier = Modifier.fillMaxWidth(),
        )
        ExpressivePrimaryButton(
            text = "Log Expense Entry",
            icon = Icons.Rounded.CheckCircle,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val parsedUsd = amountInput.toDoubleOrNull()
                if (parsedUsd == null || parsedUsd <= 0.0) {
                    onToast("Enter a valid dollar amount (e.g. 65.00)")
                    return@ExpressivePrimaryButton
                }
                val cents = (parsedUsd * 100.0).roundToLong()
                val club = teams.find { it.id == selectedClubId }
                onSaveExpense(
                    TeamExpenseEntry(
                        id = "exp_${System.currentTimeMillis()}",
                        date = dateInput.ifBlank { ScoreEngine.todayIso() },
                        teamId = club?.id.orEmpty(),
                        teamShort = club?.shortName.orEmpty(),
                        category = categoryInput,
                        description = descInput.trim().ifBlank { categoryInput },
                        amountCents = cents,
                        paidBy = paidByInput.trim().ifBlank { "Team Fund" },
                        reimbursed = paidByInput.trim().equals("Team Fund", ignoreCase = true),
                    )
                )
                amountInput = ""
                descInput = ""
            },
        )
    }

    if (visibleEntries.isEmpty()) {
        TonalListTile {
            Text(
                text = "No expenses logged yet ($0.00) — record umpire plate/base cash, tournament entries, or cage rentals above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        visibleEntries.forEach { entry ->
            TonalListTile(
                onClick = {
                    onSaveExpense(entry.copy(reimbursed = !entry.reimbursed))
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${ScoreEngine.formatCentsUsd(entry.amountCents)} • ${entry.category}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${entry.date}${if (entry.teamShort.isNotBlank()) " • ${entry.teamShort}" else ""} • ${entry.description}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Paid by ${entry.paidBy} (tap to toggle reimbursed)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusCapsule(
                            text = if (entry.reimbursed) "SETTLED ✓" else "OWED",
                            containerColor = if (entry.reimbursed) BallEmerald else Gold400,
                            contentColor = Turf950,
                        )
                        IconButton(onClick = { onDeleteExpense(entry.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = OutCrimson, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
