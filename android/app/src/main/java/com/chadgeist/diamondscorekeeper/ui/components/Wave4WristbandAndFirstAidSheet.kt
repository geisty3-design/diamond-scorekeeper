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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chadgeist.diamondscorekeeper.domain.GameErrorArmAuditReport
import com.chadgeist.diamondscorekeeper.domain.PrivateFirstAidIncidentEntry
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.domain.WristbandCallEntry
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.WristbandAndBleacherExporter

/**
 * v27.4.0 Phase II Wave 4:
 * - 3-Window Forearm Wristband Insert Generator (.PDF Youth & Varsity) + Live Dugout Call-Out Pad
 * - Private On-Device CCMA Youth Athlete First-Aid, Ice/Hydration & Return-to-Play Log
 * - Bleacher-Friendly "Grandparent & Parent Roster Spotter Card" (.PNG & .PDF — Zero Sensitive PII)
 * - Error Extra-Pitches & Unearned-Run Arm-Protection Audit Card
 */
@Composable
fun Wave4WristbandAndFirstAidSheet(
    teams: List<TeamModel>,
    initialTeamId: String = "",
    initialTab: String = "wristband", // "wristband" | "firstaid" | "bleacher"
    firstAidLogs: List<PrivateFirstAidIncidentEntry>,
    onSaveFirstAid: (PrivateFirstAidIncidentEntry) -> Unit,
    onMarkFirstAidCleared: (String, String) -> Unit,
    onDeleteFirstAid: (String) -> Unit,
    onToast: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var selectedTeamId by remember(teams, initialTeamId) {
        mutableStateOf(
            teams.find { it.id == initialTeamId }?.id
                ?: teams.firstOrNull { it.mlbId == 0 && it.players.isNotEmpty() }?.id
                ?: teams.firstOrNull()?.id
                ?: ""
        )
    }
    val activeTeam = teams.find { it.id == selectedTeamId }

    ProBottomSheet(
        title = when (activeTab) {
            "firstaid" -> "Private CCMA First-Aid & Return-to-Play"
            "bleacher" -> "Grandparent & Family Bleacher Spotter"
            else -> "3-Window Forearm Wristbands & Call-Pad"
        },
        subtitle = when (activeTab) {
            "firstaid" -> "100% On-Device Only • Excluded from Public Backups • Zero Cloud Sync"
            "bleacher" -> "First Name + Last Initial Only • Zero Ages, Birthdays or Private Notes"
            else -> "Cut-Ready Youth (3.25\"×2.0\") & Varsity (4.75\"×2.75\") .PDF Inserts"
        },
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "wristband" to "Wristbands",
                "firstaid" to "First-Aid (${firstAidLogs.count { it.isActiveHold }})",
                "bleacher" to "Bleacher Card",
            ),
            selected = activeTab,
            onSelect = { activeTab = it },
        )

        if (teams.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                teams.forEach { tm ->
                    FilterChip(
                        selected = tm.id == selectedTeamId,
                        onClick = { selectedTeamId = tm.id },
                        label = { Text(tm.shortName) },
                    )
                }
            }
        }

        if (activeTeam == null) {
            TonalListTile {
                Text("Create or select a club first to use Wristband Inserts, First-Aid Logs, and Bleacher Cards.")
            }
            return@ProBottomSheet
        }

        when (activeTab) {
            "wristband" -> {
                var sizePreset by remember { mutableStateOf("YOUTH") }
                var seriesSeed by remember { mutableIntStateOf(1) }
                var flashedEntry by remember { mutableStateOf<WristbandCallEntry?>(null) }

                val spec = remember(activeTeam, sizePreset, seriesSeed) {
                    ScoreEngine.buildForearmWristbandSpec(activeTeam, sizePreset, seriesSeed)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = sizePreset == "YOUTH",
                        onClick = { sizePreset = "YOUTH" },
                        label = { Text("Youth (3.25\" × 2.0\")") },
                    )
                    FilterChip(
                        selected = sizePreset == "VARSITY",
                        onClick = { sizePreset = "VARSITY" },
                        label = { Text("Varsity (4.75\" × 2.75\")") },
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    (1..5).forEach { keyNum ->
                        FilterChip(
                            selected = seriesSeed == keyNum,
                            onClick = {
                                seriesSeed = keyNum
                                flashedEntry = null
                            },
                            label = { Text("Cipher Key #$keyNum") },
                        )
                    }
                }

                flashedEntry?.let { entry ->
                    ExpressiveHeroCard(contentPadding = PaddingValues(16.dp)) {
                        StatusCapsule(
                            text = "DUGOUT CALL-OUT CODE • KEY #$seriesSeed",
                            containerColor = Gold400,
                            contentColor = Turf950,
                        )
                        Text(
                            text = entry.codeNumber.toCharArray().joinToString("  "),
                            fontSize = 42.sp,
                            color = Gold400,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "${entry.callLabel} (${entry.columnBand})",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                ExpressivePrimaryButton(
                    text = "Export 1:1 Cut-Ready 3-Window Wristband Sheet (.PDF)",
                    icon = Icons.Rounded.PictureAsPdf,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        WristbandAndBleacherExporter.generateAndShareForearmWristbandPdf(
                            context = context,
                            team = activeTeam,
                            sizePreset = sizePreset,
                            seriesSeed = seriesSeed,
                        ).onFailure { onToast("Wristband PDF error: ${it.message}") }
                    },
                )

                spec.windows.forEach { win ->
                    BentoCard(contentPadding = PaddingValues(12.dp)) {
                        Text(
                            text = "${win.windowTitle} (Tap any cell to flash call code)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            win.colHeaders.forEachIndexed { idx, hdr ->
                                val bg = when (idx) {
                                    0 -> BallEmerald
                                    1 -> Gold400
                                    else -> OutCrimson
                                }
                                val fg = if (idx == 2) Color.White else Turf950
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(hdr, fontSize = 10.sp, color = fg, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                        win.rows.forEach { rowEntries ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                rowEntries.forEach { cell ->
                                    val selected = flashedEntry?.codeNumber == cell.codeNumber
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (selected) Gold400.copy(alpha = 0.25f)
                                                else MaterialTheme.colorScheme.surfaceContainerHighest
                                            )
                                            .border(
                                                width = if (selected) 1.5.dp else 0.5.dp,
                                                color = if (selected) Gold400 else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            .clickable { flashedEntry = cell }
                                            .padding(vertical = 6.dp, horizontal = 5.dp),
                                    ) {
                                        Column {
                                            Text(
                                                text = cell.codeNumber,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = cell.callLabel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "firstaid" -> {
                PrivateCcmaFirstAidTabBody(
                    team = activeTeam,
                    allLogs = firstAidLogs,
                    onSave = onSaveFirstAid,
                    onMarkCleared = onMarkFirstAidCleared,
                    onDelete = onDeleteFirstAid,
                )
            }

            "bleacher" -> {
                ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
                    StatusCapsule(
                        text = "CHILD-PRIVACY SAFE • FIRST NAME + LAST INITIAL ONLY",
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                    )
                    Text(
                        text = "${activeTeam.name} Bleacher Spotter Card",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Built for grandparents & family in the stands — big jersey numbers, positions, and cheering legend with zero ages, birthdays, or private notes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Turf100,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpressivePrimaryButton(
                        text = "Share Image (.PNG)",
                        icon = Icons.Rounded.PhotoCamera,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            WristbandAndBleacherExporter.generateAndShareBleacherSpotterPng(context, activeTeam)
                                .onFailure { onToast("PNG error: ${it.message}") }
                        },
                    )
                    ExpressivePrimaryButton(
                        text = "Print Sheet (.PDF)",
                        icon = Icons.Rounded.PictureAsPdf,
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            WristbandAndBleacherExporter.generateAndShareBleacherSpotterPdf(context, activeTeam)
                                .onFailure { onToast("PDF error: ${it.message}") }
                        },
                    )
                }

                BentoCard(contentPadding = PaddingValues(12.dp)) {
                    Text(
                        text = "Spotter Preview (${activeTeam.players.size} Players)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    activeTeam.players
                        .sortedBy { it.number.toIntOrNull() ?: 999 }
                        .forEach { pl ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "#${pl.number}  ${ScoreEngine.formatBleacherSafePlayerName(pl.name)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                val pos = listOf(pl.primaryPos, pl.secondaryPos).filter { it.isNotBlank() }.joinToString("/")
                                Text(
                                    text = "$pos • B/T ${pl.bats}/${pl.throwsHand}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                }
            }
        }
    }
}

@Composable
private fun PrivateCcmaFirstAidTabBody(
    team: TeamModel,
    allLogs: List<PrivateFirstAidIncidentEntry>,
    onSave: (PrivateFirstAidIncidentEntry) -> Unit,
    onMarkCleared: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var selectedPlayerId by remember(team) {
        mutableStateOf(team.players.firstOrNull()?.id ?: "")
    }
    val activePlayer = team.players.find { it.id == selectedPlayerId }
    var incidentDate by remember { mutableStateOf(ScoreEngine.todayIso()) }
    var category by remember { mutableStateOf("HBP Contusion") }
    var inningContext by remember { mutableStateOf("") }
    var clinicalAction by remember { mutableStateOf("Cold pack 15 min, rest & observation") }
    var removedFromPlay by remember { mutableStateOf(false) }
    var concussionHold by remember { mutableStateOf(false) }
    var parentNotified by remember { mutableStateOf(true) }
    var privateNotes by remember { mutableStateOf("") }

    ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
        StatusCapsule(
            text = "🔒 PRIVATE ON-DEVICE LOG • ZERO CLOUD • EXCLUDED FROM .DSKBACKUP SHARES",
            containerColor = BallEmerald,
            contentColor = Turf950,
        )
        Text(
            text = "Youth Athlete First-Aid, Hydration & Return-to-Play",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "Practical sideline documentation (HBP ice, heat/hydration breaks, HEADS UP concussion holds & cleared return dates). Educational coaching record — always defer return-to-play clearance to parents and a licensed clinician.",
            style = MaterialTheme.typography.labelSmall,
            color = Turf100,
        )
    }

    if (team.players.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            team.players.forEach { pl ->
                FilterChip(
                    selected = pl.id == selectedPlayerId,
                    onClick = { selectedPlayerId = pl.id },
                    label = { Text("#${pl.number} ${pl.name.substringAfterLast(' ')}") },
                )
            }
        }
    }

    TonalListTile {
        DatePickerPillField(
            label = "Incident Date",
            dateIso = incidentDate,
            onDateSelected = { incidentDate = it },
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "HBP Contusion",
                "Heat / Hydration Break",
                "Concussion-Symptom Removal",
                "Sprain / Strain / Ice",
                "Blister / Abrasion",
            ).forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = {
                        category = cat
                        if (cat == "Concussion-Symptom Removal") {
                            removedFromPlay = true
                            concussionHold = true
                            clinicalAction = "Removed immediately per CDC HEADS UP ('When in doubt, sit them out'); parent notified"
                        } else if (cat == "Heat / Hydration Break") {
                            clinicalAction = "Shade rest, cold towel & electrolyte hydration check"
                        } else if (cat == "HBP Contusion") {
                            clinicalAction = "Cold pack 15 min, ROM check & observation"
                        }
                    },
                    label = { Text(cat) },
                )
            }
        }

        ModernTextField(
            value = inningContext,
            onValueChange = { inningContext = it },
            label = "Inning / Mechanism (e.g. Top 4 HBP left forearm, foul tip to mask)",
            modifier = Modifier.fillMaxWidth(),
        )
        ModernTextField(
            value = clinicalAction,
            onValueChange = { clinicalAction = it },
            label = "First-Aid / Hydration Action Taken",
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Removed From Remainder of Game", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Switch(checked = removedFromPlay, onCheckedChange = { removedFromPlay = it })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("HEADS UP Return-to-Play Hold Until Cleared", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Switch(
                checked = concussionHold,
                onCheckedChange = {
                    concussionHold = it
                    if (it) removedFromPlay = true
                },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Parent / Guardian Notified at Field", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Switch(checked = parentNotified, onCheckedChange = { parentNotified = it })
        }

        ModernTextField(
            value = privateNotes,
            onValueChange = { privateNotes = it },
            label = "Private Follow-Up Note (optional)",
            modifier = Modifier.fillMaxWidth(),
        )

        ExpressivePrimaryButton(
            text = "Save Private First-Aid Entry",
            icon = Icons.Rounded.Check,
            enabled = activePlayer != null,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val pl = activePlayer ?: return@ExpressivePrimaryButton
                onSave(
                    PrivateFirstAidIncidentEntry(
                        id = "fa_${System.currentTimeMillis()}",
                        dateIso = incidentDate,
                        teamId = team.id,
                        teamShort = team.shortName,
                        playerId = pl.id,
                        playerNumber = pl.number,
                        playerName = pl.name,
                        category = category,
                        inningOrContext = inningContext.trim(),
                        clinicalActionTaken = clinicalAction.trim(),
                        removedFromPlay = removedFromPlay,
                        concussionHoldActive = concussionHold,
                        parentNotified = parentNotified,
                        privateNotes = privateNotes.trim(),
                    )
                )
                inningContext = ""
                privateNotes = ""
                removedFromPlay = false
                concussionHold = false
            },
        )
    }

    Text(
        text = "Private On-Device First-Aid & Return-to-Play History (${allLogs.size})",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
    )
    if (allLogs.isEmpty()) {
        TonalListTile {
            Text(
                text = "Zero incidents logged — stays 100% clean until needed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        allLogs.forEach { entry ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusCapsule(
                        text = when {
                            entry.isActiveHold -> "⚠ ACTIVE RTP HOLD"
                            entry.clearedReturnDate.isNotBlank() -> "✓ CLEARED ${entry.clearedReturnDate}"
                            else -> entry.category.uppercase()
                        },
                        containerColor = when {
                            entry.isActiveHold -> OutCrimson
                            entry.clearedReturnDate.isNotBlank() -> BallEmerald
                            else -> Gold400
                        },
                        contentColor = if (entry.isActiveHold) Color.White else Turf950,
                    )
                    Text(entry.dateIso, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = "[${entry.teamShort}] #${entry.playerNumber} ${entry.playerName} — ${entry.category}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (entry.inningOrContext.isNotBlank()) {
                    Text("Context: ${entry.inningOrContext}", style = MaterialTheme.typography.bodySmall)
                }
                if (entry.clinicalActionTaken.isNotBlank()) {
                    Text("Care: ${entry.clinicalActionTaken}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
                if (entry.privateNotes.isNotBlank()) {
                    Text(entry.privateNotes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (entry.isActiveHold) {
                        SmallActionPill(
                            text = "Mark Cleared Today",
                            icon = Icons.Rounded.Check,
                            containerColor = BallEmerald,
                            contentColor = Turf950,
                            onClick = { onMarkFirstAidCleared(entry.id, ScoreEngine.todayIso()) },
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    SmallActionPill(
                        text = "Del",
                        icon = Icons.Rounded.Delete,
                        onClick = { onDelete(entry.id) },
                    )
                }
            }
        }
    }
}

/**
 * Unearned-Run & "Extra Pitches Cost by Errors" Arm-Protection Audit Card
 * Surfaced inside Scorebook -> Box so coaches see exact extra pitches a young arm threw
 * after defensive errors / dropped 3rd strikes extended an inning past 3 clean outs!
 */
@Composable
fun ErrorExtraPitchesArmAuditCard(
    audit: GameErrorArmAuditReport,
    modifier: Modifier = Modifier,
) {
    val allRows = audit.awayRows + audit.homeRows
    if (allRows.isEmpty()) return

    BentoCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Arm-Protection Audit: Extra Pitches Cost by Errors",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = audit.headlineSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = if (audit.totalExtraPitchesInGame > 0) "+${audit.totalExtraPitchesInGame} EXTRA P" else "0 EXTRA P",
                containerColor = if (audit.totalExtraPitchesInGame >= 10) StrikeAmber else BallEmerald,
                contentColor = Turf950,
            )
        }

        allRows.forEach { row ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "[${row.teamShort}] #${row.pitcherNumber} ${row.pitcherName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Official: ${row.officialPitches}P  •  Clean 3-Out Baseline: ${row.cleanBaselinePitches}P  •  Runs: ${row.totalRuns}R (${row.earnedRuns} ER / ${row.unearnedRuns} UER)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = row.armProtectionNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (row.extraPitchesAfterErrors > 0) {
                        StatusCapsule(
                            text = "+${row.extraPitchesAfterErrors}P TAX",
                            containerColor = OutCrimson,
                            contentColor = Color.White,
                        )
                    }
                }
            }
        }
    }
}
