package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.network.ProClubRosterStatusReport
import com.chadgeist.diamondscorekeeper.network.ProProbableMatchupPreview
import com.chadgeist.diamondscorekeeper.network.ProProbablePitcherCard
import com.chadgeist.diamondscorekeeper.network.ProRosterStatusPlayer
import com.chadgeist.diamondscorekeeper.network.ProStatcastBattedBallRow
import com.chadgeist.diamondscorekeeper.network.ProStatcastPitchArsenalRow
import com.chadgeist.diamondscorekeeper.network.ProWinProbLeverageSnapshot
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.ProSapphire
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf800
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor

/**
 * v20.0.0 Wave 3: Real-time situational Win-Expectancy Split Bar & High-Leverage (`LI`) Alert Pill.
 * Only renders when [snapshot.hasLiveWinProb] is true (never invents fake pre-game betting odds!).
 */
@Composable
fun ProWinProbLeverageStrip(
    snapshot: ProWinProbLeverageSnapshot,
    awayAbbr: String,
    homeAbbr: String,
    awayColorHex: String,
    homeColorHex: String,
    isDarkSurface: Boolean = false,
) {
    if (!snapshot.hasLiveWinProb) return
    val textCol = if (isDarkSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val subCol = if (isDarkSurface) Turf100 else MaterialTheme.colorScheme.onSurfaceVariant
    val awayCol = parseHexColor(awayColorHex, ProSapphire)
    val homeCol = parseHexColor(homeColorHex, BallEmerald)
    val awayFrac = (snapshot.awayWinProbPct.coerceIn(3, 97)) / 100f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$awayAbbr ${snapshot.awayWinProbPct}%",
                style = MaterialTheme.typography.labelSmall,
                color = textCol,
                fontWeight = FontWeight.ExtraBold,
            )
            if (snapshot.leverageBadge.isNotBlank()) {
                StatusCapsule(
                    text = snapshot.leverageBadge,
                    containerColor = if (snapshot.isHighLeverage) OutCrimson else Gold400,
                    contentColor = if (snapshot.isHighLeverage) Color.White else Turf950,
                )
            } else if (snapshot.leverageIndex > 0.0) {
                Text(
                    text = String.format("WIN EXPECTANCY • %.2fx LI", snapshot.leverageIndex),
                    style = MaterialTheme.typography.labelSmall,
                    color = subCol,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Text(
                    text = "WIN EXPECTANCY",
                    style = MaterialTheme.typography.labelSmall,
                    color = subCol,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "${snapshot.homeWinProbPct}% $homeAbbr",
                style = MaterialTheme.typography.labelSmall,
                color = textCol,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(homeCol.copy(alpha = 0.85f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(awayFrac)
                    .background(awayCol),
            )
        }
    }
}

/**
 * v20.0.0 Wave 3: Full Statcast Batted-Ball & Pitch Arsenal Physics Panel inside Pro Match Center.
 * Displays 100% official MLB live-feed physics (`EV`, `LA`, `Dist`, `Spin RPM`, `Extension`, `IVB`, `Whiff%`)
 * and renders honest `"—"` at minor-league parks without Hawk-Eye tracking.
 */
@Composable
fun ProStatcastPhysicsPanel(
    battedBalls: List<ProStatcastBattedBallRow>,
    pitchArsenals: List<ProStatcastPitchArsenalRow>,
    onTapPlayer: (Int) -> Unit,
) {
    var showAllBattedBalls by remember { mutableStateOf(false) }
    var expandArsenal by remember { mutableStateOf(true) }

    // 1. Statcast Batted-Ball Exit Velocity, Launch Angle & Projected Distance Table
    BentoCard(contentPadding = PaddingValues(14.dp)) {
        val barrelCount = battedBalls.count { it.isBarrel }
        val hardHitCount = battedBalls.count { it.exitVeloMph >= 95.0 }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusCapsule(
                    text = "STATCAST BATTED-BALL PHYSICS",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${battedBalls.size} Tracked Balls in Play",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "🔥 $barrelCount Barrels • ⚡ $hardHitCount Hard-Hit (95+ mph)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (battedBalls.size > 10) {
                SmallActionPill(
                    text = if (showAllBattedBalls) "Top 10" else "Show All (${battedBalls.size})",
                    onClick = { showAllBattedBalls = !showAllBattedBalls },
                )
            }
        }

        if (battedBalls.isEmpty()) {
            TonalListTile {
                Text(
                    text = "— No Statcast batted-ball radar telemetry reported by the official feed at this ballpark yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val visibleBalls = if (showAllBattedBalls) battedBalls else battedBalls.take(10)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("HITTER / PLAY", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf("EV", "LA", "DIST").forEach { col ->
                    Text(
                        text = col,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(56.dp),
                    )
                }
            }
            visibleBalls.forEach { bb ->
                TonalListTile(
                    onClick = if (bb.batterMlbId > 0) ({ onTapPlayer(bb.batterMlbId) }) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (bb.isBarrel) {
                                    StatusCapsule(text = "🔥 BARREL", containerColor = OutCrimson, contentColor = Color.White)
                                } else if (bb.exitVeloMph >= 95.0) {
                                    StatusCapsule(text = "95+ HARD", containerColor = Gold400, contentColor = Turf950)
                                }
                                Text(
                                    text = "${bb.batterName} (${bb.teamAbbr})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${bb.inningLabel} • ${bb.resultLabel} • ${bb.trajectory} (${bb.pitchType})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = bb.exitVeloText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (bb.exitVeloMph >= 100.0) BallEmerald else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(56.dp),
                        )
                        Text(
                            text = bb.launchAngleText,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(56.dp),
                        )
                        Text(
                            text = bb.distanceText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(56.dp),
                        )
                    }
                }
            }
        }
    }

    // 2. Collapsible Per-Pitcher Pitch Arsenal Physics (MPH, Spin RPM, Extension, IVB, Whiff%)
    BentoCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { expandArsenal = !expandArsenal },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusCapsule(
                    text = "PITCH ARSENAL SPIN & EXTENSION",
                    containerColor = ProSapphire,
                    contentColor = Color.White,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pitch Physics Breakdown (${pitchArsenals.size} Arsenals)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Icon(
                imageVector = if (expandArsenal) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = "Toggle Pitch Physics",
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        AnimatedVisibility(visible = expandArsenal) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pitchArsenals.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = "— No pitch-tracking radar telemetry reported by the official feed for this game.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val groupedByPitcher = pitchArsenals.groupBy { it.pitcherMlbId to "${it.pitcherName} (${it.teamAbbr})" }
                    groupedByPitcher.forEach { (key, rows) ->
                        val (pitId, headerTitle) = key
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable(enabled = pitId > 0) { onTapPlayer(pitId) },
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row {
                                            Text("PITCH", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(104.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            listOf("#", "AVG", "MAX", "SPIN", "EXT", "IVB", "WHIFF").forEach { h ->
                                                Text(
                                                    text = h,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.width(48.dp),
                                                )
                                            }
                                        }
                                        rows.forEach { r ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = r.pitchTypeName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.width(104.dp),
                                                )
                                                Text("${r.count}", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                                                Text(r.avgMphText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                                                Text(r.maxMphText, style = MaterialTheme.typography.labelMedium, color = Gold400, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                                                Text(r.avgSpinRpmText, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                                                Text(r.avgExtensionFtText, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                                                Text(r.ivbInchesText, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                                                Text(r.whiffPctText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = BallEmerald, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * v20.0.0 Wave 3: Active 26-Man / Active Roster, 40-Man Reserve, & Injured List (`10-Day` / `15-Day` / `60-Day IL`) Sheet.
 */
@Composable
fun ProClubRosterStatusSheet(
    report: ProClubRosterStatusReport,
    onTapPlayer: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember(report.mlbTeamId) {
        mutableStateOf(if (report.injuredListPlayers.isNotEmpty()) "active" else "active")
    }

    ProBottomSheet(
        title = "${report.teamName} (${report.levelCode})",
        subtitle = "Active: ${report.activePlayers.size} • Injured List: ${report.injuredListPlayers.size} • 40-Man/Reserve: ${report.fortyManReservePlayers.size}",
        onDismiss = onDismiss,
    ) {
        ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TeamCrestBadge(shortName = report.teamAbbr, colorHex = report.colorHex, size = 44.dp)
                    Column {
                        StatusCapsule(
                            text = if (report.levelCode == "MLB") "OFFICIAL 26-MAN / 40-MAN & IL" else "OFFICIAL ${report.levelCode} ROSTER & IL",
                            containerColor = Gold400,
                            contentColor = Turf950,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = report.teamName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                if (report.injuredListPlayers.isNotEmpty()) {
                    StatusCapsule(
                        text = "${report.injuredListPlayers.size} ON IL",
                        containerColor = OutCrimson,
                        contentColor = Color.White,
                    )
                }
            }
        }

        val tabs = buildList {
            add("active" to "Active (${report.activePlayers.size})")
            add("il" to "Injured List (${report.injuredListPlayers.size})")
            if (report.fortyManReservePlayers.isNotEmpty()) {
                add("reserve" to "40-Man / Minors (${report.fortyManReservePlayers.size})")
            }
        }
        SegmentedPillRow(
            options = tabs,
            selected = tab,
            onSelect = { tab = it },
        )

        val currentList: List<ProRosterStatusPlayer> = when (tab) {
            "il" -> report.injuredListPlayers
            "reserve" -> report.fortyManReservePlayers
            else -> report.activePlayers
        }

        if (currentList.isEmpty()) {
            TonalListTile {
                Text(
                    text = if (tab == "il") "Zero players currently on the Injured List for ${report.teamName}." else "No roster entries returned in this bucket.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            currentList.forEach { pl ->
                val badgeBg = when {
                    pl.statusBadge.contains("60-DAY") -> OutCrimson
                    pl.statusBadge.contains("IL") || pl.statusBadge.contains("INJURED") -> StrikeAmber
                    pl.bucket == "ACTIVE" -> BallEmerald
                    else -> MaterialTheme.colorScheme.secondaryContainer
                }
                val badgeFg = when {
                    pl.statusBadge.contains("60-DAY") -> Color.White
                    pl.bucket == "ACTIVE" || pl.statusBadge.contains("IL") -> Turf950
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }

                TonalListTile(onClick = { onTapPlayer(pl.mlbPersonId) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerPortraitAvatar(
                                playerId = "mlb_pl_${pl.mlbPersonId}",
                                number = pl.jerseyNumber,
                                teamColorHex = report.colorHex,
                                size = 44.dp,
                                cornerRadius = 13.dp,
                                showNumberPill = pl.jerseyNumber.isNotBlank(),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        if (pl.jerseyNumber.isNotBlank()) append("#${pl.jerseyNumber} ")
                                        append(pl.fullName)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${pl.pos} • B/T ${pl.batsThrows} • ${pl.statusDetail}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        StatusCapsule(
                            text = pl.statusBadge,
                            containerColor = badgeBg,
                            contentColor = badgeFg,
                        )
                    }
                }
            }
        }
    }
}

/**
 * v20.0.0 Wave 3: Probable Starting Pitcher Season Matchup & Recent 3-Start Game Log Preview Sheet.
 */
@Composable
fun ProProbableMatchupSheet(
    preview: ProProbableMatchupPreview,
    onTapPlayer: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ProBottomSheet(
        title = preview.matchupHeadline,
        subtitle = preview.venueAndTime.ifBlank { "Official Probable Starting Pitchers & Last 3 Outings" },
        onDismiss = onDismiss,
    ) {
        ProbablePitcherCardView(
            roleLabel = "AWAY PROBABLE STARTER",
            card = preview.awayPitcher,
            onTapPlayer = onTapPlayer,
        )
        ProbablePitcherCardView(
            roleLabel = "HOME PROBABLE STARTER",
            card = preview.homePitcher,
            onTapPlayer = onTapPlayer,
        )
    }
}

@Composable
private fun ProbablePitcherCardView(
    roleLabel: String,
    card: ProProbablePitcherCard,
    onTapPlayer: (Int) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Turf950,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.1.dp, Gold400.copy(alpha = 0.55f), RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = card.mlbPersonId > 0) { onTapPlayer(card.mlbPersonId) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    if (card.mlbPersonId > 0) {
                        PlayerPortraitAvatar(
                            playerId = "mlb_pl_${card.mlbPersonId}",
                            number = card.jerseyNumber,
                            teamColorHex = card.colorHex,
                            size = 58.dp,
                            cornerRadius = 16.dp,
                            showNumberPill = card.jerseyNumber.isNotBlank(),
                        )
                    } else {
                        TeamCrestBadge(shortName = card.teamAbbr, colorHex = card.colorHex, size = 50.dp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        StatusCapsule(
                            text = "$roleLabel • ${card.teamAbbr}",
                            containerColor = Gold400,
                            contentColor = Turf950,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${card.fullName} (${card.throwsHand})",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${card.teamName} • ${card.seasonLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Turf100,
                        )
                    }
                }
            }

            // Season Stat Strip (100% real data, "—" when TBD or 0 IP)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Turf800.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf(
                        "W-L" to card.recordText,
                        "ERA" to card.eraText,
                        "WHIP" to card.whipText,
                        "IP" to card.ipText,
                        "K / BB" to card.kBbRatioText,
                    ).forEach { (lbl, value) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = Turf100)
                            Text(
                                text = value,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (lbl == "ERA") Gold400 else Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }

            // Recent 3 Starts Game Log Table
            Text(
                text = "RECENT 3 OUTINGS GAME LOG",
                style = MaterialTheme.typography.labelSmall,
                color = Gold400,
                fontWeight = FontWeight.ExtraBold,
            )
            if (card.recentStarts.isEmpty()) {
                Text(
                    text = "— No official game-log outings posted for this starter yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Turf100,
                )
            } else {
                card.recentStarts.forEach { out ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusCapsule(
                                    text = out.decisionBadge,
                                    containerColor = when (out.decisionBadge) {
                                        "W", "SV" -> BallEmerald
                                        "L" -> OutCrimson
                                        else -> Color.White.copy(alpha = 0.22f)
                                    },
                                    contentColor = if (out.decisionBadge == "L") Color.White else if (out.decisionBadge in listOf("W", "SV")) Turf950 else Color.White,
                                )
                                Column {
                                    Text(
                                        text = "${out.dateIso.takeLast(5)} ${out.opponentLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "${out.ip} IP • ${out.pitchesText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Turf100,
                                    )
                                }
                            }
                            Text(
                                text = "${out.hits}H  ${out.er}ER  ${out.bb}BB  ${out.so}K",
                                style = MaterialTheme.typography.labelMedium,
                                color = Gold400,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
