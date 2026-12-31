package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.ClayDirt
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v19.0.0 (Wave 2): Interactive 9-Fielder Defensive Shift & Outfield Depth Card Sheet.
 * Combines live game situation (`outs`, `bases`, `inning`, `score margin`) with the current
 * batter's 100% real historical spray chart (`0` artificial spray dots!).
 */
@Composable
fun DefensiveShiftCardSheet(
    st: DerivedGameState,
    allGames: List<GameModel>,
    activeAlignmentCode: String = "STANDARD",
    onSelectActiveAlignment: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val card = remember(st, allGames) {
        ScoreEngine.buildDefensivePositioningCard(st, allGames)
    }
    val alignmentAuditRows = remember(allGames) {
        ScoreEngine.summarizeDefensiveAlignmentEffectiveness(allGames)
    }

    ProBottomSheet(
        title = "Defensive Shift & Outfield Depth",
        subtitle = "${card.batterLabel} (${card.batterHand})  •  ${card.situationLabel}",
        onDismiss = onDismiss,
    ) {
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusCapsule(
                        text = "INFIELD: ${card.infieldAlignment}",
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                    StatusCapsule(
                        text = "OUTFIELD: ${card.outfieldAlignment}",
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                    )
                }
            }
            Text(
                text = card.coachingRationale,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Historical Spray: ${card.spraySummaryText}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }

        // Visual 9-Fielder Shifted Diamond + Real Historical Spray Dots
        val labelPaint = remember {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 23f
                textAlign = Paint.Align.CENTER
                color = android.graphics.Color.rgb(7, 22, 16)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(275.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Turf900),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val home = Offset(w * 0.50f, h * 0.86f)
                val first = Offset(w * 0.70f, h * 0.58f)
                val second = Offset(w * 0.50f, h * 0.36f)
                val third = Offset(w * 0.30f, h * 0.58f)

                drawLine(Color.White.copy(alpha = 0.42f), home, Offset(w * 0.05f, h * 0.24f), strokeWidth = 2.4f)
                drawLine(Color.White.copy(alpha = 0.42f), home, Offset(w * 0.95f, h * 0.24f), strokeWidth = 2.4f)

                val dirt = Path().apply {
                    moveTo(home.x, home.y)
                    lineTo(first.x, first.y)
                    lineTo(second.x, second.y)
                    lineTo(third.x, third.y)
                    close()
                }
                drawPath(dirt, ClayDirt.copy(alpha = 0.52f))
                drawPath(dirt, Color.White.copy(alpha = 0.65f), style = Stroke(width = 2f))

                // Real historical spray points (Gold = Hits, Crimson = Outs)
                card.historicalSprayPoints.forEach { sp ->
                    val pt = Offset(sp.x * w, sp.y * h)
                    drawCircle(
                        color = if (sp.isHit) Gold400.copy(alpha = 0.85f) else OutCrimson.copy(alpha = 0.75f),
                        radius = if (sp.isExtraBase) 10f else 7.5f,
                        center = pt,
                    )
                    drawCircle(Color.White, radius = if (sp.isExtraBase) 10f else 7.5f, center = pt, style = Stroke(width = 1.6f))
                }

                // Recommended 9 Defender Tokens
                card.defenderNormalizedCoords.forEach { (pos, xy) ->
                    val pt = Offset(xy.first * w, xy.second * h)
                    val isShifted = pos !in setOf("P", "C")
                    drawCircle(Color.White, radius = 20f, center = pt)
                    drawCircle(if (isShifted) BallEmerald else Gold400, radius = 17.5f, center = pt)
                    drawContext.canvas.nativeCanvas.drawText(pos, pt.x, pt.y + 8f, labelPaint)
                }
            }
        }

        TonalListTile {
            Text(
                text = "Stamp Active Defensive Alignment on Plays in Play",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScoreEngine.DEFENSIVE_ALIGNMENT_OPTIONS.forEach { (code, lbl) ->
                    FilterChip(
                        selected = activeAlignmentCode == code,
                        onClick = { onSelectActiveAlignment(code) },
                        label = { Text(lbl) },
                    )
                }
            }
            val trackedRows = alignmentAuditRows.filter { it.ballsInPlay > 0 }
            if (trackedRows.isNotEmpty()) {
                trackedRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${row.alignmentLabel} (${row.ballsInPlay} BIP)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${row.outsRecorded} Outs • ${row.hitsAllowed} H • Out% ${row.outConversionPctText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            } else {
                Text(
                    text = "Alignment Audit: — (Select an alignment above to auto-stamp balls in play and track Out Conversion %).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        ExpressivePrimaryButton(
            text = "Share Shift & Depth Call",
            icon = Icons.Rounded.Share,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val txt = buildString {
                    appendLine("🛡 DEFENSIVE ALIGNMENT — ${card.batterLabel} (${card.batterHand})")
                    appendLine("Situation: ${card.situationLabel}")
                    appendLine("Infield: ${card.infieldAlignment}")
                    appendLine("Outfield: ${card.outfieldAlignment}")
                    appendLine("Note: ${card.coachingRationale}")
                }.trim()
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, txt)
                }
                context.startActivity(Intent.createChooser(send, "Share Defensive Alignment"))
            },
        )
    }
}
