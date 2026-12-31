package com.chadgeist.diamondscorekeeper.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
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
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.ScorebookSideProof
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v25.0.0 Wave 8: 5-Second Scorebook Discrepancy Checker (`Home Book vs. Visitor Book`).
 * Verifies official Box-Score Proof (`PA == R + Outs + LOB + ActiveOnBase`), checks Proper Next Batter,
 * and shows half-inning Runs / Hits / Outs / LOB so two scorekeepers reconcile books in seconds!
 */
@Composable
fun ScorebookDiscrepancySheet(
    game: GameModel,
    st: DerivedGameState,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val audit = remember(game, st) { ScoreEngine.buildScorebookDiscrepancyAudit(game, st) }

    var compareSide by remember { mutableStateOf("away") }
    val targetProof: ScorebookSideProof = if (compareSide == "away") audit.awayProof else audit.homeProof
    var otherRunsTxt by remember(compareSide, targetProof.runsScored) { mutableStateOf(targetProof.runsScored.toString()) }
    var otherLobTxt by remember(compareSide, targetProof.totalLeftOnBase) { mutableStateOf(targetProof.totalLeftOnBase.toString()) }
    var otherNextSlotTxt by remember(compareSide, targetProof.properNextSlotNumber) { mutableStateOf(targetProof.properNextSlotNumber.toString()) }

    ProBottomSheet(
        title = "5-Second Scorebook Discrepancy Audit",
        subtitle = "Box-Score Proof (PA = R + Outs + LOB) • Proper Batter • Inning Reconciliation",
        onDismiss = onDismiss,
    ) {
        // 1. Both Clubs' Official Box-Score Proof Cards
        listOf(audit.awayProof, audit.homeProof).forEach { proof ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${proof.teamName} (${proof.teamShort})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    StatusCapsule(
                        text = if (proof.isBalanced) "✓ BALANCED" else "CHECK OVERRIDE",
                        containerColor = if (proof.isBalanced) BallEmerald else StrikeAmber,
                        contentColor = Turf950,
                    )
                }
                Text(
                    text = proof.proofEquationText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Proper Next Batter: ${proof.properNextBatterLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 2. Quick Compare With Opposing Scorekeeper's Book
        TonalListTile {
            Text(
                text = "Compare With Other Scorekeeper's Book",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            SegmentedPillRow(
                options = listOf("away" to audit.awayProof.teamShort, "home" to audit.homeProof.teamShort),
                selected = compareSide,
                onSelect = { compareSide = it },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(
                    value = otherRunsTxt,
                    onValueChange = { otherRunsTxt = it.filter(Char::isDigit).take(2) },
                    label = "Their Runs",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = otherLobTxt,
                    onValueChange = { otherLobTxt = it.filter(Char::isDigit).take(2) },
                    label = "Their LOB",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = otherNextSlotTxt,
                    onValueChange = { otherNextSlotTxt = it.filter(Char::isDigit).take(2) },
                    label = "Their Slot #",
                    modifier = Modifier.weight(1f),
                )
            }
            val otherR = otherRunsTxt.toIntOrNull() ?: targetProof.runsScored
            val otherLob = otherLobTxt.toIntOrNull() ?: targetProof.totalLeftOnBase
            val otherSlot = otherNextSlotTxt.toIntOrNull() ?: targetProof.properNextSlotNumber
            val diffs = buildList {
                if (otherR != targetProof.runsScored) {
                    add("Runs differ: Your book has ${targetProof.runsScored} R vs. their $otherR R (check half-innings below).")
                }
                if (otherLob != targetProof.totalLeftOnBase) {
                    add("LOB differs: Your book has ${targetProof.totalLeftOnBase} LOB vs. their $otherLob LOB.")
                }
                if (otherSlot != targetProof.properNextSlotNumber) {
                    add("Batting Order differs: Your book has ${targetProof.properNextBatterLabel} up next vs. their Slot #$otherSlot.")
                }
            }
            Text(
                text = if (diffs.isEmpty()) {
                    "✓ Books Match 100% on ${targetProof.teamShort} Runs (${targetProof.runsScored}), LOB (${targetProof.totalLeftOnBase}), and Next Batter (Slot #${targetProof.properNextSlotNumber})!"
                } else {
                    diffs.joinToString("\n")
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (diffs.isEmpty()) BallEmerald else OutCrimson,
                fontWeight = FontWeight.Bold,
            )
        }

        // 3. Half-Inning Runs / Hits / Outs / LOB Ledger
        if (audit.inningRows.isNotEmpty()) {
            Text(
                text = "Half-Inning Reconciliation Ledger",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            audit.inningRows.forEach { row ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${row.halfLabel} • ${row.teamShort}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${row.runs} R  •  ${row.hits} H  •  ${row.outsRecorded} Outs  •  ${row.leftOnBase} LOB",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (row.lastOutSummary != "—") {
                        Text(
                            text = "End of Half: ${row.lastOutSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (audit.protestMarkers.isNotEmpty()) {
            TonalListTile {
                Text("Official Protest Stamps in Game", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                audit.protestMarkers.forEach { p ->
                    Text(p, style = MaterialTheme.typography.bodySmall, color = OutCrimson, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ExpressivePrimaryButton(
                text = "Share Book Audit",
                icon = Icons.Rounded.Share,
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.weight(1f),
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, audit.shareableSummaryText)
                    }
                    context.startActivity(Intent.createChooser(send, "Share Scorebook Audit"))
                },
            )
            SmallActionPill(
                text = "Copy",
                icon = Icons.Rounded.ContentCopy,
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Scorebook Audit", audit.shareableSummaryText))
                    onToast("Copied Scorebook Audit summary!")
                },
            )
        }
    }
}
