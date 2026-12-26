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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.BracketMatchupNode
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v18.0.0 (Wave 1): Weekend Tournament Pool-Play Tiebreaker & Elimination Bracket Sheet.
 * 100% Real Scored/Imported Games Only — zero artificial seed clubs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TournamentPoolAndBracketSheet(
    games: List<GameModel>,
    teams: List<TeamModel>,
    initialSeasonTag: String = "",
    onAssignGameTournamentTag: (gameId: String, seasonTag: String, bracketRound: String) -> Unit,
    onLaunchBracketMatchup: (node: BracketMatchupNode, seasonTag: String) -> Unit,
    onOpenExistingGame: (gameId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val knownTags = remember(games) {
        games.map { it.rules.seasonTag.trim() }.filter { it.isNotBlank() }.distinct()
    }
    var activeTag by remember(knownTags, initialSeasonTag) {
        mutableStateOf(initialSeasonTag.ifBlank { knownTags.firstOrNull().orEmpty() })
    }
    var diffCap by remember { mutableIntStateOf(8) }
    var includeConsolation by remember { mutableStateOf(false) }
    var customTagInput by remember { mutableStateOf(activeTag) }

    val standings = remember(games, activeTag, diffCap) {
        ScoreEngine.buildTournamentStandings(
            games = games,
            seasonFilter = activeTag,
            maxRunDiffCap = diffCap,
            poolOnly = true,
        )
    }
    val bracketNodes = remember(games, teams, activeTag, diffCap, includeConsolation) {
        ScoreEngine.buildChampionshipBracket(
            games = games,
            teams = teams,
            seasonFilter = activeTag,
            maxRunDiffCap = diffCap,
            includeConsolation = includeConsolation,
        )
    }

    ProBottomSheet(
        title = "Tournament Pool Tiebreakers & Bracket",
        subtitle = "Official Cascade: Win % → Head-to-Head → Fewest RA → ±${if (diffCap > 0) "$diffCap" else "∞"} Run Diff → RS",
        onDismiss = onDismiss,
    ) {
        // 1. Tournament Tag Filter & Run-Diff Cap Selector
        if (knownTags.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = activeTag.isBlank(),
                    onClick = { activeTag = "" },
                    label = { Text("All Games (${games.size})") },
                )
                knownTags.forEach { tag ->
                    FilterChip(
                        selected = activeTag.equals(tag, ignoreCase = true),
                        onClick = {
                            activeTag = tag
                            customTagInput = tag
                        },
                        label = { Text(tag) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(8 to "±8 Cap", 10 to "±10 Cap", 0 to "Uncapped").forEach { (cap, lbl) ->
                    FilterChip(
                        selected = diffCap == cap,
                        onClick = { diffCap = cap },
                        label = { Text(lbl) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("3rd Place", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Switch(checked = includeConsolation, onCheckedChange = { includeConsolation = it })
            }
        }

        // 2. Pool-Play Standings Table with Explicit Tiebreaker Explanation Badges
        if (standings.isEmpty()) {
            TonalListTile {
                Text(
                    text = "0 games recorded for this tournament pool yet — score or import real games (or tag an existing game below) to compute seeds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Text("Pool Standings & Seeding (${standings.size} Clubs)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            standings.forEachIndexed { idx, row ->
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
                                text = "#${idx + 1}",
                                containerColor = if (idx == 0) Gold400 else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (idx == 0) Turf950 else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            TeamCrestBadge(row.shortName, row.colorHex, size = 34.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.teamName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                val capText = if (row.cappedRunDiff >= 0) "+${row.cappedRunDiff}" else "${row.cappedRunDiff}"
                                Text(
                                    text = "RA ${row.runsAgainst} (${row.raPerGame}/G) • RS ${row.runsFor} • Capped Diff $capText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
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
                        Text(
                            text = "${row.wins}-${row.losses}${if (row.ties > 0) "-${row.ties}" else ""}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        // 3. Auto-Seeded Elimination Bracket Tree
        if (bracketNodes.isNotEmpty()) {
            Text("Elimination Bracket Tree", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            bracketNodes.forEach { node ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusCapsule(
                            text = node.roundTitle,
                            containerColor = if (node.roundCode == "CHAMP") Gold400 else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (node.roundCode == "CHAMP") Turf950 else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        when {
                            node.isFinal && node.linkedGameId != null -> {
                                SmallActionPill(
                                    text = "FINAL • View",
                                    containerColor = BallEmerald.copy(alpha = 0.25f),
                                    onClick = { onOpenExistingGame(node.linkedGameId) },
                                )
                            }
                            node.isLive && node.linkedGameId != null -> {
                                SmallActionPill(
                                    text = "LIVE • Open",
                                    containerColor = BallEmerald,
                                    contentColor = Turf950,
                                    onClick = { onOpenExistingGame(node.linkedGameId) },
                                )
                            }
                            node.topSeed != null && node.bottomSeed != null -> {
                                SmallActionPill(
                                    text = "Start Game",
                                    icon = Icons.Rounded.PlayArrow,
                                    containerColor = Gold400,
                                    contentColor = Turf950,
                                    onClick = { onLaunchBracketMatchup(node, activeTag) },
                                )
                            }
                        }
                    }

                    val topTxt = node.topSeed?.let { "#${it.seed} ${it.name}" } ?: "TBD (Awaiting Winner)"
                    val botTxt = node.bottomSeed?.let { "#${it.seed} ${it.name}" } ?: "TBD (Awaiting Winner)"
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(topTxt, style = MaterialTheme.typography.bodyMedium, fontWeight = if (node.winner == node.topSeed && node.topSeed != null) FontWeight.ExtraBold else FontWeight.Medium)
                        Text(node.topScore?.toString() ?: "—", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(botTxt, style = MaterialTheme.typography.bodyMedium, fontWeight = if (node.winner == node.bottomSeed && node.bottomSeed != null) FontWeight.ExtraBold else FontWeight.Medium)
                        Text(node.bottomScore?.toString() ?: "—", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // 4. Quick-Tag Existing Games into This Tournament Pool or Bracket Round
        if (games.isNotEmpty()) {
            TonalListTile {
                Text("Tag Saved Game into Tournament Pool / Round", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                ModernTextField(
                    value = customTagInput,
                    onValueChange = { customTagInput = it },
                    label = "Tournament / Weekend Name (e.g., Frontier Summer Classic)",
                    modifier = Modifier.fillMaxWidth(),
                )
                games.take(5).forEach { g ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${g.away.shortName} @ ${g.home.shortName} (${g.date})",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("POOL", "SF1", "SF2", "CHAMP").forEach { rnd ->
                                val isCur = g.rules.seasonTag.equals(customTagInput.trim(), ignoreCase = true) &&
                                    (g.rules.bracketRound.equals(rnd, ignoreCase = true) || (rnd == "POOL" && g.rules.bracketRound.isBlank()))
                                SmallActionPill(
                                    text = rnd,
                                    containerColor = if (isCur) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = if (isCur) Turf950 else MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        val cleanTag = customTagInput.trim().ifBlank { "Weekend Tournament" }
                                        customTagInput = cleanTag
                                        activeTag = cleanTag
                                        onAssignGameTournamentTag(g.id, cleanTag, if (rnd == "POOL") "" else rnd)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (standings.isNotEmpty()) {
            ExpressivePrimaryButton(
                text = "Share Pool Standings & Bracket to BAND / SMS",
                icon = Icons.Rounded.Share,
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val summaryText = buildString {
                        appendLine("🏆 ${activeTag.ifBlank { "TOURNAMENT" }.uppercase()} POOL STANDINGS & BRACKET")
                        standings.forEachIndexed { i, r ->
                            val diffStr = if (r.cappedRunDiff >= 0) "+${r.cappedRunDiff}" else "${r.cappedRunDiff}"
                            val tb = if (r.tiebreakNote.isNotBlank()) " [${r.tiebreakNote}]" else ""
                            appendLine("#${i + 1} ${r.teamName}: ${r.wins}-${r.losses}${if (r.ties > 0) "-${r.ties}" else ""} (RA ${r.runsAgainst}, RS ${r.runsFor}, Diff $diffStr)$tb")
                        }
                        if (bracketNodes.isNotEmpty()) {
                            appendLine()
                            appendLine("BRACKET:")
                            bracketNodes.forEach { n ->
                                val t = n.topSeed?.shortName ?: "TBD"
                                val b = n.bottomSeed?.shortName ?: "TBD"
                                val score = if (n.topScore != null && n.bottomScore != null) " (${n.topScore}-${n.bottomScore})" else ""
                                appendLine("• ${n.roundTitle}: $t vs. $b$score")
                            }
                        }
                    }.trim()
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, summaryText)
                    }
                    context.startActivity(Intent.createChooser(send, "Share Tournament Standings"))
                },
            )
        }
    }
}
