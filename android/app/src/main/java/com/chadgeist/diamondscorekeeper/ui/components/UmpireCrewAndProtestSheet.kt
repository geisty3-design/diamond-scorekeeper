package com.chadgeist.diamondscorekeeper.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamExpenseEntry
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import kotlin.math.roundToLong

/**
 * v25.0.0 Wave 8: Umpire Crew Log, Official Protest Game-State Marker (OBR 7.04) & Fee Ledger Link.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UmpireCrewAndProtestSheet(
    game: GameModel,
    st: DerivedGameState,
    onSaveUmpireCrew: (plateUmpire: String, baseUmpires: String) -> Unit,
    onLogUmpireExpense: (TeamExpenseEntry) -> Unit,
    onStampProtestEvent: (GameEvent) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var plateUmp by remember(game.rules.plateUmpire) { mutableStateOf(game.rules.plateUmpire) }
    var baseUmps by remember(game.rules.baseUmpires) { mutableStateOf(game.rules.baseUmpires) }

    var feeUsdText by remember { mutableStateOf("65") }
    var paidByName by remember { mutableStateOf("Chad") }
    var feeSideKey by remember { mutableStateOf("home") }

    var protestSide by remember { mutableStateOf(st.offenseKey) }
    var protestNote by remember { mutableStateOf("") }

    ProBottomSheet(
        title = "Umpire Crew, Fee Link & OBR 7.04 Protest",
        subtitle = "Log game officials, send game cash directly to your Fee Ledger, or stamp an official protest.",
        onDismiss = onDismiss,
    ) {
        // 1. Official Umpire Crew Assignment
        TonalListTile {
            Text("1. Official Umpire Crew Log", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            Text(
                text = "Saved directly onto this game's official box score, PA welcome cue card, and CSV/newspaper reports.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ModernTextField(
                value = plateUmp,
                onValueChange = { plateUmp = it },
                label = "Home Plate Umpire",
                modifier = Modifier.fillMaxWidth(),
            )
            ModernTextField(
                value = baseUmps,
                onValueChange = { baseUmps = it },
                label = "Base Umpire(s) (1B / 3B)",
                modifier = Modifier.fillMaxWidth(),
            )
            ExpressivePrimaryButton(
                text = "Save Umpire Crew on Game",
                icon = Icons.Rounded.CheckCircle,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSaveUmpireCrew(plateUmp.trim(), baseUmps.trim()) },
            )
        }

        // 2. 1-Tap Umpire Fee -> Club Expense Ledger Integration
        TonalListTile {
            Text("2. 1-Tap Log Umpire Pay → Fee Ledger", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            SegmentedPillRow(
                options = listOf("away" to st.away.shortName, "home" to st.home.shortName),
                selected = feeSideKey,
                onSelect = { feeSideKey = it },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("50", "65", "75", "90", "130", "150").forEach { presetAmt ->
                    FilterChip(
                        selected = feeUsdText == presetAmt,
                        onClick = { feeUsdText = presetAmt },
                        label = { Text("\$$presetAmt") },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(
                    value = feeUsdText,
                    onValueChange = { feeUsdText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = "Umpire Fee (\$)",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = paidByName,
                    onValueChange = { paidByName = it },
                    label = "Paid By",
                    modifier = Modifier.weight(1f),
                )
            }
            SmallActionPill(
                text = "Log Umpire Pay to Club Expense Ledger",
                icon = Icons.Rounded.TableChart,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = {
                    val cents = ((feeUsdText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                    if (cents <= 0L) {
                        onToast("Enter an umpire fee amount > \$0")
                    } else {
                        val sideSetup = if (feeSideKey == "away") game.away else game.home
                        val crewTag = listOfNotNull(
                            plateUmp.trim().takeIf { it.isNotBlank() }?.let { "HP $it" },
                            baseUmps.trim().takeIf { it.isNotBlank() }?.let { "Bases $it" },
                        ).joinToString(", ")
                        val desc = buildString {
                            append("Umpire Pay (${st.away.shortName} @ ${st.home.shortName})")
                            if (crewTag.isNotBlank()) append(" — $crewTag")
                        }
                        onLogUmpireExpense(
                            TeamExpenseEntry(
                                id = "exp_ump_${System.currentTimeMillis()}",
                                date = game.date,
                                teamId = sideSetup.teamId.orEmpty(),
                                teamShort = sideSetup.shortName,
                                category = "Umpire Fee",
                                description = desc,
                                amountCents = cents,
                                paidBy = paidByName.trim().ifBlank { "Coach" },
                                reimbursed = false,
                            )
                        )
                    }
                },
            )
        }

        // 3. Official Rule Protest Marker (OBR 7.04 / NFHS / LL Rule 4.19)
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("3. Official Protest Game-State Marker", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                StatusCapsule(text = "OBR 7.04", containerColor = OutCrimson.copy(alpha = 0.22f), contentColor = OutCrimson)
            }
            Text(
                text = "Stamps the exact inning, count (${st.balls}-${st.strikes}), outs (${st.outs}), base runners, batter, pitcher & pitch count permanently into the play log before the next pitch.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SegmentedPillRow(
                options = listOf("away" to "${st.away.shortName} Protesting", "home" to "${st.home.shortName} Protesting"),
                selected = protestSide,
                onSelect = { protestSide = it },
            )
            ModernTextField(
                value = protestNote,
                onValueChange = { protestNote = it },
                label = "Rule Interpretation Protested (e.g., Obstruction / Illegal Sub)",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ExpressivePrimaryButton(
                    text = "Stamp Protest in Play Log",
                    icon = Icons.Rounded.Gavel,
                    containerColor = OutCrimson,
                    contentColor = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (plateUmp.trim() != game.rules.plateUmpire || baseUmps.trim() != game.rules.baseUmpires) {
                            onSaveUmpireCrew(plateUmp.trim(), baseUmps.trim())
                        }
                        onStampProtestEvent(
                            GameEvent(
                                type = "PRO_EVENT",
                                action = "OFFICIAL_PROTEST",
                                side = protestSide,
                                note = protestNote.trim().ifBlank { "Rule interpretation protest logged prior to next pitch" },
                            )
                        )
                    },
                )
                SmallActionPill(
                    text = "Share",
                    icon = Icons.Rounded.Share,
                    onClick = {
                        val txt = ScoreEngine.buildOfficialProtestSnapshotText(game, st, protestSide, protestNote)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("OBR 7.04 Protest Record", txt))
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, txt)
                        }
                        context.startActivity(Intent.createChooser(send, "Share Official Protest Record"))
                    },
                )
            }
        }
    }
}
