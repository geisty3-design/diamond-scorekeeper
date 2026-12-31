package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.chadgeist.diamondscorekeeper.domain.FieldOpsReference
import com.chadgeist.diamondscorekeeper.domain.MeritBadgeWorkbookRecord
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.YouthSkillProgressEntry
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.MeritBadgeWorkbookExporter

private data class DiamondFlashcard(
    val id: String,
    val badge: String,
    val question: String,
    val coachingAnswer: String,
)

private val YOUTH_TEACHING_FLASHCARDS = listOf(
    DiamondFlashcard(
        id = "fc_force_tag",
        badge = "BASE RUNNING",
        question = "Runner on 1B only — ground ball hit to SS. Is 2B a force play or a tag play?",
        coachingAnswer = "Force play! Because the batter becomes a runner, R1 is forced to vacate 1B. Stepping on 2B with the ball before R1 arrives records the out (no tag required unless 1B was already retired first!).",
    ),
    DiamondFlashcard(
        id = "fc_iff",
        badge = "RULE IQ",
        question = "When is the Infield Fly Rule in effect?",
        coachingAnswer = "Runners on 1B & 2B (or bases loaded) with LESS than 2 outs, on a fair fly ball (not a line drive or bunt) that an infielder can catch with ordinary effort. Batter is out immediately; runners may advance at their own risk.",
    ),
    DiamondFlashcard(
        id = "fc_backup",
        badge = "9 POSITIONS",
        question = "Ball hit to the infield — where should the Right Fielder (RF) and Left Fielder (LF) move on every single pitch?",
        coachingAnswer = "Never stand flat-footed! RF sprints to back up throws to 1B (and 2B from the left side); LF sprints to back up throws to 3B (and 2B from the right side); CF backs up 2B up the middle.",
    ),
    DiamondFlashcard(
        id = "fc_tagup",
        badge = "SITUATIONAL",
        question = "Runner on 3B with 1 out — deep fly ball hit to CF. What is R3's job?",
        coachingAnswer = "Get back to 3B immediately, put heels on the bag facing CF, watch the ball hit the outfielder's leather, and sprint home the instant it is first touched!",
    ),
    DiamondFlashcard(
        id = "fc_cutoff",
        badge = "RELAYS",
        question = "Single to RF with a runner on 1B advancing toward 3B — who is the cutoff and where do they line up?",
        coachingAnswer = "Shortstop (or 1B depending on league system) lines up directly on a straight string between the RF and 3B about 45–60 feet in front of 3B, hands up calling 'BALL! BALL!' while P backs up behind 3B.",
    ),
    DiamondFlashcard(
        id = "fc_pitcher_cover",
        badge = "BATTERY",
        question = "Ground ball hit to the right side (1B) — what is the Pitcher's immediate responsibility?",
        coachingAnswer = "Break toward the 1B line, curl parallel to the baseline ~10 feet inside fair territory, take the underhand feed before the bag, touch the inside edge of 1B, and peel inside to avoid a collision.",
    ),
)

private val SCOUT_LAW_DIAMOND_POINTS = listOf(
    "Trustworthy & Honest" to "Own every play honestly, respect pitch-count safety rules, and never cut corners on effort.",
    "Helpful & Friendly" to "First one out of the dugout to pick up a teammate after an error or strikeout, and thank the umpires after the game.",
    "Courteous & Kind" to "Zero chirp toward opposing players or officials — let our gloves, bats, and hustle speak.",
    "Obedient & Disciplined" to "Eyes on the 3B/dugout coach before stepping in, know the outs and where the play is before the pitch.",
    "Brave & Resilient" to "Step in confident with 2 strikes, stay in front of hard grounders, and bounce right back on the next pitch.",
    "Clean Dugout" to "Leave every dugout and field cleaner than we found it — trash picked up, bats racked, gear accounted for.",
)

