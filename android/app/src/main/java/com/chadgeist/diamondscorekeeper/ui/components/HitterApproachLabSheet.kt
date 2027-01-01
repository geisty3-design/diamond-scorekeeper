package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chadgeist.diamondscorekeeper.domain.CageHittingSessionLog
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.HitterCoachingCardExporter

/**
 * v27.2.0 Phase II Wave 2: Hitter Approach, Granular QAB, Count-Leverage Splits,
 * Batted-Ball Trajectory (GB / LD / FB / Pop-Up % for Hitter & Pitcher),
 * 9-Zone + Chase Scorebook Damage Grid & 1-Page Mid-Season Coaching Card (.PDF).
 */
@Composable
fun HitterApproachLabSheet(
    teams: List<TeamModel>,
    allGames: List<GameModel>,
    cageLogs: List<CageHittingSessionLog>,
    initialTeamId: String = "",
    initialPlayerId: String = "",
    onOpen9ZoneCageScorer: () -> Unit = {},
    onToast: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var selectedTeamId by remember(teams, initialTeamId) {
        mutableStateOf(
            teams.find { it.id == initialTeamId }?.id
                ?: teams.firstOrNull { it.mlbId == 0 && it.players.isNotEmpty() }?.id
                ?: teams.firstOrNull { it.players.isNotEmpty() }?.id
                ?: teams.firstOrNull()?.id
                ?: ""
        )
    }
    val activeTeam = teams.find { it.id == selectedTeamId }

    var selectedPlayerId by remember(activeTeam, initialPlayerId) {
        mutableStateOf(
            activeTeam?.players?.find { it.id == initialPlayerId }?.id
                ?: activeTeam?.players?.firstOrNull()?.id
                ?: ""
        )
    }
    val activePlayer = activeTeam?.players?.find { it.id == selectedPlayerId }

    var zoneGridMode by remember { mutableStateOf("slg") } // "slg" | "contact" | "cage"
    var trajectoryAsPitcher by remember { mutableStateOf(false) }
    var coachNote by remember(selectedPlayerId) { mutableStateOf("") }

    ProBottomSheet(
        title = "Hitter Approach & 9-Zone Lab",
        subtitle = "Granular QAB Wins • Count-Leverage Splits • 9-Zone Damage • 1-Page Coaching .PDF",
        onDismiss = onDismiss,
    ) {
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

        if (activeTeam == null || activeTeam.players.isEmpty() || activePlayer == null) {
            TonalListTile {
                Text(
                    text = "Add players to a club roster to unlock Hitter Approach Lab, 9-Zone Damage Grids, and 1-Page Coaching .PDF cards.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            return@ProBottomSheet
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            activeTeam.players.forEach { pl ->
                FilterChip(
                    selected = pl.id == selectedPlayerId,
                    onClick = { selectedPlayerId = pl.id },
                    label = { Text("#${pl.number} ${pl.name.substringAfterLast(' ')}") },
                )
            }
        }

        val report = remember(activePlayer, activeTeam, allGames, cageLogs) {
            ScoreEngine.buildHitterApproachLabReport(activePlayer, activeTeam, allGames, cageLogs)
        }
        val pitcherTrajectory = remember(activePlayer, allGames) {
            ScoreEngine.computeBattedBallTrajectoryProfile(
                playerId = activePlayer.id,
                playerName = activePlayer.name,
                batsHand = activePlayer.throwsHand,
                asPitcher = true,
                allGames = allGames,
            )
        }
        val qab = report.qab
        val qabPctInt = if (qab.totalPa > 0) (qab.totalQab * 100) / qab.totalPa else 0
        val ldPctInt = if (report.trajectory.ballsInPlay > 0) {
            (report.trajectory.lineDrives * 100) / report.trajectory.ballsInPlay
        } else 0

        // 1. Hero Header with Portrait, QAB Ring, LD% Ring & Plate Discipline Pills
        ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerPortraitAvatar(
                    playerId = activePlayer.id,
                    number = activePlayer.number,
                    teamColorHex = activeTeam.colorHex,
                    photoUri = activePlayer.photoUri,
                    size = 64.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    StatusCapsule(
                        text = "${activeTeam.shortName} • B/T ${activePlayer.bats}/${activePlayer.throwsHand}",
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "#${activePlayer.number} ${activePlayer.name}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Z-Swing: ${report.inZoneSwingPctText} (${report.totalInZoneSwings}/${report.totalInZonePitches})  •  Chase: ${report.chasePctText} (${report.totalChaseSwings}/${report.totalOutOfZonePitches})",
                        style = MaterialTheme.typography.labelSmall,
                        color = Turf100,
                    )
                }
                RadialStatGauge(
                    valuePct = qabPctInt,
                    label = "QAB %",
                    centerText = qab.qabPctText,
                    accentColor = Gold400,
                    size = 66.dp,
                )
                RadialStatGauge(
                    valuePct = ldPctInt,
                    label = "LD %",
                    centerText = report.trajectory.ldPctText,
                    accentColor = BallEmerald,
                    size = 66.dp,
                )
            }
        }

        // 2. Granular Quality At-Bat (QAB) Reason Breakdown
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "1. Granular Quality At-Bat (QAB) Breakdown",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                StatusCapsule(
                    text = "${qab.totalQab} / ${qab.totalPa} PA (${qab.qabPctText})",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
            }
            val qabTiles = listOf(
                "Hard Contact" to qab.hardContactCount,
                "6+ Pitch Battles" to qab.sixPlusPitchBattles,
                "Runner Advanced" to qab.runnerAdvancedOuts,
                "BB / HBP" to qab.walksAndHbp,
                "2-Out RBI" to qab.twoOutRbiPlays,
                "SAC / SF" to qab.sacBuntsAndFlies,
            )
            qabTiles.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { (lbl, cnt) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(vertical = 8.dp, horizontal = 8.dp),
                        ) {
                            Column {
                                Text(
                                    text = "$cnt",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (cnt > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = qab.encouragingSummaryNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 3. Count-Leverage Batting Splits
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Text(
                text = "2. Count-Leverage Batting Splits",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Count Bucket", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.6f), fontWeight = FontWeight.Bold)
                Text("PA", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp), fontWeight = FontWeight.Bold)
                Text("H", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(24.dp), fontWeight = FontWeight.Bold)
                Text("AVG", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(42.dp), fontWeight = FontWeight.Bold)
                Text("OBP", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(42.dp), fontWeight = FontWeight.Bold)
                Text("SLG", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(42.dp), fontWeight = FontWeight.Bold)
                Text("K%", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(38.dp), fontWeight = FontWeight.Bold)
            }
            HorizontalDivider()
            report.countSplits.forEach { sp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(sp.bucketLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.6f), fontWeight = FontWeight.SemiBold)
                    Text("${sp.pa}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp))
                    Text("${sp.hits}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(24.dp))
                    Text(sp.avgText, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(42.dp), fontWeight = FontWeight.Bold)
                    Text(sp.obpText, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(42.dp))
                    Text(sp.slgText, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(42.dp), fontWeight = FontWeight.Bold)
                    Text(sp.kPctText, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(38.dp))
                }
            }
        }

        // 4. Batted-Ball Trajectory (GB / LD / FB / Pop-Up %) — Hitter vs Pitcher Toggle
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "3. GB / LD / FB / Pop-Up % Trajectory",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !trajectoryAsPitcher,
                        onClick = { trajectoryAsPitcher = false },
                        label = { Text("As Hitter") },
                    )
                    FilterChip(
                        selected = trajectoryAsPitcher,
                        onClick = { trajectoryAsPitcher = true },
                        label = { Text("As Pitcher") },
                    )
                }
            }
            val activeTraj = if (trajectoryAsPitcher) pitcherTrajectory else report.trajectory
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "LD %" to "${activeTraj.ldPctText} (${activeTraj.lineDrives})",
                    "GB %" to "${activeTraj.gbPctText} (${activeTraj.groundBalls})",
                    "FB %" to "${activeTraj.fbPctText} (${activeTraj.flyBalls})",
                    "POP %" to "${activeTraj.popUpPctText} (${activeTraj.popUps})",
                ).forEach { (lbl, value) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Text(
                text = "BIP: ${activeTraj.ballsInPlay}  •  GB/FB Ratio: ${activeTraj.gbFbRatioText}  •  Pull / Center / Oppo: ${activeTraj.pullPctText} / ${activeTraj.centerPctText} / ${activeTraj.oppoPctText}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = activeTraj.tendencyHeadline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 5. Local Scorebook 9-Zone + Chase-Zone Batter Damage Grid
        SegmentedPillRow(
            options = listOf(
                "slg" to "Zone SLG Damage",
                "contact" to "Zone Contact %",
                "cage" to "9-Zone Cage LD%",
            ),
            selected = zoneGridMode,
            onSelect = { zoneGridMode = it },
        )
        val selectedHeatmap = when (zoneGridMode) {
            "contact" -> report.contactZoneGrid
            "cage" -> report.cageZoneGrid
            else -> report.damageZoneGrid
        }
        SavantZoneHeatmapCard(heatmap = selectedHeatmap)

        if (zoneGridMode == "cage") {
            ExpressivePrimaryButton(
                text = "Open 9-Zone Tee & Front-Toss Cage Scorer",
                containerColor = BallEmerald,
                contentColor = Turf950,
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpen9ZoneCageScorer,
            )
        }

        // 6. Encouraging Open-Day Practice Focus Cues & 1-Page Coaching Card (.PDF)
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            val nextOpenDay = remember { ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso()) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "4. Positive Practice Cues & 1-Page Card",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                StatusCapsule(
                    text = "NEXT OPEN DAY: $nextOpenDay",
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                )
            }
            report.encouragingFocusCues.forEachIndexed { idx, cue ->
                Text(
                    text = "${idx + 1}. $cue",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            ModernTextField(
                value = coachNote,
                onValueChange = { coachNote = it },
                label = "Personal Coach Note on .PDF (optional — positive, grounded voice)",
                modifier = Modifier.fillMaxWidth(),
            )
            ExpressivePrimaryButton(
                text = "Export 1-Page Mid-Season Player Coaching Card (.PDF)",
                icon = Icons.Rounded.PictureAsPdf,
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    HitterCoachingCardExporter.generateAndSharePlayerCoachingCardPdf(
                        context = context,
                        player = activePlayer,
                        team = activeTeam,
                        allGames = allGames,
                        cageLogs = cageLogs,
                        customCoachNote = coachNote,
                    ).onFailure { err ->
                        onToast("Coaching PDF error: ${err.message}")
                    }
                },
            )
        }
    }
}
