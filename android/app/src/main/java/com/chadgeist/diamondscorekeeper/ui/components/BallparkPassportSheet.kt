package com.chadgeist.diamondscorekeeper.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material3.FilterChip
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
import com.chadgeist.diamondscorekeeper.domain.BallparkDimensionsCatalog
import com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.network.PinnedOfflineProBoxScore
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950

data class OfficialBallparkVenue(
    val venueId: String,
    val levelBadge: String, // "MLB" | "PA MiLB"
    val clubName: String,
    val ballparkName: String,
    val cityState: String,
)

object BallparkPassportCatalog {
    val ALL_30_MLB_PARKS: List<OfficialBallparkVenue> = listOf(
        OfficialBallparkVenue("mlb_phi", "MLB", "Philadelphia Phillies", "Citizens Bank Park", "Philadelphia, PA"),
        OfficialBallparkVenue("mlb_pit", "MLB", "Pittsburgh Pirates", "PNC Park", "Pittsburgh, PA"),
        OfficialBallparkVenue("mlb_bal", "MLB", "Baltimore Orioles", "Oriole Park at Camden Yards", "Baltimore, MD"),
        OfficialBallparkVenue("mlb_wsh", "MLB", "Washington Nationals", "Nationals Park", "Washington, DC"),
        OfficialBallparkVenue("mlb_nyy", "MLB", "New York Yankees", "Yankee Stadium", "Bronx, NY"),
        OfficialBallparkVenue("mlb_nym", "MLB", "New York Mets", "Citi Field", "Queens, NY"),
        OfficialBallparkVenue("mlb_bos", "MLB", "Boston Red Sox", "Fenway Park", "Boston, MA"),
        OfficialBallparkVenue("mlb_tor", "MLB", "Toronto Blue Jays", "Rogers Centre", "Toronto, ON"),
        OfficialBallparkVenue("mlb_tb", "MLB", "Tampa Bay Rays", "Tropicana Field", "St. Petersburg, FL"),
        OfficialBallparkVenue("mlb_atl", "MLB", "Atlanta Braves", "Truist Park", "Atlanta, GA"),
        OfficialBallparkVenue("mlb_mia", "MLB", "Miami Marlins", "loanDepot park", "Miami, FL"),
        OfficialBallparkVenue("mlb_cle", "MLB", "Cleveland Guardians", "Progressive Field", "Cleveland, OH"),
        OfficialBallparkVenue("mlb_cin", "MLB", "Cincinnati Reds", "Great American Ball Park", "Cincinnati, OH"),
        OfficialBallparkVenue("mlb_det", "MLB", "Detroit Tigers", "Comerica Park", "Detroit, MI"),
        OfficialBallparkVenue("mlb_chc", "MLB", "Chicago Cubs", "Wrigley Field", "Chicago, IL"),
        OfficialBallparkVenue("mlb_cws", "MLB", "Chicago White Sox", "Rate Field", "Chicago, IL"),
        OfficialBallparkVenue("mlb_mil", "MLB", "Milwaukee Brewers", "American Family Field", "Milwaukee, WI"),
        OfficialBallparkVenue("mlb_min", "MLB", "Minnesota Twins", "Target Field", "Minneapolis, MN"),
        OfficialBallparkVenue("mlb_stl", "MLB", "St. Louis Cardinals", "Busch Stadium", "St. Louis, MO"),
        OfficialBallparkVenue("mlb_kc", "MLB", "Kansas City Royals", "Kauffman Stadium", "Kansas City, MO"),
        OfficialBallparkVenue("mlb_hou", "MLB", "Houston Astros", "Daikin Park", "Houston, TX"),
        OfficialBallparkVenue("mlb_tex", "MLB", "Texas Rangers", "Globe Life Field", "Arlington, TX"),
        OfficialBallparkVenue("mlb_col", "MLB", "Colorado Rockies", "Coors Field", "Denver, CO"),
        OfficialBallparkVenue("mlb_az", "MLB", "Arizona Diamondbacks", "Chase Field", "Phoenix, AZ"),
        OfficialBallparkVenue("mlb_lad", "MLB", "Los Angeles Dodgers", "Dodger Stadium", "Los Angeles, CA"),
        OfficialBallparkVenue("mlb_laa", "MLB", "Los Angeles Angels", "Angel Stadium", "Anaheim, CA"),
        OfficialBallparkVenue("mlb_sd", "MLB", "San Diego Padres", "Petco Park", "San Diego, CA"),
        OfficialBallparkVenue("mlb_sf", "MLB", "San Francisco Giants", "Oracle Park", "San Francisco, CA"),
        OfficialBallparkVenue("mlb_sea", "MLB", "Seattle Mariners", "T-Mobile Park", "Seattle, WA"),
        OfficialBallparkVenue("mlb_ath", "MLB", "Athletics", "Sutter Health Park", "West Sacramento, CA"),
    )

