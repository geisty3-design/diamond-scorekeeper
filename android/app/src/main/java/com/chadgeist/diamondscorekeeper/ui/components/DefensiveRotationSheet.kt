package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.DefensiveRotationPlan
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.ProSapphire
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.DugoutFenceCardExporter

/**
 * v11.0.0: Interactive 6-Inning Defensive Rotation Optimizer & Printable Dugout Fence Card Sheet.
 * - Balances bench innings, guarantees infield reps, prevents back-to-back bench sitting, and guards P <-> C eligibility
 * - Tap any two position cells in the same inning column to swap assignments on the fly with instant rule re-audit
 * - Exports a crisp Landscape 11x8.5 Dugout Chain-Link Fence PDF
 */
@Composable
fun DefensiveRotationSheet(
    team: TeamModel,
    initialInnings: Int = 6,
    initialFourOutfielders: Boolean = false,
    startingPitcherId: String? = null,
    gameMetaLabel: String = "",
    onApplyInningOneDefense: ((Map<String, String>) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var inningCount by remember { mutableIntStateOf(initialInnings.coerceIn(4, 9)) }
    var fourOutfielders by remember { mutableStateOf(initialFourOutfielders) }
    var plan by remember(team, inningCount, fourOutfielders, startingPitcherId) {
        mutableStateOf(
            ScoreEngine.buildDefensiveRotationPlan(
                team = team,
                inningCount = inningCount,
                fourOutfielders = fourOutfielders,
                startingPitcherId = startingPitcherId,
            )
        )
    }

    // Selected cell `(inningIdx, playerId)` for 2-tap same-inning position swaps
    var selectedSwapCell by remember { mutableStateOf<Pair<Int, String>?>(null) }

    ProBottomSheet(
        title = "${team.shortName} ${plan.inningCount}-Inning Defense Plan",
        subtitle = "Tap two positions in the same inning to swap • Ready for Dugout Fence PDF",
        onDismiss = onDismiss,
        trailingHeader = {
            SmallActionPill(
                text = "Fence PDF",
                icon = Icons.Rounded.PictureAsPdf,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = {
                    DugoutFenceCardExporter.generateAndShareFencePdf(
                        context = context,
                        plan = plan,
                        gameMetaLabel = gameMetaLabel,
                    )
                },
            )
        },
    ) {
        // 1. Inning Count & 9 vs 10 Fielder Controls + Re-Optimize Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(5, 6, 7).forEach { inn ->
                FilterChip(
                    selected = inningCount == inn,
                    onClick = {
                        selectedSwapCell = null
                        inningCount = inn
                    },
                    label = { Text("$inn Inn") },
                )
            }
            FilterChip(
                selected = fourOutfielders,
                onClick = {
                    selectedSwapCell = null
                    fourOutfielders = !fourOutfielders
                },
                label = { Text(if (fourOutfielders) "10 Field (4 OF)" else "9 Field (3 OF)") },
            )
            SmallActionPill(
                text = "Re-Optimize",
                icon = Icons.Rounded.AutoAwesome,
                onClick = {
                    selectedSwapCell = null
                    plan = ScoreEngine.buildDefensiveRotationPlan(
                        team = team,
                        inningCount = inningCount,
                        fourOutfielders = fourOutfielders,
                        startingPitcherId = startingPitcherId,
                    )
                },
            )
        }

        // 2. Fair-Play & Pitcher/Catcher Rule Compliance Banner
        ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusCapsule(
                    text = if (plan.isRuleCompliant) "✓ RULE & FAIR-PLAY COMPLIANT" else "⚠ CHECK RULE ALERTS",
                    containerColor = if (plan.isRuleCompliant) BallEmerald else OutCrimson,
                    contentColor = if (plan.isRuleCompliant) Turf950 else Color.White,
                )
                Text(
                    text = "${plan.rows.size} Players • ${plan.positionsUsed.size} Field Slots",
                    style = MaterialTheme.typography.labelSmall,
                    color = Turf100,
                )
            }
            if (plan.complianceAlerts.isEmpty()) {
                Text(
                    text = "Zero back-to-back bench innings, balanced infield reps, and clean Pitcher ↔ Catcher eligibility.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                )
            } else {
                plan.complianceAlerts.take(3).forEach { alert ->
                    Text(
                        text = "• $alert",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // 3. Interactive Scrollable Inning-by-Inning Defensive Grid
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Header row
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "BAT / PLAYER",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.width(136.dp),
                        )
                        for (inn in 1..plan.inningCount) {
                            Text(
                                text = "I$inn",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(44.dp),
                            )
                        }
                        Text("INF", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.width(34.dp))
                        Text("BN", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.width(34.dp))
                    }

                    // Player rows
                    plan.rows.forEachIndexed { rIdx, row ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${rIdx + 1}. #${row.number} ${row.name}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .width(136.dp)
                                    .padding(end = 6.dp),
                            )

                            row.innings.forEachIndexed { innIdx, pos ->
                                val isSelected = selectedSwapCell == (innIdx to row.playerId)
                                val bg = when (pos) {
                                    "P", "C" -> Gold400
                                    "1B", "2B", "3B", "SS" -> BallEmerald.copy(alpha = 0.28f)
                                    "BN" -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    else -> ProSapphire.copy(alpha = 0.28f)
                                }
                                val fg = when (pos) {
                                    "P", "C" -> Turf950
                                    "BN" -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> MaterialTheme.colorScheme.onSurface
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .width(44.dp)
                                        .padding(horizontal = 2.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .then(
                                            if (isSelected) Modifier.border(2.dp, Color.White, RoundedCornerShape(8.dp))
                                            else Modifier
                                        )
                                        .clickable {
                                            val prev = selectedSwapCell
                                            if (prev == null) {
                                                selectedSwapCell = innIdx to row.playerId
                                            } else if (prev.first == innIdx && prev.second != row.playerId) {
                                                plan = ScoreEngine.swapRotationInningAssignment(
                                                    plan = plan,
                                                    inningIdx = innIdx,
                                                    playerAId = prev.second,
                                                    playerBId = row.playerId,
                                                )
                                                selectedSwapCell = null
                                            } else {
                                                selectedSwapCell = if (prev == innIdx to row.playerId) null else (innIdx to row.playerId)
                                            }
                                        }
                                        .padding(vertical = 6.dp),
                                ) {
                                    Text(
                                        text = pos,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = fg,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }

                            Text(
                                text = "${row.infieldInnings}",
                                style = MaterialTheme.typography.labelMedium,
                                color = BallEmerald,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(34.dp),
                            )
                            Text(
                                text = "${row.benchInnings}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(34.dp),
                            )
                        }
                    }
                }
            }
        }

        if (onApplyInningOneDefense != null) {
            ExpressivePrimaryButton(
                text = "Apply Inning 1 Positions to Starting Lineup",
                icon = Icons.Rounded.Check,
                containerColor = BallEmerald,
                contentColor = Turf950,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val inn1Map = mutableMapOf<String, String>()
                    plan.rows.forEach { r ->
                        val p1 = r.innings.firstOrNull().orEmpty()
                        if (p1.isNotBlank() && p1 != "BN") {
                            inn1Map[p1] = r.playerId
                        }
                    }
                    onApplyInningOneDefense(inn1Map)
                    onDismiss()
                },
            )
        }

        ExpressivePrimaryButton(
            text = "Print / Share Dugout Fence Lineup PDF",
            icon = Icons.Rounded.PictureAsPdf,
            containerColor = Gold400,
            contentColor = Turf950,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                DugoutFenceCardExporter.generateAndShareFencePdf(
                    context = context,
                    plan = plan,
                    gameMetaLabel = gameMetaLabel,
                )
            },
        )
        Spacer(Modifier.padding(bottom = 4.dp))
    }
}
