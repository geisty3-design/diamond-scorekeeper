package com.chadgeist.diamondscorekeeper.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.TradingCardExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v21.0.0 Wave 4: Interactive Youth Baseball/Softball Collector Trading Card Studio Sheet.
 * Lets Chad preview Front & Back cards for any player (or Aubree & Chase!) with 100% real verified stats
 * and export either a Front+Back `.PNG` or an 8.5"x11" exact 2.5"x3.5" Cut-and-Fold `.PDF`!
 */
@Composable
fun TradingCardStudioSheet(
    team: TeamModel,
    allGames: List<GameModel>,
    initialPlayerId: String = "",
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val players = team.players

    var selectedPlayerId by remember(team.id, initialPlayerId) {
        mutableStateOf(
            players.find { it.id == initialPlayerId }?.id
                ?: players.firstOrNull()?.id.orEmpty()
        )
    }
    var cardSide by remember { mutableStateOf("front") } // "front" | "back"
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    val activePlayer = players.find { it.id == selectedPlayerId } ?: players.firstOrNull()
    val cardData = remember(activePlayer, team, allGames) {
        activePlayer?.let { ScoreEngine.buildTradingCardData(it, team, allGames) }
    }

    LaunchedEffect(cardData, cardSide) {
        val cd = cardData ?: return@LaunchedEffect
        val rendered = withContext(Dispatchers.IO) {
            if (cardSide == "front") {
                TradingCardExporter.renderCardFrontBitmap(context, cd)
            } else {
                TradingCardExporter.renderCardBackBitmap(cd)
            }
        }
        previewBmp = rendered
    }

    ProBottomSheet(
        title = "Collector Trading Card Studio",
        subtitle = "${team.name} • Classic 2.5\" × 3.5\" Front & Verified Stats Back",
        onDismiss = onDismiss,
    ) {
        if (players.isEmpty()) {
            TonalListTile {
                Text("Add players to ${team.name} first to generate trading cards.", style = MaterialTheme.typography.bodyMedium)
            }
            return@ProBottomSheet
        }

        // Player Picker Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            players.forEach { pl ->
                FilterChip(
                    selected = pl.id == activePlayer?.id,
                    onClick = { selectedPlayerId = pl.id },
                    label = { Text("#${pl.number} ${pl.name}") },
                )
            }
        }

        SegmentedPillRow(
            options = listOf(
                "front" to "Collector Front (Portrait & Crest)",
                "back" to "Verified Stat Back",
            ),
            selected = cardSide,
            onSelect = { cardSide = it },
        )

        // Live Rendered Card Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(370.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Turf950)
                .border(1.5.dp, Gold400.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = previewBmp
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Trading Card Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(344.dp),
                )
            } else {
                CircularProgressIndicator()
            }
        }

        if (cardData != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpressivePrimaryButton(
                        text = "Front+Back .PNG",
                        icon = Icons.Rounded.Image,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        enabled = !isExporting,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            isExporting = true
                            scope.launch {
                                TradingCardExporter.shareFrontAndBackPng(context, cardData)
                                    .onFailure { onToast("PNG error: ${it.message}") }
                                isExporting = false
                            }
                        },
                    )
                    ExpressivePrimaryButton(
                        text = "Cut-Out .PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                        enabled = !isExporting,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            isExporting = true
                            scope.launch {
                                TradingCardExporter.sharePrintableTradingCardsPdf(
                                    context = context,
                                    titleLabel = "#${cardData.number} ${cardData.name}",
                                    cards = listOf(cardData),
                                ).onFailure { onToast("PDF error: ${it.message}") }
                                isExporting = false
                            }
                        },
                    )
                }

                if (players.size > 1) {
                    ExpressivePrimaryButton(
                        text = "Print Full ${team.shortName} Roster Sheet (${players.size} Cards .PDF)",
                        icon = Icons.Rounded.PictureAsPdf,
                        enabled = !isExporting,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            isExporting = true
                            onToast("Building printable 2.5\"×3.5\" cardstock PDF for all ${players.size} players...")
                            scope.launch {
                                val allCards = withContext(Dispatchers.IO) {
                                    players.map { ScoreEngine.buildTradingCardData(it, team, allGames) }
                                }
                                TradingCardExporter.sharePrintableTradingCardsPdf(
                                    context = context,
                                    titleLabel = team.name,
                                    cards = allCards,
                                ).onFailure { onToast("Team PDF error: ${it.message}") }
                                isExporting = false
                            }
                        },
                    )
                }
            }
        }
    }
}
