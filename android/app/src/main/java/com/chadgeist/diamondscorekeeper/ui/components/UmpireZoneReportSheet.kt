package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v18.0.0 (Wave 1): Plate Umpire Strike-Zone Consistency & "Expanded Corner" Live Report Sheet.
 * Built 100% from real charted `1..13` taken pitches (`BALL` & `CALLED_STRIKE`) + real ABS Challenges.
 */
@Composable
fun UmpireZoneReportSheet(
    game: GameModel,
    onDismiss: () -> Unit,
) {
    val report = remember(game) { ScoreEngine.buildUmpireZoneConsistencyReport(game) }

    ProBottomSheet(
        title = "Plate Umpire Strike-Zone Report",
        subtitle = "${report.totalChartedCalledPitches} Zone-Charted Taken Pitches • 100% Real Charted Data",
        onDismiss = onDismiss,
    ) {
        // 1. Live Dugout Tendency Headline
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = when {
                report.shadowExpandedStrikes >= 2 -> StrikeAmber.copy(alpha = 0.22f)
                report.inZoneCalledBalls >= 2 -> OutCrimson.copy(alpha = 0.16f)
                else -> BallEmerald.copy(alpha = 0.18f)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "LIVE PLATE TENDENCY",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = report.headlineTendency,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        // 2. Accuracy & Fairness KPI Strip
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf(
                    "In-Box (1–9)" to report.inZoneAccuracyPctText,
                    "Shadow (10–13)" to report.shadowDisciplinePctText,
                    "Wide Strikes" to "${report.shadowExpandedStrikes}",
                    "Squeezed Balls" to "${report.inZoneCalledBalls}",
                ).forEach { (lbl, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // 3. Visual 3x3 Rulebook Strike Zone + 4 Outer Shadow Ring Map
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Turf900,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val highCell = report.zoneCells.first { it.zoneId == 10 }
                ShadowRingPill("HIGH CHASE (10)", highCell.calledStrikes, highCell.calledBalls)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val inCell = report.zoneCells.first { it.zoneId == 12 }
                    ShadowRingPill("IN\n(12)", inCell.calledStrikes, inCell.calledBalls)

                    Column(
                        modifier = Modifier
                            .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        for (row in 0..2) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                for (col in 1..3) {
                                    val zId = row * 3 + col
                                    val cell = report.zoneCells.first { it.zoneId == zId }
                                    val bg = when {
                                        cell.totalCalled == 0 -> Color.White.copy(alpha = 0.08f)
                                        cell.calledBalls > 0 && cell.calledStrikes == 0 -> OutCrimson.copy(alpha = 0.72f)
                                        cell.calledBalls > 0 -> StrikeAmber.copy(alpha = 0.75f)
                                        else -> BallEmerald.copy(alpha = 0.72f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "Z$zId",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.80f),
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = if (cell.totalCalled > 0) "${cell.calledStrikes}S / ${cell.calledBalls}B" else "—",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val outCell = report.zoneCells.first { it.zoneId == 13 }
                    ShadowRingPill("OUT\n(13)", outCell.calledStrikes, outCell.calledBalls)
                }

                val lowCell = report.zoneCells.first { it.zoneId == 11 }
                ShadowRingPill("LOW DIRT (11)", lowCell.calledStrikes, lowCell.calledBalls)
            }
        }

        // 4. Visitor vs. Home Expanded-Zone Fairness & ABS Challenge Log
        TonalListTile {
            Text("Club-by-Club Shadow Call Fairness", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            Text(
                text = "Expanded strikes called against ${game.away.shortName} hitters: ${report.awayExpandedStrikesAgainst}  •  Against ${game.home.shortName} hitters: ${report.homeExpandedStrikesAgainst}",
                style = MaterialTheme.typography.bodySmall,
            )
            if (report.absChallengesTotal > 0 || game.rules.absChallengeLimit > 0) {
                Text(
                    text = "ABS Pitch Challenges: ${report.absOverturns} Overturned / ${report.absChallengesTotal} Challenged",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ShadowRingPill(
    label: String,
    calledStrikes: Int,
    calledBalls: Int,
) {
    val bg = when {
        calledStrikes > 0 -> Gold400
        calledBalls > 0 -> BallEmerald.copy(alpha = 0.28f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    val fg = if (calledStrikes > 0) Turf950 else Color.White
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.ExtraBold)
        Text(
            text = if (calledStrikes + calledBalls > 0) "${calledStrikes}S / ${calledBalls}B" else "—",
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
        )
    }
}