    val PA_AND_REGIONAL_PARKS: List<OfficialBallparkVenue> = listOf(
        OfficialBallparkVenue("milb_lhv", "PA MiLB", "Lehigh Valley IronPigs (AAA)", "Coca-Cola Park", "Allentown, PA"),
        OfficialBallparkVenue("milb_alt", "PA MiLB", "Altoona Curve (AA)", "PeoplesNatural Gas Field", "Altoona, PA"),
        OfficialBallparkVenue("milb_hbg", "PA MiLB", "Harrisburg Senators (AA)", "FNB Field", "Harrisburg, PA"),
        OfficialBallparkVenue("milb_rea", "PA MiLB", "Reading Fightin Phils (AA)", "FirstEnergy Stadium", "Reading, PA"),
        OfficialBallparkVenue("milb_swb", "PA MiLB", "Scranton/WB RailRiders (AAA)", "PNC Field", "Moosic, PA"),
        OfficialBallparkVenue("milb_eri", "PA MiLB", "Erie SeaWolves (AA)", "UPMC Park", "Erie, PA"),
        OfficialBallparkVenue("milb_lan", "PA MiLB", "Lancaster Stormers", "Penn Medicine Park", "Lancaster, PA"),
        OfficialBallparkVenue("ll_wms", "PA Historic", "Little League World Series", "Howard J. Lamade Stadium", "South Williamsport, PA"),
    )
}

/**
 * v14.0.0: Family MLB, PA MiLB & Tournament Ballpark Passport Sheet.
 * Starts 100% clean (0 pre-checked visits!) — tracks real stadium visits, dates, scores & family seat memories
 * completely offline in Room SQLite with zero MLB login or ads.
 */
