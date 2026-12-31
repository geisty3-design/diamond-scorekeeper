package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.ProSapphire
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import java.util.Locale

/**
 * v27.1.0 Phase II Wave 1:
 * 1) Live RE24 Run-Expectancy & Bunt-vs-Swing-vs-Steal Decision Matrix
 * 2) Little League Reg IV(i) Mandatory-Play Compliance (6 Defensive Outs + 1 PA)
 */
@Composable
fun Re24AndMandatoryPlaySheet(
    game: GameModel,
    st: DerivedGameState,
    allGames: List<GameModel>,
    initialTab: String = "re24", // "re24" | "mandatory"
    onAutoSubMandatoryPlayers: ((sideKey: String, updatedDefenseMap: Map<String, String>) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    val re24 = remember(st, allGames) { ScoreEngine.computeRe24DecisionMatrix(st, allGames) }
    val compliance = remember(game, st) { ScoreEngine.computeMandatoryPlayCompliance(game, st) }

    ProBottomSheet(
        title = if (tab == "re24") "RE24 Run-Expectancy & Bunt Matrix" else "Reg IV(i) Mandatory-Play Guardrail",
        subtitle = if (tab == "re24") {
            "${re24.baseOutLabel} • Base RE24 ${String.format(Locale.US, "%.2f R", re24.baseRe24)} (${re24.baseScoreOnePlusPct}% P≥1R)"
        } else {
            "Tracks exact real Defensive Outs (${compliance.requiredDefOuts} req) & Plate Appearances (${compliance.requiredPa} req)."
        },
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "re24" to "RE24 Tactics",
                "mandatory" to "Reg IV(i) (${compliance.awayPending.size + compliance.homePending.size})",
            ),
            selected = tab,
            onSelect = { tab = it },
        )

        if (tab == "re24") {
            ExpressiveHeroCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusCapsule(
                        text = re24.baseOutLabel.uppercase(),
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                    StatusCapsule(
                        text = "${re24.baseScoreOnePlusPct}% SCORE 1+ RUN",
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                    )
                }
                Text(
                    text = re24.batterSummaryNote,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${re24.oneRunRecommendation}  •  ${re24.bigInningRecommendation}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Turf100,
                )
            }

            re24.tactics.forEach { row ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = row.tacticTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                if (row.isRecommendedForOneRun) {
                                    StatusCapsule(
                                        text = "BEST 1-RUN",
                                        containerColor = BallEmerald,
                                        contentColor = Turf950,
                                    )
                                }
                                if (row.isRecommendedForBigInning) {
                                    StatusCapsule(
                                        text = "BIG INNING",
                                        containerColor = Gold400,
                                        contentColor = Turf950,
                                    )
                                }
                            }
                            Text(
                                text = "Delta: ${row.deltaRe24Text}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = row.expectedRunsText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${row.scoreOnePlusPct}% P≥1R",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = row.coachingNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            ExpressiveHeroCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (compliance.hasPendingPlayers) Gold400 else BallEmerald,
                    )
                    StatusCapsule(
                        text = if (!compliance.hasPendingPlayers) "100% COMPLIANT" else if (compliance.isWarningWindowActive) "LATE-INNING ALERT" else "TRACKING LIVE",
                        containerColor = if (!compliance.hasPendingPlayers) BallEmerald else if (compliance.isWarningWindowActive) OutCrimson else Gold400,
                        contentColor = if (compliance.isWarningWindowActive && compliance.hasPendingPlayers) Color.White else Turf950,
                    )
                }
                Text(
                    text = compliance.headlineBanner,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            listOf(
                Triple("away", st.away, compliance.awayPending),
                Triple("home", st.home, compliance.homePending),
            ).forEach { (sideKey, sideState, pendingRows) ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${sideState.name} (${if (pendingRows.isEmpty()) "All Met" else "${pendingRows.size} Pending"})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        val defPending = pendingRows.filter { it.defOutsNeeded > 0 }
                        if (defPending.isNotEmpty() && onAutoSubMandatoryPlayers != null && !st.isOver) {
                            SmallActionPill(
                                text = "Sub Onto Defense",
                                icon = Icons.Rounded.AutoAwesome,
                                containerColor = Gold400,
                                contentColor = Turf950,
                                onClick = {
                                    // Place pending defenders into non-battery spots first (RF, LF, CF, 2B, 3B, 1B, SS)
                                    val subOrder = listOf("RF", "LF", "CF", "SF", "2B", "3B", "1B", "SS")
                                    val nextDef = sideState.defense.toMutableMap()
                                    val activeOnField = nextDef.values.toMutableSet()
                                    val availSpots = subOrder.filter { pos ->
                                        val curId = nextDef[pos]
                                        curId != null && defPending.none { it.playerId == curId }
                                    }.toMutableList()
                                    defPending.filter { it.playerId !in activeOnField }.forEach { row ->
                                        val spot = availSpots.removeFirstOrNull()
                                        if (spot != null) {
                                            nextDef[spot] = row.playerId
                                            activeOnField.add(row.playerId)
                                        }
                                    }
                                    onAutoSubMandatoryPlayers(sideKey, nextDef)
                                },
                            )
                        }
                    }

                    if (pendingRows.isEmpty()) {
                        Text(
                            text = "Every rostered player has completed ≥${compliance.requiredDefOuts} defensive outs and ≥${compliance.requiredPa} PA.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        pendingRows.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "#${row.number} ${row.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                val needsTxt = buildList {
                                    if (row.defOutsNeeded > 0) add("Need ${row.defOutsNeeded} Def Out (${row.defensiveOutsPlayed}/${compliance.requiredDefOuts})")
                                    if (row.atBatsNeeded > 0) add("Need ${row.atBatsNeeded} AB")
                                }.joinToString(" • ")
                                Text(
                                    text = needsTxt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (compliance.isWarningWindowActive) OutCrimson else ProSapphire,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * v27.1.0 Phase II Wave 1: 1-Tap Doubleheader "Game 2 Instant Flip" Sheet.
 * Swaps Home/Visitor, carries over Game 1 Pitch Smart lockouts onto fresh starting pitchers,
 * and optionally continues continuous batting orders right where Game 1 ended!
 */
@Composable
fun DoubleheaderGame2FlipSheet(
    game1: GameModel,
    pitchRules: PitchRulesConfig,
    onLaunchGame2: (GameModel) -> Unit,
    onDismiss: () -> Unit,
) {
    var swapHomeAway by remember { mutableStateOf(true) }
    var rotateContinuousOrder by remember { mutableStateOf(game1.rules.lineupMode == "continuous") }

    val (previewGame2, summary) = remember(game1, pitchRules, swapHomeAway, rotateContinuousOrder) {
        ScoreEngine.buildDoubleheaderGame2Model(
            game1 = game1,
            pitchRules = pitchRules,
            swapHomeAway = swapHomeAway,
            rotateContinuousOrder = rotateContinuousOrder,
        )
    }

    ProBottomSheet(
        title = "Doubleheader Game 2 Instant Flip",
        subtitle = "${summary.game1ScoreHeadline} → ${previewGame2.away.shortName} at ${previewGame2.home.shortName}",
        onDismiss = onDismiss,
    ) {
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Swap Home & Visitor Dugouts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${previewGame2.away.name} (Visitors) at ${previewGame2.home.name} (Home)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = swapHomeAway, onCheckedChange = { swapHomeAway = it })
            }
        }

        if (game1.rules.lineupMode == "continuous") {
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Continue Batting Order Where Game 1 Left Off", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Lets bottom-of-the-order hitters lead off Game 2 fairly.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = rotateContinuousOrder, onCheckedChange = { rotateContinuousOrder = it })
                }
            }
        }

        TonalListTile {
            Text(
                text = "Game 2 Fresh Starting Pitchers & Pitch Smart Carryover",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "• ${summary.awayNextStarterName}\n• ${summary.homeNextStarterName}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (summary.armRows.isEmpty()) {
                Text(
                    text = "No pitches logged in Game 1 — all arms eligible.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                summary.armRows.forEach { arm ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${arm.sideLabel}: #${arm.number} ${arm.name}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        StatusCapsule(
                            text = if (arm.eligibleForGame2Mound) "${arm.game1Pitches}P OK" else "LOCKED (${arm.game1Pitches}P)",
                            containerColor = if (arm.eligibleForGame2Mound) BallEmerald else OutCrimson,
                            contentColor = if (arm.eligibleForGame2Mound) Turf950 else Color.White,
                        )
                    }
                }
            }
        }

        ExpressivePrimaryButton(
            text = "Start Doubleheader Game 2 Now",
            icon = Icons.Rounded.SwapHoriz,
            containerColor = Gold400,
            contentColor = Turf950,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onLaunchGame2(previewGame2) },
        )
    }
}
