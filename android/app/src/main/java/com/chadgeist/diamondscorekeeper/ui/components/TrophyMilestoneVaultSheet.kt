package com.chadgeist.diamondscorekeeper.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.ProSapphire
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v27.0.0 Wave 10: Multi-Year Family & Club Trophy Room / Milestone Vault.
 * Surfaces 100% real career milestones (`1st Hit`, `25th RBI`, `50th Strikeout`, `100th Game Scored`,
 * `1st Home Run`, `10th Club Win`) across seasons — zero artificial or invented badges.
 */
@Composable
fun TrophyMilestoneVaultSheet(
    games: List<GameModel>,
    teams: List<TeamModel>,
    crossTeamLinks: List<Set<String>>,
    initialSearchFilter: String = "",
    onOpenGameScorebook: (String) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var categoryTab by remember { mutableStateOf("ALL") } // "ALL" | "HITTING" | "PITCHING" | "SPEED_DEFENSE" | "CLUB_SCORER"
    var searchQuery by remember(initialSearchFilter) { mutableStateOf(initialSearchFilter) }

    val vault = remember(games, teams, crossTeamLinks) {
        ScoreEngine.buildCareerTrophyVault(
            games = games,
            teams = teams,
            crossTeamLinks = crossTeamLinks,
        )
    }

    val filteredPlaques = remember(vault.plaques, categoryTab, searchQuery) {
        val q = searchQuery.trim()
        vault.plaques.filter { p ->
            val catOk = when (categoryTab) {
                "HITTING" -> p.category == "HITTING"
                "PITCHING" -> p.category == "PITCHING"
                "SPEED_DEFENSE" -> p.category == "SPEED_DEFENSE"
                "CLUB_SCORER" -> p.category == "CLUB" || p.category == "SCORER"
                else -> true
            }
            val searchOk = q.isEmpty() ||
                p.holderName.contains(q, ignoreCase = true) ||
                p.teamName.contains(q, ignoreCase = true) ||
                p.title.contains(q, ignoreCase = true) ||
                p.seasonTag.contains(q, ignoreCase = true)
            catOk && searchOk
        }
    }

    ProBottomSheet(
        title = "Family & Club Trophy Milestone Vault",
        subtitle = "100% real multi-season milestones across ${vault.totalScoredGames} scored games — zero artificial badges.",
        onDismiss = onDismiss,
    ) {
        ExpressiveHeroCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Gold400)
                    StatusCapsule(
                        text = "${vault.plaques.size} VERIFIED MILESTONES",
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                }
                if (vault.plaques.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallActionPill(
                            text = "Copy",
                            icon = Icons.Rounded.ContentCopy,
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                            onClick = {
                                val text = ScoreEngine.formatTrophyVaultKeepsakeText(vault, searchQuery)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Diamond Trophy Vault", text))
                                onToast("Copied Trophy Milestone keepsake summary!")
                            },
                        )
                        SmallActionPill(
                            text = "Share",
                            icon = Icons.Rounded.Share,
                            containerColor = BallEmerald,
                            contentColor = Turf950,
                            onClick = {
                                val text = ScoreEngine.formatTrophyVaultKeepsakeText(vault, searchQuery)
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Diamond Scorekeeper Milestone Vault")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Trophy Vault"))
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = if (vault.seasonsCovered.isNotEmpty()) {
                    "Seasons: ${vault.seasonsCovered.joinToString(" • ")}"
                } else {
                    "Score games to unlock verified career plaques"
                },
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "${vault.totalScoredGames} Games • ${vault.totalCareerHitsLogged} Real Hits • ${vault.totalCareerStrikeoutsLogged} Real Strikeouts",
                style = MaterialTheme.typography.labelMedium,
                color = Turf100,
            )
        }

        SegmentedPillRow(
            options = listOf(
                "ALL" to "All",
                "HITTING" to "Hitting",
                "PITCHING" to "Pitching",
                "SPEED_DEFENSE" to "Speed/Catch",
                "CLUB_SCORER" to "Club/Vault",
            ),
            selected = categoryTab,
            onSelect = { categoryTab = it },
        )

        ModernTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Filter by Athlete, Club, or Season (e.g. Chase, Aubree, 2026)",
            modifier = Modifier.fillMaxWidth(),
        )

        if (filteredPlaques.isEmpty()) {
            TonalListTile {
                Text(
                    text = if (vault.totalScoredGames == 0) {
                        "No scored games in the vault yet"
                    } else {
                        "No milestones match this filter yet"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Milestones appear automatically the moment an athlete or club crosses a real career mark (1st Hit, 1st HR, 10th/25th/50th Hit or RBI, 10th/25th/50th Strikeout, 1st/10th/25th/100th Game Scored).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            filteredPlaques.forEach { plaque ->
                val badgeColor = when (plaque.category) {
                    "HITTING" -> BallEmerald
                    "PITCHING" -> ProSapphire
                    "SPEED_DEFENSE" -> Gold400
                    else -> Gold400
                }
                val badgeFg = if (plaque.category == "PITCHING") Color.White else Turf950

                TonalListTile(
                    onClick = {
                        if (plaque.gameId.isNotBlank()) {
                            onOpenGameScorebook(plaque.gameId)
                        }
                    },
                ) {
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
                            TeamCrestBadge(
                                shortName = plaque.teamName.take(3).uppercase().ifBlank { "🏆" },
                                colorHex = plaque.teamColorHex,
                                size = 38.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusCapsule(
                                        text = plaque.title.uppercase(),
                                        containerColor = badgeColor,
                                        contentColor = badgeFg,
                                    )
                                    Text(
                                        text = plaque.achievedDate,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "${plaque.holderName}${if (plaque.teamName.isNotBlank() && plaque.teamName != plaque.holderName) " • ${plaque.teamName}" else ""}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = plaque.detailNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (plaque.seasonTag.isNotBlank()) "${plaque.seasonTag} • ${plaque.matchupSummary}" else plaque.matchupSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Open Book →",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }
}
