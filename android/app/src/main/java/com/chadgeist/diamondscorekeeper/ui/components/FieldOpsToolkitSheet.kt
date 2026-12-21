package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Context
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.FieldOpsReference
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.ClayDirt
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

private const val GEAR_PREFS = "diamond_field_ops_prefs"

/**
 * v12.0.0: 100% Offline Field Ops & Umpire Toolkit Sheet:
 * 1) Side-by-Side Offline Rulebook & Dispute Solver (MLB vs Little League vs USSSA vs NFHS vs Fastpitch)
 * 2) Bat-Stamp Legality Checker (USABat vs USSSA 1.15 vs BBCOR -3 vs Wood vs Fastpitch)
 * 3) Interactive Cut-Off & Relay Teaching Whiteboard (with live coach chalk drawing!)
 * 4) Coach's Bucket & Medical First-Aid Bag Checklist
 */
@Composable
fun FieldOpsToolkitSheet(
    initialTab: String = "rules", // "rules" | "bats" | "whiteboard" | "bag"
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableStateOf(initialTab) }

    ProBottomSheet(
        title = "Field Ops & Umpire Toolkit",
        subtitle = "100% Offline Rulebook, Bat Legality, Cut-Off Whiteboard & First-Aid Bag",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "rules" to "Rules",
                "bats" to "Bat Check",
                "whiteboard" to "Relays",
                "bag" to "Gear/Med",
            ),
            selected = tab,
            onSelect = { tab = it },
        )

        when (tab) {
            "rules" -> OfflineRulebookTab()
            "bats" -> BatLegalityCheckerTab()
            "whiteboard" -> RelayCutWhiteboardTab()
            "bag" -> CoachGearAndMedBagTab()
        }
    }
}