@Composable
fun BallparkPassportSheet(
    visits: List<BallparkPassportVisit>,
    pinnedOfflineBoxes: List<PinnedOfflineProBoxScore> = emptyList(),
    onSaveVisit: (BallparkPassportVisit) -> Unit,
    onDeleteVisit: (String) -> Unit,
    onOpenOfficialSlateForDate: ((String) -> Unit)? = null,
    onOpenPinnedOfflineBox: ((Long) -> Unit)? = null,
    onDeletePinnedOfflineBox: ((Long) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var filterTab by remember { mutableStateOf("MLB") } // "MLB" | "PA" | "VISITED" | "OFFLINE_BOXES" | "CUSTOM"
    var searchQuery by remember { mutableStateOf("") }
    var activeVenueToStamp by remember { mutableStateOf<OfficialBallparkVenue?>(null) }

    val visitedById = remember(visits) { visits.associateBy { it.venueId } }
    val mlbVisitedCount = remember(visits) {
        BallparkPassportCatalog.ALL_30_MLB_PARKS.count { it.venueId in visitedById }
    }

    ProBottomSheet(
        title = "Family Ballpark Passport",
        subtitle = "100% Offline MLB, PA MiLB & Travel Complex Stadium Tracker",
        onDismiss = onDismiss,
    ) {
        ExpressiveHeroCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    StatusCapsule(
                        text = "$mlbVisitedCount / 30 MLB BALLPARKS STAMPED",
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${visits.size} Total Ballparks Visited",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Tap any ballpark below to stamp a real game date, score & family memory.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Turf100,
                    )
                }
                RadialStatGauge(
                    valuePct = ((mlbVisitedCount * 100) / 30).coerceIn(0, 100),
                    label = "30 MLB",
                    centerText = "$mlbVisitedCount/30",
                    accentColor = BallEmerald,
                    size = 66.dp,
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "MLB" to "30 MLB Parks ($mlbVisitedCount/30)",
                "PA" to "PA MiLB & Williamsport",
                "VISITED" to "Stamped (${visits.size})",
                "OFFLINE_BOXES" to "📌 Offline Box Scores (${pinnedOfflineBoxes.size})",
                "CUSTOM" to "+ Custom Park",
            ).forEach { (code, lbl) ->
                FilterChip(
                    selected = filterTab == code,
                    onClick = { filterTab = code },
                    label = { Text(lbl) },
                )
            }
        }

        // Inline Stamp Editor when a venue is tapped
        activeVenueToStamp?.let { venue ->
            val existing = visitedById[venue.venueId]
            var visitDate by remember(venue.venueId) { mutableStateOf(existing?.visitedDate ?: ScoreEngine.todayIso()) }
            var matchup by remember(venue.venueId) { mutableStateOf(existing?.matchupAndScore.orEmpty()) }
            var notes by remember(venue.venueId) { mutableStateOf(existing?.memoryNotes.orEmpty()) }
            var stampPhotos by remember(venue.venueId, existing?.photoUris) {
                mutableStateOf(existing?.photoUris.orEmpty())
            }

            TonalListTile {
                Text(
                    text = "Stamp Visit: ${venue.ballparkName} (${venue.clubName})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                BallparkDimensionsCatalog.lookupByVenueOrClub(venue.venueId)?.let { dims ->
                    BallparkWallOverlayCard(dims = dims)
                }
                DatePickerPillField(
                    label = "Visit Date",
                    dateIso = visitDate,
                    onDateSelected = { visitDate = it },
                )
                ModernTextField(
                    value = matchup,
                    onValueChange = { matchup = it },
                    label = "Matchup & Final Score (optional, e.g. Phillies 6, Pirates 4)",
                    modifier = Modifier.fillMaxWidth(),
                )
                ModernTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Seats / Family Memory (optional, e.g. Sec 114 w/ Alyssa, Aubree & Chase)",
                    modifier = Modifier.fillMaxWidth(),
                )
                LocalPhotoScrapbookCard(
                    title = "Ballpark Scrapbook Photos (${stampPhotos.size})",
                    subtitle = "Attach real gallery photos from your ballpark visit (100% offline)",
                    ownerKey = venue.venueId,
                    photoPaths = stampPhotos,
                    onAddPersistedPhoto = { p -> stampPhotos = stampPhotos + p },
                    onRemovePhoto = { p -> stampPhotos = stampPhotos.filterNot { it == p } },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressivePrimaryButton(
                        text = "Save Passport Stamp",
                        icon = Icons.Rounded.Check,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSaveVisit(
                                BallparkPassportVisit(
                                    venueId = venue.venueId,
                                    levelBadge = venue.levelBadge,
                                    clubName = venue.clubName,
                                    ballparkName = venue.ballparkName,
                                    cityState = venue.cityState,
                                    visitedDate = visitDate,
                                    matchupAndScore = matchup.trim(),
                                    memoryNotes = notes.trim(),
                                    photoUris = stampPhotos,
                                    pinnedGamePk = existing?.pinnedGamePk ?: 0L,
                                )
                            )
                            activeVenueToStamp = null
                        },
                    )
                    SmallActionPill(text = "Cancel", onClick = { activeVenueToStamp = null })
                }
            }
        }

        when (filterTab) {
            "CUSTOM" -> {
                var customPark by remember { mutableStateOf("") }
                var customCity by remember { mutableStateOf("") }
                var customDate by remember { mutableStateOf(ScoreEngine.todayIso()) }
                var customNotes by remember { mutableStateOf("") }

                TonalListTile {
                    Text("Stamp Custom Tournament Complex or MiLB Park", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    ModernTextField(
                        value = customPark,
                        onValueChange = { customPark = it },
                        label = "Ballpark / Complex Name (e.g. Ripken Experience Aberdeen)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = customCity,
                        onValueChange = { customCity = it },
                        label = "City, State",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DatePickerPillField(
                        label = "Visit Date",
                        dateIso = customDate,
                        onDateSelected = { customDate = it },
                    )
                    ModernTextField(
                        value = customNotes,
                        onValueChange = { customNotes = it },
                        label = "Tournament / Score / Family Memory",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExpressivePrimaryButton(
                        text = "Add to Passport",
                        icon = Icons.Rounded.Add,
                        enabled = customPark.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onSaveVisit(
                                BallparkPassportVisit(
                                    venueId = "custom_${System.currentTimeMillis()}",
                                    levelBadge = "TRAVEL",
                                    clubName = "Tournament / Custom Park",
                                    ballparkName = customPark.trim(),
                                    cityState = customCity.trim(),
                                    visitedDate = customDate,
                                    memoryNotes = customNotes.trim(),
                                )
                            )
                            customPark = ""
                            customCity = ""
                            customNotes = ""
                            filterTab = "VISITED"
                        },
                    )
                }
            }

            "OFFLINE_BOXES" -> {
                if (pinnedOfflineBoxes.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = "No attended pro box scores pinned offline yet — open any Phillies, Pirates, IronPigs, Curve, or MLB game in Pro Hub -> Game Center and tap '📌 Pin Box Score Offline Forever'!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    pinnedOfflineBoxes.forEach { box ->
                        TonalListTile(
                            onClick = if (onOpenPinnedOfflineBox != null) ({ onOpenPinnedOfflineBox(box.gamePk) }) else null,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StatusCapsule(
                                        text = "📌 OFFLINE FOREVER • ${box.dateIso.ifBlank { "SAVED" }}",
                                        containerColor = Gold400,
                                        contentColor = Turf950,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = box.headlineScore,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "${box.venueName} • ${box.detail.awayBatters.size + box.detail.homeBatters.size} batters & ${box.detail.scoringPlays.size} scoring plays stored in Room SQLite",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (onOpenPinnedOfflineBox != null) {
                                        SmallActionPill(
                                            text = "Open",
                                            containerColor = BallEmerald,
                                            contentColor = Turf950,
                                            onClick = { onOpenPinnedOfflineBox(box.gamePk) },
                                        )
                                    }
                                    if (onDeletePinnedOfflineBox != null) {
                                        SmallActionPill(
                                            text = "Del",
                                            icon = Icons.Rounded.Delete,
                                            onClick = { onDeletePinnedOfflineBox(box.gamePk) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "VISITED" -> {
                if (visits.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = "No ballparks stamped yet — tap any MLB or PA MiLB stadium to log your first real visit!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    visits.sortedByDescending { it.visitedDate }.forEach { v ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StatusCapsule(text = "${v.levelBadge} • STAMPED ${v.visitedDate}", containerColor = BallEmerald, contentColor = Turf950)
                                    Spacer(Modifier.height(3.dp))
                                    Text("${v.ballparkName} (${v.cityState})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                    if (v.clubName.isNotBlank()) {
                                        Text(v.clubName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                    if (v.matchupAndScore.isNotBlank()) {
                                        Text(v.matchupAndScore, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (v.memoryNotes.isNotBlank()) {
                                        Text(v.memoryNotes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (v.photoUris.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            v.photoUris.forEach { pPath ->
                                                AsyncImage(
                                                    model = if (pPath.startsWith("/")) File(pPath) else pPath,
                                                    contentDescription = "Ballpark Memory Photo",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .width(88.dp)
                                                        .height(66.dp)
                                                        .clip(RoundedCornerShape(10.dp)),
                                                )
                                            }
                                        }
                                    }
                                    if (v.pinnedGamePk > 0L && onOpenPinnedOfflineBox != null) {
                                        Spacer(Modifier.height(5.dp))
                                        SmallActionPill(
                                            text = "📌 Open Offline Saved Box Score →",
                                            icon = Icons.Rounded.SportsBaseball,
                                            containerColor = BallEmerald,
                                            contentColor = Turf950,
                                            onClick = { onOpenPinnedOfflineBox(v.pinnedGamePk) },
                                        )
                                    }
                                    if (onOpenOfficialSlateForDate != null && v.visitedDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && v.levelBadge in setOf("MLB", "PA MiLB", "AAA", "AA", "A+")) {
                                        Spacer(Modifier.height(5.dp))
                                        SmallActionPill(
                                            text = "Official Box Score (${v.visitedDate}) →",
                                            icon = Icons.Rounded.SportsBaseball,
                                            containerColor = Gold400,
                                            contentColor = Turf950,
                                            onClick = { onOpenOfficialSlateForDate(v.visitedDate) },
                                        )
                                    }
                                }
                                SmallActionPill(
                                    text = "Del",
                                    icon = Icons.Rounded.Delete,
                                    onClick = { onDeleteVisit(v.venueId) },
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                ModernTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Search ballpark, club, or city",
                    modifier = Modifier.fillMaxWidth(),
                )
                val baseList = if (filterTab == "PA") BallparkPassportCatalog.PA_AND_REGIONAL_PARKS else BallparkPassportCatalog.ALL_30_MLB_PARKS
                val q = searchQuery.trim().lowercase()
                val shown = if (q.isEmpty()) baseList else baseList.filter {
                    it.ballparkName.lowercase().contains(q) ||
                        it.clubName.lowercase().contains(q) ||
                        it.cityState.lowercase().contains(q)
                }

                shown.forEach { venue ->
                    val visit = visitedById[venue.venueId]
                    TonalListTile(onClick = { activeVenueToStamp = venue }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(venue.ballparkName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                Text("${venue.clubName} • ${venue.cityState}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                BallparkDimensionsCatalog.lookupByVenueOrClub(venue.venueId)?.let { dims ->
                                    Text(
                                        text = "${dims.dimensionsStripText}  •  ${dims.wallHeightsStripText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (visit != null) {
                                    val detail = listOf(visit.visitedDate, visit.matchupAndScore, visit.memoryNotes).filter { it.isNotBlank() }.joinToString(" • ")
                                    Text("✓ Visited: $detail", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    if (onOpenOfficialSlateForDate != null && visit.visitedDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                                        Spacer(Modifier.height(4.dp))
                                        SmallActionPill(
                                            text = "Open ${visit.visitedDate} Official Box Score →",
                                            icon = Icons.Rounded.SportsBaseball,
                                            containerColor = Gold400,
                                            contentColor = Turf950,
                                            onClick = { onOpenOfficialSlateForDate(visit.visitedDate) },
                                        )
                                    }
                                }
                            }
                            SmallActionPill(
                                text = if (visit != null) "Stamped ✓" else "Stamp",
                                icon = if (visit != null) Icons.Rounded.CheckCircle else Icons.Rounded.Place,
                                containerColor = if (visit != null) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = if (visit != null) Turf950 else MaterialTheme.colorScheme.onSurface,
                                onClick = { activeVenueToStamp = venue },
                            )
                        }
                    }
                }
            }
        }
    }
}
