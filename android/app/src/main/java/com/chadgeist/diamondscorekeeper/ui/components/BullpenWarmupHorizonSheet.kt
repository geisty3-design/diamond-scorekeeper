package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import kotlinx.coroutines.delay

/**
 * v19.0.0 (Wave 2): Multi-Pitcher Bullpen Warmup Tracker & Tomorrow Pitch-Smart Eligibility Horizon Sheet.
 */
@Composable
fun BullpenWarmupHorizonSheet(
    game: GameModel,
    st: DerivedGameState,
    teams: List<TeamModel>,
    allGames: List<GameModel>,
    pitchRules: PitchRulesConfig,
    onSendPitcherToMound: (sideKey: String, pitcherPlayerId: String, pitcherName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var sideKey by remember { mutableStateOf(st.defenseKey) }
    val activeSide = if (sideKey == "away") st.away else st.home
    val currentMoundPid = activeSide.defense["P"].orEmpty()

    // Synthesize a TeamModel from either the saved club or live game roster so 100% of arms appear
    val resolvedTeam = remember(sideKey, activeSide, teams) {
        teams.find { it.id == activeSide.teamId } ?: TeamModel(
            id = activeSide.teamId ?: "live_$sideKey",
            name = activeSide.name,
            shortName = activeSide.shortName,
            colorHex = activeSide.colorHex,
            players = activeSide.roster.map { sl ->
                PlayerModel(
                    id = sl.playerId,
                    number = sl.number,
                    name = sl.name,
                    age = sl.age,
                    bats = sl.bats,
                    throwsHand = sl.throwsHand,
                    primaryPos = sl.primaryPos.ifBlank { sl.startPos },
                )
            },
        )
    }

    val horizonRows = remember(resolvedTeam, allGames, pitchRules, game.date) {
        ScoreEngine.buildTournamentPitchBudget(
            team = resolvedTeam,
            allGames = allGames,
            config = pitchRules,
            targetDateStr = game.date.ifBlank { ScoreEngine.todayIso() },
        )
    }

    // Live Bullpen Warmup State (supports warming 2 arms side-by-side)
    val warmupStartMsByPid = remember { mutableStateMapOf<String, Long>() }
    val warmupThrowsByPid = remember { mutableStateMapOf<String, Int>() }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(warmupStartMsByPid.size) {
        while (warmupStartMsByPid.isNotEmpty()) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val zeroRestMax = pitchRules.restTiers.firstOrNull { it.restDays == 0 }?.max ?: 20
    val oneRestMax = pitchRules.restTiers.firstOrNull { it.restDays == 1 }?.max ?: 35

    ProBottomSheet(
        title = "Bullpen Warmup & Tomorrow Horizon",
        subtitle = "Track bullpen warmup throws + live ${zeroRestMax}P (0-Day) & ${oneRestMax}P (1-Day) Pitch Smart cutoffs.",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "away" to "${st.away.shortName} Bullpen",
                "home" to "${st.home.shortName} Bullpen",
            ),
            selected = sideKey,
            onSelect = { sideKey = it },
        )

        // 1. Active Bullpen Warmup Slots
        Text("1. Live Bullpen Warmup Clock", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        val reliefCandidates = remember(activeSide, currentMoundPid) {
            activeSide.roster.filter { it.playerId != currentMoundPid }
                .sortedBy { if (it.primaryPos == "P") 0 else 1 }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            reliefCandidates.take(10).forEach { arm ->
                val isWarming = warmupStartMsByPid.containsKey(arm.playerId)
                FilterChip(
                    selected = isWarming,
                    onClick = {
                        if (isWarming) {
                            warmupStartMsByPid.remove(arm.playerId)
                            warmupThrowsByPid.remove(arm.playerId)
                        } else {
                            warmupStartMsByPid[arm.playerId] = System.currentTimeMillis()
                            warmupThrowsByPid[arm.playerId] = 0
                        }
                    },
                    label = { Text("${if (isWarming) "🔥 " else "+ "}#${arm.number} ${arm.name.substringAfterLast(' ')}") },
                )
            }
        }

        if (warmupStartMsByPid.isEmpty()) {
            TonalListTile {
                Text(
                    text = "Tap a reliever above when they start throwing in the bullpen to track warmup time & throws.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            warmupStartMsByPid.entries.toList().forEach { (pid, startMs) ->
                val slot = activeSide.findPlayer(pid) ?: return@forEach
                val throwsCnt = warmupThrowsByPid[pid] ?: 0
                val elapsedSec = ((nowMs - startMs).coerceAtLeast(0L) / 1000L).toInt()
                val isHot = throwsCnt in 15..28 || elapsedSec >= 180
                val isOverthrowing = throwsCnt >= 30
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${slot.number} ${slot.name} (${slot.throwsHand}HP)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "Warming %d:%02d  •  %d Warmup Throws".format(elapsedSec / 60, elapsedSec % 60, throwsCnt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        StatusCapsule(
                            text = when {
                                isOverthrowing -> "⚠ ${throwsCnt}P PEN"
                                isHot -> "🔥 HOT / READY"
                                else -> "WARMING"
                            },
                            containerColor = when {
                                isOverthrowing -> StrikeAmber
                                isHot -> BallEmerald
                                else -> Gold400
                            },
                            contentColor = Turf950,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallActionPill(
                            text = "+5 Throws",
                            icon = Icons.Rounded.Add,
                            onClick = { warmupThrowsByPid[pid] = throwsCnt + 5 },
                        )
                        SmallActionPill(
                            text = "Sit Down",
                            icon = Icons.Rounded.Refresh,
                            onClick = {
                                warmupStartMsByPid.remove(pid)
                                warmupThrowsByPid.remove(pid)
                            },
                        )
                        SmallActionPill(
                            text = "Put on Mound",
                            icon = Icons.Rounded.SwapHoriz,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = {
                                warmupStartMsByPid.remove(pid)
                                onSendPitcherToMound(sideKey, pid, slot.name)
                            },
                        )
                    }
                }
            }
        }

        // 2. Tomorrow & Bracket Pitch-Smart Horizon Table
        Text("2. Tomorrow & Bracket Pitch-Smart Horizon", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("PITCHER", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(135.dp))
                    HorizonCell("TODAY", 52.dp, true)
                    HorizonCell("0d (≤$zeroRestMax)", 68.dp, true)
                    HorizonCell("1d (≤$oneRestMax)", 68.dp, true)
                    HorizonCell("MAX LEFT", 68.dp, true)
                    Text("STATUS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(110.dp))
                }
                horizonRows.forEach { r ->
                    val onMound = r.playerId == currentMoundPid
                    val pitchesInThisGame = activeSide.pitcherStats[r.playerId]?.pitches ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${if (onMound) "⚾ " else ""}#${r.number} ${r.name}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (onMound) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(135.dp),
                        )
                        HorizonCell("${pitchesInThisGame}P", 52.dp)
                        HorizonCell(if (r.eligibleToday) "${r.zeroDayRestBudget}P" else "—", 68.dp)
                        HorizonCell(if (r.eligibleToday) "${r.oneDayRestBudget}P" else "—", 68.dp)
                        HorizonCell(if (r.eligibleToday) "${r.dailyMaxBudget}P" else "REST", 68.dp)
                        Text(
                            text = when {
                                !r.eligibleToday -> "Rest til ${r.eligibleDate}"
                                r.zeroDayRestBudget > 0 -> "Eligible Tmrw ✓"
                                else -> "Needs Rest Tmrw"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!r.eligibleToday) OutCrimson else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(110.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonCell(text: String, width: androidx.compose.ui.unit.Dp, header: Boolean = false) {
    Text(
        text = text,
        style = if (header) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
        fontWeight = if (header) FontWeight.ExtraBold else FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(width),
    )
}
