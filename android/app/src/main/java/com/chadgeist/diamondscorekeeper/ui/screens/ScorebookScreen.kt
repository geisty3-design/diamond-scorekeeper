package com.chadgeist.diamondscorekeeper.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameCatcherScorecardRow
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.ScorebookCell
import com.chadgeist.diamondscorekeeper.domain.SideDerivedState
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.DiamondTab
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.AnimatedScoreNumber
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.ErrorExtraPitchesArmAuditCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressiveHeroCard
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.LocalPhotoScrapbookCard
import com.chadgeist.diamondscorekeeper.ui.components.PlayerPortraitAvatar
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.RadialStatGauge
import com.chadgeist.diamondscorekeeper.ui.components.SavantZoneHeatmapCard
import com.chadgeist.diamondscorekeeper.ui.components.ScorebookDiscrepancySheet
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.SpokenRadioRecapPlayerCard
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TeamCrestBadge
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.UmpireZoneReportSheet
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.ProSapphire
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor
import com.chadgeist.diamondscorekeeper.util.AnimatedGameStoryMp4Exporter
import com.chadgeist.diamondscorekeeper.util.BurnedScorebugMp4Exporter
import com.chadgeist.diamondscorekeeper.util.CsvStatsExporter
import com.chadgeist.diamondscorekeeper.util.GameHandoffManager
import com.chadgeist.diamondscorekeeper.util.HighlightCardExporter
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter
import com.chadgeist.diamondscorekeeper.util.VideoHighlightReelExtractor
import kotlin.math.max