@Composable
private fun OfflineRulebookTab() {
    var query by remember { mutableStateOf("") }
    var codeFilter by remember { mutableStateOf("ALL") } // "ALL" | "MLB" | "LL" | "USSSA" | "NFHS" | "FP"
    var expandedId by remember { mutableStateOf(FieldOpsReference.RULE_TOPICS.first().id) }

    ModernTextField(
        value = query,
        onValueChange = { query = it },
        label = "Search dispute (e.g., infield fly, balk, catcher, 3rd strike, obstruction)",
        modifier = Modifier.fillMaxWidth(),
    )

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            "ALL" to "Compare All",
            "LL" to "Little League",
            "USSSA" to "USSSA Travel",
            "NFHS" to "NFHS HS",
            "MLB" to "MLB / OBR",
            "FP" to "Fastpitch",
        ).forEach { (code, lbl) ->
            FilterChip(
                selected = codeFilter == code,
                onClick = { codeFilter = code },
                label = { Text(lbl) },
            )
        }
    }

    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) FieldOpsReference.RULE_TOPICS
        else FieldOpsReference.RULE_TOPICS.filter { t ->
            t.title.lowercase().contains(q) ||
                t.category.lowercase().contains(q) ||
                t.situationSummary.lowercase().contains(q) ||
                t.mlbRuling.lowercase().contains(q) ||
                t.littleLeagueRuling.lowercase().contains(q) ||
                t.nfhsHighSchoolRuling.lowercase().contains(q)
        }
    }

    filtered.forEach { topic ->
        val open = expandedId == topic.id || filtered.size == 1
        TonalListTile(onClick = { expandedId = if (expandedId == topic.id) "" else topic.id }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                StatusCapsule(
                    text = topic.category,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = topic.situationSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (open) {
                Spacer(Modifier.height(6.dp))
                val rows = buildList {
                    if (codeFilter in listOf("ALL", "LL")) add("LITTLE LEAGUE" to topic.littleLeagueRuling)
                    if (codeFilter in listOf("ALL", "USSSA")) add("USSSA TRAVEL" to topic.usssaTravelRuling)
                    if (codeFilter in listOf("ALL", "NFHS")) add("NFHS HIGH SCHOOL" to topic.nfhsHighSchoolRuling)
                    if (codeFilter in listOf("ALL", "MLB")) add("MLB / MiLB (OBR)" to topic.mlbRuling)
                    if (codeFilter in listOf("ALL", "FP")) add("FASTPITCH" to topic.fastpitchRuling)
                }
                rows.forEach { (badge, text) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(text = text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun BatLegalityCheckerTab() {
    var league by remember { mutableStateOf("LL_MAJORS") }
    var stamp by remember { mutableStateOf("USABAT") }
    var drop by remember { mutableIntStateOf(-10) }

    val res = remember(league, stamp, drop) {
        FieldOpsReference.checkBatLegality(league, stamp, drop)
    }

    Text("1. League / Tournament Ruleset", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            "LL_MAJORS" to "Little League (46/60)",
            "LL_5070_JR" to "LL 50/70 & Junior",
            "USSSA" to "USSSA Travel",
            "NFHS_HS" to "NFHS High School",
            "FASTPITCH" to "Fastpitch Softball",
        ).forEach { (code, lbl) ->
            FilterChip(selected = league == code, onClick = { league = code }, label = { Text(lbl) })
        }
    }

    Text("2. Barrel Certification Stamp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            "USABAT" to "USA Baseball (USABat)",
            "USSSA_115" to "USSSA 1.15 BPF",
            "BBCOR" to "BBCOR .50",
            "WOOD" to "1-Piece Wood",
            "FP_120" to "Fastpitch 1.20 / ASA",
        ).forEach { (code, lbl) ->
            FilterChip(selected = stamp == code, onClick = { stamp = code }, label = { Text(lbl) })
        }
    }

    Text("3. Length-to-Weight Drop", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(-12, -10, -8, -5, -3).forEach { d ->
            FilterChip(selected = drop == d, onClick = { drop = d }, label = { Text("$d") })
        }
    }

    ExpressiveHeroCard {
        StatusCapsule(
            text = if (res.isLegal) "APPROVED FOR GAME PLAY" else "DO NOT STEP INTO BOX",
            containerColor = if (res.isLegal) BallEmerald else OutCrimson,
            contentColor = if (res.isLegal) Turf950 else Color.White,
        )
        Text(
            text = res.headline,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = res.explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = Turf100,
        )
        if (res.penaltyIfIllegal.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = res.penaltyIfIllegal,
                style = MaterialTheme.typography.labelMedium,
                color = Gold400,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun RelayCutWhiteboardTab() {
    var scenarioIdx by remember { mutableIntStateOf(0) }
    val scenario = FieldOpsReference.RELAY_SCENARIOS[scenarioIdx]
    val chalkPaths = remember { mutableStateListOf<List<Offset>>() }
    val activeChalk = remember { mutableStateListOf<Offset>() }

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FieldOpsReference.RELAY_SCENARIOS.forEachIndexed { idx, sc ->
            FilterChip(
                selected = scenarioIdx == idx,
                onClick = {
                    scenarioIdx = idx
                    chalkPaths.clear()
                },
                label = { Text(sc.title) },
            )
        }
    }

    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = scenario.coachingCue,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            if (chalkPaths.isNotEmpty()) {
                SmallActionPill(
                    text = "Erase Chalk",
                    icon = Icons.Rounded.Delete,
                    onClick = { chalkPaths.clear() },
                )
            }
        }

        val posTextPaint = remember {
            AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(7, 22, 16)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 24f
                textAlign = AndroidPaint.Align.CENTER
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Turf900),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(scenario.id) {
                        detectDragGestures(
                            onDragStart = { pt ->
                                activeChalk.clear()
                                activeChalk.add(Offset(pt.x / size.width, pt.y / size.height))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activeChalk.add(Offset(change.position.x / size.width, change.position.y / size.height))
                            },
                            onDragEnd = {
                                if (activeChalk.size > 1) chalkPaths.add(activeChalk.toList())
                                activeChalk.clear()
                            },
                        )
                    },
            ) {
                val w = size.width
                val h = size.height
                val home = Offset(w * 0.50f, h * 0.86f)
                val first = Offset(w * 0.70f, h * 0.58f)
                val second = Offset(w * 0.50f, h * 0.36f)
                val third = Offset(w * 0.30f, h * 0.58f)

                // Outfield fence arc + foul lines
                drawLine(Color.White.copy(alpha = 0.45f), home, Offset(w * 0.05f, h * 0.24f), strokeWidth = 2.5f)
                drawLine(Color.White.copy(alpha = 0.45f), home, Offset(w * 0.95f, h * 0.24f), strokeWidth = 2.5f)

                val infield = Path().apply {
                    moveTo(home.x, home.y)
                    lineTo(first.x, first.y)
                    lineTo(second.x, second.y)
                    lineTo(third.x, third.y)
                    close()
                }
                drawPath(infield, ClayDirt.copy(alpha = 0.55f))
                drawPath(infield, Color.White.copy(alpha = 0.6f), style = Stroke(width = 2f))

                // Throw vector dotted relay chain
                val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                for (i in 1 until scenario.throwChain.size) {
                    val a = Offset(scenario.throwChain[i - 1].x * w, scenario.throwChain[i - 1].y * h)
                    val b = Offset(scenario.throwChain[i].x * w, scenario.throwChain[i].y * h)
                    drawLine(Gold400, a, b, strokeWidth = 5f, pathEffect = dash)
                }

                // Baseball location marker
                val ball = Offset(scenario.ballPos.x * w, scenario.ballPos.y * h)
                drawCircle(OutCrimson, radius = 12f, center = ball)
                drawCircle(Color.White, radius = 8f, center = ball)

                // 9 Fielders in situation positions
                scenario.defenderPositions.forEach { (posCode, pair) ->
                    val pt = Offset(pair.first.x * w, pair.first.y * h)
                    val isRelay = pair.second.contains("CUT", ignoreCase = true) || pair.second.contains("RELAY", ignoreCase = true)
                    drawCircle(Color.White, radius = 21f, center = pt)
                    drawCircle(if (isRelay) Gold400 else BallEmerald, radius = 18.5f, center = pt)
                    drawContext.canvas.nativeCanvas.drawText(posCode, pt.x, pt.y + 8f, posTextPaint)
                }

                // Freehand coach chalk lines
                (chalkPaths + listOf(activeChalk)).forEach { pts ->
                    if (pts.size > 1) {
                        val p = Path().apply {
                            moveTo(pts.first().x * w, pts.first().y * h)
                            pts.drop(1).forEach { lineTo(it.x * w, it.y * h) }
                        }
                        drawPath(p, Color.Cyan, style = Stroke(width = 5.5f, cap = StrokeCap.Round))
                    }
                }
            }
        }

        Text(
            text = "Draw on the field with your finger to sketch custom shifts or rundown lanes.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        scenario.defenderPositions.entries.forEach { (pos, pair) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = pos,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.width(30.dp),
                )
                Text(text = pair.second, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CoachGearAndMedBagTab() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(GEAR_PREFS, Context.MODE_PRIVATE) }
    var checkedSet by remember {
        mutableStateOf(prefs.getStringSet("checked_ids", emptySet())?.toSet() ?: emptySet())
    }
    var customRaw by remember {
        mutableStateOf(prefs.getString("custom_items", "").orEmpty())
    }
    var newItemInput by remember { mutableStateOf("") }

    val customItems = remember(customRaw) {
        customRaw.lines().map { it.trim() }.filter { it.isNotBlank() }.mapIndexed { idx, txt ->
            "custom_$idx" to txt
        }
    }
    val allItems = FieldOpsReference.DEFAULT_COACH_GEAR_CHECKLIST + customItems

    fun saveChecked(next: Set<String>) {
        checkedSet = next
        prefs.edit().putStringSet("checked_ids", next).apply()
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${checkedSet.count { id -> allItems.any { it.first == id } }} / ${allItems.size} Packed & Ready",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        SmallActionPill(
            text = "Reset for Next Game",
            icon = Icons.Rounded.Refresh,
            onClick = { saveChecked(emptySet()) },
        )
    }

    allItems.forEach { (id, label) ->
        val isChecked = id in checkedSet
        TonalListTile(
            onClick = {
                val next = if (isChecked) checkedSet - id else checkedSet + id
                saveChecked(next)
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = { on ->
                        saveChecked(if (on) checkedSet + id else checkedSet - id)
                    },
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isChecked) FontWeight.Normal else FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModernTextField(
            value = newItemInput,
            onValueChange = { newItemInput = it },
            label = "Add custom bag item",
            modifier = Modifier.weight(1f),
        )
        SmallActionPill(
            text = "Add",
            icon = Icons.Rounded.Add,
            containerColor = Gold400,
            contentColor = Turf950,
            enabled = newItemInput.isNotBlank(),
            onClick = {
                val clean = newItemInput.trim()
                if (clean.isNotBlank()) {
                    val updated = if (customRaw.isBlank()) clean else "$customRaw\n$clean"
                    customRaw = updated
                    prefs.edit().putString("custom_items", updated).apply()
                    newItemInput = ""
                }
            },
        )
    }
}
