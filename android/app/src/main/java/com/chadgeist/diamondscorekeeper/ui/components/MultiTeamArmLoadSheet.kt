package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.BullpenSessionLog
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v23.0.0 Wave 6: Multi-Team Combined 7-Day Arm-Load Safety Monitor (`Rec + Travel + School`).
 * Automatically merges identical athlete names across saved youth/local clubs and lets Chad link
 * nicknames or different jersey entries across clubs so combined 7-day game + bullpen pitch totals
 * and consecutive-day Pitch Smart rest rules protect every kid's arm.
 */
@Composable
fun MultiTeamArmLoadSheet(
    teams: List<TeamModel>,
    games: List<GameModel>,
    bullpenLogs: List<BullpenSessionLog>,
    manualLinks: List<Set<String>>,
    pitchRules: PitchRulesConfig,
    onLinkPlayers: (String, String) -> Unit,
    onUnlinkGroup: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val localClubs = remember(teams) {
        teams.filter { it.mlbId == 0 && it.proLevel.isBlank() }
    }
    var clubAId by remember(localClubs) { mutableStateOf(localClubs.getOrNull(0)?.id.orEmpty()) }
    var clubBId by remember(localClubs) {
        mutableStateOf(localClubs.getOrNull(1)?.id ?: localClubs.getOrNull(0)?.id.orEmpty())
    }
    val clubA = localClubs.find { it.id == clubAId }
    val clubB = localClubs.find { it.id == clubBId }

    var playerAId by remember(clubA) { mutableStateOf(clubA?.players?.firstOrNull()?.id.orEmpty()) }
    var playerBId by remember(clubB) { mutableStateOf(clubB?.players?.firstOrNull()?.id.orEmpty()) }
    var showLinker by remember { mutableStateOf(false) }

    val combinedRows = remember(teams, games, bullpenLogs, manualLinks, pitchRules) {
        ScoreEngine.buildCombinedSevenDayArmLoadBoard(
            teams = teams,
            games = games,
            bullpenLogs = bullpenLogs,
            manualLinkGroups = manualLinks,
            config = pitchRules,
        )
    }

    ProBottomSheet(
        title = "Multi-Team 7-Day Arm Safety",
        subtitle = "Unified Rec + Travel + School Pitch Smart rest & 7-day workload monitor.",
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusCapsule(
                text = "AUTO-LINKS MATCHING NAMES",
                containerColor = BallEmerald.copy(alpha = 0.22f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
            if (localClubs.size >= 2) {
                SmallActionPill(
                    text = if (showLinker) "Close Linker" else "+ Link Nickname",
                    icon = Icons.Rounded.AddLink,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = { showLinker = !showLinker },
                )
            }
        }

        if (showLinker && localClubs.size >= 2) {
            BentoCard(contentPadding = PaddingValues(12.dp)) {
                Text(
                    text = "Link Same Pitcher Across Two Clubs",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Pitchers with the same full name auto-link automatically. Use this if a player is listed under a nickname on a second club.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Club 1:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    localClubs.forEach { tm ->
                        FilterChip(selected = tm.id == clubAId, onClick = { clubAId = tm.id }, label = { Text(tm.shortName) })
                    }
                }
                if (clubA != null) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        clubA.players.forEach { pl ->
                            FilterChip(
                                selected = pl.id == playerAId,
                                onClick = { playerAId = pl.id },
                                label = { Text("#${pl.number} ${pl.name}") },
                            )
                        }
                    }
                }

                Text("Club 2:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    localClubs.filter { it.id != clubAId }.forEach { tm ->
                        FilterChip(selected = tm.id == clubBId, onClick = { clubBId = tm.id }, label = { Text(tm.shortName) })
                    }
                }
                if (clubB != null && clubB.id != clubAId) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        clubB.players.forEach { pl ->
                            FilterChip(
                                selected = pl.id == playerBId,
                                onClick = { playerBId = pl.id },
                                label = { Text("#${pl.number} ${pl.name}") },
                            )
                        }
                    }
                }

                ExpressivePrimaryButton(
                    text = "Link Pitcher Across Clubs",
                    icon = Icons.Rounded.AddLink,
                    enabled = playerAId.isNotBlank() && playerBId.isNotBlank() && playerAId != playerBId && clubAId != clubBId,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onLinkPlayers(playerAId, playerBId)
                        showLinker = false
                    },
                )
            }
        }

        if (manualLinks.isNotEmpty()) {
            val playerLookup = remember(teams) {
                teams.flatMap { tm -> tm.players.map { pl -> pl.id to "[${tm.shortName}] #${pl.number} ${pl.name}" } }.toMap()
            }
            TonalListTile {
                Text("Custom Cross-Club Links", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                manualLinks.forEach { grp ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = grp.mapNotNull { playerLookup[it] }.joinToString(" ↔ "),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f),
                        )
                        SmallActionPill(
                            text = "Unlink",
                            icon = Icons.Rounded.LinkOff,
                            onClick = { onUnlinkGroup(grp) },
                        )
                    }
                }
            }
        }

        if (combinedRows.isEmpty()) {
            TonalListTile {
                Text(
                    text = "No youth/local pitching workload recorded yet — score a game or log a bullpen to monitor 7-day multi-team arm load.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            combinedRows.forEach { row ->
                val loadPct = ((row.combinedPitches7d * 100f) / row.sevenDayCap.coerceAtLeast(1)).toInt().coerceIn(0, 100)
                TonalListTile {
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
                            PlayerPortraitAvatar(
                                playerId = row.athleteKey,
                                number = row.primaryNumber,
                                teamColorHex = row.primaryColorHex,
                                photoUri = row.primaryPhotoUri,
                                size = 48.dp,
                                cornerRadius = 14.dp,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(row.athleteName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                    if (row.isMultiTeamLinked) {
                                        StatusCapsule(
                                            text = "${row.linkedClubShorts.size} CLUBS",
                                            containerColor = Gold400,
                                            contentColor = Turf950,
                                        )
                                    }
                                }
                                Text(
                                    text = row.clubBreakdownText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = row.statusHeadline,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (row.alertLevel == "danger") OutCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        RadialStatGauge(
                            valuePct = loadPct,
                            label = "7d/${row.sevenDayCap}",
                            centerText = "${row.combinedPitches7d}P",
                            accentColor = when (row.alertLevel) {
                                "danger" -> OutCrimson
                                "warn" -> StrikeAmber
                                else -> BallEmerald
                            },
                            size = 58.dp,
                        )
                    }
                }
            }
        }
    }
}