@Composable
fun ScorebookScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    val game = state.activeGame
    val st = state.activeDerived
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showExportsSheet by remember { mutableStateOf(false) }
    var showUmpireZoneSheet by remember { mutableStateOf(false) }
    var showDiscrepancySheet by remember { mutableStateOf(false) }
    var exportingBookmarkId by remember { mutableStateOf("") }

    if (game == null || st == null) {
        val recentGame = state.games.firstOrNull { it.status == "live" } ?: state.games.firstOrNull()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BentoCard {
                Text("No Scorebook Open", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Start a new game or reopen a saved game to view its traditional diamond paper scorebook, box score, radio recap, and PDF exports.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExpressivePrimaryButton(
                    text = "Set Up New Game",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { vm.selectTab(DiamondTab.NEW_GAME) },
                )
                if (recentGame != null) {
                    SmallActionPill(
                        text = "Open ${recentGame.away.shortName} @ ${recentGame.home.shortName}",
                        icon = Icons.Rounded.PlayArrow,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = { vm.selectGame(recentGame.id, DiamondTab.SCOREBOOK) },
                    )
                }
            }
        }
        return
    }

    var subTab by remember { mutableStateOf("paper") } // "paper" | "box" | "awards" | "recap"
    var sideTab by remember { mutableStateOf("away") }
    var isRenderingAnimatedStoryMp4 by remember { mutableStateOf(false) }
    val insights = remember(game, st) { ScoreEngine.buildPostGameInsights(game, st) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Unified Live & Scorebook Workspace Switcher
        SegmentedPillRow(
            options = listOf(
                "live" to "⚾ Live Scorepad",
                "book" to "📖 Book & Recap",
            ),
            selected = "book",
            onSelect = { mode ->
                if (mode == "live") vm.selectTab(DiamondTab.LIVE)
            },
        )

        // Photographic Broadcast Scoreboard Hero Banner
        ExpressiveHeroCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusCapsule(
                    text = if (st.isOver) st.endReason.ifBlank { "FINAL" }.uppercase() else "LIVE • ${if (st.half == "top") "▲" else "▼"}${st.inning}",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                val metaParts = buildList {
                    add(game.date)
                    if (game.location.isNotBlank()) add(game.location)
                    if (game.rules.weatherSummary.isNotBlank()) {
                        val wWind = if (game.rules.windMph > 0) " (${game.rules.windMph}mph ${game.rules.windDirLabel})" else ""
                        add("${game.rules.weatherSummary}$wWind")
                    }
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = Turf100,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TeamCrestBadge(st.away.shortName, st.away.colorHex, size = 42.dp)
                    Column {
                        Text(st.away.shortName, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        Text("${st.away.hits}H • ${st.away.errors}E", style = MaterialTheme.typography.labelSmall, color = Turf100)
                    }
                }
                AnimatedScoreNumber(score = st.away.runs, style = MaterialTheme.typography.headlineLarge, color = Gold400)
                Text("—", style = MaterialTheme.typography.titleLarge, color = Turf100)
                AnimatedScoreNumber(score = st.home.runs, style = MaterialTheme.typography.headlineLarge, color = Gold400)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(st.home.shortName, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        Text("${st.home.hits}H • ${st.home.errors}E", style = MaterialTheme.typography.labelSmall, color = Turf100)
                    }
                    TeamCrestBadge(st.home.shortName, st.home.colorHex, size = 42.dp)
                }
            }
        }

        // Clean 3-Control Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressivePrimaryButton(
                text = "Paper Book PDF",
                icon = Icons.Rounded.PictureAsPdf,
                modifier = Modifier.weight(1f),
                onClick = {
                    PdfScorebookExporter.generateAndSharePdf(context, game)
                        .onFailure { vm.showToast("PDF export error: ${it.message}") }
                },
            )
            SmallActionPill(
                text = "Ump Zone",
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = { showUmpireZoneSheet = true },
            )
            SmallActionPill(
                text = "Exports",
                icon = Icons.Rounded.IosShare,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = { showExportsSheet = true },
            )
            SmallActionPill(
                text = "Pad",
                icon = Icons.Rounded.PlayArrow,
                onClick = { vm.selectTab(DiamondTab.LIVE) },
            )
        }

        SegmentedPillRow(
            options = listOf(
                "paper" to "Book",
                "box" to "Box",
                "counts" to "Counts",
                "zones" to "9-Zone",
                "awards" to "Awards",
                "recap" to "Story",
            ),
            selected = subTab,
            onSelect = { subTab = it },
        )

        when (subTab) {
            "paper" -> {
                SegmentedPillRow(
                    options = listOf(
                        "away" to "${st.away.shortName} (${st.away.runs}R)",
                        "home" to "${st.home.shortName} (${st.home.runs}R)",
                    ),
                    selected = sideTab,
                    onSelect = { sideTab = it },
                )
                val activeSide = if (sideTab == "away") st.away else st.home
                PaperScorebookGridCard(st = st, side = activeSide)
            }

            "box" -> {
                val errorArmAudit = remember(game) { ScoreEngine.computeErrorExtraPitchesAudit(game) }
                SideBoxScoreCard(side = st.away, role = "VISITOR")
                SideBoxScoreCard(side = st.home, role = "HOME")
                ErrorExtraPitchesArmAuditCard(audit = errorArmAudit)
                CatcherDefensiveCommandCard(
                    game = game,
                    teams = state.teams,
                    onSavePopTime = { teamId, playerId, popSec ->
                        vm.recordPlayerPopTime(teamId, playerId, popSec)
                    },
                )
                GameFieldingBoxCard(game = game, st = st)
            }

            "counts" -> {
                CountLeverageAnalyticsSection(
                    game = game,
                    st = st,
                    sideTab = sideTab,
                    onSelectSide = { sideTab = it },
                )
            }

            "awards" -> {
                // Visual Telemetry Ring Gauges (Zero Wall-of-Text!)
                BentoCard {
                    Text("Game Execution Telemetry", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        RadialStatGauge(
                            valuePct = insights.firstPitchStrikePct,
                            label = "0-0 Strike %",
                            accentColor = if (insights.firstPitchStrikePct >= 56) BallEmerald else StrikeAmber,
                        )
                        RadialStatGauge(
                            valuePct = insights.qualityAtBatPct,
                            label = "Quality AB %",
                            accentColor = Gold400,
                        )
                        RadialStatGauge(
                            valuePct = insights.cleanDefensePct,
                            label = "Clean Defense",
                            accentColor = BallEmerald,
                        )
                    }
                }

                // Photographic Game-Ball Trading Cards
                insights.awards.forEach { award ->
                    ExpressiveHeroCard(useMacroBaseballPhoto = true, contentPadding = PaddingValues(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                PlayerPortraitAvatar(
                                    playerId = award.playerId,
                                    number = award.number,
                                    teamColorHex = award.colorHex,
                                    photoUri = award.photoUri,
                                    size = 64.dp,
                                    cornerRadius = 18.dp,
                                )
                                Column {
                                    StatusCapsule(text = award.awardTitle, containerColor = Gold400, contentColor = Turf950)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = award.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "${award.teamShort} • ${award.statLine}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Gold400,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            SmallActionPill(
                                text = "Share",
                                icon = Icons.Rounded.Share,
                                containerColor = Gold400,
                                contentColor = Turf950,
                                onClick = {
                                    HighlightCardExporter.shareGameBallAwardPng(
                                        context = context,
                                        award = award,
                                        gameDate = game.date,
                                        matchupLabel = "${st.away.shortName} @ ${st.home.shortName}",
                                    ).onFailure { vm.showToast("Export error: ${it.message}") }
                                },
                            )
                        }
                    }
                }

                // 3 Crisp Practice Prescription Cards
                BentoCard {
                    Text("Next Practice Focus", style = MaterialTheme.typography.titleMedium)
                    insights.drills.forEach { d ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(d.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                                    Text(d.drillTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                StatusCapsule(
                                    text = d.metricBadge,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            "zones" -> {
                val activeSide = if (sideTab == "away") st.away else st.home
                SegmentedPillRow(
                    options = listOf(
                        "away" to st.away.shortName,
                        "home" to st.home.shortName,
                    ),
                    selected = sideTab,
                    onSelect = { sideTab = it },
                )
                var selectedZonePid by remember(sideTab, activeSide.lineup) {
                    mutableStateOf(activeSide.lineup.firstOrNull()?.playerId.orEmpty())
                }
                var zoneRole by remember { mutableStateOf("batting") }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    activeSide.lineup.forEach { sl ->
                        val active = sl.playerId == selectedZonePid
                        SmallActionPill(
                            text = "#${sl.number} ${sl.name.substringAfterLast(' ')}",
                            containerColor = if (active) Gold400 else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (active) Turf950 else MaterialTheme.colorScheme.onSurface,
                            onClick = { selectedZonePid = sl.playerId },
                        )
                    }
                }
                SegmentedPillRow(
                    options = listOf("batting" to "Hitting Zones", "pitching" to "Pitching Zones"),
                    selected = zoneRole,
                    onSelect = { zoneRole = it },
                )
                val targetSlot = activeSide.findPlayer(selectedZonePid) ?: activeSide.lineup.firstOrNull()
                if (targetSlot != null) {
                    val tempPlayer = PlayerModel(
                        id = targetSlot.playerId,
                        number = targetSlot.number,
                        name = targetSlot.name,
                        age = targetSlot.age,
                        bats = targetSlot.bats,
                        throwsHand = targetSlot.throwsHand,
                        primaryPos = targetSlot.primaryPos,
                    )
                    val tempTeam = TeamModel(
                        id = activeSide.teamId ?: "game_side",
                        name = activeSide.name,
                        shortName = activeSide.shortName,
                        colorHex = activeSide.colorHex,
                    )
                    val hm = remember(targetSlot.playerId, zoneRole, game) {
                        ScoreEngine.buildYouthPlayerZoneHeatmap(tempPlayer, tempTeam, listOf(game), zoneRole)
                    }
                    SavantZoneHeatmapCard(heatmap = hm)
                }
            }

            "recap" -> {
                val awayTmObj = remember(state.teams, game.away.teamId) { state.teams.find { it.id == game.away.teamId } }
                val homeTmObj = remember(state.teams, game.home.teamId) { state.teams.find { it.id == game.home.teamId } }
                val gamePhotos = remember(state.gameScrapbookPhotos, game.id) {
                    state.gameScrapbookPhotos.filter { it.gameId == game.id }.map { it.photoUri }
                }
                val gameBookmarks = remember(state.highlightBookmarks, game.id) {
                    state.highlightBookmarks.filter { it.gameId == game.id }
                }

                // v21.0.0 Wave 4: Spoken Post-Game Radio Box-Score Recap (TTS Audio Player)
                SpokenRadioRecapPlayerCard(game = game, st = st)

                WinProbabilityGraphCard(
                    game = game,
                    awayColorHex = st.away.colorHex,
                    homeColorHex = st.home.colorHex,
                )
                val beatStory = remember(game, st) { ScoreEngine.buildBeatWriterGameRecap(game, st) }
                val bandRecap = remember(game, st) { ScoreEngine.formatBandRecap(game, st) }
                val fullBeatArticle = remember(beatStory) {
                    buildString {
                        appendLine("📰 ${beatStory.headline}")
                        appendLine(beatStory.dateline)
                        appendLine()
                        beatStory.paragraphs.forEach { p ->
                            appendLine(p)
                            appendLine()
                        }
                        if (beatStory.topStars.isNotEmpty()) {
                            appendLine("⭐ Three Stars:")
                            beatStory.topStars.forEach { s -> appendLine("• $s") }
                        }
                    }.trim()
                }

                // 1. Sports-Page Beat-Writer Newspaper Article Card + Final Score Social Poster
                ExpressiveHeroCard(useMacroBaseballPhoto = true) {
                    StatusCapsule(text = "DIAMOND SPORTS DESK • BEAT STORY", containerColor = Gold400, contentColor = Turf950)
                    Text(
                        text = beatStory.headline,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = beatStory.dateline,
                        style = MaterialTheme.typography.labelSmall,
                        color = Turf100,
                    )
                    ExpressivePrimaryButton(
                        text = "Final Score & Top 3 Performers Poster (.PNG)",
                        icon = Icons.Rounded.PhotoCamera,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            HighlightCardExporter.generateAndShareFinalScoreTopPerformersPoster(
                                context = context,
                                game = game,
                                awayTeam = awayTmObj,
                                homeTeam = homeTmObj,
                            ).onFailure { vm.showToast("Poster error: ${it.message}") }
                        },
                    )
                    SmallActionPill(
                        text = "Share Newspaper Story + Line-Score Bundle",
                        icon = Icons.Rounded.Share,
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                        onClick = {
                            HighlightCardExporter.generateAndShareSportsPageBundle(context, game)
                                .onFailure { vm.showToast("Graphic error: ${it.message}") }
                        },
                    )
                    ExpressivePrimaryButton(
                        text = if (isRenderingAnimatedStoryMp4) "Encoding 720p Animated Story (.MP4)..." else "🎬 Export No-Camera Animated Game Story (.MP4)",
                        icon = Icons.Rounded.Movie,
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                        enabled = !isRenderingAnimatedStoryMp4,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            isRenderingAnimatedStoryMp4 = true
                            vm.showToast("Rendering animated line score, win-prob curve & spray arcs (.MP4)...")
                            scope.launch {
                                val res = AnimatedGameStoryMp4Exporter.generateAndShareGameStoryMp4(context, game)
                                isRenderingAnimatedStoryMp4 = false
                                res.onFailure { vm.showToast("Animated MP4 error: ${it.message}") }
                            }
                        },
                    )
                }

                // v21.0.0 Wave 4: Bookmarked Burned-In Scorebug .MP4 Highlight Clips
                if (gameBookmarks.isNotEmpty()) {
                    BentoCard {
                        Text("★ Bookmarked Scorebug Video Highlights", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        gameBookmarks.forEach { bm ->
                            val isBusy = exportingBookmarkId == bm.id
                            TonalListTile {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(bm.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text("Trim Window: ${bm.startMs / 1000}s – ${bm.endMs / 1000}s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    SmallActionPill(
                                        text = if (isBusy) "Encoding..." else "Burn Scorebug .MP4",
                                        containerColor = Gold400,
                                        contentColor = Turf950,
                                        enabled = exportingBookmarkId.isEmpty(),
                                        onClick = {
                                            exportingBookmarkId = bm.id
                                            vm.showToast("Burning live scorebug graphic into .MP4 highlight clip...")
                                            scope.launch {
                                                val res = BurnedScorebugMp4Exporter.exportBurnedScorebugClip(context, bm)
                                                exportingBookmarkId = ""
                                                res.onSuccess { mp4 ->
                                                    VideoHighlightReelExtractor.shareClipFile(context, mp4, bm.label)
                                                }.onFailure { err ->
                                                    vm.showToast("Clip export note: ${err.message}")
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // v21.0.0 Wave 4: 100% Local Gameday Photo Scrapbook
                LocalPhotoScrapbookCard(
                    title = "Gameday Photo Scrapbook (${gamePhotos.size})",
                    subtitle = "Attach real Pixel gallery photos to this game (100% local, zero cloud account)",
                    ownerKey = game.id,
                    photoPaths = gamePhotos,
                    onAddPersistedPhoto = { savedPath -> vm.addGameScrapbookPhoto(game.id, savedPath) },
                    onRemovePhoto = { path -> vm.removeGameScrapbookPhotoByPath(game.id, path) },
                )

                BentoCard {
                    beatStory.paragraphs.forEach { para ->
                        Text(
                            text = para,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    TonalListTile {
                        Text("TURNING POINT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                        Text(beatStory.turningPoint, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("PITCHING LINE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                        Text(beatStory.pitchingDecisionLine, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ExpressivePrimaryButton(
                            text = "Text Story",
                            icon = Icons.Rounded.Share,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, fullBeatArticle)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Beat-Writer Game Story"))
                            },
                        )
                        SmallActionPill(
                            text = "Copy Story",
                            icon = Icons.Rounded.ContentCopy,
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Sports-Page Story", fullBeatArticle))
                                vm.showToast("Sports-page story copied!")
                            },
                        )
                    }
                }

                // 2. Quick Bullet BAND Recap
                BentoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Quick BAND Box Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        SmallActionPill(
                            text = "Copy Box",
                            icon = Icons.Rounded.ContentCopy,
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Game Recap", bandRecap))
                                vm.showToast("BAND summary copied!")
                            },
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = bandRecap,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(86.dp))
    }

    // Unified Exports & Share Bottom Sheet
    if (showExportsSheet) {
        ProBottomSheet(
            title = "Share & Official Exports",
            subtitle = "${st.away.name} at ${st.home.name} • ${game.date}",
            onDismiss = { showExportsSheet = false },
        ) {
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    if (!isRenderingAnimatedStoryMp4) {
                        isRenderingAnimatedStoryMp4 = true
                        vm.showToast("Rendering 720p Animated Game Story (.MP4)...")
                        scope.launch {
                            val res = AnimatedGameStoryMp4Exporter.generateAndShareGameStoryMp4(context, game)
                            isRenderingAnimatedStoryMp4 = false
                            res.onFailure { vm.showToast("Animated MP4 error: ${it.message}") }
                        }
                    }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = BallEmerald)
                    Column {
                        Text("No-Camera Animated Game Story Video (.MP4)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("720p H.264 animated line score, win-probability curve, diamond spray arcs & MVP card", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    val awayTm = state.teams.find { it.id == game.away.teamId }
                    val homeTm = state.teams.find { it.id == game.home.teamId }
                    HighlightCardExporter.generateAndShareFinalScoreTopPerformersPoster(context, game, awayTm, homeTm)
                        .onFailure { vm.showToast("Poster error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Broadcast Final Score & Top 3 Performers Poster (.PNG)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("1080×1350 stadium-lit card with team crests, line score, winning pitcher & top 3 player headshots", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    HighlightCardExporter.generateAndShareSportsPageBundle(context, game)
                        .onFailure { vm.showToast("Story bundle error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Sports-Page Story + Final Line-Score Graphic (.PNG)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Shares both the beat-writer newspaper article and 1080×1350 line-score graphic", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    HighlightCardExporter.generateAndShareHighlightPng(context, game)
                        .onFailure { vm.showToast("Card export error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Stadium Scoreboard & MVP Card (.PNG)", style = MaterialTheme.typography.titleSmall)
                        Text("1080×1350 emerald-and-gold highlight graphic for BAND & texts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    PdfScorebookExporter.generateAndSharePdf(context, game)
                        .onFailure { vm.showToast("PDF export error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Traditional Paper Scorebook (.PDF)", style = MaterialTheme.typography.titleSmall)
                        Text("2-page landscape Visitor & Home diamond scorebook sheets", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    PdfScorebookExporter.generateAndShareLineupCardPdf(context, game, sideTab)
                        .onFailure { vm.showToast("Lineup card error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Official 4-Copy Umpire Lineup Card (.PDF)", style = MaterialTheme.typography.titleSmall)
                        Text("Plate Umpire, Opposing Coach, Scorekeeper & Dugout copies", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    if (!isRenderingAnimatedStoryMp4) {
                        isRenderingAnimatedStoryMp4 = true
                        vm.showToast("Rendering 720p Animated Game Story (.MP4)...")
                        scope.launch {
                            val res = AnimatedGameStoryMp4Exporter.generateAndShareGameStoryMp4(context, game)
                            isRenderingAnimatedStoryMp4 = false
                            res.onFailure { vm.showToast("Animated MP4 error: ${it.message}") }
                        }
                    }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = BallEmerald)
                    Column {
                        Text("No-Camera Animated Game Story Video (.MP4)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("720p H.264 animated line score, win-probability curve, diamond spray arcs & MVP card", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    val awayTm = state.teams.find { it.id == game.away.teamId }
                    val homeTm = state.teams.find { it.id == game.home.teamId }
                    GameHandoffManager.exportAndShareHandoffPacket(context, game, awayTm, homeTm)
                        .onFailure { vm.showToast("Handoff error: ${it.message}") }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Beam Mid-Game Scorekeeper Handoff (.JSON)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Pass this live game to another phone & merge back cleanly when finished", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    showDiscrepancySheet = true
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Assignment, contentDescription = null, tint = BallEmerald)
                    Column {
                        Text("5-Second Scorebook Discrepancy Checker", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Verify PA = R + Outs + LOB box-score proof & compare Home vs. Visitor books", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    CsvStatsExporter.copyAndShareNewspaperBoxScore(context, game)
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = Gold400)
                    Column {
                        Text("Classic Newspaper Box Score (Copy & Share Text)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Formatted AB-R-H-BI tables, line score, 2B/HR/SB notes & pitching IP-H-R-ER-BB-SO", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TonalListTile(
                onClick = {
                    showExportsSheet = false
                    CsvStatsExporter.exportAndShareGameBoxCsv(context, game)
                        .onFailure { vm.showToast("CSV export error: ${it.message}") }
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Universal League Box Score (.CSV & .TSV)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Full batting, pitching, fielding & umpire lines for Sheets, Excel, or League portals", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SmallActionPill(
                        text = ".TSV",
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = {
                            showExportsSheet = false
                            CsvStatsExporter.exportAndShareGameBoxTsv(context, game)
                                .onFailure { vm.showToast("TSV export error: ${it.message}") }
                        },
                    )
                }
            }
        }
    }

    if (showDiscrepancySheet) {
        ScorebookDiscrepancySheet(
            game = game,
            st = st,
            onToast = { vm.showToast(it) },
            onDismiss = { showDiscrepancySheet = false },
        )
    }

    if (showUmpireZoneSheet) {
        UmpireZoneReportSheet(
            game = game,
            onDismiss = { showUmpireZoneSheet = false },
        )
    }
}

@Composable
private fun WinProbabilityGraphCard(
    game: GameModel,
    awayColorHex: String,
    homeColorHex: String,
) {
    val wpGraph = remember(game) { ScoreEngine.buildWinProbGameGraph(game) }
    val homeAccent = parseHexColor(homeColorHex, BallEmerald)
    val awayAccent = parseHexColor(awayColorHex, ProSapphire)

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Live Win-Probability Worm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(
                    text = "Top 100% = ${wpGraph.homeShort} • Bottom 0% = ${wpGraph.awayShort} • ${wpGraph.points.size - 1} Plays Plotted",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val latestHomeWp = wpGraph.points.lastOrNull()?.homeWinProbPct ?: 50
            StatusCapsule(
                text = if (latestHomeWp >= 50) "${wpGraph.homeShort} $latestHomeWp%" else "${wpGraph.awayShort} ${100 - latestHomeWp}%",
                containerColor = Gold400,
                contentColor = Turf950,
            )
        }

        if (wpGraph.points.size <= 1) {
            TonalListTile {
                Text(
                    text = "No completed plays yet — Win Probability starts at 50% / 50% and plots each real play automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Turf950)
                    .padding(10.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val midY = h * 0.5f

                    // 50% dashed center line
                    drawLine(
                        color = Color.White.copy(alpha = 0.30f),
                        start = Offset(0f, midY),
                        end = Offset(w, midY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    )

                    val pts = wpGraph.points
                    val maxStep = (pts.size - 1).coerceAtLeast(1)
                    val path = Path()
                    pts.forEachIndexed { idx, p ->
                        val x = (idx.toFloat() / maxStep.toFloat()) * w
                        val y = h - (p.homeWinProbPct.coerceIn(0, 100) / 100f) * h
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = Gold400,
                        style = Stroke(width = 5f, cap = StrokeCap.Round),
                    )

                    // Highlight Biggest Momentum Swing dot
                    wpGraph.biggestSwing?.let { peak ->
                        val pIdx = pts.indexOf(peak).takeIf { it >= 0 } ?: return@let
                        val px = (pIdx.toFloat() / maxStep.toFloat()) * w
                        val py = h - (peak.homeWinProbPct.coerceIn(0, 100) / 100f) * h
                        drawCircle(Color.White, radius = 10f, center = Offset(px, py))
                        drawCircle(if (peak.swingDeltaPct >= 0) homeAccent else awayAccent, radius = 7f, center = Offset(px, py))
                    }
                }
            }

            wpGraph.biggestSwing?.let { big ->
                val favoredClub = if (big.swingDeltaPct >= 0) wpGraph.homeShort else wpGraph.awayShort
                val absSwing = kotlin.math.abs(big.swingDeltaPct)
                TonalListTile {
                    Text(
                        text = "BIGGEST MOMENTUM SWING (+$absSwing% $favoredClub WIN PROB)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "${big.inningLabel}: ${big.playSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CatcherDefensiveCommandCard(
    game: GameModel,
    teams: List<TeamModel>,
    onSavePopTime: (teamId: String?, playerId: String, popTimeSec: Double) -> Unit,
) {
    val rows = remember(game, teams) {
        ScoreEngine.buildGameCatcherScorecard(game, teams)
    }
    var selectedCatcherId by remember(rows) {
        mutableStateOf(rows.firstOrNull()?.playerId.orEmpty())
    }
    var popStartNano by remember { mutableLongStateOf(0L) }
    var lastMeasuredPopSec by remember { mutableDoubleStateOf(0.0) }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Catcher Defensive Command Scorecard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(
                    text = "100% Real Scored Steals, Blocks & Corner Framing + Live 2B Pop Stopwatch",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (rows.isEmpty()) {
            TonalListTile {
                Text(
                    text = "Assign a Catcher ('C') on defense to track real CS%, Passed Balls, Battery Pairings, and 2B throwdown pop times.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            rows.forEach { row ->
                TonalListTile(onClick = { selectedCatcherId = row.playerId }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "[${row.teamShort}] #${row.number} ${row.name}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            val batteryTxt = if (row.batteryPartners.isNotEmpty()) {
                                "Battery: ${row.batteryPartners.joinToString(", ")}"
                            } else {
                                "Battery: —"
                            }
                            val bestPopTxt = if (row.bestPopTimeSec > 0.0) {
                                " • Best 2B Pop %.2fs".format(java.util.Locale.US, row.bestPopTimeSec)
                            } else {
                                ""
                            }
                            Text(
                                text = "${row.inningsCaught} Inn • $batteryTxt$bestPopTxt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusCapsule(
                            text = "CS ${row.csRecorded}/${row.csRecorded + row.sbAllowed} (${row.csPctText})",
                            containerColor = BallEmerald.copy(alpha = 0.22f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "PB: ${row.passedBalls}  •  WP Handled: ${row.wildPitchesHandled}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Corner Frame: ${row.framingPctText} (${row.shadowCalledStrikes}/${row.shadowOpportunities})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Live 2B Throwdown Pop-Time Stopwatch
            val activeCatcher: GameCatcherScorecardRow? = rows.find { it.playerId == selectedCatcherId } ?: rows.firstOrNull()
            if (activeCatcher != null) {
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "2B Throwdown Pop Timer • #${activeCatcher.number} ${activeCatcher.name}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = if (lastMeasuredPopSec > 0.0) {
                                    "Last Timed Throwdown: %.2fs (Glove Pop -> 2B Tag)".format(java.util.Locale.US, lastMeasuredPopSec)
                                } else {
                                    "Tap 1 on catcher mitt pop • Tap 2 when tag hits 2B"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (rows.size > 1) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rows.forEach { r ->
                                SmallActionPill(
                                    text = "${r.teamShort} #${r.number}",
                                    containerColor = if (r.playerId == activeCatcher.playerId) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = if (r.playerId == activeCatcher.playerId) Turf950 else MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        selectedCatcherId = r.playerId
                                        popStartNano = 0L
                                    },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExpressivePrimaryButton(
                            text = if (popStartNano == 0L) "1. Tap Mitt Pop" else "2. TAP 2B TAG!",
                            icon = Icons.Rounded.Timer,
                            containerColor = if (popStartNano == 0L) Gold400 else OutCrimson,
                            contentColor = if (popStartNano == 0L) Turf950 else Color.White,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (popStartNano == 0L) {
                                    popStartNano = System.nanoTime()
                                } else {
                                    val elapsed = (System.nanoTime() - popStartNano) / 1_000_000_000.0
                                    popStartNano = 0L
                                    if (elapsed in 1.25..4.80) {
                                        lastMeasuredPopSec = elapsed
                                    }
                                }
                            },
                        )
                        if (lastMeasuredPopSec > 0.0 && activeCatcher.teamId != null) {
                            SmallActionPill(
                                text = "Save %.2fs".format(java.util.Locale.US, lastMeasuredPopSec),
                                containerColor = BallEmerald,
                                contentColor = Turf950,
                                onClick = {
                                    onSavePopTime(activeCatcher.teamId, activeCatcher.playerId, lastMeasuredPopSec)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountLeverageAnalyticsSection(
    game: GameModel,
    st: DerivedGameState,
    sideTab: String,
    onSelectSide: (String) -> Unit,
) {
    SegmentedPillRow(
        options = listOf(
            "away" to "${st.away.shortName} Pitching",
            "home" to "${st.home.shortName} Pitching",
        ),
        selected = sideTab,
        onSelect = onSelectSide,
    )

    val report = remember(game, sideTab) {
        ScoreEngine.buildCountLeverageReport(game, sideTab)
    }
    val fpsPctText = if (report.firstPitchOpportunities > 0) {
        "${(report.firstPitchStrikes * 100) / report.firstPitchOpportunities}% (${report.firstPitchStrikes}/${report.firstPitchOpportunities})"
    } else {
        "—"
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Count-Leverage Execution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(
                    text = "100% Real Scored Pitches • ${report.totalTrackedPitches} Tracked • 0-0 Strikes: $fpsPctText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (report.totalTrackedPitches == 0) {
            TonalListTile {
                Text(
                    text = "No pitch-by-pitch events recorded for this pitching staff yet. Untracked buckets stay blank (\"—\") with zero artificial numbers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            report.buckets.forEach { b ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${b.pitchesTracked} Pitches (${b.strikesTracked} Strikes) • ${b.hitsAllowed}-${b.ballsInPlayOrPa} H-AB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusCapsule(
                                text = "STR ${b.strikePctText}",
                                containerColor = BallEmerald.copy(alpha = 0.20f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                            StatusCapsule(
                                text = "BAA ${b.battingAvgAgainstText}",
                                containerColor = Gold400.copy(alpha = 0.24f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    if (report.pitchMixRows.isNotEmpty()) {
        BentoCard {
            Text("Pitch-Mix Effectiveness (Real Tagged Pitches)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            report.pitchMixRows.forEach { row ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.pitchType, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            val mphNote = if (row.peakMph > 0) " • Peak ${row.peakMph} MPH" else ""
                            Text(
                                text = "${row.totalThrown} Thrown • ${row.whiffs} Whiffs$mphNote",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusCapsule(
                            text = "${row.strikePctText} Strikes",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PaperScorebookGridCard(
    st: DerivedGameState,
    side: SideDerivedState,
) {
    val maxInn = max(st.maxInning, max(st.regInnings, 6))
    val borderCol = MaterialTheme.colorScheme.outlineVariant
    val primaryStroke = MaterialTheme.colorScheme.primary

    BentoCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TeamCrestBadge(shortName = side.shortName, colorHex = side.colorHex, size = 34.dp)
            Column {
                Text(
                    text = side.name,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Traditional Diamond Paper Scorebook",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(0.5.dp, borderCol),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#  BATTER",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .width(132.dp)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                    for (inn in 1..maxInn) {
                        Text(
                            text = inn.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(56.dp),
                        )
                    }
                    Text(
                        text = "AB-R-H-RBI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(82.dp),
                    )
                }

                side.lineup.forEachIndexed { slotIdx, slot ->
                    val bs = side.batterStats[slot.playerId]
                    Row(
                        modifier = Modifier.border(0.5.dp, borderCol),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "${slotIdx + 1}. #${slot.number} ${slot.name}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${slot.startPos.ifBlank { slot.primaryPos }} • ${slot.bats}/${slot.throwsHand}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        for (inn in 1..maxInn) {
                            val cells = side.scorebook[slotIdx]?.get(inn).orEmpty()
                            PaperDiamondCell(
                                cell = cells.lastOrNull(),
                                countInInning = cells.size,
                                activeColor = primaryStroke,
                                borderColor = borderCol,
                            )
                        }

                        Text(
                            text = "${bs?.ab ?: 0}-${bs?.r ?: 0}-${bs?.h ?: 0}-${bs?.rbi ?: 0}",
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(82.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(0.5.dp, borderCol),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "INNING RUNS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .width(132.dp)
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                    )
                    for (inn in 1..maxInn) {
                        Text(
                            text = (side.inningRuns[inn] ?: 0).toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(56.dp),
                        )
                    }
                    Text(
                        text = "${side.runs}R ${side.hits}H ${side.errors}E",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(82.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PaperDiamondCell(
    cell: ScorebookCell?,
    countInInning: Int,
    activeColor: Color,
    borderColor: Color,
) {
    val faintDiamond = borderColor.copy(alpha = 0.75f)
    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 52.dp)
            .border(0.5.dp, borderColor)
            .padding(3.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.54f
            val r = size.minDimension * 0.30f

            val home = Offset(cx, cy + r)
            val first = Offset(cx + r, cy)
            val second = Offset(cx, cy - r)
            val third = Offset(cx - r, cy)

            val diamond = Path().apply {
                moveTo(home.x, home.y)
                lineTo(first.x, first.y)
                lineTo(second.x, second.y)
                lineTo(third.x, third.y)
                close()
            }
            drawPath(diamond, color = faintDiamond, style = Stroke(width = 1.5f))

            if (cell != null) {
                if (cell.scored || cell.maxBase >= 4) {
                    drawPath(diamond, color = BallEmerald.copy(alpha = 0.32f))
                }
                val sw = 3.2f
                if (cell.maxBase >= 1) drawLine(activeColor, home, first, strokeWidth = sw)
                if (cell.maxBase >= 2) drawLine(activeColor, first, second, strokeWidth = sw)
                if (cell.maxBase >= 3) drawLine(activeColor, second, third, strokeWidth = sw)
                if (cell.maxBase >= 4 || cell.scored) drawLine(activeColor, third, home, strokeWidth = sw)
            }
        }

        if (cell != null) {
            Text(
                text = if (countInInning > 1) "${cell.notation}*" else cell.notation,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.align(Alignment.TopStart),
            )
            if (cell.balls > 0 || cell.strikes > 0) {
                Text(
                    text = "${cell.balls}-${cell.strikes}",
                    fontSize = 7.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
            if (cell.outNum > 0) {
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(OutCrimson)
                        .align(Alignment.BottomEnd),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = cell.outNum.toString(),
                        fontSize = 8.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SideBoxScoreCard(
    side: SideDerivedState,
    role: String,
) {
    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TeamCrestBadge(shortName = side.shortName, colorHex = side.colorHex, size = 34.dp)
                Column {
                    Text(role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(side.name, style = MaterialTheme.typography.titleMedium)
                }
            }
            Text(
                text = "${side.runs} R • ${side.hits} H • ${side.errors} E",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        Text("Batting", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BoxStatRow(
                nameCol = "BATTER",
                cols = listOf("AB", "R", "H", "2B", "3B", "HR", "RBI", "BB", "K", "SB", "QAB"),
                isHeader = true,
            )
            side.lineup.forEach { slot ->
                val b = side.batterStats[slot.playerId]
                BoxStatRow(
                    nameCol = "#${slot.number} ${slot.name}",
                    cols = listOf(
                        "${b?.ab ?: 0}",
                        "${b?.r ?: 0}",
                        "${b?.h ?: 0}",
                        "${b?.doubles ?: 0}",
                        "${b?.triples ?: 0}",
                        "${b?.hr ?: 0}",
                        "${b?.rbi ?: 0}",
                        "${b?.bb ?: 0}",
                        "${b?.k ?: 0}",
                        "${b?.sb ?: 0}",
                        "${b?.qab ?: 0}",
                    ),
                )
            }
        }

        val pitchers = side.pitcherOrder.mapNotNull { side.pitcherStats[it] }
        if (pitchers.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Pitching", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BoxStatRow(
                    nameCol = "PITCHER",
                    cols = listOf("IP", "H", "R", "ER", "BB", "K", "P", "S", "FPS", "MPH"),
                    isHeader = true,
                )
                pitchers.forEach { p ->
                    BoxStatRow(
                        nameCol = "#${p.number} ${p.name}",
                        cols = listOf(
                            ScoreEngine.formatIp(p.outsRecorded),
                            "${p.h}",
                            "${p.r}",
                            "${p.er}",
                            "${p.bb}",
                            "${p.k}",
                            "${p.pitches}",
                            "${p.strikes}",
                            "${p.firstPitchStrikes}",
                            if (p.maxVelocityMph > 0) "${p.maxVelocityMph}" else "—",
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxStatRow(
    nameCol: String,
    cols: List<String>,
    isHeader: Boolean = false,
) {
    Row(
        modifier = Modifier
            .background(
                if (isHeader) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                RoundedCornerShape(8.dp),
            )
            .padding(vertical = 4.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = nameCol,
            style = if (isHeader) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (isHeader) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(136.dp),
        )
        cols.forEach { c ->
            Text(
                text = c,
                style = if (isHeader) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                fontWeight = if (isHeader) FontWeight.ExtraBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(32.dp),
            )
        }
    }
}

@Composable
private fun GameFieldingBoxCard(
    game: GameModel,
    st: DerivedGameState,
) {
    val awayDef = remember(game) { ScoreEngine.buildGameDefensiveStats(game, "away") }
    val homeDef = remember(game) { ScoreEngine.buildGameDefensiveStats(game, "home") }
    if (awayDef.isEmpty() && homeDef.isEmpty()) return

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Individual Defensive Box (PO • A • E • DP • FPCT)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            StatusCapsule(
                text = "AUTO-PARSED",
                containerColor = BallEmerald,
                contentColor = Turf950,
            )
        }

        listOf(
            st.away.name to awayDef,
            st.home.name to homeDef,
        ).forEach { (teamLabel, rows) ->
            if (rows.isNotEmpty()) {
                Text(
                    text = teamLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    BoxStatRow(
                        nameCol = "FIELDER",
                        cols = listOf("POS", "TC", "PO", "A", "E", "DP", "FPCT"),
                        isHeader = true,
                    )
                    rows.forEach { r ->
                        BoxStatRow(
                            nameCol = "#${r.number} ${r.name}",
                            cols = listOf(
                                r.primaryPos,
                                "${r.totalChances}",
                                "${r.po}",
                                "${r.assists}",
                                "${r.errors}",
                                "${r.doublePlays}",
                                r.fpct,
                            ),
                        )
                    }
                }
            }
        }
    }
}
