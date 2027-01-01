package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.AutoAudioBriefingTrack
import com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.MeritBadgeWorkbookRecord
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.QuickJumpResultItem
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.domain.WorkspaceRoleProfile
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.ProSapphire
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

/**
 * v28.0.0 Major Wave 5:
 * 1. Sub-10ms Universal Quick-Jump Spotlight Search (`⌘` Bar in App Header) + Progressive Workspace Role Profiles!
 * 2. Android Auto Hands-Free Drive-Home Gameday Audio Hub Preview & Instant Playback Sheet!
 */
@Composable
fun UniversalQuickJumpSheet(
    teams: List<TeamModel>,
    games: List<GameModel>,
    passportVisits: List<BallparkPassportVisit>,
    meritRecords: List<MeritBadgeWorkbookRecord>,
    activeRoleProfile: String,
    onSelectRoleProfile: (String) -> Unit,
    onTriggerResult: (QuickJumpResultItem) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }

    val results = remember(query, teams, games, passportVisits, meritRecords, activeRoleProfile) {
        ScoreEngine.searchUniversalQuickJump(
            query = query,
            teams = teams,
            games = games,
            passportVisits = passportVisits,
            meritRecords = meritRecords,
            roleProfile = activeRoleProfile,
            limit = 28,
        )
    }

    val activeProfileTuple = remember(activeRoleProfile) {
        val norm = WorkspaceRoleProfile.normalize(activeRoleProfile)
        WorkspaceRoleProfile.ALL_PROFILES.firstOrNull { it.first == norm } ?: WorkspaceRoleProfile.ALL_PROFILES.first()
    }

    ProBottomSheet(
        title = "⌘ Quick-Jump Spotlight & Role Workspace",
        subtitle = "Sub-10ms Offline Search: Clubs, Athletes, Games, Rules, Passport, Merit Badges & Tools",
        onDismiss = onDismiss,
    ) {
        // 1-Tap Progressive Workspace Role Switcher (keeps 4-tab dock uncluttered!)
        BentoCard(contentPadding = PaddingValues(12.dp)) {
            Text(
                text = "Active Workspace Role: ${activeProfileTuple.second}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = activeProfileTuple.third,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WorkspaceRoleProfile.ALL_PROFILES.forEach { (roleId, roleLabel, _) ->
                    FilterChip(
                        selected = WorkspaceRoleProfile.normalize(activeRoleProfile) == roleId,
                        onClick = { onSelectRoleProfile(roleId) },
                        label = { Text(roleLabel) },
                    )
                }
            }
        }

        ModernTextField(
            value = query,
            onValueChange = { query = it },
            label = "Search athlete (#7 Chase), club, game date, rule (OBR 6.03), ballpark or tool...",
            modifier = Modifier.fillMaxWidth(),
        )

        if (results.isEmpty()) {
            TonalListTile {
                Text(
                    text = "No offline records matched \"$query\". Try searching a jersey #, club name, rule keyword (Infield Fly, Reg VI), or tool.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            results.forEach { item ->
                val (badgeBg, badgeFg) = when (item.category) {
                    "TOOL" -> Gold400 to Turf950
                    "GAME" -> BallEmerald to Turf950
                    "CLUB", "ATHLETE" -> ProSapphire to Color.White
                    else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                }
                TonalListTile(
                    onClick = { onTriggerResult(item) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusCapsule(
                                    text = item.category,
                                    containerColor = badgeBg,
                                    contentColor = badgeFg,
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AndroidAutoAudioHubSheet(
    games: List<GameModel>,
    pitchRules: PitchRulesConfig,
    proGames: List<ScheduledProGame>,
    favoriteMlbIds: Set<Int>,
    onSpeakBriefing: (AutoAudioBriefingTrack) -> Unit,
    onStopAudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tracks = remember(games, pitchRules, proGames, favoriteMlbIds) {
        ScoreEngine.buildAutoAudioBriefingCatalog(
            games = games,
            pitchRules = pitchRules,
            proGames = proGames,
            favoriteMlbIds = favoriteMlbIds,
        )
    }

    ProBottomSheet(
        title = "Android Auto Drive-Home Audio Hub",
        subtitle = "Hands-Free Car Dashboard MediaBrowserService • Youth Box-Score Recaps & Keystone PA Scores",
        onDismiss = onDismiss,
    ) {
        ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
            StatusCapsule(
                text = "🚗 ANDROID AUTO MEDIABROWSERSERVICE READY",
                containerColor = Gold400,
                contentColor = Turf950,
            )
            Text(
                text = "Hands-Free Post-Game Radio Recaps in Your Car",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Plug in or connect wirelessly to Android Auto and open Diamond Scorekeeper in your car media launcher — or tap any track below to listen right now.",
                style = MaterialTheme.typography.labelSmall,
                color = Turf100,
            )
            SmallActionPill(
                text = "⏹ Stop Spoken Audio",
                containerColor = Color.White.copy(alpha = 0.16f),
                contentColor = Color.White,
                onClick = onStopAudio,
            )
        }

        tracks.forEach { trk ->
            TonalListTile(
                onClick = { onSpeakBriefing(trk) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = trk.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${trk.subtitle} • ~${trk.durationEstimateSec}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SmallActionPill(
                        text = "Play",
                        icon = Icons.Rounded.PlayArrow,
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                        onClick = { onSpeakBriefing(trk) },
                    )
                }
            }
        }
    }
}