/**
 * v26.0.0 Wave 9: Complete Scouting America Sports & Athletics Merit Badge Counselor Workbook,
 * Youth Diamond Sportsmanship Code, Situational IQ Flashcards & Real Open-Day Skill Progress Log.
 * Strictly respects Chad's Protected Days (Wed Roundtable, Thu Scouts, Fri Rest, Sun Family).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouthDiamondClinicSheet(
    progressLogs: List<YouthSkillProgressEntry>,
    meritRecords: List<MeritBadgeWorkbookRecord> = emptyList(),
    onSaveProgress: (YouthSkillProgressEntry) -> Unit,
    onDeleteProgress: (String) -> Unit,
    onSaveMeritRecord: (MeritBadgeWorkbookRecord) -> Unit = {},
    onDeleteMeritRecord: (String) -> Unit = {},
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf("merit") } // "merit" | "code" | "flashcards" | "progress"

    ProBottomSheet(
        title = "Scouting America Merit Workbook & Youth Clinic",
        subtitle = "Sports & Athletics Merit Badge Counselor Tracker (.PDF) • Scout Law Code • Open-Day Skill Log",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "merit" to "Merit Badge",
                "progress" to "Skill Log (${progressLogs.size})",
                "code" to "Code",
                "flashcards" to "IQ Cards",
            ),
            selected = tab,
            onSelect = { tab = it },
        )

        when (tab) {
            "merit" -> {
                var badgeType by remember { mutableStateOf("SPORTS") } // "SPORTS" | "ATHLETICS"
                var activeRecordId by remember { mutableStateOf("") }
                var scoutName by remember { mutableStateOf("") }
                var unitLabel by remember { mutableStateOf("Frontier District") }
                var counselorName by remember { mutableStateOf("Chad Geist") }
                var counselorNotes by remember { mutableStateOf("") }
                var reviewDate by remember { mutableStateOf(ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())) }
                var checkedIds by remember { mutableStateOf(emptySet<String>()) }

                val reqDefs = if (badgeType == "ATHLETICS") {
                    FieldOpsReference.ATHLETICS_MERIT_BADGE_REQUIREMENTS
                } else {
                    FieldOpsReference.SPORTS_MERIT_BADGE_REQUIREMENTS
                }
                val doneCnt = reqDefs.count { it.id in checkedIds }

                SegmentedPillRow(
                    options = listOf(
                        "SPORTS" to "Sports Merit Badge",
                        "ATHLETICS" to "Athletics Merit Badge",
                    ),
                    selected = badgeType,
                    onSelect = { badgeType = it },
                )

                // Saved Workbooks Switcher
                val matchingWorkbooks = remember(meritRecords, badgeType) {
                    meritRecords.filter { it.badgeType.equals(badgeType, ignoreCase = true) }
                }
                if (matchingWorkbooks.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = activeRecordId.isBlank(),
                            onClick = {
                                activeRecordId = ""
                                scoutName = ""
                                counselorNotes = ""
                                checkedIds = emptySet()
                            },
                            label = { Text("+ New Scout") },
                        )
                        matchingWorkbooks.forEach { rec ->
                            FilterChip(
                                selected = activeRecordId == rec.id,
                                onClick = {
                                    activeRecordId = rec.id
                                    scoutName = rec.scoutName
                                    unitLabel = rec.unitLabel
                                    counselorName = rec.counselorName
                                    counselorNotes = rec.counselorNotes
                                    reviewDate = ScoreEngine.nextOpenPracticeDate(rec.updatedDate.ifBlank { ScoreEngine.todayIso() })
                                    checkedIds = rec.completedReqIds
                                },
                                label = { Text("${rec.scoutName} (${rec.completedReqIds.size}/${reqDefs.size})") },
                            )
                        }
                    }
                }

                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Counselor Review Sheet ($doneCnt / ${reqDefs.size} Complete)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        StatusCapsule(
                            text = "OPEN DAYS ONLY",
                            containerColor = BallEmerald,
                            contentColor = Turf950,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(
                            value = scoutName,
                            onValueChange = { scoutName = it },
                            label = "Scout Name",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = unitLabel,
                            onValueChange = { unitLabel = it },
                            label = "Troop / District",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(
                            value = counselorName,
                            onValueChange = { counselorName = it },
                            label = "Counselor",
                            modifier = Modifier.weight(1f),
                        )
                        DatePickerPillField(
                            label = "Open Review Date",
                            dateIso = reviewDate,
                            onDateSelected = { picked ->
                                val shifted = ScoreEngine.nextOpenPracticeDate(picked)
                                if (shifted != picked) {
                                    onToast("Protected Wed/Thu/Fri/Sun day — shifted to $shifted")
                                }
                                reviewDate = shifted
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                reqDefs.forEach { req ->
                    val isDone = req.id in checkedIds
                    TonalListTile(
                        onClick = {
                            checkedIds = if (isDone) checkedIds - req.id else checkedIds + req.id
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                checked = isDone,
                                onCheckedChange = { on ->
                                    checkedIds = if (on) checkedIds + req.id else checkedIds - req.id
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${req.code} — ${req.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = req.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                ModernTextField(
                    value = counselorNotes,
                    onValueChange = { counselorNotes = it },
                    label = "Counselor Review Notes (Sportsmanship, Effort & Next Steps)",
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ExpressivePrimaryButton(
                        text = "Save Workbook",
                        icon = Icons.Rounded.CheckCircle,
                        enabled = scoutName.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val id = activeRecordId.ifBlank { "mb_${System.currentTimeMillis()}" }
                            activeRecordId = id
                            onSaveMeritRecord(
                                MeritBadgeWorkbookRecord(
                                    id = id,
                                    scoutName = scoutName.trim(),
                                    unitLabel = unitLabel.trim().ifBlank { "Frontier District" },
                                    badgeType = badgeType,
                                    completedReqIds = checkedIds,
                                    counselorName = counselorName.trim().ifBlank { "Chad Geist" },
                                    counselorNotes = counselorNotes.trim(),
                                    updatedDate = ScoreEngine.nextOpenPracticeDate(reviewDate),
                                )
                            )
                        },
                    )
                    ExpressivePrimaryButton(
                        text = "Export .PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val rec = MeritBadgeWorkbookRecord(
                                id = activeRecordId.ifBlank { "mb_pdf" },
                                scoutName = scoutName.trim().ifBlank { "Scout" },
                                unitLabel = unitLabel.trim().ifBlank { "Frontier District" },
                                badgeType = badgeType,
                                completedReqIds = checkedIds,
                                counselorName = counselorName.trim().ifBlank { "Chad Geist" },
                                counselorNotes = counselorNotes.trim(),
                                updatedDate = ScoreEngine.nextOpenPracticeDate(reviewDate),
                            )
                            if (scoutName.isNotBlank()) {
                                onSaveMeritRecord(rec)
                            }
                            MeritBadgeWorkbookExporter.generateAndShareWorkbookPdf(
                                context = context,
                                record = rec,
                                skillLogs = progressLogs,
                            ).onFailure { onToast("PDF export error: ${it.message}") }
                        },
                    )
                }

                if (activeRecordId.isNotBlank()) {
                    SmallActionPill(
                        text = "Delete Selected Workbook",
                        icon = Icons.Rounded.Delete,
                        containerColor = OutCrimson.copy(alpha = 0.18f),
                        contentColor = OutCrimson,
                        onClick = {
                            onDeleteMeritRecord(activeRecordId)
                            activeRecordId = ""
                            scoutName = ""
                            checkedIds = emptySet()
                        },
                    )
                }
            }

            "code" -> {
                ExpressiveHeroCard(useMacroBaseballPhoto = true) {
                    StatusCapsule(
                        text = "CHARACTER • HUSTLE • SPORTSMANSHIP",
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Play Hard, Play Clean, Leave the Dugout Better",
                        style = MaterialTheme.typography.titleLarge,
                        color = androidx.compose.ui.graphics.Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Pre-game team huddle points grounded in the Scout Oath & Scout Law.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Turf100,
                    )
                }

                SCOUT_LAW_DIAMOND_POINTS.forEach { (pillar, note) ->
                    TonalListTile {
                        Text(pillar, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                ExpressivePrimaryButton(
                    text = "Share Pre-Game Team Huddle Card",
                    icon = Icons.Rounded.Share,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val text = buildString {
                            appendLine("⚾ TEAM DIAMOND CODE & HUDDLE CHECKLIST")
                            SCOUT_LAW_DIAMOND_POINTS.forEach { (p, n) ->
                                appendLine("• $p: $n")
                            }
                        }.trim()
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(send, "Share Team Huddle Code"))
                    },
                )
            }

            "flashcards" -> {
                var revealedIds by remember { mutableStateOf(emptySet<String>()) }
                Text(
                    text = "Tap any situational card to reveal the coaching answer:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                YOUTH_TEACHING_FLASHCARDS.forEach { fc ->
                    val open = fc.id in revealedIds
                    TonalListTile(
                        onClick = {
                            revealedIds = if (open) revealedIds - fc.id else revealedIds + fc.id
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusCapsule(
                                text = fc.badge,
                                containerColor = if (open) BallEmerald else Gold400,
                                contentColor = Turf950,
                            )
                            Text(
                                text = if (open) "Hide Answer ▲" else "Reveal Answer ▾",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(fc.question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        if (open) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = fc.coachingAnswer,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            else -> {
                val categories = listOf(
                    "Home→1B Split",
                    "1B→3B Split",
                    "Home→Home 4-Base",
                    "60-Yd Dash",
                    "Throwing Accuracy",
                    "Fielding Clean Reps",
                    "Conditioning / Push-Ups",
                )
                var athleteName by remember { mutableStateOf("") }
                var category by remember { mutableStateOf(categories.first()) }
                var baseDate by remember { mutableStateOf(ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())) }
                var baseVal by remember { mutableStateOf("") }
                var latestDate by remember { mutableStateOf(ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())) }
                var latestVal by remember { mutableStateOf("") }
                var goalNote by remember { mutableStateOf("") }

                TonalListTile {
                    Text(
                        text = "Log Real Baseline → Current Skill Progress (Open Days Only)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )

                    ModernTextField(
                        value = athleteName,
                        onValueChange = { athleteName = it },
                        label = "Player / Scout Name",
                        modifier = Modifier.fillMaxWidth(),
                    )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatePickerPillField(
                            label = "Baseline Date",
                            dateIso = baseDate,
                            onDateSelected = { baseDate = ScoreEngine.nextOpenPracticeDate(it) },
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = baseVal,
                            onValueChange = { baseVal = it },
                            label = "Baseline (e.g. 5.10s)",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatePickerPillField(
                            label = "Check-In Date",
                            dateIso = latestDate,
                            onDateSelected = { latestDate = ScoreEngine.nextOpenPracticeDate(it) },
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = latestVal,
                            onValueChange = { latestVal = it },
                            label = "Current (e.g. 4.82s)",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    ModernTextField(
                        value = goalNote,
                        onValueChange = { goalNote = it },
                        label = "Personal Goal / Notes (Optional)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExpressivePrimaryButton(
                        text = "Save Real Progress Entry",
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (athleteName.isBlank() || baseVal.isBlank()) {
                                onToast("Enter athlete name and real baseline measurement")
                                return@ExpressivePrimaryButton
                            }
                            onSaveProgress(
                                YouthSkillProgressEntry(
                                    id = "sk_${System.currentTimeMillis()}",
                                    athleteName = athleteName.trim(),
                                    skillCategory = category,
                                    baselineDate = ScoreEngine.nextOpenPracticeDate(baseDate),
                                    baselineValue = baseVal.trim(),
                                    latestDate = ScoreEngine.nextOpenPracticeDate(latestDate),
                                    latestValue = latestVal.trim().ifBlank { baseVal.trim() },
                                    goalNote = goalNote.trim(),
                                )
                            )
                            athleteName = ""
                            baseVal = ""
                            latestVal = ""
                            goalNote = ""
                        },
                    )
                }

                if (progressLogs.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = "0 skill entries logged yet — record an athlete's real Day-1 baseline above (or from Speed Lab) to track improvement over the season.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    progressLogs.forEach { entry ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${entry.athleteName} • ${entry.skillCategory}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "Baseline (${entry.baselineDate}): ${entry.baselineValue}  →  Current (${entry.latestDate}): ${entry.latestValue}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (entry.goalNote.isNotBlank()) {
                                        Text(
                                            text = entry.goalNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteProgress(entry.id) },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = OutCrimson, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
