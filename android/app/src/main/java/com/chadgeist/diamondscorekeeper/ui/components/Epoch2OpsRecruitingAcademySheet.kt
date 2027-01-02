package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.AthleteRecruitingDossierMeta
import com.chadgeist.diamondscorekeeper.domain.CutoffDragGrade
import com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GoverningTiebreakerFormula
import com.chadgeist.diamondscorekeeper.domain.LocalDivisionGameResult
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.RulesAndCutoffAcademyEngine
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamExpenseEntry
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.domain.ThirdBaseSignSystem
import com.chadgeist.diamondscorekeeper.domain.TournamentFieldSlotState
import com.chadgeist.diamondscorekeeper.domain.TournamentUmpireSlot
import com.chadgeist.diamondscorekeeper.domain.YouthSkillProgressEntry
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.Epoch2PdfExporters

/**
 * Epoch 2 Unified Hub Sheet covering Waves 6, 7 & 8 (`v28.1.0` → `v28.3.0`):
 * - Tab `"tourney"`: Wave 6 Multi-Field Complex Board (Fields 1–6), Governing-Body Tiebreaker Switcher
 *   & Clinch Math, Weekend Umpire Assignment Grid + Protected-Day Checker, Official Pitch Affidavit `.PDF`
 *   & Headquarters Wall Bracket Poster `.PDF`.
 * - Tab `"recruiting"`: Wave 7 Verified 1-Page Recruiting Profile `.PDF` + QR + First-Person Endorsement,
 *   Combine Growth Curves, All-Time Club Record Book, Active Streaks & Two-Strike Toughness Leaderboard.
 * - Tab `"academy"`: Wave 8 50-Scenario Baseball & Fastpitch Rules Quiz Academy, "Drag Your Position"
 *   Cutoff Chalkboard Quiz, Stolen-Base Battery Attribution, 3B Sign Flashcard Trainer, Mound Tempo & Dugout IQ `.PDF`.
 */
@Composable
fun Epoch2OpsRecruitingAcademySheet(
    initialTab: String = "tourney", // "tourney" | "recruiting" | "academy"
    teams: List<TeamModel>,
    games: List<GameModel>,
    activeGame: GameModel?,
    pitchRules: PitchRulesConfig,
    divisionResults: List<LocalDivisionGameResult>,
    skillLogs: List<YouthSkillProgressEntry>,
    complexFields: List<TournamentFieldSlotState>,
    umpireSlots: List<TournamentUmpireSlot>,
    dossiersByPlayerId: Map<String, AthleteRecruitingDossierMeta>,
    initialTeamId: String = "",
    onUpdateComplexField: (TournamentFieldSlotState) -> Unit,
    onSaveUmpireSlot: (TournamentUmpireSlot) -> Unit,
    onDeleteUmpireSlot: (String) -> Unit,
    onPushUmpiresToExpenseLedger: (List<TeamExpenseEntry>) -> Unit,
    onSaveRecruitingDossier: (AthleteRecruitingDossierMeta) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var selectedTeamId by remember(teams, initialTeamId) {
        mutableStateOf(
            teams.find { it.id == initialTeamId }?.id
                ?: teams.firstOrNull { it.mlbId == 0 && it.players.isNotEmpty() }?.id
                ?: teams.firstOrNull()?.id.orEmpty()
        )
    }
    val selectedTeam = teams.find { it.id == selectedTeamId }

    ProBottomSheet(
        title = when (activeTab) {
            "recruiting" -> "Showcase Recruiting, Record Book & Streaks"
            "academy" -> "50-Rule Quiz, Cutoff Drag Lab & Sign Academy"
            else -> "Tournament Director Multi-Field Ops & Affidavits"
        },
        subtitle = "100% Real Scored Data • Protected Days Respected • Offline Printable .PDFs",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "tourney" to "Tourney Ops",
                "recruiting" to "Recruiting & Records",
                "academy" to "Rules & IQ",
            ),
            selected = activeTab,
            onSelect = { activeTab = it },
        )

        if (teams.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                teams.filter { it.mlbId == 0 }.ifEmpty { teams.take(6) }.forEach { tm ->
                    FilterChip(
                        selected = tm.id == selectedTeamId,
                        onClick = { selectedTeamId = tm.id },
                        label = { Text(tm.shortName) },
                    )
                }
            }
        }

        when (activeTab) {
            "tourney" -> Wave6TournamentDirectorBody(
                context = context,
                teams = teams,
                games = games,
                activeGame = activeGame,
                selectedTeam = selectedTeam,
                pitchRules = pitchRules,
                divisionResults = divisionResults,
                complexFields = complexFields,
                umpireSlots = umpireSlots,
                onUpdateComplexField = onUpdateComplexField,
                onSaveUmpireSlot = onSaveUmpireSlot,
                onDeleteUmpireSlot = onDeleteUmpireSlot,
                onPushUmpiresToExpenseLedger = onPushUmpiresToExpenseLedger,
                onToast = onToast,
            )

            "recruiting" -> Wave7RecruitingAndRecordBookBody(
                context = context,
                team = selectedTeam,
                games = games,
                skillLogs = skillLogs,
                dossiersByPlayerId = dossiersByPlayerId,
                onSaveRecruitingDossier = onSaveRecruitingDossier,
                onToast = onToast,
            )

            else -> Wave8RulesAndCutoffAcademyBody(
                context = context,
                selectedTeam = selectedTeam,
                activeGame = activeGame,
                onToast = onToast,
            )
        }
    }
}

