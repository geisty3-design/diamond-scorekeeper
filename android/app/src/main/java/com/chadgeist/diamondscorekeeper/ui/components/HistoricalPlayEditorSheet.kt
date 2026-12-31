package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import java.util.Locale
import kotlin.math.max

/**
 * v18.0.0 (Wave 1): Non-Destructive Mid-Game Play Editor Sheet.
 * Lets Chad fix an Official Scorer ruling from 2 innings ago (`Hit ↔ Error`, `6-3 ↔ 5-3`,
 * `RBI` credit, or fielder zone) in place without undoing any plays scored after it!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoricalPlayEditorSheet(
    evIndex: Int,
    originalSummary: String,
    event: GameEvent,
    onApplyEdit: (
        newCode: String,
        newNotation: String,
        newLocation: String,
        newNote: String,
        awardRbi: Boolean?,
        newContactQuality: String?,
        newShortGameStyle: String?,
        newHomeToFirstSec: Double?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val isPlay = event.type == "PLAY"
    var code by remember(evIndex, event) {
        mutableStateOf(if (isPlay) event.code else event.action)
    }
    var notation by remember(evIndex, event) { mutableStateOf(event.notation) }
    var location by remember(evIndex, event) { mutableStateOf(event.location) }
    var contactQuality by remember(evIndex, event) { mutableStateOf(event.contactQuality) }
    var shortGameStyle by remember(evIndex, event) { mutableStateOf(event.shortGameStyle) }
    var homeToFirstSec by remember(evIndex, event) { mutableDoubleStateOf(event.homeToFirstSec) }
    var note by remember(evIndex, event) { mutableStateOf(event.note) }
    val hasScoredRunners = remember(event) { event.runnerMoves.any { it.scored } }
    var awardRbi by remember(evIndex, event) {
        mutableStateOf(event.runnerMoves.filter { it.scored }.all { it.rbi })
    }

    ProBottomSheet(
        title = "Edit Earlier Play (No Undo Needed)",
        subtitle = "Play #${evIndex + 1} • $originalSummary — all subsequent plays & stats auto-recalculate.",
        onDismiss = onDismiss,
    ) {
        if (isPlay) {
            // 1. Fast Hit <-> Error (Official Scorer Ruling Flip)
            if (code in setOf("1B", "BUNT1B", "2B", "ROE", "FC")) {
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Official Scorer Ruling Flip", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = if (code == "ROE") "Currently ruled Error (No Hit / No RBI / Unearned)" else "Currently ruled $code",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SmallActionPill(
                            text = if (code == "ROE") "Flip → 1B Hit" else "Flip → Error (ROE)",
                            icon = Icons.Rounded.SwapHoriz,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = {
                                if (code == "ROE") {
                                    code = "1B"
                                    notation = "1B"
                                    if (hasScoredRunners) awardRbi = true
                                } else {
                                    code = "ROE"
                                    notation = when (location) {
                                        "1B" -> "E3"; "2B" -> "E4"; "3B" -> "E5"; "LF" -> "E7"; "CF" -> "E8"; "RF" -> "E9"; else -> "E6"
                                    }
                                    if (hasScoredRunners) awardRbi = false
                                }
                            },
                        )
                    }
                }
            }

            // 2. Play Outcome Code Selector
            Text("Outcome Ruling", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "1B", "2B", "3B", "HR", "ROE", "FC", "BB", "HBP",
                    "GO", "FO", "LO", "PO", "DP", "SF", "SAC", "K", "KC",
                ).forEach { opt ->
                    FilterChip(
                        selected = code == opt,
                        onClick = {
                            code = opt
                            if (opt == "ROE" && !notation.startsWith("E", ignoreCase = true)) {
                                notation = "E6"
                                awardRbi = false
                            } else if (opt in setOf("1B", "2B", "3B", "HR")) {
                                notation = opt
                                awardRbi = true
                            }
                        },
                        label = { Text(opt) },
                    )
                }
            }

            // 3. Quick Defensive Scoring Notation Chips (Feeds Individual PO/A/E/DP Stats!)
            Text("Defensive Notation (Updates Individual PO / A / E / DP)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "6-3", "4-3", "5-3", "1-3", "3U", "4-6-3", "6-4-3", "5-4-3",
                    "F7", "F8", "F9", "L6", "E6", "E5", "E4", "E3",
                ).forEach { presetNote ->
                    SmallActionPill(
                        text = presetNote,
                        containerColor = if (notation.equals(presetNote, ignoreCase = true)) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (notation.equals(presetNote, ignoreCase = true)) Turf950 else MaterialTheme.colorScheme.onSurface,
                        onClick = { notation = presetNote },
                    )
                }
            }

            ModernTextField(
                value = notation,
                onValueChange = { notation = it },
                label = "Scorebook Notation (e.g., 6-3, E5, F8, 2B)",
                modifier = Modifier.fillMaxWidth(),
            )

            // 4. Fielder / Spray Zone Location
            Text("Field Zone / Defender", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "LCF", "CF", "RCF", "RF").forEach { z ->
                    FilterChip(
                        selected = location.equals(z, ignoreCase = true),
                        onClick = { location = if (location.equals(z, ignoreCase = true)) "" else z },
                        label = { Text(z) },
                    )
                }
            }

            if (code !in setOf("K", "KC", "D3K", "BB", "IBB", "HBP", "CI")) {
                Text("Contact Quality (Optional — Feeds Hard-Hit % & Soft %)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "BARREL" to "🔥 Barrel",
                        "LINER" to "⚡ Liner",
                        "MEDIUM" to "⚾ Medium",
                        "SOFT" to "🪶 Soft",
                    ).forEach { (cqKey, cqLbl) ->
                        FilterChip(
                            selected = contactQuality.equals(cqKey, ignoreCase = true),
                            onClick = {
                                contactQuality = if (contactQuality.equals(cqKey, ignoreCase = true)) "" else cqKey
                            },
                            label = { Text(cqLbl) },
                        )
                    }
                }

                Text("Short-Game / Slap Style & H→1B Beat-Time (Optional)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Presets.SHORT_GAME_STYLES.forEach { (sgKey, sgLbl) ->
                        FilterChip(
                            selected = shortGameStyle == sgKey,
                            onClick = { shortGameStyle = if (shortGameStyle == sgKey) "" else sgKey },
                            label = { Text(sgLbl) },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("H→1B Split:", style = MaterialTheme.typography.labelMedium)
                    SmallActionPill(
                        text = "−",
                        onClick = {
                            homeToFirstSec = if (homeToFirstSec <= 2.25) 0.0 else max(0.0, homeToFirstSec - 0.05)
                        },
                    )
                    Text(
                        text = if (homeToFirstSec > 0.0) String.format(Locale.US, "%.2fs", homeToFirstSec) else "—",
                        fontWeight = FontWeight.ExtraBold,
                    )
                    SmallActionPill(
                        text = "+",
                        onClick = {
                            homeToFirstSec = if (homeToFirstSec <= 0.0) 2.85 else (homeToFirstSec + 0.05).coerceAtMost(7.50)
                        },
                    )
                    if (homeToFirstSec > 0.0) {
                        SmallActionPill(text = "Clear", onClick = { homeToFirstSec = 0.0 })
                    }
                }
            }

            if (hasScoredRunners) {
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Credit RBI on Runs Scored", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Turn off if runs scored via fielding error, wild pitch, or double play.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = awardRbi, onCheckedChange = { awardRbi = it })
                    }
                }
            }
        } else {
            Text("Runner Event Ruling", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "SB" to "Stolen Base (SB)",
                    "DI" to "Defensive Indifference",
                    "WP" to "Wild Pitch (WP)",
                    "PB" to "Passed Ball (PB)",
                    "BK" to "Balk (BK)",
                    "CS" to "Caught Stealing (CS)",
                    "PO" to "Pickoff (PO)",
                    "LOOK_BACK_OUT" to "Look-Back Out",
                    "LEAVING_EARLY_OUT" to "Left Early Out",
                ).forEach { (actCode, lbl) ->
                    FilterChip(
                        selected = code == actCode,
                        onClick = { code = actCode },
                        label = { Text(lbl) },
                    )
                }
            }
        }

        ModernTextField(
            value = note,
            onValueChange = { note = it },
            label = "Official Scorer Note (Optional)",
            modifier = Modifier.fillMaxWidth(),
        )

        ExpressivePrimaryButton(
            text = "Save Play Edit & Recalculate Box Score",
            icon = Icons.Rounded.CheckCircle,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onApplyEdit(
                    code,
                    notation,
                    location,
                    note,
                    if (isPlay && hasScoredRunners) awardRbi else null,
                    if (isPlay) contactQuality else null,
                    if (isPlay) shortGameStyle else null,
                    if (isPlay) homeToFirstSec else null,
                )
            },
        )
    }
}
