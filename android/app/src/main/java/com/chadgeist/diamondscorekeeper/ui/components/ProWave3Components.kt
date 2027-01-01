package com.chadgeist.diamondscorekeeper.ui.components

import android.graphics.Paint as NativePaint
import android.graphics.Typeface as NativeTypeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chadgeist.diamondscorekeeper.domain.BallparkWallDimensions
import com.chadgeist.diamondscorekeeper.network.ProGameCenterDetail
import com.chadgeist.diamondscorekeeper.network.ProPostseasonBracket
import com.chadgeist.diamondscorekeeper.network.ProPostseasonSeriesNode
import com.chadgeist.diamondscorekeeper.network.ProStatcastBattedBallRow
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.ClayDirt
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * v27.3.0 Phase II Wave 3:
 * 1. BallparkWallOverlayCard — Visual LF / LCF / CF / RCF / RF Outfield Wall Geometry & Real Park-Factor Overlay
 * 2. ProQuadBoxScoreboardCard — 4-Game 2x2 Simultaneous Live Pro Scoreboard
 * 3. ProPostseasonBracketPanel — Wild Card -> Division Series -> Championship Series -> World Series Bracket
 */
@Composable
fun BallparkWallOverlayCard(
    dims: BallparkWallDimensions,
    battedBalls: List<ProStatcastBattedBallRow> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val labelPaint = remember {
        NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            textAlign = NativePaint.Align.CENTER
            typeface = NativeTypeface.create(NativeTypeface.SANS_SERIF, NativeTypeface.BOLD)
            textSize = 23f
            color = android.graphics.Color.WHITE
            setShadowLayer(4f, 0f, 1f, android.graphics.Color.argb(200, 0, 0, 0))
        }
    }
    val heightPaint = remember {
        NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            textAlign = NativePaint.Align.CENTER
            typeface = NativeTypeface.create(NativeTypeface.SANS_SERIF, NativeTypeface.BOLD)
            textSize = 19f
            color = android.graphics.Color.rgb(250, 204, 21)
        }
    }

    BentoCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${dims.ballparkName} (${dims.cityState})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${dims.clubName} • ${dims.roofType}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = dims.parkFactorBadgeText,
                containerColor = when {
                    (dims.parkFactorBasic ?: 100) >= 103 -> Gold400
                    (dims.parkFactorBasic ?: 100) <= 97 -> BallEmerald
                    else -> MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (dims.parkFactorBasic != null && (dims.parkFactorBasic >= 103 || dims.parkFactorBasic <= 97)) {
                    Turf950
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Turf950)
                .padding(8.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(190.dp)) {
                val w = size.width
                val h = size.height
                val homeX = w * 0.50f
                val homeY = h * 0.90f
                val maxScaleFt = maxOf(dims.cfFt, dims.lcfFt, dims.rcfFt, 415).toFloat()
                val maxRadiusPx = minOf(w * 0.45f, h * 0.78f)

                fun polarFromHome(angleDegFromCf: Float, distFt: Int): Offset {
                    val r = (distFt.toFloat() / maxScaleFt).coerceIn(0.35f, 1.03f) * maxRadiusPx
                    val rad = ((angleDegFromCf - 90f) * PI / 180.0).toFloat()
                    return Offset(homeX + r * cos(rad), homeY + r * sin(rad))
                }

                val pLf = polarFromHome(-45f, dims.lfFt)
                val pLcf = polarFromHome(-22.5f, dims.lcfFt)
                val pCf = polarFromHome(0f, dims.cfFt)
                val pRcf = polarFromHome(22.5f, dims.rcfFt)
                val pRf = polarFromHome(45f, dims.rfFt)

                // Fair-territory grass wedge fill
                val turfPath = Path().apply {
                    moveTo(homeX, homeY)
                    lineTo(pLf.x, pLf.y)
                    lineTo(pLcf.x, pLcf.y)
                    lineTo(pCf.x, pCf.y)
                    lineTo(pRcf.x, pRcf.y)
                    lineTo(pRf.x, pRf.y)
                    close()
                }
                drawPath(path = turfPath, color = Color(0xFF143C29))

                // Foul lines
                drawLine(Color.White.copy(alpha = 0.55f), Offset(homeX, homeY), pLf, strokeWidth = 2.2f)
                drawLine(Color.White.copy(alpha = 0.55f), Offset(homeX, homeY), pRf, strokeWidth = 2.2f)

                // Infield dirt diamond
                val infDist = (dims.cfFt.coerceAtMost(400) * 0.27f).toInt()
                val b1 = polarFromHome(45f, infDist)
                val b2 = polarFromHome(0f, (infDist * 1.41f).toInt())
                val b3 = polarFromHome(-45f, infDist)
                val dirtPath = Path().apply {
                    moveTo(homeX, homeY)
                    lineTo(b3.x, b3.y)
                    lineTo(b2.x, b2.y)
                    lineTo(b1.x, b1.y)
                    close()
                }
                drawPath(dirtPath, color = ClayDirt.copy(alpha = 0.60f))

                // Outfield Wall Segments — stroke thickness & gold accent reflect real wall height (e.g. 37' Monster, 21' Clemente Wall)
                val segments = listOf(
                    Triple(pLf, pLcf, dims.lfWallHeightFt),
                    Triple(pLcf, pCf, maxOf(dims.lfWallHeightFt, dims.cfWallHeightFt)),
                    Triple(pCf, pRcf, maxOf(dims.cfWallHeightFt, dims.rfWallHeightFt)),
                    Triple(pRcf, pRf, dims.rfWallHeightFt),
                )
                segments.forEach { (a, b, wallHt) ->
                    val wallColor = if (wallHt >= 15) Gold400 else BallEmerald
                    val strokePx = (3.5f + (wallHt.coerceIn(3, 37) * 0.25f))
                    drawLine(
                        color = wallColor,
                        start = a,
                        end = b,
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )
                }

                // Overlay real Statcast batted-ball distances from the active game (if available)
                battedBalls.filter { it.distanceFt >= 240 }.take(8).forEachIndexed { idx, bb ->
                    val spreadAngle = when {
                        idx % 3 == 0 -> -24f
                        idx % 3 == 1 -> 4f
                        else -> 26f
                    }
                    val pt = polarFromHome(spreadAngle, bb.distanceFt.coerceAtMost(450))
                    val dotCol = if (bb.resultLabel.contains("Home Run", ignoreCase = true)) Gold400 else Color.White
                    drawCircle(color = dotCol, radius = if (bb.isBarrel) 6.5f else 4.5f, center = pt)
                }

                // Draw LF / LCF / CF / RCF / RF distance markers + wall heights
                val markers = listOf(
                    Triple(pLf, "${dims.lfFt}'", "${dims.lfWallHeightFt}'H"),
                    Triple(pLcf, "${dims.lcfFt}'", ""),
                    Triple(pCf, "${dims.cfFt}'", "${dims.cfWallHeightFt}'H"),
                    Triple(pRcf, "${dims.rcfFt}'", ""),
                    Triple(pRf, "${dims.rfFt}'", "${dims.rfWallHeightFt}'H"),
                )
                markers.forEach { (pt, distTxt, htTxt) ->
                    drawContext.canvas.nativeCanvas.drawText(distTxt, pt.x, (pt.y - 10f).coerceAtLeast(22f), labelPaint)
                    if (htTxt.isNotEmpty()) {
                        drawContext.canvas.nativeCanvas.drawText(htTxt, pt.x, (pt.y + 18f).coerceAtMost(h - 6f), heightPaint)
                    }
                }
            }
        }

        Text(
            text = "${dims.dimensionsStripText}  •  ${dims.wallHeightsStripText}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.ExtraBold,
        )
        if (dims.signatureWallNote.isNotBlank()) {
            Text(
                text = dims.signatureWallNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ProQuadBoxScoreboardCard(
    pinnedGamePks: List<Long>,
    allScheduledGames: List<ScheduledProGame>,
    liveDetails: Map<Long, ProGameCenterDetail>,
    onAutoFillFour: () -> Unit,
    onRefreshDetails: () -> Unit,
    onClearAll: () -> Unit,
    onUnpinGame: (Long) -> Unit,
    onOpenGameCenter: (Long) -> Unit,
) {
    val resolvedGames = remember(pinnedGamePks, allScheduledGames) {
        pinnedGamePks.mapNotNull { pk -> allScheduledGames.find { it.gamePk == pk } }.take(4)
    }

    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.GridView, contentDescription = null, tint = Gold400, modifier = Modifier.size(20.dp))
                Column {
                    Text(
                        text = "2×2 Quad-Box Live Scoreboard (${resolvedGames.size}/4)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Watch up to 4 MLB & PA MiLB games simultaneously",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallActionPill(
                    text = if (resolvedGames.isEmpty()) "Auto-Fill 4" else "Top 4",
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = onAutoFillFour,
                )
                if (resolvedGames.isNotEmpty()) {
                    SmallActionPill(
                        text = "↻",
                        icon = Icons.Rounded.Refresh,
                        onClick = onRefreshDetails,
                    )
                    SmallActionPill(
                        text = "Clear",
                        onClick = onClearAll,
                    )
                }
            }
        }

        if (resolvedGames.isEmpty()) {
            Text(
                text = "Tap 'Auto-Fill 4' above or tap '⊞ Quad' on any Phillies, Pirates, IronPigs, Curve, or MLB game card below to monitor 4 games side-by-side.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            resolvedGames.chunked(2).forEach { rowPair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowPair.forEach { g ->
                        QuadBoxGameTile(
                            game = g,
                            detail = liveDetails[g.gamePk],
                            onOpen = { onOpenGameCenter(g.gamePk) },
                            onUnpin = { onUnpinGame(g.gamePk) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowPair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuadBoxGameTile(
    game: ScheduledProGame,
    detail: ProGameCenterDetail?,
    onOpen: () -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusText = when {
        game.isLive && game.currentInning > 0 -> "● ${game.inningHalf.uppercase()} ${game.currentInning}"
        game.isFinal -> "FINAL"
        game.startTimeLocal.isNotBlank() -> game.startTimeLocal
        else -> game.statusText
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Turf950,
        modifier = modifier
            .border(
                width = 1.1.dp,
                color = if (game.isLive) BallEmerald else Gold400.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable { onOpen() },
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusCapsule(
                    text = "${game.levelCode} • $statusText",
                    containerColor = if (game.isLive) BallEmerald else Gold400,
                    contentColor = Turf950,
                )
                IconButton(
                    onClick = onUnpin,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove from Quad-Box",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            TeamCrestBadge(shortName = game.awayAbbr, colorHex = game.awayColorHex, size = 22.dp)
                            Text(game.awayAbbr, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                        Text(
                            text = if (game.isLive || game.isFinal) "${game.awayScore}" else "—",
                            color = Gold400,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            TeamCrestBadge(shortName = game.homeAbbr, colorHex = game.homeColorHex, size = 22.dp)
                            Text(game.homeAbbr, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                        Text(
                            text = if (game.isLive || game.isFinal) "${game.homeScore}" else "—",
                            color = Gold400,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                        )
                    }
                }

                if (game.isLive) {
                    Spacer(Modifier.width(6.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(modifier = Modifier.size(28.dp)) {
                            val cw = size.width
                            val ch = size.height
                            listOf(
                                game.onFirst to Offset(cw * 0.78f, ch * 0.56f),
                                game.onSecond to Offset(cw * 0.50f, ch * 0.24f),
                                game.onThird to Offset(cw * 0.22f, ch * 0.56f),
                            ).forEach { (occ, pt) ->
                                rotate(45f, pt) {
                                    drawRect(
                                        color = if (occ) Gold400 else Color.Gray.copy(alpha = 0.38f),
                                        topLeft = Offset(pt.x - 4.5f, pt.y - 4.5f),
                                        size = Size(9f, 9f),
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${game.balls}-${game.strikes}•${game.outs}O",
                            color = Turf100,
                            fontSize = 9.5f.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            val lm = detail?.liveMatchup
            val footerLine = when {
                lm != null && (lm.batterName.isNotBlank() || lm.pitcherName.isNotBlank()) -> {
                    val bLast = lm.batterName.substringAfterLast(' ')
                    val pLast = lm.pitcherName.substringAfterLast(' ')
                    val playBit = lm.lastPitchSummary.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                    "AB: $bLast vs $pLast$playBit"
                }
                detail?.scoringPlays?.isNotEmpty() == true -> detail.scoringPlays.first().description
                game.decisionSummary.isNotBlank() -> game.decisionSummary
                game.awayProbablePitcherName.isNotBlank() || game.homeProbablePitcherName.isNotBlank() ->
                    "${game.awayProbablePitcherName.substringAfterLast(' ').ifBlank { "TBD" }} vs ${game.homeProbablePitcherName.substringAfterLast(' ').ifBlank { "TBD" }}"
                else -> game.venueName
            }
            if (footerLine.isNotBlank()) {
                Text(
                    text = footerLine,
                    color = Turf100,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ProPostseasonBracketPanel(
    bracket: ProPostseasonBracket?,
    favoriteIds: Set<Int>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onOpenSeriesGamePk: (Long) -> Unit,
) {
    if (isLoading && bracket == null) {
        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusCapsule(
                    text = if (bracket?.isLivePostseason == true) "● LIVE OCTOBER POSTSEASON" else "OFFICIAL MLB POSTSEASON BRACKET",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${bracket?.seasonYear ?: ""} Wild Card → World Series Tree".trim(),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Tap any series matchup to open the official MLB Game Center box score.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Turf100,
                )
            }
            SmallActionPill(
                text = if (isLoading) "..." else "↻ Sync",
                onClick = onRefresh,
            )
        }
    }

    if (bracket == null || bracket.seriesList.isEmpty()) {
        BentoCard {
            Text(
                text = "Connect online and tap Sync to load the official MLB Wild Card, Division Series, LCS & World Series bracket.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    val roundLabels = listOf(
        "WS" to "🏆 WORLD SERIES (BEST OF 7)",
        "CS" to "LEAGUE CHAMPIONSHIP SERIES (ALCS & NLCS • BEST OF 7)",
        "DS" to "DIVISION SERIES (ALDS & NLDS • BEST OF 5)",
        "WC" to "WILD CARD SERIES (ALWC & NLWC • BEST OF 3)",
    )

    roundLabels.forEach { (rCode, rTitle) ->
        val roundNodes = bracket.seriesList.filter { it.roundCode == rCode }
        if (roundNodes.isNotEmpty()) {
            BentoCard(contentPadding = PaddingValues(12.dp)) {
                Text(
                    text = rTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                roundNodes.forEach { node ->
                    PostseasonSeriesCard(
                        node = node,
                        isStarred = node.topMlbId in favoriteIds || node.bottomMlbId in favoriteIds,
                        onClick = { if (node.latestGamePk > 0L) onOpenSeriesGamePk(node.latestGamePk) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PostseasonSeriesCard(
    node: ProPostseasonSeriesNode,
    isStarred: Boolean,
    onClick: () -> Unit,
) {
    TonalListTile(
        containerColor = if (isStarred) Turf900 else MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = if (node.latestGamePk > 0L) onClick else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = node.roundTitle,
                style = MaterialTheme.typography.labelMedium,
                color = if (isStarred) Turf100 else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
            )
            StatusCapsule(
                text = node.statusBadge,
                containerColor = if (node.winnerMlbId > 0) Gold400 else BallEmerald,
                contentColor = Turf950,
            )
        }
        listOf(
            Triple(node.topMlbId, node.topAbbr to node.topName, node.topColorHex to node.topWins),
            Triple(node.bottomMlbId, node.bottomAbbr to node.bottomName, node.bottomColorHex to node.bottomWins),
        ).forEach { (tmId, names, hexWins) ->
            val isWinner = node.winnerMlbId > 0 && node.winnerMlbId == tmId
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    TeamCrestBadge(shortName = names.first, colorHex = hexWins.first, size = 26.dp)
                    Text(
                        text = "${names.second}${if (isWinner) " ✓" else ""}",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isStarred) Color.White else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (isWinner) FontWeight.Black else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${hexWins.second}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isWinner) Gold400 else if (isStarred) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }
}