@Composable
private fun Wave6TournamentDirectorBody(
    context: android.content.Context,
    teams: List<TeamModel>,
    games: List<GameModel>,
    activeGame: GameModel?,
    selectedTeam: TeamModel?,
    pitchRules: PitchRulesConfig,
    divisionResults: List<LocalDivisionGameResult>,
    complexFields: List<TournamentFieldSlotState>,
    umpireSlots: List<TournamentUmpireSlot>,
    onUpdateComplexField: (TournamentFieldSlotState) -> Unit,
    onSaveUmpireSlot: (TournamentUmpireSlot) -> Unit,
    onDeleteUmpireSlot: (String) -> Unit,
    onPushUmpiresToExpenseLedger: (List<TeamExpenseEntry>) -> Unit,
    onToast: (String) -> Unit,
) {
    var formula by remember { mutableStateOf(GoverningTiebreakerFormula.LITTLE_LEAGUE) }
    var seasonFilter by remember { mutableStateOf("") }

    val standings = remember(games, divisionResults, seasonFilter, formula) {
        Epoch2TournamentAndRecruitingEngine.computeStandingsWithGoverningFormula(
            games = games,
            divisionResults = divisionResults,
            seasonTagFilter = seasonFilter,
            rawFormula = formula,
        )
    }
    val clinchReport = remember(standings, selectedTeam) {
        Epoch2TournamentAndRecruitingEngine.computePoolClinchScenarios(
            standings = standings,
            targetTeamShort = selectedTeam?.shortName.orEmpty(),
        )
    }
    val bracketNodes = remember(games, teams, seasonFilter) {
        ScoreEngine.buildChampionshipBracket(games, teams, seasonFilter, includeConsolation = true)
    }

    // 1. Official Pitch-Count Verification Affidavit & Wall Bracket Poster PDFs
    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("Official Tournament Table Certificates (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        val targetGame = activeGame ?: games.firstOrNull()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ExpressivePrimaryButton(
                text = "Pitch Affidavit .PDF",
                icon = Icons.Rounded.PictureAsPdf,
                enabled = targetGame != null,
                modifier = Modifier.weight(1f),
                onClick = {
                    val g = targetGame ?: return@ExpressivePrimaryButton
                    Epoch2PdfExporters.generateAndSharePitchAffidavitPdf(context, g, pitchRules)
                        .onFailure { onToast("Affidavit PDF error: ${it.message}") }
                },
            )
            ExpressivePrimaryButton(
                text = "Wall Bracket .PDF",
                icon = Icons.Rounded.PictureAsPdf,
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.weight(1f),
                onClick = {
                    Epoch2PdfExporters.generateAndShareWallBracketPosterPdf(
                        context = context,
                        tournamentTitle = seasonFilter.ifBlank { "Championship Pool & Bracket" },
                        standings = standings,
                        bracketNodes = bracketNodes,
                    ).onFailure { onToast("Wall Poster PDF error: ${it.message}") }
                },
            )
        }
    }

    // 2. Governing-Body Tiebreaker Switcher & Clinch Scenario Engine
    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("Governing-Body Tiebreaker Switcher & Clinch Scenarios", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GoverningTiebreakerFormula.ALL_FORMULAS.forEach { (code, label) ->
                FilterChip(
                    selected = formula == code,
                    onClick = { formula = code },
                    label = { Text(label.substringBefore(" (")) },
                )
            }
        }
        ModernTextField(
            value = seasonFilter,
            onValueChange = { seasonFilter = it },
            label = "Optional Tournament / Pool Tag Filter (leave blank for all)",
            modifier = Modifier.fillMaxWidth(),
        )
        TonalListTile {
            Text("CLINCH & WILD-CARD SCENARIO (${clinchReport.teamShort})", style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.ExtraBold)
            Text(clinchReport.clinchFirstSeedHeadline, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Text(clinchReport.wildCardSafetyHeadline, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        standings.forEach { row ->
            TonalListTile {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("#${row.seedNumber} ${row.teamName} (${row.wins}-${row.losses})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text("RS ${row.runsScored} • RA ${row.runsAllowed}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Text(row.tiebreakerAuditNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    // 3. Multi-Field Tournament Complex Board (Fields 1–6 Prep & Lightning Tracker)
    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("Multi-Field Complex Board (Fields 1–6 Turnaround)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        val effectiveFields = complexFields.ifEmpty { TournamentFieldSlotState.defaultSixFields() }
        effectiveFields.forEach { fld ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${fld.fieldLabel}${if (fld.activeMatchup.isNotBlank()) " • ${fld.activeMatchup}" else ""}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    StatusCapsule(
                        text = when {
                            fld.lightningHoldActive -> "⚡ DELAY HOLD"
                            fld.isFieldTurnaroundReady -> "✓ FIELD READY"
                            else -> "PREP NEEDED"
                        },
                        containerColor = when {
                            fld.lightningHoldActive -> OutCrimson
                            fld.isFieldTurnaroundReady -> BallEmerald
                            else -> StrikeAmber
                        },
                        contentColor = if (fld.lightningHoldActive) Color.White else Turf950,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = fld.dragged,
                        onClick = { onUpdateComplexField(fld.copy(dragged = !fld.dragged)) },
                        label = { Text("Dragged") },
                    )
                    FilterChip(
                        selected = fld.chalked,
                        onClick = { onUpdateComplexField(fld.copy(chalked = !fld.chalked)) },
                        label = { Text("Chalked") },
                    )
                    FilterChip(
                        selected = fld.watered,
                        onClick = { onUpdateComplexField(fld.copy(watered = !fld.watered)) },
                        label = { Text("Watered") },
                    )
                    FilterChip(
                        selected = fld.lightningHoldActive,
                        onClick = { onUpdateComplexField(fld.copy(lightningHoldActive = !fld.lightningHoldActive)) },
                        label = { Text("⚡ Hold") },
                    )
                }
            }
        }
    }

    // 4. Weekend Umpire Assignment Grid & Conflict / Protected-Day Checker
    var umpDate by remember { mutableStateOf(ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())) }
    var umpTime by remember { mutableStateOf("10:00 AM") }
    var umpField by remember { mutableIntStateOf(1) }
    var plateUmp by remember { mutableStateOf("") }
    var baseUmp by remember { mutableStateOf("") }
    val umpAudit = remember(umpireSlots) { Epoch2TournamentAndRecruitingEngine.auditUmpireAssignments(umpireSlots) }

    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("Weekend Umpire Grid & Conflict Checker (\$${umpAudit.totalWeekendFeeDollars} Total)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        umpAudit.doubleBookedAlerts.forEach { alert ->
            StatusCapsule(text = alert, containerColor = OutCrimson, contentColor = Color.White)
        }
        umpAudit.protectedDayAlerts.forEach { pAlert ->
            StatusCapsule(text = pAlert, containerColor = StrikeAmber, contentColor = Turf950)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(value = umpDate, onValueChange = { umpDate = it }, label = "Date (YYYY-MM-DD)", modifier = Modifier.weight(1f))
            ModernTextField(value = umpTime, onValueChange = { umpTime = it }, label = "Time Slot", modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(value = plateUmp, onValueChange = { plateUmp = it }, label = "Plate Umpire", modifier = Modifier.weight(1f))
            ModernTextField(value = baseUmp, onValueChange = { baseUmp = it }, label = "Base Umpire", modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..4).forEach { fNum ->
                FilterChip(selected = umpField == fNum, onClick = { umpField = fNum }, label = { Text("F$fNum") })
            }
            SmallActionPill(
                text = "+ Assign",
                icon = Icons.Rounded.Check,
                containerColor = BallEmerald,
                contentColor = Turf950,
                onClick = {
                    if (plateUmp.isBlank() && baseUmp.isBlank()) {
                        onToast("Enter at least a Plate Umpire name")
                    } else {
                        onSaveUmpireSlot(
                            TournamentUmpireSlot(
                                id = "ump_${System.currentTimeMillis()}",
                                dateIso = umpDate.trim(),
                                timeSlot = umpTime.trim(),
                                fieldNumber = umpField,
                                plateUmpire = plateUmp.trim(),
                                baseUmpire = baseUmp.trim(),
                            )
                        )
                        plateUmp = ""; baseUmp = ""
                    }
                },
            )
        }
        if (umpireSlots.isNotEmpty()) {
            ExpressivePrimaryButton(
                text = "Push Unbilled Umpire Fees to Expense Ledger",
                icon = Icons.Rounded.Bolt,
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val entries = umpireSlots.filter { !it.pushedToLedger && it.totalSlotDollars > 0 }.map { sl ->
                        TeamExpenseEntry(
                            id = "exp_${sl.id}",
                            date = sl.dateIso,
                            teamId = selectedTeam?.id.orEmpty(),
                            teamShort = selectedTeam?.shortName.orEmpty(),
                            category = "Umpire Fee",
                            description = "Field ${sl.fieldNumber} (${sl.timeSlot}): Plate ${sl.plateUmpire} / Base ${sl.baseUmpire}",
                            amountCents = sl.totalSlotDollars * 100L,
                        )
                    }
                    onPushUmpiresToExpenseLedger(entries)
                },
            )
            umpireSlots.forEach { sl ->
                TonalListTile {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sl.dateIso} ${sl.timeSlot} • Field ${sl.fieldNumber} (\$${sl.totalSlotDollars})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                            Text("Plate: ${sl.plateUmpire.ifBlank { "—" }} • Base: ${sl.baseUmpire.ifBlank { "—" }}", style = MaterialTheme.typography.labelSmall)
                        }
                        SmallActionPill(text = "Del", icon = Icons.Rounded.Delete, onClick = { onDeleteUmpireSlot(sl.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Wave7RecruitingAndRecordBookBody(
    context: android.content.Context,
    team: TeamModel?,
    games: List<GameModel>,
    skillLogs: List<YouthSkillProgressEntry>,
    dossiersByPlayerId: Map<String, AthleteRecruitingDossierMeta>,
    onSaveRecruitingDossier: (AthleteRecruitingDossierMeta) -> Unit,
    onToast: (String) -> Unit,
) {
    if (team == null || team.players.isEmpty()) {
        TonalListTile {
            Text("Select a club with rostered athletes to build Recruiting Profiles, Record Books, and Streak Trackers.")
        }
        return
    }
    var selectedPlayerId by remember(team) { mutableStateOf(team.players.first().id) }
    val player = team.players.find { it.id == selectedPlayerId } ?: team.players.first()
    val existingDos = dossiersByPlayerId[player.id] ?: AthleteRecruitingDossierMeta(playerId = player.id)

    var gradYear by remember(player.id, existingDos) { mutableStateOf(existingDos.gradYear) }
    var schoolTown by remember(player.id, existingDos) { mutableStateOf(existingDos.schoolAndTown) }
    var gpaHonors by remember(player.id, existingDos) { mutableStateOf(existingDos.gpaAndHonors) }
    var videoUrl by remember(player.id, existingDos) { mutableStateOf(existingDos.highlightVideoUrl) }
    var coachNote by remember(player.id, existingDos) { mutableStateOf(existingDos.coachFirstPersonEndorsement) }

    val streaks = remember(team, games) { Epoch2TournamentAndRecruitingEngine.computeActiveTeamStreaks(team, games) }
    val records = remember(team, games) { Epoch2TournamentAndRecruitingEngine.buildClubAllTimeRecordBook(team, games) }
    val toughness = remember(team, games) { Epoch2TournamentAndRecruitingEngine.computeTwoStrikeToughnessLeaderboard(team, games) }
    val curves = remember(player, skillLogs) { Epoch2TournamentAndRecruitingEngine.buildAthleteCombineGrowthCurves(player, skillLogs) }

    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        team.players.forEach { pl ->
            FilterChip(
                selected = pl.id == player.id,
                onClick = { selectedPlayerId = pl.id },
                label = { Text("#${pl.number} ${pl.name.substringBefore(" ")}") },
            )
        }
    }

    // 1. Verified 1-Page Recruiting Profile & First-Person Coach Endorsement
    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("Verified 1-Page Recruiting Dossier (#${player.number} ${player.name})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(value = gradYear, onValueChange = { gradYear = it }, label = "Grad Year (e.g. 2030)", modifier = Modifier.weight(1f))
            ModernTextField(value = gpaHonors, onValueChange = { gpaHonors = it }, label = "GPA / Academic Honors", modifier = Modifier.weight(1.2f))
        }
        ModernTextField(value = schoolTown, onValueChange = { schoolTown = it }, label = "School & Hometown (PA)", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = videoUrl, onValueChange = { videoUrl = it }, label = "Highlight Video Link (renders QR on PDF)", modifier = Modifier.fillMaxWidth())
        ModernTextField(
            value = coachNote,
            onValueChange = { coachNote = it },
            label = "First-Person Coach Character & Hustle Endorsement",
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SmallActionPill(
                text = "Save Dossier",
                icon = Icons.Rounded.Check,
                containerColor = BallEmerald,
                contentColor = Turf950,
                onClick = {
                    onSaveRecruitingDossier(
                        AthleteRecruitingDossierMeta(
                            playerId = player.id,
                            gradYear = gradYear.trim(),
                            schoolAndTown = schoolTown.trim(),
                            gpaAndHonors = gpaHonors.trim(),
                            highlightVideoUrl = videoUrl.trim(),
                            coachFirstPersonEndorsement = coachNote.trim(),
                        )
                    )
                },
            )
            ExpressivePrimaryButton(
                text = "Export Recruiting .PDF",
                icon = Icons.Rounded.PictureAsPdf,
                modifier = Modifier.weight(1f),
                onClick = {
                    val dos = AthleteRecruitingDossierMeta(
                        playerId = player.id,
                        gradYear = gradYear.trim(),
                        schoolAndTown = schoolTown.trim(),
                        gpaAndHonors = gpaHonors.trim(),
                        highlightVideoUrl = videoUrl.trim(),
                        coachFirstPersonEndorsement = coachNote.trim(),
                    )
                    onSaveRecruitingDossier(dos)
                    Epoch2PdfExporters.generateAndShareRecruitingProfilePdf(
                        context = context,
                        team = team,
                        player = player,
                        allGames = games,
                        skillLogs = skillLogs,
                        dossier = dos,
                    ).onFailure { onToast("Recruiting PDF error: ${it.message}") }
                },
            )
        }
    }

    // 2. Multi-Year Combine Growth Curves
    if (curves.isNotEmpty()) {
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Text("Combine & Skill Growth Curves (${player.name})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            curves.forEach { cv ->
                TonalListTile {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cv.skillLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        StatusCapsule(text = cv.deltaImprovementLabel, containerColor = Gold400, contentColor = Turf950)
                    }
                    Text("${cv.baselineText} (${cv.baselineDate}) → ${cv.latestText} (${cv.latestDate})", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    // 3. Active Team Streaks
    if (streaks.isNotEmpty()) {
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Text("Active Multi-Game Hitting, On-Base & Scoreless Streaks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            streaks.forEach { stBadge ->
                TonalListTile {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("#${stBadge.playerNumber} ${stBadge.playerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        StatusCapsule(text = stBadge.badgeLabel, containerColor = BallEmerald, contentColor = Turf950)
                    }
                }
            }
        }
    }

    // 4. All-Time Club Record Book
    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("${team.shortName} All-Time Club Record Book", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        if (records.isEmpty()) {
            Text("Score games with ${team.name} to populate Single-Game, Single-Season, and Career records.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            records.forEach { rec ->
                TonalListTile {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("[${rec.category}] ${rec.recordTitle}", style = MaterialTheme.typography.labelMedium, color = Gold400, fontWeight = FontWeight.ExtraBold)
                        Text(rec.valueText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("${rec.holderLabel} • ${rec.contextDateOrSeason}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    // 5. Two-Strike Toughness Leaderboard
    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("Two-Strike Toughness & Contact-Consistency Index", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        toughness.take(9).forEach { row ->
            TonalListTile {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("#${row.number} ${row.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Put-Away Resist: ${row.putAwayResistancePctText}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                }
                Text("AB/K: ${row.abPerStrikeoutText}  •  2-Strike Foul Spoils: ${row.twoStrikeFoulSpoils}  •  2-Strike Survived: ${row.twoStrikeInPlayOrWalks}/${row.twoStrikePas}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun Wave8RulesAndCutoffAcademyBody(
    context: android.content.Context,
    selectedTeam: TeamModel?,
    activeGame: GameModel?,
    onToast: (String) -> Unit,
) {
    val scenarios = RulesAndCutoffAcademyEngine.FIFTY_RULES_SCENARIOS
    var qIdx by remember { mutableIntStateOf(0) }
    var pickedChoice by remember { mutableIntStateOf(-1) }
    var correctTotal by remember { mutableIntStateOf(0) }
    val curQ = scenarios[qIdx % scenarios.size]

    // 1. 50-Scenario Rules Quiz Academy
    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("50-Scenario Rules Quiz (#${curQ.id}/50 • ${curQ.topicBadge})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = "Score: $correctTotal", containerColor = Gold400, contentColor = Turf950)
        }
        Text(curQ.situationQuestion, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        curQ.choices.forEachIndexed { idx, ch ->
            val isPicked = pickedChoice == idx
            val isAns = idx == curQ.correctChoiceIndex
            TonalListTile(
                onClick = {
                    if (pickedChoice < 0) {
                        pickedChoice = idx
                        if (isAns) correctTotal += 1
                    }
                },
            ) {
                Text(
                    text = "${if (pickedChoice >= 0 && isAns) "✓ " else if (isPicked) "✗ " else ""}$ch",
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        pickedChoice >= 0 && isAns -> BallEmerald
                        isPicked -> OutCrimson
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    fontWeight = if (isPicked || (pickedChoice >= 0 && isAns)) FontWeight.ExtraBold else FontWeight.Normal,
                )
            }
        }
        if (pickedChoice >= 0) {
            TonalListTile {
                Text(curQ.officialCitation, style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.ExtraBold)
                Text(curQ.explanation, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallActionPill(
                text = "Next Scenario →",
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = {
                    pickedChoice = -1
                    qIdx = (qIdx + 1) % scenarios.size
                },
            )
            SmallActionPill(
                text = "Print Dugout IQ Chart .PDF",
                icon = Icons.Rounded.PictureAsPdf,
                onClick = {
                    Epoch2PdfExporters.generateAndShareDugoutIqBenchChartPdf(context, selectedTeam?.name.orEmpty())
                        .onFailure { onToast("IQ PDF error: ${it.message}") }
                },
            )
        }
    }

    // 2. "Drag Your Position" Cutoff & Bunt-Defense Chalkboard Quiz
    var cutoffIdx by remember { mutableIntStateOf(0) }
    val cutoffSc = RulesAndCutoffAcademyEngine.CUTOFF_QUIZ_SCENARIOS[cutoffIdx % RulesAndCutoffAcademyEngine.CUTOFF_QUIZ_SCENARIOS.size]
    var myPos by remember { mutableStateOf("2B") }
    var dragX by remember(cutoffIdx, myPos) { mutableFloatStateOf(0.50f) }
    var dragY by remember(cutoffIdx, myPos) { mutableFloatStateOf(0.50f) }
    var checkedGrade by remember(cutoffIdx, myPos) { mutableStateOf<CutoffDragGrade?>(null) }

    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("\"Drag Your Position\" Cutoff & Backup Chalkboard", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        Text("${cutoffSc.title}: ${cutoffSc.situationText}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF").forEach { p ->
                FilterChip(selected = myPos == p, onClick = { myPos = p }, label = { Text(p) })
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0B291C))
                .border(1.dp, Gold400.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .pointerInput(cutoffIdx, myPos) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        if (size.width > 0 && size.height > 0) {
                            dragX = (dragX + dragAmount.x / size.width.toFloat()).coerceIn(0.06f, 0.94f)
                            dragY = (dragY + dragAmount.y / size.height.toFloat()).coerceIn(0.06f, 0.94f)
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val home = Offset(w * 0.50f, h * 0.85f)
                val b1 = Offset(w * 0.71f, h * 0.57f)
                val b2 = Offset(w * 0.50f, h * 0.43f)
                val b3 = Offset(w * 0.29f, h * 0.57f)
                val path = Path().apply {
                    moveTo(home.x, home.y); lineTo(b1.x, b1.y); lineTo(b2.x, b2.y); lineTo(b3.x, b3.y); close()
                }
                drawPath(path, color = Color.White.copy(alpha = 0.45f), style = Stroke(width = 3f))

                // If checked, reveal all 9 ideal fielder positions!
                if (checkedGrade != null) {
                    cutoffSc.idealCoordsByPos.forEach { (pCode, xy) ->
                        drawCircle(
                            color = if (pCode == myPos) BallEmerald else Color.White.copy(alpha = 0.45f),
                            radius = if (pCode == myPos) 16f else 10f,
                            center = Offset(w * xy.first, h * xy.second),
                        )
                    }
                }
                // Player's dragged token
                drawCircle(color = Gold400, radius = 18f, center = Offset(w * dragX, h * dragY))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpressivePrimaryButton(
                text = "Check My $myPos Spot",
                modifier = Modifier.weight(1f),
                onClick = {
                    checkedGrade = RulesAndCutoffAcademyEngine.gradeCutoffDragPosition(cutoffSc.id, myPos, dragX, dragY)
                },
            )
            SmallActionPill(
                text = "Next Play",
                onClick = { cutoffIdx += 1 },
            )
        }
        checkedGrade?.let { gr ->
            TonalListTile {
                StatusCapsule(text = gr.gradeBadge, containerColor = if (gr.scoreOutOf100 >= 75) BallEmerald else StrikeAmber, contentColor = Turf950)
                Text(gr.dutyExplanation, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    // 3. Stolen-Base Battery Attribution Calculator
    var slideStep by remember { mutableStateOf("1.42") }
    var popTime by remember { mutableStateOf("2.02") }
    var baseFeet by remember { mutableIntStateOf(90) }
    val sbAttr = remember(slideStep, popTime, baseFeet) {
        RulesAndCutoffAcademyEngine.evaluateStolenBaseBatteryAttribution(
            slideStepSec = slideStep.toDoubleOrNull() ?: 1.40,
            catcherPopSec = popTime.toDoubleOrNull() ?: 2.00,
            basepathFeet = baseFeet,
        )
    }

    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("Stolen-Base Battery Attribution (Mound vs. Catcher)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(60 to "60 ft (LL/Softball)", 70 to "70 ft (50/70)", 90 to "90 ft (HS/MLB)").forEach { (ft, lbl) ->
                FilterChip(selected = baseFeet == ft, onClick = { baseFeet = ft }, label = { Text(lbl) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(value = slideStep, onValueChange = { slideStep = it }, label = "Slide-Step (sec)", modifier = Modifier.weight(1f))
            ModernTextField(value = popTime, onValueChange = { popTime = it }, label = "Catcher Pop (sec)", modifier = Modifier.weight(1f))
        }
        TonalListTile {
            Text(sbAttr.primaryAttributionHeadline, style = MaterialTheme.typography.titleSmall, color = Gold400, fontWeight = FontWeight.ExtraBold)
            Text(sbAttr.coachingCue, style = MaterialTheme.typography.bodySmall)
        }
    }

    // 4. 3B Coach Sign-System Flashcard Trainer & Mound Tempo
    var signSeed by remember { mutableIntStateOf(1) }
    var signGuess by remember { mutableStateOf("") }
    val signSystem = remember { ThirdBaseSignSystem() }
    val flashcard = remember(signSeed) { RulesAndCutoffAcademyEngine.generateSignFlashcardChallenge(signSystem, signSeed) }

    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Text("3B Coach Sign Flashcard Trainer (Indicator: ${signSystem.indicatorTouch})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        Text("Steal = ${signSystem.stealTouch} • Bunt = ${signSystem.buntTouch} • Take = ${signSystem.takeTouch} • H&R = ${signSystem.hitAndRunTouch} • Wipe = ${signSystem.wipeOffTouch}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TonalListTile {
            Text("3B COACH SEQUENCE:  ${flashcard.sequenceTouches.joinToString("  →  ")}", style = MaterialTheme.typography.titleSmall, color = Gold400, fontWeight = FontWeight.ExtraBold)
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            flashcard.options.forEach { opt ->
                FilterChip(
                    selected = signGuess == opt,
                    onClick = { signGuess = opt },
                    label = { Text(opt) },
                )
            }
        }
        if (signGuess.isNotBlank()) {
            val right = signGuess == flashcard.correctCall
            Text(
                text = "${if (right) "✓ Correct!" else "✗ Answer: ${flashcard.correctCall}"} — ${flashcard.explanation}",
                style = MaterialTheme.typography.bodySmall,
                color = if (right) BallEmerald else StrikeAmber,
                fontWeight = FontWeight.Bold,
            )
        }
        SmallActionPill(text = "Next Sign Rep →", containerColor = Gold400, contentColor = Turf950, onClick = { signGuess = ""; signSeed += 1 })
    }

    if (activeGame != null) {
        val tempoRows = remember(activeGame) { RulesAndCutoffAcademyEngine.computePitcherMoundTempoReport(activeGame) }
        if (tempoRows.isNotEmpty()) {
            BentoCard(contentPadding = PaddingValues(12.dp)) {
                Text("Pitcher Mound Tempo & Rhythm Monitor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                tempoRows.forEach { tr ->
                    TonalListTile {
                        Text(tr.pitcherLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Bases Empty: ${tr.avgSecBasesEmptyText}  •  Runners On: ${tr.avgSecRunnersOnText}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(tr.tempoCoachingNote, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
