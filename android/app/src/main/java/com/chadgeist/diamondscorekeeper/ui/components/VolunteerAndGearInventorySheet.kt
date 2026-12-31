package com.chadgeist.diamondscorekeeper.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.EquipmentCheckoutItem
import com.chadgeist.diamondscorekeeper.domain.GamedayVolunteerRoster
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v26.0.0 Wave 9:
 * 1) Gameday Dugout & Press-Box Volunteer Duty Roster (BAND / SMS plain-text share, strictly ZERO CalendarContract writes!)
 * 2) Team Uniform Number, Helmet & Catcher's Gear Check-Out Inventory
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolunteerAndGearInventorySheet(
    teams: List<TeamModel>,
    initialTeamId: String = "",
    initialTab: String = "volunteers", // "volunteers" | "gear"
    volunteerRosters: List<GamedayVolunteerRoster>,
    equipmentItems: List<EquipmentCheckoutItem>,
    onSaveVolunteerRoster: (GamedayVolunteerRoster) -> Unit,
    onDeleteVolunteerRoster: (String) -> Unit,
    onSaveEquipmentItem: (EquipmentCheckoutItem) -> Unit,
    onToggleEquipmentReturned: (String) -> Unit,
    onDeleteEquipmentItem: (String) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var tab by remember(initialTab) { mutableStateOf(initialTab) }

    val localTeams = remember(teams) {
        teams.filter { it.mlbId == 0 && it.proLevel.isBlank() }.ifEmpty { teams }
    }
    var selectedTeamId by remember(localTeams, initialTeamId) {
        mutableStateOf(
            localTeams.find { it.id == initialTeamId }?.id
                ?: localTeams.firstOrNull()?.id
                ?: ""
        )
    }
    val activeTeam = localTeams.find { it.id == selectedTeamId }

    ProBottomSheet(
        title = "Gameday Volunteer Crew & Gear Inventory",
        subtitle = "BAND / SMS Gameday Duty Roster (Zero Calendar Writes) • Uniform, Helmet & Catcher Gear Tracker",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "volunteers" to "Gameday Crew",
                "gear" to "Uniforms & Gear",
            ),
            selected = tab,
            onSelect = { tab = it },
        )

        if (localTeams.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                localTeams.forEach { tm ->
                    FilterChip(
                        selected = tm.id == selectedTeamId,
                        onClick = { selectedTeamId = tm.id },
                        label = { Text(tm.shortName) },
                    )
                }
            }
        }

        if (tab == "volunteers") {
            var gameDate by remember { mutableStateOf(ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())) }
            var opponentAndVenue by remember { mutableStateOf("") }
            var extraNotes by remember { mutableStateOf("") }
            val roleAssignments = remember { mutableStateMapOf<String, String>() }
            val protectedWarn = remember(gameDate) { ScoreEngine.isProtectedScheduleDay(gameDate) }

            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Assign Gameday Dugout & Booth Crew", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    StatusCapsule(text = "NO CALENDAR WRITES", containerColor = BallEmerald, contentColor = Turf950)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DatePickerPillField(
                        label = "Gameday Date",
                        dateIso = gameDate,
                        onDateSelected = { gameDate = it },
                        modifier = Modifier.weight(0.95f),
                    )
                    ModernTextField(
                        value = opponentAndVenue,
                        onValueChange = { opponentAndVenue = it },
                        label = "Opponent & Field",
                        modifier = Modifier.weight(1.25f),
                    )
                }
                if (protectedWarn != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Protected Day Notice: $protectedWarn",
                            style = MaterialTheme.typography.labelSmall,
                            color = OutCrimson,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        SmallActionPill(
                            text = "Shift Open Day",
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = { gameDate = ScoreEngine.nextOpenPracticeDate(gameDate) },
                        )
                    }
                }

                GamedayVolunteerRoster.STANDARD_ROLES.forEach { role ->
                    ModernTextField(
                        value = roleAssignments[role].orEmpty(),
                        onValueChange = { roleAssignments[role] = it },
                        label = role,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                ModernTextField(
                    value = extraNotes,
                    onValueChange = { extraNotes = it },
                    label = "Arrival / Warm-Up Note (e.g., Cage opens 45m before first pitch)",
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ExpressivePrimaryButton(
                        text = "Save & Share to BAND / SMS",
                        icon = Icons.Rounded.Share,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val roster = GamedayVolunteerRoster(
                                id = "vol_${System.currentTimeMillis()}",
                                teamId = activeTeam?.id.orEmpty(),
                                teamName = activeTeam?.name ?: "Diamond Club",
                                gameDate = gameDate,
                                opponentAndVenue = opponentAndVenue.trim(),
                                assignments = roleAssignments.filterValues { it.isNotBlank() }.toMap(),
                                notes = extraNotes.trim(),
                            )
                            onSaveVolunteerRoster(roster)
                            val msg = ScoreEngine.formatVolunteerDutyRosterMessage(roster)
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, msg)
                            }
                            context.startActivity(Intent.createChooser(send, "Share Gameday Volunteer Roster"))
                        },
                    )
                    SmallActionPill(
                        text = "Copy",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = {
                            val roster = GamedayVolunteerRoster(
                                id = "vol_tmp",
                                teamId = activeTeam?.id.orEmpty(),
                                teamName = activeTeam?.name ?: "Diamond Club",
                                gameDate = gameDate,
                                opponentAndVenue = opponentAndVenue.trim(),
                                assignments = roleAssignments.filterValues { it.isNotBlank() }.toMap(),
                                notes = extraNotes.trim(),
                            )
                            val msg = ScoreEngine.formatVolunteerDutyRosterMessage(roster)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Volunteer Crew", msg))
                            onToast("Copied Gameday Volunteer Crew message!")
                        },
                    )
                }
            }

            val teamRosters = remember(volunteerRosters, selectedTeamId) {
                if (selectedTeamId.isBlank()) volunteerRosters
                else volunteerRosters.filter { it.teamId.isBlank() || it.teamId == selectedTeamId }
            }
            if (teamRosters.isNotEmpty()) {
                Text("Saved Gameday Volunteer Rosters (${teamRosters.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                teamRosters.forEach { vr ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${vr.gameDate} • ${vr.opponentAndVenue.ifBlank { vr.teamName }}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = vr.assignments.entries.joinToString(" • ") { "${it.key}: ${it.value}" }.ifBlank { "Open volunteer slots" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        val msg = ScoreEngine.formatVolunteerDutyRosterMessage(vr)
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, msg)
                                        }
                                        context.startActivity(Intent.createChooser(send, "Share Volunteer Roster"))
                                    },
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Gold400)
                                }
                                IconButton(onClick = { onDeleteVolunteerRoster(vr.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = OutCrimson)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // TAB 2: TEAM UNIFORM NUMBER, HELMET & CATCHER'S GEAR CHECK-OUT INVENTORY
            val categories = listOf(
                "Jersey / Uniform",
                "Batting Helmet",
                "Catcher's Gear",
                "Team Bat / Bag",
                "Practice Bucket",
            )
            var category by remember { mutableStateOf(categories.first()) }
            var itemLabel by remember { mutableStateOf("") }
            var numOrSize by remember { mutableStateOf("") }
            var assignedTo by remember { mutableStateOf("") }
            var conditionNote by remember { mutableStateOf("") }

            val scopedItems = remember(equipmentItems, selectedTeamId) {
                if (selectedTeamId.isBlank()) equipmentItems
                else equipmentItems.filter { it.teamId.isBlank() || it.teamId == selectedTeamId }
            }
            val invSummary = remember(scopedItems) {
                ScoreEngine.summarizeEquipmentInventory(scopedItems)
            }

            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Club Gear & Jersey Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusCapsule(
                            text = "${invSummary.checkedOutActiveCount} OUT",
                            containerColor = if (invSummary.checkedOutActiveCount > 0) StrikeAmber else BallEmerald,
                            contentColor = Turf950,
                        )
                        StatusCapsule(
                            text = "${invSummary.returnedCount} IN ✓",
                            containerColor = BallEmerald.copy(alpha = 0.25f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            TonalListTile {
                Text("Check Out Uniform, Helmet, or Catcher's Gear", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                        )
                    }
                }

                if (activeTeam != null && activeTeam.players.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        activeTeam.players.take(14).forEach { pl ->
                            SmallActionPill(
                                text = "#${pl.number} ${pl.name.substringAfterLast(' ')}",
                                onClick = {
                                    assignedTo = pl.name
                                    if (numOrSize.isBlank() && category == "Jersey / Uniform") {
                                        numOrSize = "#${pl.number}"
                                    }
                                },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(
                        value = itemLabel,
                        onValueChange = { itemLabel = it },
                        label = "Item (e.g., Home Jersey / Easton Catcher Set)",
                        modifier = Modifier.weight(1.35f),
                    )
                    ModernTextField(
                        value = numOrSize,
                        onValueChange = { numOrSize = it },
                        label = "# / Size",
                        modifier = Modifier.weight(0.65f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(
                        value = assignedTo,
                        onValueChange = { assignedTo = it },
                        label = "Checked Out To (Player / Coach)",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = conditionNote,
                        onValueChange = { conditionNote = it },
                        label = "Condition (e.g., New / Throat Guard OK)",
                        modifier = Modifier.weight(1f),
                    )
                }
                ExpressivePrimaryButton(
                    text = "Check Out Equipment Item",
                    icon = Icons.Rounded.Add,
                    enabled = assignedTo.isNotBlank() && (itemLabel.isNotBlank() || category.isNotBlank()),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onSaveEquipmentItem(
                            EquipmentCheckoutItem(
                                id = "eq_${System.currentTimeMillis()}",
                                teamId = activeTeam?.id.orEmpty(),
                                teamShort = activeTeam?.shortName.orEmpty(),
                                category = category,
                                itemLabel = itemLabel.trim().ifBlank { category },
                                numberOrSize = numOrSize.trim(),
                                assignedToName = assignedTo.trim(),
                                checkedOutDate = ScoreEngine.todayIso(),
                                conditionNote = conditionNote.trim(),
                            )
                        )
                        itemLabel = ""
                        numOrSize = ""
                        conditionNote = ""
                    },
                )
            }

            if (scopedItems.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Issued Gear Ledger (${scopedItems.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    if (invSummary.checkedOutActiveCount > 0) {
                        SmallActionPill(
                            text = "Share Return List",
                            icon = Icons.Rounded.Share,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = {
                                val unreturned = scopedItems.filterNot { it.isReturned }
                                val msg = buildString {
                                    appendLine("🎒 ${(activeTeam?.name ?: "CLUB").uppercase()} — LOANER GEAR & UNIFORM RETURN CHECKLIST")
                                    unreturned.forEach { eq ->
                                        val sz = if (eq.numberOrSize.isNotBlank()) " (${eq.numberOrSize})" else ""
                                        appendLine("• ${eq.assignedToName}: ${eq.itemLabel}$sz — Issued ${eq.checkedOutDate}")
                                    }
                                }.trim()
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, msg)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Gear Return List"))
                            },
                        )
                    }
                }

                scopedItems.forEach { eq ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val sz = if (eq.numberOrSize.isNotBlank()) " (${eq.numberOrSize})" else ""
                                Text(
                                    text = "${eq.itemLabel}$sz → ${eq.assignedToName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                val statusSub = if (eq.isReturned) {
                                    "Returned ${eq.returnedDate} ✓"
                                } else {
                                    "Checked out ${eq.checkedOutDate}${if (eq.conditionNote.isNotBlank()) " • ${eq.conditionNote}" else ""}"
                                }
                                Text(
                                    text = statusSub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (eq.isReturned) BallEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                SmallActionPill(
                                    text = if (eq.isReturned) "Returned ✓" else "Mark In",
                                    icon = Icons.Rounded.CheckCircle,
                                    containerColor = if (eq.isReturned) BallEmerald else Gold400,
                                    contentColor = Turf950,
                                    onClick = { onToggleEquipmentReturned(eq.id) },
                                )
                                IconButton(onClick = { onDeleteEquipmentItem(eq.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = OutCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
