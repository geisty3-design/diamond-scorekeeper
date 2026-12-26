package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.OpponentRematchScoutingCard
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import java.io.File
import java.io.FileOutputStream

/**
 * v19.0.0 (Wave 2): 1-Page Printable / `.PNG` Opponent Rematch Scouting Tendency Card Sheet.
 * Built 100% from real prior games vs. the selected club (`"—"` on un-faced hitters).
 */
@Composable
fun OpponentScoutingCardSheet(
    teams: List<TeamModel>,
    allGames: List<GameModel>,
    favoriteMlbIds: Set<Int> = emptySet(),
    initialTeamId: String = "",
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val orgSections = remember(teams, favoriteMlbIds) {
        ScoreEngine.groupTeamsByOrganization(teams, favoriteMlbIds)
    }
    val initialOrgKey = remember(orgSections, initialTeamId) {
        orgSections.firstOrNull { sec -> sec.teams.any { it.id == initialTeamId } }?.orgKey
            ?: orgSections.firstOrNull()?.orgKey.orEmpty()
    }
    var selectedOrgKey by remember(initialOrgKey) { mutableStateOf(initialOrgKey) }
    val activeOrg = orgSections.find { it.orgKey == selectedOrgKey } ?: orgSections.firstOrNull()
    var selectedTeamId by remember(activeOrg, initialTeamId) {
        mutableStateOf(
            activeOrg?.teams?.find { it.id == initialTeamId }?.id
                ?: activeOrg?.teams?.firstOrNull()?.id
                ?: teams.firstOrNull()?.id.orEmpty()
        )
    }
    val selectedTeam = teams.find { it.id == selectedTeamId } ?: teams.firstOrNull()

    val card = remember(selectedTeam, allGames) {
        selectedTeam?.let { ScoreEngine.buildOpponentRematchScoutingCard(it, allGames) }
    }

    ProBottomSheet(
        title = "1-Page Opponent Rematch Scout Card",
        subtitle = "100% Real Prior Matchups • Spray Bias, 0-0 Ambush, 2-Strike Whiff% & Steal Green-Light",
        onDismiss = onDismiss,
    ) {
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

        if (card == null) {
            TonalListTile {
                Text("Select a club above to generate its dugout scouting card.")
            }
        } else {
            ExpressiveHeroCard(useMacroBaseballPhoto = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TeamCrestBadge(card.shortName, card.colorHex, size = 40.dp)
                        Column {
                            Text(card.teamName, style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "${card.priorGamesAnalysed} Prior ${if (card.priorGamesAnalysed == 1) "Game" else "Games"} • ${card.totalTrackedPa} Real Tracked PAs",
                                style = MaterialTheme.typography.labelSmall,
                                color = Turf100,
                            )
                        }
                    }
                    StatusCapsule(
                        text = if (card.priorGamesAnalysed > 0) "REAL DATA" else "0 PRIOR GP",
                        containerColor = if (card.priorGamesAnalysed > 0) BallEmerald else Gold400,
                        contentColor = Turf950,
                    )
                }
            }

            // Horizontally scrollable Dugout Wall Tendency Table
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    ScoutRowHeader()
                    card.rows.forEach { r ->
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "#${r.number} ${r.name} (${r.bats})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(142.dp),
                            )
                            ScoutCell("${r.pa}", 36.dp)
                            ScoutCell(r.avgText, 46.dp)
                            ScoutCell(r.sprayDirectionLabel, 94.dp)
                            ScoutCell(r.firstPitchSwingPctText, 52.dp)
                            ScoutCell(r.twoStrikeWhiffPctText, 52.dp)
                            ScoutCell(r.stealGreenLightText, 62.dp)
                            Text(
                                text = r.dugoutPlanNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (r.pa > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (r.pa > 0) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(185.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePrimaryButton(
                    text = "Share Dugout Wall Card (.PNG)",
                    icon = Icons.Rounded.Image,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        OpponentScoutingPngExporter.shareScoutingCardPng(context, card)
                            .onFailure { onToast("PNG export error: ${it.message}") }
                    },
                )
                SmallActionPill(
                    text = "Text",
                    icon = Icons.Rounded.Share,
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    onClick = {
                        val txt = OpponentScoutingPngExporter.buildPlainTextSheet(card)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Dugout Scouting Card: ${card.teamName}")
                            putExtra(Intent.EXTRA_TEXT, txt)
                        }
                        context.startActivity(Intent.createChooser(send, "Share Dugout Scouting Sheet"))
                    },
                )
            }
        }
    }
}

