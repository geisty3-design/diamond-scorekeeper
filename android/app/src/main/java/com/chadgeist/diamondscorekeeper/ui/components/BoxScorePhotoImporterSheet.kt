package com.chadgeist.diamondscorekeeper.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.BoxScoreOcrParser
import com.chadgeist.diamondscorekeeper.util.ParsedBoxBatterLine
import com.chadgeist.diamondscorekeeper.util.ParsedBoxPitcherLine
import kotlinx.coroutines.launch

/**
 * v17.0.0: Post-Game Box-Score / Opposing Scorebook Photo Importer Sheet (100% Offline ML Kit OCR).
 */
@Composable
fun BoxScorePhotoImporterSheet(
    teams: List<TeamModel>,
    favoriteMlbIds: Set<Int>,
    onImportGame: (GameModel) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val orgSections = remember(teams, favoriteMlbIds) {
        ScoreEngine.groupTeamsByOrganization(teams, favoriteMlbIds)
    }
    var selectedOrgKey by remember(orgSections) {
        mutableStateOf(orgSections.firstOrNull()?.orgKey.orEmpty())
    }
    val activeOrg = orgSections.find { it.orgKey == selectedOrgKey } ?: orgSections.firstOrNull()
    var selectedTeamId by remember(activeOrg) {
        mutableStateOf(activeOrg?.teams?.firstOrNull()?.id ?: teams.firstOrNull()?.id.orEmpty())
    }
    val selectedTeam = teams.find { it.id == selectedTeamId } ?: teams.firstOrNull()

    var myIsHome by remember { mutableStateOf(true) }
    var dateIso by remember { mutableStateOf(ScoreEngine.todayIso()) }
    var location by remember { mutableStateOf("Ballpark") }
    var opponentName by remember { mutableStateOf("Opponent") }
    var myRunsText by remember { mutableStateOf("0") }
    var oppRunsText by remember { mutableStateOf("0") }

    var isScanning by remember { mutableStateOf(false) }
    var batters by remember { mutableStateOf<List<ParsedBoxBatterLine>>(emptyList()) }
    var pitchers by remember { mutableStateOf<List<ParsedBoxPitcherLine>>(emptyList()) }

    // Manual Pitcher Quick-Add for Pitch Smart accuracy even on blurry photos
    var pNum by remember { mutableStateOf("") }
    var pName by remember { mutableStateOf("") }
    var pIp by remember { mutableStateOf("3.0") }
    var pPitches by remember { mutableStateOf("") }
    var pKs by remember { mutableStateOf("0") }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            isScanning = true
            scope.launch {
                BoxScoreOcrParser.scanBitmap(bmp)
                    .onSuccess { draft ->
                        batters = draft.batters
                        pitchers = draft.pitchers
                        if (myIsHome) {
                            oppRunsText = draft.detectedAwayRuns.toString()
                            myRunsText = draft.detectedHomeRuns.toString()
                        } else {
                            myRunsText = draft.detectedAwayRuns.toString()
                            oppRunsText = draft.detectedHomeRuns.toString()
                        }
                        onToast("Extracted ${draft.batters.size} hitters & ${draft.pitchers.size} pitchers")
                    }
                    .onFailure { onToast("OCR error: ${it.message}") }
                isScanning = false
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            isScanning = true
            scope.launch {
                BoxScoreOcrParser.scanUri(context, uri)
                    .onSuccess { draft ->
                        batters = draft.batters
                        pitchers = draft.pitchers
                        if (myIsHome) {
                            oppRunsText = draft.detectedAwayRuns.toString()
                            myRunsText = draft.detectedHomeRuns.toString()
                        } else {
                            myRunsText = draft.detectedAwayRuns.toString()
                            oppRunsText = draft.detectedHomeRuns.toString()
                        }
                        onToast("Extracted ${draft.batters.size} hitters & ${draft.pitchers.size} pitchers")
                    }
                    .onFailure { onToast("OCR error: ${it.message}") }
                isScanning = false
            }
        }
    }

    ProBottomSheet(
        title = "Import Box Score / Paper Book Photo",
        subtitle = "100% Offline ML Kit OCR • Review every parsed line before saving to Pitch Smart & Season Stats.",
        onDismiss = onDismiss,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ExpressivePrimaryButton(
                text = "Snap Box Photo",
                icon = Icons.Rounded.PhotoCamera,
                modifier = Modifier.weight(1f),
                onClick = { cameraLauncher.launch(null) },
            )
            SmallActionPill(
                text = "Pick Screenshot",
                icon = Icons.Rounded.PhotoLibrary,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = { galleryLauncher.launch("image/*") },
            )
        }

        if (isScanning) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Scanning box-score columns offline on your Pixel...", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Organization -> Club Picker
        if (orgSections.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                orgSections.forEach { sec ->
                    FilterChip(
                        selected = sec.orgKey == activeOrg?.orgKey,
                        onClick = {
                            selectedOrgKey = sec.orgKey
                            sec.teams.firstOrNull()?.let { selectedTeamId = it.id }
                        },
                        label = { Text(sec.orgTitle.removeSuffix(" Organization")) },
                    )
                }
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            (activeOrg?.teams ?: teams).forEach { tm ->
                FilterChip(
                    selected = tm.id == selectedTeam?.id,
                    onClick = { selectedTeamId = tm.id },
                    label = { Text(tm.name) },
                )
            }
        }

        SegmentedPillRow(
            options = listOf(
                "home" to "${selectedTeam?.shortName ?: "MY CLUB"} Was Home",
                "away" to "${selectedTeam?.shortName ?: "MY CLUB"} Was Visitor",
            ),
            selected = if (myIsHome) "home" else "away",
            onSelect = { myIsHome = it == "home" },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerPillField(
                label = "Game Date",
                dateIso = dateIso,
                onDateSelected = { dateIso = it },
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = opponentName,
                onValueChange = { opponentName = it },
                label = "Opponent Name",
                modifier = Modifier.weight(1f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(
                value = myRunsText,
                onValueChange = { myRunsText = it.filter(Char::isDigit).take(2) },
                label = "${selectedTeam?.shortName ?: "My Club"} Runs",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = oppRunsText,
                onValueChange = { oppRunsText = it.filter(Char::isDigit).take(2) },
                label = "Opponent Runs",
                modifier = Modifier.weight(1f),
            )
        }

        // Pitching Verification & Quick-Add (Keeps Pitch Smart 100% accurate!)
        TonalListTile {
            Text(
                text = "Pitchers & Exact Pitch Counts (${pitchers.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            pitchers.forEachIndexed { idx, p ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#${p.number} ${p.name} • ${ScoreEngine.formatIp(p.outsRecorded)} IP • ${p.pitches}P • ${p.k}K • ${p.bb}BB",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { pitchers = pitchers.filterIndexed { i, _ -> i != idx } },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = OutCrimson, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ModernTextField(value = pNum, onValueChange = { pNum = it.take(3) }, label = "#", modifier = Modifier.weight(0.55f))
                ModernTextField(value = pName, onValueChange = { pName = it }, label = "Pitcher", modifier = Modifier.weight(1.35f))
                ModernTextField(value = pIp, onValueChange = { pIp = it.take(4) }, label = "IP", modifier = Modifier.weight(0.65f))
                ModernTextField(value = pPitches, onValueChange = { pPitches = it.filter(Char::isDigit).take(3) }, label = "Pitches", modifier = Modifier.weight(0.85f))
            }
            SmallActionPill(
                text = "+ Add / Confirm Pitcher Outing",
                icon = Icons.Rounded.Add,
                containerColor = BallEmerald,
                contentColor = Turf950,
                onClick = {
                    val cleanPitches = pPitches.toIntOrNull() ?: 0
                    val outs = BoxScoreOcrParser.parseIpToOuts(pIp)
                    if (pName.isBlank() && pNum.isBlank()) {
                        onToast("Enter pitcher # or name")
                        return@SmallActionPill
                    }
                    pitchers = pitchers + ParsedBoxPitcherLine(
                        number = pNum.ifBlank { "1" },
                        name = pName.ifBlank { "Pitcher #$pNum" },
                        outsRecorded = outs,
                        h = 0,
                        r = 0,
                        er = 0,
                        bb = 0,
                        k = pKs.toIntOrNull() ?: 0,
                        pitches = cleanPitches,
                    )
                    pNum = ""
                    pName = ""
                    pPitches = ""
                },
            )
        }

        if (batters.isNotEmpty()) {
            TonalListTile {
                Text(
                    text = "Extracted Batting Lines (${batters.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                batters.forEachIndexed { idx, b ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "#${b.number} ${b.name}: ${b.h}-for-${b.ab} (${b.r}R, ${b.rbi}RBI, ${b.bb}BB, ${b.k}K)",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { batters = batters.filterIndexed { i, _ -> i != idx } },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = OutCrimson, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        ExpressivePrimaryButton(
            text = "Save Official Imported Game",
            icon = Icons.Rounded.CheckCircle,
            enabled = selectedTeam != null,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val tm = selectedTeam ?: return@ExpressivePrimaryButton
                val imported = BoxScoreOcrParser.buildImportedGameModel(
                    dateIso = dateIso,
                    location = location,
                    myTeam = tm,
                    myTeamIsHome = myIsHome,
                    opponentName = opponentName,
                    myRuns = myRunsText.toIntOrNull() ?: 0,
                    oppRuns = oppRunsText.toIntOrNull() ?: 0,
                    batters = batters,
                    myPitchers = pitchers,
                )
                onImportGame(imported)
            },
        )
    }
}
