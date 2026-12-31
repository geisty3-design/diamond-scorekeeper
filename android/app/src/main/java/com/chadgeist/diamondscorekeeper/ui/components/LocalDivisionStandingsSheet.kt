package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.LocalDivisionGameResult
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v25.0.0 Wave 8: Offline Local Division Standings & Schedule Score Ledger.
 * Combines real scored games + offline commissioner/league final scores from other teams in your
 * division into official W-L-T, PCT, GB, RS, RA, and Head-to-Head standings (zero fake seed data!).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalDivisionStandingsSheet(
    games: List<GameModel>,
    teams: List<TeamModel>,
    reportedResults: List<LocalDivisionGameResult>,
    initialDivisionFilter: String = "",
    onSaveDivisionResult: (LocalDivisionGameResult) -> Unit,
    onDeleteDivisionResult: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    val knownDivisions = remember(games, teams, reportedResults) {
        buildSet {
            teams.filter { it.mlbId == 0 && it.proLevel.isBlank() }
                .mapNotNull { it.division.trim().takeIf { d -> d.isNotEmpty() } }
                .forEach { add(it) }
            games.filter { it.mlbGamePk == 0L }
                .mapNotNull { it.rules.seasonTag.trim().takeIf { t -> t.isNotEmpty() } }
                .forEach { add(it) }
            reportedResults.mapNotNull { it.divisionName.trim().takeIf { d -> d.isNotEmpty() } }
                .forEach { add(it) }
        }.toList()
    }

    var divisionFilter by remember(initialDivisionFilter, knownDivisions) {
        mutableStateOf(initialDivisionFilter.ifBlank { knownDivisions.firstOrNull().orEmpty() })
    }
    var newDivName by remember(divisionFilter) { mutableStateOf(divisionFilter.ifBlank { "Frontier Majors" }) }
    var newDate by remember { mutableStateOf(ScoreEngine.todayIso()) }
    var awayName by remember { mutableStateOf("") }
    var awayRunsTxt by remember { mutableStateOf("0") }
    var homeName by remember { mutableStateOf("") }
    var homeRunsTxt by remember { mutableStateOf("0") }

    val standings = remember(games, reportedResults, divisionFilter, teams) {
        ScoreEngine.buildLocalDivisionStandings(
            scoredGames = games,
            reportedResults = reportedResults,
            divisionFilter = divisionFilter,
            teams = teams,
        )
    }

    val filteredExternal = remember(reportedResults, divisionFilter) {
        if (divisionFilter.isBlank()) reportedResults
        else reportedResults.filter { it.divisionName.trim().equals(divisionFilter, ignoreCase = true) }
    }

    ProBottomSheet(
        title = "Offline Division Standings & Score Ledger",
        subtitle = "Official W-L-T • PCT • Games Back (GB) • RS / RA • Head-to-Head Tiebreakers",
        onDismiss = onDismiss,
    ) {
        if (knownDivisions.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = divisionFilter.isBlank(),
                    onClick = { divisionFilter = "" },
                    label = { Text("All Local Divisions") },
                )
                knownDivisions.forEach { div ->
                    FilterChip(
                        selected = divisionFilter.equals(div, ignoreCase = true),
                        onClick = {
                            divisionFilter = div
                            newDivName = div
                        },
                        label = { Text(div) },
                    )
                }
            }
        }

        // 1. Official Division Standings Table
        if (standings.isEmpty()) {
            TonalListTile {
                Text(
                    text = "0 division games recorded yet — score a final game or log an around-the-league division score below to calculate W-L-T, PCT, and Games Back.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Text(
                text = "${divisionFilter.ifBlank { "Local League" }} Standings (${standings.size} Clubs)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            standings.forEach { row ->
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
                            StatusCapsule(
                                text = "#${row.rank}",
                                containerColor = if (row.rank == 1) Gold400 else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (row.rank == 1) Turf950 else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            TeamCrestBadge(row.shortName, row.colorHex, size = 34.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.teamName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                val diffTxt = if (row.runDiff >= 0) "+${row.runDiff}" else "${row.runDiff}"
                                Text(
                                    text = "PCT ${row.winPctText} • GB ${row.gamesBackText} • RS ${row.runsScored} / RA ${row.runsAllowed} ($diffTxt)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (row.h2hSummaryText != "—") {
                                    Text(
                                        text = row.h2hSummaryText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${row.wins}-${row.losses}${if (row.ties > 0) "-${row.ties}" else ""}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            ExpressivePrimaryButton(
                text = "Share Division Standings to BAND / SMS",
                icon = Icons.Rounded.Share,
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val txt = buildString {
                        appendLine("🏆 ${divisionFilter.ifBlank { "LOCAL DIVISION" }.uppercase()} STANDINGS")
                        standings.forEach { r ->
                            val record = "${r.wins}-${r.losses}${if (r.ties > 0) "-${r.ties}" else ""}"
                            val gb = if (r.gamesBackText == "—") "Leader" else "${r.gamesBackText} GB"
                            appendLine("#${r.rank} ${r.teamName}: $record (${r.winPctText} • $gb • RS ${r.runsScored} / RA ${r.runsAllowed})")
                        }
                    }.trim()
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, txt)
                    }
                    context.startActivity(Intent.createChooser(send, "Share Division Standings"))
                },
            )
        }

        // 2. Quick-Log Other Division Game Score (Offline Commissioner Ledger)
        TonalListTile {
            Text(
                text = "Log Around-the-Division Final Score (Other Clubs)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(
                    value = newDivName,
                    onValueChange = { newDivName = it },
                    label = "Division / Pool",
                    modifier = Modifier.weight(1.2f),
                )
                DatePickerPillField(
                    label = "Date",
                    dateIso = newDate,
                    onDateSelected = { newDate = it },
                    modifier = Modifier.weight(1f),
                )
            }
            val localClubNames = remember(teams) {
                teams.filter { it.mlbId == 0 && it.proLevel.isBlank() }.map { it.name }.distinct().take(8)
            }
            if (localClubNames.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    localClubNames.forEach { nm ->
                        SmallActionPill(
                            text = nm,
                            onClick = {
                                if (awayName.isBlank()) awayName = nm
                                else if (homeName.isBlank() && !awayName.equals(nm, ignoreCase = true)) homeName = nm
                                else awayName = nm
                            },
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(
                    value = awayName,
                    onValueChange = { awayName = it },
                    label = "Visitor Club",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = awayRunsTxt,
                    onValueChange = { awayRunsTxt = it.filter(Char::isDigit).take(2) },
                    label = "R",
                    modifier = Modifier.weight(0.38f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(
                    value = homeName,
                    onValueChange = { homeName = it },
                    label = "Home Club",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = homeRunsTxt,
                    onValueChange = { homeRunsTxt = it.filter(Char::isDigit).take(2) },
                    label = "R",
                    modifier = Modifier.weight(0.38f),
                )
            }
            ExpressivePrimaryButton(
                text = "Add Final Score to Division Ledger",
                icon = Icons.Rounded.Add,
                enabled = awayName.isNotBlank() && homeName.isNotBlank() && !awayName.trim().equals(homeName.trim(), ignoreCase = true),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val cleanDiv = newDivName.trim().ifBlank { "Local Division" }
                    onSaveDivisionResult(
                        LocalDivisionGameResult(
                            id = "div_${System.currentTimeMillis()}",
                            divisionName = cleanDiv,
                            date = newDate,
                            awayTeamName = awayName.trim(),
                            awayRuns = awayRunsTxt.toIntOrNull() ?: 0,
                            homeTeamName = homeName.trim(),
                            homeRuns = homeRunsTxt.toIntOrNull() ?: 0,
                        )
                    )
                    divisionFilter = cleanDiv
                    awayName = ""
                    homeName = ""
                    awayRunsTxt = "0"
                    homeRunsTxt = "0"
                },
            )
        }

        // 3. Logged Around-the-Division Scores List
        if (filteredExternal.isNotEmpty()) {
            Text(
                text = "Logged Division Scores (${filteredExternal.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            filteredExternal.take(15).forEach { entry ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${entry.awayTeamName} ${entry.awayRuns} @ ${entry.homeTeamName} ${entry.homeRuns}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${entry.date} • ${entry.divisionName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteDivisionResult(entry.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = OutCrimson)
                        }
                    }
                }
            }
        }
    }
}
