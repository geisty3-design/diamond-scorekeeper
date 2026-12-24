package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v14.0.0: Explained Real-Stats Batting Order Optimizer Sheet.
 * Orders 1-9 / Continuous lineup strictly from real recorded season stats (OBP, SB, QAB%, OPS, SLG, RISP)
 * plus Left/Right handedness alternation. When a team has 0 real PAs logged, it refuses to guess and keeps
 * their existing roster order untouched.
 */
@Composable
fun LineupOptimizerSheet(
    team: TeamModel,
    allGames: List<GameModel>,
    applyButtonLabel: String = "Apply Optimized Batting Order",
    onApplyOrder: (List<PlayerModel>) -> Unit,
    onDismiss: () -> Unit,
) {
    val report = remember(team, allGames) {
        ScoreEngine.buildExplainedLineupOptimization(team, allGames)
    }

    ProBottomSheet(
        title = "Real-Stats Lineup Optimizer",
        subtitle = "${team.name} • ${report.gamesSampled} Real Games Sampled (${report.totalTeamPa} PA)",
        onDismiss = onDismiss,
    ) {
        if (!report.hasRealStats) {
            ExpressiveHeroCard {
                StatusCapsule(
                    text = "ZERO-GUESSING GUARANTEE • 0 REAL PA LOGGED",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                Text(
                    text = "Score 1+ Game First to Unlock Stat Optimization",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${team.name} has 0 recorded plate appearances so far. Rather than inventing ratings or shuffling players arbitrarily, your current order is preserved as-is.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Turf100,
                )
            }
        } else {
            ExpressiveHeroCard {
                StatusCapsule(
                    text = "100% REAL SEASON STATS • L/R PLATOON BALANCE",
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                )
                Text(
                    text = "Recommended 1–${report.slots.size} Batting Order",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Built strictly from ${report.totalTeamPa} real plate appearances across ${report.gamesSampled} scored games.",
                    style = MaterialTheme.typography.labelMedium,
                    color = Turf100,
                )
                Spacer(Modifier.height(4.dp))
                ExpressivePrimaryButton(
                    text = applyButtonLabel,
                    icon = Icons.Rounded.AutoAwesome,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onApplyOrder(report.slots.map { it.player }) },
                )
            }
        }

        report.slots.forEach { slot ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slot.roleTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${slot.slotNumber}. #${slot.player.number} ${slot.player.name} (${slot.player.bats} • ${slot.player.primaryPos})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    StatusCapsule(
                        text = slot.statBadge,
                        containerColor = if (report.hasRealStats && slot.statBadge != "0 PA") Gold400.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = slot.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