@Composable
private fun ScoutRowHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("BATTER", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(142.dp))
        ScoutCell("PA", 36.dp, header = true)
        ScoutCell("AVG", 46.dp, header = true)
        ScoutCell("SPRAY", 94.dp, header = true)
        ScoutCell("0-0%", 52.dp, header = true)
        ScoutCell("2K K%", 52.dp, header = true)
        ScoutCell("STEAL", 62.dp, header = true)
        Text("DUGOUT PLAN", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(185.dp))
    }
}

@Composable
private fun ScoutCell(text: String, width: androidx.compose.ui.unit.Dp, header: Boolean = false) {
    Text(
        text = text,
        style = if (header) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
        fontWeight = if (header) FontWeight.ExtraBold else FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier.width(width),
    )
}

object OpponentScoutingPngExporter {

    fun buildPlainTextSheet(card: OpponentRematchScoutingCard): String = buildString {
        appendLine("📋 DUGOUT REMATCH SCOUTING CARD — ${card.teamName.uppercase()} (${card.priorGamesAnalysed} GP • ${card.totalTrackedPa} PA)")
        card.rows.forEach { r ->
            if (r.pa == 0) {
                appendLine("• #${r.number} ${r.name} (${r.bats}): No prior at-bats recorded")
            } else {
                appendLine("• #${r.number} ${r.name} (${r.bats}): ${r.avgText} (${r.hits}/${r.ab}) | Spray: ${r.sprayDirectionLabel} | 0-0 Swing: ${r.firstPitchSwingPctText} | 2K Whiff: ${r.twoStrikeWhiffPctText} | SB: ${r.stealGreenLightText} -> ${r.dugoutPlanNote}")
            }
        }
    }.trim()

    fun shareScoutingCardPng(
        context: Context,
        card: OpponentRematchScoutingCard,
    ): Result<File> = runCatching {
        val visibleRows = card.rows.take(15)
        val width = 1140
        val height = (220 + visibleRows.size * 50 + 50).coerceAtLeast(480)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)

        c.drawColor(android.graphics.Color.rgb(7, 22, 16))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val gold = android.graphics.Color.rgb(243, 190, 88)
        val mint = android.graphics.Color.rgb(205, 238, 220)

        paint.color = android.graphics.Color.rgb(18, 46, 34)
        c.drawRoundRect(RectF(24f, 22f, width - 24f, 138f), 22f, 22f, paint)

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 18f
            color = gold
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 30f
            color = android.graphics.Color.WHITE
        }
        val colHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 17f
            color = gold
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 17.5f
            color = android.graphics.Color.WHITE
        }
        val planPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 16.5f
            color = mint
        }

        c.drawText("DIAMOND SCOREKEEPER  •  1-PAGE DUGOUT REMATCH SCOUTING SHEET", 46f, 58f, eyebrowPaint)
        c.drawText("${card.teamName} (${card.shortName})  —  ${card.priorGamesAnalysed} Real Prior GP • ${card.totalTrackedPa} PA", 46f, 98f, titlePaint)

        val yHdr = 180f
        c.drawText("BATTER", 38f, yHdr, colHeaderPaint)
        c.drawText("PA", 285f, yHdr, colHeaderPaint)
        c.drawText("AVG", 345f, yHdr, colHeaderPaint)
        c.drawText("SPRAY", 430f, yHdr, colHeaderPaint)
        c.drawText("0-0%", 590f, yHdr, colHeaderPaint)
        c.drawText("2K K%", 675f, yHdr, colHeaderPaint)
        c.drawText("STEAL", 765f, yHdr, colHeaderPaint)
        c.drawText("DUGOUT PLAN", 865f, yHdr, colHeaderPaint)

        var y = 224f
        visibleRows.forEachIndexed { idx, r ->
            if (idx % 2 == 0) {
                paint.color = android.graphics.Color.argb(38, 255, 255, 255)
                c.drawRoundRect(RectF(28f, y - 30f, width - 28f, y + 12f), 10f, 10f, paint)
            }
            c.drawText("#${r.number} ${r.name} (${r.bats})".take(23), 38f, y, rowPaint)
            c.drawText("${r.pa}", 285f, y, rowPaint)
            c.drawText(r.avgText, 345f, y, rowPaint)
            c.drawText(r.sprayDirectionLabel.take(15), 430f, y, rowPaint)
            c.drawText(r.firstPitchSwingPctText, 590f, y, rowPaint)
            c.drawText(r.twoStrikeWhiffPctText, 675f, y, rowPaint)
            c.drawText(r.stealGreenLightText, 765f, y, rowPaint)
            c.drawText(r.dugoutPlanNote.take(28), 865f, y, planPaint)
            y += 50f
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Dugout_Scout_${card.shortName.replace(Regex("[^A-Za-z0-9]"), "")}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share Dugout Wall Scouting Card (.PNG)"))
    }
}
