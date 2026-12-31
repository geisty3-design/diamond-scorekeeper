package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chadgeist.diamondscorekeeper.domain.ClassicMlbReplayGame
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.ClayDirt
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf700
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import kotlinx.coroutines.delay

/**
 * v27.0.0 Wave 10: Historical MLB Classic Game Interactive Play-by-Play Replayer.
 * Step through iconic Phillies & Pirates World Series / NLCS wins (or any live/historical MLB
 * Time Machine game fetched by `gamePk`) play-by-play on an animated diamond canvas!
 */
@Composable
fun ClassicMlbGameReplayerSheet(
    initialGame: ClassicMlbReplayGame? = null,
    catalog: List<ClassicMlbReplayGame> = ScoreEngine.CLASSIC_MLB_REPLAY_CATALOG,
    onJumpToHistoricalBoxDate: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val allGames = remember(initialGame, catalog) {
        if (initialGame != null && catalog.none { it.id == initialGame.id }) {
            listOf(initialGame) + catalog
        } else {
            catalog
        }
    }
    var selectedGame by remember(initialGame) {
        mutableStateOf(initialGame ?: allGames.first())
    }
    var stepIndex by remember(selectedGame.id) { mutableIntStateOf(0) }
    var isAutoPlaying by remember(selectedGame.id) { mutableStateOf(false) }

    val steps = selectedGame.steps
    val safeIdx = stepIndex.coerceIn(0, (steps.size - 1).coerceAtLeast(0))
    val currentStep = steps.getOrNull(safeIdx)

    val arcProgress = remember { Animatable(0f) }
    LaunchedEffect(selectedGame.id, safeIdx) {
        arcProgress.snapTo(0f)
        arcProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        )
    }

    LaunchedEffect(isAutoPlaying, selectedGame.id, safeIdx) {
        if (isAutoPlaying) {
            delay(2800L)
            if (safeIdx < steps.lastIndex) {
                stepIndex = safeIdx + 1
            } else {
                isAutoPlaying = false
            }
        }
    }

    ProBottomSheet(
        title = "Historical MLB Play-by-Play Replayer",
        subtitle = "${selectedGame.title} • ${selectedGame.venue}",
        onDismiss = {
            isAutoPlaying = false
            onDismiss()
        },
    ) {
        // 1. Classic Game Selector Strip (Phillies, Pirates & Loaded MLB Time Machine Games)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            allGames.forEach { g ->
                val isSelected = g.id == selectedGame.id
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) Gold400 else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            isAutoPlaying = false
                            selectedGame = g
                            stepIndex = 0
                        },
                ) {
                    Text(
                        text = "${g.badge} (${g.dateIso.take(4)})",
                        color = if (isSelected) Turf950 else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }

        if (currentStep != null) {
            // 2. Live Broadcast Scorebug Header
            ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusCapsule(
                            text = "${if (currentStep.half == "top") "▲ TOP" else "▼ BOT"} ${currentStep.inning}",
                            containerColor = Gold400,
                            contentColor = Turf950,
                        )
                        StatusCapsule(
                            text = "${currentStep.outsAfter} OUT",
                            containerColor = OutCrimson,
                            contentColor = Color.White,
                        )
                    }
                    Text(
                        text = "Play ${safeIdx + 1} of ${steps.size} • ${selectedGame.dateIso}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Turf100,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(6.dp))
                listOf(
                    Triple(selectedGame.awayAbbr, selectedGame.awayName, selectedGame.awayColorHex) to Triple(currentStep.awayRuns, currentStep.awayHits, currentStep.awayErrors),
                    Triple(selectedGame.homeAbbr, selectedGame.homeName, selectedGame.homeColorHex) to Triple(currentStep.homeRuns, currentStep.homeHits, currentStep.homeErrors),
                ).forEach { (club, rhe) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            TeamCrestBadge(shortName = club.first, colorHex = club.third, size = 30.dp)
                            Column {
                                Text(
                                    text = club.second,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${rhe.second} H • ${rhe.third} E",
                                    color = Turf100,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                        Text(
                            text = rhe.first.toString(),
                            color = Gold400,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }

            // 3. Animated Interactive Diamond Canvas with Base Runners & Batted-Ball Arc
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(225.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Turf950)
                    .border(1.5.dp, Gold400.copy(alpha = 0.45f), RoundedCornerShape(22.dp)),
            ) {
                val animT = arcProgress.value
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val homePt = Offset(w * 0.50f, h * 0.86f)
                    val firstPt = Offset(w * 0.71f, h * 0.57f)
                    val secondPt = Offset(w * 0.50f, h * 0.30f)
                    val thirdPt = Offset(w * 0.29f, h * 0.57f)
                    val moundPt = Offset(w * 0.50f, h * 0.58f)

                    // Outfield Turf Fan
                    val fanPath = Path().apply {
                        moveTo(homePt.x, homePt.y)
                        lineTo(w * 0.08f, h * 0.32f)
                        quadraticTo(w * 0.50f, -h * 0.10f, w * 0.92f, h * 0.32f)
                        close()
                    }
                    drawPath(fanPath, color = Turf700.copy(alpha = 0.55f))
                    drawPath(fanPath, color = Color.White.copy(alpha = 0.35f), style = Stroke(width = 2.5f))

                    // Infield Dirt Diamond
                    val dirtPath = Path().apply {
                        moveTo(homePt.x, homePt.y)
                        lineTo(firstPt.x, firstPt.y)
                        lineTo(secondPt.x, secondPt.y)
                        lineTo(thirdPt.x, thirdPt.y)
                        close()
                    }
                    drawPath(dirtPath, color = ClayDirt.copy(alpha = 0.75f))
                    drawPath(dirtPath, color = Color.White.copy(alpha = 0.55f), style = Stroke(width = 2f))
                    drawCircle(color = ClayDirt, radius = 14f, center = moundPt)

                    // Bases (Gold when occupied, White when empty)
                    fun drawBaseBag(center: Offset, occupied: Boolean) {
                        rotate(degrees = 45f, pivot = center) {
                            drawRect(
                                color = if (occupied) Gold400 else Color.White,
                                topLeft = Offset(center.x - 10f, center.y - 10f),
                                size = Size(20f, 20f),
                            )
                        }
                    }
                    drawBaseBag(firstPt, currentStep.b1)
                    drawBaseBag(secondPt, currentStep.b2)
                    drawBaseBag(thirdPt, currentStep.b3)
                    drawCircle(color = Color.White, radius = 8f, center = homePt)

                    // Animated Batted-Ball / Pitch Trajectory Arc
                    val dst = Offset(
                        x = (w * (0.08f + currentStep.sprayX.coerceIn(0.05f, 0.95f) * 0.84f)),
                        y = (h * (0.07f + currentStep.sprayY.coerceIn(0.05f, 0.92f) * 0.80f)),
                    )
                    val isHr = currentStep.playCode == "HR"
                    val isHit = currentStep.playCode in setOf("1B", "2B", "3B", "HR")
                    val arcColor = when {
                        isHr -> Gold400
                        isHit -> BallEmerald
                        else -> OutCrimson
                    }
                    val ctrl = Offset(
                        x = (homePt.x + dst.x) / 2f,
                        y = if (isHr) minOf(homePt.y, dst.y) - h * 0.28f else minOf(homePt.y, dst.y) - h * 0.14f,
                    )
                    val fullArc = Path().apply {
                        moveTo(homePt.x, homePt.y)
                        quadraticTo(ctrl.x, ctrl.y, dst.x, dst.y)
                    }
                    val pm = PathMeasure().apply { setPath(fullArc, false) }
                    val partial = Path()
                    pm.getSegment(0f, pm.length * animT, partial, true)
                    drawPath(
                        path = partial,
                        color = arcColor,
                        style = Stroke(width = if (isHr) 7f else 5f, cap = StrokeCap.Round),
                    )
                    val ballPos = pm.getPosition(pm.length * animT)
                    if (ballPos != Offset.Unspecified) {
                        drawCircle(color = arcColor.copy(alpha = 0.35f), radius = if (isHr) 16f else 12f, center = ballPos)
                        drawCircle(color = Color.White, radius = if (isHr) 8f else 6.5f, center = ballPos)
                    }
                }

                // Overlay Matchup Badge inside Canvas Footer
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.58f))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "AB: ${currentStep.batterName}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "P: ${currentStep.pitcherName}",
                        color = Gold400,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 4. Broadcast Callout Description Card
            TonalListTile {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusCapsule(
                        text = currentStep.playCode,
                        containerColor = when {
                            currentStep.playCode == "HR" -> Gold400
                            currentStep.playCode in setOf("1B", "2B", "3B") -> BallEmerald
                            else -> OutCrimson
                        },
                        contentColor = if (currentStep.playCode in setOf("1B", "2B", "3B", "HR")) Turf950 else Color.White,
                    )
                    Text(
                        text = currentStep.headlineCall,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Text(
                    text = currentStep.playDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 5. Transport Scrub Slider & Step Controls
            if (steps.size > 1) {
                Slider(
                    value = safeIdx.toFloat(),
                    onValueChange = {
                        isAutoPlaying = false
                        stepIndex = it.toInt().coerceIn(0, steps.lastIndex)
                    },
                    valueRange = 0f..steps.lastIndex.toFloat(),
                    steps = (steps.size - 2).coerceAtLeast(0),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallActionPill(
                    text = "Start",
                    icon = Icons.Rounded.FastRewind,
                    enabled = safeIdx > 0,
                    onClick = {
                        isAutoPlaying = false
                        stepIndex = 0
                    },
                )
                SmallActionPill(
                    text = "Prev",
                    icon = Icons.Rounded.SkipPrevious,
                    enabled = safeIdx > 0,
                    onClick = {
                        isAutoPlaying = false
                        stepIndex = (safeIdx - 1).coerceAtLeast(0)
                    },
                )
                ExpressivePrimaryButton(
                    text = if (isAutoPlaying) "Pause" else "Auto-Play",
                    icon = if (isAutoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!isAutoPlaying && safeIdx >= steps.lastIndex) {
                            stepIndex = 0
                        }
                        isAutoPlaying = !isAutoPlaying
                    },
                )
                SmallActionPill(
                    text = "Next",
                    icon = Icons.Rounded.SkipNext,
                    enabled = safeIdx < steps.lastIndex,
                    onClick = {
                        isAutoPlaying = false
                        stepIndex = (safeIdx + 1).coerceAtMost(steps.lastIndex)
                    },
                )
                SmallActionPill(
                    text = "End",
                    icon = Icons.Rounded.FastForward,
                    enabled = safeIdx < steps.lastIndex,
                    onClick = {
                        isAutoPlaying = false
                        stepIndex = steps.lastIndex
                    },
                )
            }

            if (onJumpToHistoricalBoxDate != null) {
                SmallActionPill(
                    text = "Open Official ${selectedGame.dateIso} MLB Box Score in Pro Hub →",
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        isAutoPlaying = false
                        onJumpToHistoricalBoxDate(selectedGame.dateIso)
                    },
                )
            }
        }
    }
}
