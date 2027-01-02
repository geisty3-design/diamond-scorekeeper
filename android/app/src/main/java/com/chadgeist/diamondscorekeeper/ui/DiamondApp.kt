package com.chadgeist.diamondscorekeeper.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Scoreboard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chadgeist.diamondscorekeeper.BuildConfig
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.WorkspaceRoleProfile
import com.chadgeist.diamondscorekeeper.network.AppUpdater
import com.chadgeist.diamondscorekeeper.ui.components.AndroidAutoAudioHubSheet
import com.chadgeist.diamondscorekeeper.ui.components.Epoch2OpsRecruitingAcademySheet
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.FastpitchChampionshipSuiteSheet
import com.chadgeist.diamondscorekeeper.ui.components.MajorWave10StudioSheet
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.PlayerPortraitAvatar
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.UniversalQuickJumpSheet
import com.chadgeist.diamondscorekeeper.ui.components.VaultBackupSheet
import com.chadgeist.diamondscorekeeper.ui.components.Wave9ProArmchairGmAndMapSheet
import com.chadgeist.diamondscorekeeper.ui.components.rememberHapticTap
import com.chadgeist.diamondscorekeeper.ui.screens.CleanLiveScorekeeperScreen
import com.chadgeist.diamondscorekeeper.ui.screens.CleanProScoresScreen
import com.chadgeist.diamondscorekeeper.ui.screens.CleanTeamsAndGamesHomeScreen
import com.chadgeist.diamondscorekeeper.ui.screens.NewGameScreen
import com.chadgeist.diamondscorekeeper.ui.screens.ScorebookScreen
import com.chadgeist.diamondscorekeeper.ui.screens.TeamsScreen
import com.chadgeist.diamondscorekeeper.ui.screens.ToolkitMoreScreen
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Gold500
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf700
import com.chadgeist.diamondscorekeeper.ui.theme.Turf800
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.AnimatedGameStoryMp4Exporter
import com.chadgeist.diamondscorekeeper.util.BallparkAudioController
import com.chadgeist.diamondscorekeeper.util.CommandCenterBridge
import com.chadgeist.diamondscorekeeper.util.HighlightCardExporter
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter
import java.io.File
import kotlinx.coroutines.launch

private data class NavTabMeta(
    val primaryTab: DiamondTab,
    val matchesTabs: Set<DiamondTab>,
    val label: String,
    val icon: ImageVector,
)

private val NAV_TABS = listOf(
    NavTabMeta(
        primaryTab = DiamondTab.GAMES,
        matchesTabs = setOf(DiamondTab.GAMES, DiamondTab.TEAMS, DiamondTab.NEW_GAME),
        label = "Teams & Games",
        icon = Icons.Rounded.Groups,
    ),
    NavTabMeta(
        primaryTab = DiamondTab.LIVE,
        matchesTabs = setOf(DiamondTab.LIVE, DiamondTab.SCOREBOOK),
        label = "Scorekeeper",
        icon = Icons.Rounded.SportsBaseball,
    ),
    NavTabMeta(
        primaryTab = DiamondTab.PRO_HUB,
        matchesTabs = setOf(DiamondTab.PRO_HUB),
        label = "Pro Scores",
        icon = Icons.Rounded.LiveTv,
    ),
    NavTabMeta(
        primaryTab = DiamondTab.TOOLKIT,
        matchesTabs = setOf(DiamondTab.TOOLKIT),
        label = "Toolkit",
        icon = Icons.Rounded.Tune,
    ),
)

@Composable
fun DiamondApp(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val tap = rememberHapticTap()
    var showSettingsSheet by remember { mutableStateOf(false) }
    var settingsTab by remember { mutableStateOf("general") } // "general" | "autopilot" | "updates" | "vault"
    var showVaultBackupSheet by remember { mutableStateOf(false) }
    var showQuickJumpSheet by remember { mutableStateOf(false) }
    var showAutoAudioHubSheet by remember { mutableStateOf(false) }
    var exportingPostGameStoryMp4 by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = vm.exportBackupJson()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    vm.showToast("JSON backup exported")
                }.onFailure { err ->
                    vm.showToast("Export failed: ${err.message}")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                if (raw.isNotBlank()) vm.importBackupJson(raw)
            }.onFailure { err ->
                vm.showToast("Import failed: ${err.message}")
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            vm.clearToast()
        }
    }

    val currentlyDark = when (state.themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    val updateState = state.updateState
    val latestRelease = updateState.latestInfo

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // =================================================================
            // CLEAN MINIMALIST PRO-SPORTS TOP BAR
            // =================================================================
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    tap()
                                    vm.selectTab(DiamondTab.GAMES)
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.SportsBaseball,
                                    contentDescription = "Diamond",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Text(
                                text = "Diamond",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }

                        val watchOutdatedBadge = state.pairedWatchVersion.isNotBlank() &&
                            AppUpdater.isRemoteVersionNewer(BuildConfig.VERSION_NAME, state.pairedWatchVersion)
                        val hasUpdateAttention = latestRelease?.isNewer == true || watchOutdatedBadge
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HeaderCircleButton(
                                icon = Icons.Rounded.Search,
                                contentDescription = "Quick Search",
                                active = false,
                                onClick = {
                                    tap()
                                    showQuickJumpSheet = true
                                },
                            )
                            Box {
                                HeaderCircleButton(
                                    icon = Icons.Rounded.Settings,
                                    contentDescription = "Settings & Updates",
                                    active = hasUpdateAttention,
                                    onClick = {
                                        tap()
                                        if (hasUpdateAttention) {
                                            settingsTab = "updates"
                                        }
                                        showSettingsSheet = true
                                    },
                                )
                                if (hasUpdateAttention) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(BallEmerald),
                                    )
                                }
                            }
                        }
                    }

                    // Live Game Return Capsule when browsing away from LIVE / SCOREBOOK
                    val activeDerived = state.activeDerived
                    if (state.currentTab !in setOf(DiamondTab.LIVE, DiamondTab.SCOREBOOK) && activeDerived != null && !activeDerived.isOver) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BallEmerald.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, BallEmerald.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .clickable {
                                    tap()
                                    vm.selectTab(DiamondTab.LIVE)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "LIVE • ${activeDerived.away.shortName} ${activeDerived.away.runs} - ${activeDerived.home.shortName} ${activeDerived.home.runs} (${if (activeDerived.half == "top") "▲" else "▼"}${activeDerived.inning})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Score →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }

                    // Clean Update Ready Banner
                    if (latestRelease != null && latestRelease.isNewer) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    settingsTab = "updates"
                                    showSettingsSheet = true
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text(
                                        text = "Update ${latestRelease.tagName} ready",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "Install →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }

            // =================================================================
            // SPRING-ANIMATED CONTENT STAGE
            // =================================================================
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                if (!state.isReady) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else {
                    AnimatedContent(
                        targetState = state.currentTab,
                        transitionSpec = {
                            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)) togetherWith
                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
                        },
                        label = "diamondTabTransition",
                    ) { targetTab ->
                        when (targetTab) {
                            DiamondTab.GAMES -> CleanTeamsAndGamesHomeScreen(
                                state = state,
                                vm = vm,
                            )
                            DiamondTab.PRO_HUB -> CleanProScoresScreen(state = state, vm = vm)
                            DiamondTab.NEW_GAME -> NewGameScreen(state = state, vm = vm)
                            DiamondTab.LIVE -> CleanLiveScorekeeperScreen(state = state, vm = vm)
                            DiamondTab.SCOREBOOK -> ScorebookScreen(state = state, vm = vm)
                            DiamondTab.TEAMS -> Column(modifier = Modifier.fillMaxSize()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { vm.selectTab(DiamondTab.GAMES) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "← Back to My Teams & Games",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Full Roster Studio",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    TeamsScreen(state = state, vm = vm)
                                }
                            }
                            DiamondTab.TOOLKIT -> ToolkitMoreScreen(
                                state = state,
                                vm = vm,
                                onOpenSettingsTab = { tabKey ->
                                    settingsTab = tabKey
                                    showSettingsSheet = true
                                },
                                onOpenVaultBackup = { showVaultBackupSheet = true },
                                onOpenAutoAudioHub = { showAutoAudioHubSheet = true },
                            )
                        }
                    }
                }
            }

            // =================================================================
            // CLEAN 4-TAB BOTTOM NAVIGATION BAR (ICON + CLEAR LABEL ALWAYS VISIBLE)
            // =================================================================
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NAV_TABS.forEach { meta ->
                            val isSelected = state.currentTab in meta.matchesTabs
                            val tint by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "navTint",
                            )
                            val indicatorBg by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "navBg",
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        tap()
                                        val destination = if (
                                            meta.primaryTab == DiamondTab.LIVE &&
                                            state.activeDerived?.isOver == true &&
                                            state.currentTab !in meta.matchesTabs
                                        ) {
                                            DiamondTab.SCOREBOOK
                                        } else {
                                            meta.primaryTab
                                        }
                                        vm.selectTab(destination)
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(indicatorBg)
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = meta.icon,
                                        contentDescription = meta.label,
                                        tint = tint,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                Text(
                                    text = meta.label,
                                    fontSize = 11.sp,
                                    color = tint,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // UNIFIED SETTINGS, AUTOPILOT, UPDATES & VAULT BOTTOM SHEET
    // =========================================================================
    if (showSettingsSheet) {
        var repoInput by remember(state.githubRepo) {
            mutableStateOf(state.githubRepo.ifBlank { AppUpdater.DEFAULT_REPO })
        }
        val ap = state.autopilot
        val watchOutdated = state.pairedWatchVersion.isNotBlank() &&
            AppUpdater.isRemoteVersionNewer(BuildConfig.VERSION_NAME, state.pairedWatchVersion)

        ProBottomSheet(
            title = "Settings, Sync & Vault",
            subtitle = "Diamond Scorekeeper v${BuildConfig.VERSION_NAME} • Pixel 10 Pro XL & Watch 4",
            onDismiss = {
                vm.saveGithubRepo(repoInput)
                showSettingsSheet = false
            },
        ) {
            SegmentedPillRow(
                options = listOf(
                    "general" to "General",
                    "autopilot" to "Autopilot",
                    "updates" to "Updates",
                    "vault" to "Vault",
                ),
                selected = settingsTab,
                onSelect = { settingsTab = it },
            )

            when (settingsTab) {
                "general" -> {
                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (currentlyDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text("Display & 1000-Nit Daylight Theme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Use ☀️ Bleacher for ultra-high-contrast ink-on-chalk visibility in July sun.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            SegmentedPillRow(
                                options = listOf(
                                    "system" to "Pixel Auto",
                                    "light" to "Light",
                                    "dark" to "Carbon",
                                    "bleacher" to "Sunlight",
                                ),
                                selected = state.themeMode,
                                onSelect = { vm.setThemeMode(it) },
                            )
                        }
                    }

                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Blind-Thumb Scoring Haptics & Tones", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Distinct tactile pulses: Ball (soft tick), Strike (double-tap), Hit (rising triple), Out (firm thud), 3rd Out (flip cadence).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SegmentedPillRow(
                                options = listOf(
                                    "off" to "Off",
                                    "haptic" to "Haptics",
                                    "haptic_tone" to "Haptic + Tone",
                                ),
                                selected = state.hapticProfile,
                                onSelect = { vm.setHapticProfile(it) },
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        TonalListTile {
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
                                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text("Pixel Material You Palette", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "Match colors to your Pixel 10 Pro XL wallpaper.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = state.dynamicColor,
                                    onCheckedChange = { vm.toggleDynamicColor() },
                                )
                            }
                        }
                    }

                    TonalListTile {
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
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = if (state.batterySaverMode) BallEmerald else Gold400)
                                Column {
                                    Text("Triple-Header Battery Saver", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        text = "True-Black OLED zero-draw canvas & throttled background pro ticker for 4-game tournament Saturdays.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = state.batterySaverMode,
                                onCheckedChange = { vm.toggleBatterySaverMode() },
                            )
                        }
                    }

                    TonalListTile {
                        val bridgePreview = remember(
                            state.games,
                            state.activeGameId,
                            state.scheduledTeamEvents,
                            state.scheduledProGames,
                            state.favoriteMlbIds,
                        ) {
                            CommandCenterBridge.buildLiveStatusBridge(
                                games = state.games,
                                pitchRules = state.pitchRules,
                                activeGame = state.activeGame,
                                scheduledTeamEvents = state.scheduledTeamEvents,
                                scheduledProGames = state.scheduledProGames,
                                favoriteMlbIds = state.favoriteMlbIds,
                                mlbDirectory = state.mlbDirectory,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    Icon(Icons.Rounded.Explore, contentDescription = null, tint = Gold400)
                                    Column {
                                        Text("Geist Command Center Live Bridge", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                        Text(
                                            text = "${bridgePreview.activeGameHeadline} • ${bridgePreview.nextPracticeOrEventLine}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = state.commandCenterAutoBridge,
                                    onCheckedChange = { vm.toggleCommandCenterAutoBridge() },
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                ExpressivePrimaryButton(
                                    text = "Beam & Open HQ",
                                    icon = Icons.Rounded.Explore,
                                    containerColor = Gold400,
                                    contentColor = Turf950,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        showSettingsSheet = false
                                        CommandCenterBridge.syncToGeistCommandCenter(
                                            context = context,
                                            games = state.games,
                                            pitchRules = state.pitchRules,
                                            activeGame = state.activeGame,
                                            scheduledTeamEvents = state.scheduledTeamEvents,
                                            scheduledProGames = state.scheduledProGames,
                                            favoriteMlbIds = state.favoriteMlbIds,
                                            mlbDirectory = state.mlbDirectory,
                                            seasonFilter = "",
                                            onToast = { vm.showToast(it) },
                                        )
                                    },
                                )
                                SmallActionPill(
                                    text = "Copy Digest",
                                    icon = Icons.Rounded.ContentCopy,
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Diamond Command Center Bridge", bridgePreview.plainTextSummary))
                                        vm.showToast("Copied live Command Center status bridge!")
                                    },
                                )
                            }
                        }
                    }
                }

                "autopilot" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusCapsule(
                            text = "${ap.activeCount}/6 AUTOMATIONS ACTIVE",
                            containerColor = if (ap.activeCount > 0) BallEmerald else MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (ap.activeCount > 0) Turf950 else MaterialTheme.colorScheme.onSurface,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallActionPill(text = "All ON", onClick = { vm.setAllAutopilot(true) })
                            SmallActionPill(text = "Manual", onClick = { vm.setAllAutopilot(false) })
                        }
                    }

                    AutopilotSwitchTile(
                        title = "1-Tap Unambiguous Plays",
                        desc = "Instant 1-tap routine hits & outs; prompts only on runner judgment plays.",
                        checked = ap.oneTapRoutinePlays,
                        onToggle = { vm.updateAutopilotToggle("oneTap", it) },
                    )
                    AutopilotSwitchTile(
                        title = "Auto-Start 15s / 18s Pitch Clock",
                        desc = "Resets and starts the MLB/MiLB pitch clock after each pitch.",
                        checked = ap.autoStartPitchClock,
                        onToggle = { vm.updateAutopilotToggle("pitchClock", it) },
                    )
                    AutopilotSwitchTile(
                        title = "Auto Pitch-Smart Threshold Lock",
                        desc = "Locks rest-day tier automatically under Little League Reg VI(c).",
                        checked = ap.autoLockPitchThresholds,
                        onToggle = { vm.updateAutopilotToggle("pitchLock", it) },
                    )
                    AutopilotSwitchTile(
                        title = "Auto Fair-Play Lineup & Rotation",
                        desc = "Balances continuous batting order and defensive innings.",
                        checked = ap.autoFairPlayDefense,
                        onToggle = { vm.updateAutopilotToggle("fairPlay", it) },
                    )
                    AutopilotSwitchTile(
                        title = "Background Wi-Fi Club Sync",
                        desc = "Keeps ${state.favoriteMlbIds.size} starred MLB/MiLB rosters fresh offline.${if (state.lastAutopilotSyncNote.isNotBlank()) " (${state.lastAutopilotSyncNote})" else ""}",
                        checked = ap.backgroundWifiSync,
                        onToggle = { vm.updateAutopilotToggle("bgSync", it) },
                    )
                    AutopilotSwitchTile(
                        title = "End-of-Game Package",
                        desc = "Auto-saves PDF scorebook, JSON backup, BAND recap & rest alerts.",
                        checked = ap.postGamePackage,
                        onToggle = { vm.updateAutopilotToggle("postGame", it) },
                    )
                }

                "updates" -> {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Auto-check on launch & resume",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Switch(
                            checked = state.autoCheckUpdates,
                            onCheckedChange = { vm.setAutoCheckUpdates(it) },
                        )
                    }

                    ModernTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = "GitHub Repo (owner/repo)",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (updateState.statusMessage.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = updateState.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (latestRelease != null && latestRelease.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = latestRelease.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (updateState.downloading) {
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                            strokeCap = StrokeCap.Round,
                        )
                        Text(
                            text = "${updateState.downloadProgress}% downloaded",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }

                    if (latestRelease != null && latestRelease.isNewer && latestRelease.apkDownloadUrl.isNotBlank()) {
                        Button(
                            onClick = { vm.downloadAndInstallUpdate(latestRelease.apkDownloadUrl) },
                            enabled = !updateState.downloading,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Gold500,
                                contentColor = Turf950,
                            ),
                        ) {
                            Text("Download & Install ${latestRelease.tagName}", fontWeight = FontWeight.Bold)
                        }
                    }

                    TonalListTile {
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
                                Icon(
                                    Icons.Rounded.Watch,
                                    contentDescription = null,
                                    tint = if (watchOutdated) OutCrimson else MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(
                                        text = if (state.connectedWatches.isNotEmpty()) {
                                            "${state.connectedWatches.first()} Connected"
                                        } else {
                                            "Pixel Watch 4 Companion"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    val verStatus = when {
                                        state.pairedWatchVersion.isBlank() -> "Open watch app or tap Sync to verify watch version"
                                        watchOutdated -> "Update Needed: Watch v${state.pairedWatchVersion} < Phone v${BuildConfig.VERSION_NAME}"
                                        else -> "✓ Version Synced (Watch v${state.pairedWatchVersion})"
                                    }
                                    Text(
                                        text = verStatus,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (watchOutdated) OutCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (watchOutdated) FontWeight.ExtraBold else FontWeight.Normal,
                                    )
                                }
                            }
                            SmallActionPill(
                                text = "Sync",
                                onClick = { vm.refreshWatchConnectionAndSync(silent = false) },
                            )
                        }

                        Button(
                            onClick = { vm.pushWatchOtaOverBluetooth(silent = false) },
                            enabled = !updateState.downloading,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (watchOutdated) Gold500 else BallEmerald,
                                contentColor = Turf950,
                            ),
                        ) {
                            Icon(Icons.Rounded.Watch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (watchOutdated) {
                                    "⬆ Auto-Push v${BuildConfig.VERSION_NAME} OTA to Watch (Bluetooth)"
                                } else {
                                    "⬆ Push Built-In Watch OTA (Bluetooth)"
                                },
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }

                        OutlinedButton(
                            onClick = { vm.downloadAndBeamWatchApk() },
                            enabled = !updateState.downloading,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Share Watch APK (Wear Installer 2 Fallback)",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            vm.loadMlbDirectory()
                            vm.showToast("Syncing 150-club MLB & MiLB directory...")
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Refresh Live 150-Club MLB & MiLB Directory")
                    }

                    ExpressivePrimaryButton(
                        text = if (updateState.checking) "Checking GitHub Releases..." else "Check for Updates Now",
                        enabled = !updateState.checking && !updateState.downloading,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { vm.checkForUpdates(repoSlug = repoInput, silentIfUpToDate = false) },
                    )
                }

                "vault" -> {
                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Full-Vault .dskbackup Archive", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "Backs up or restores all ${state.teams.size} clubs, ${state.games.size} games, practice logs, tryout boards, fee ledgers & photos in one portable file.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            ExpressivePrimaryButton(
                                text = "Open Full-Vault Backup & Restore",
                                icon = Icons.Rounded.Download,
                                containerColor = BallEmerald,
                                contentColor = Turf950,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    showSettingsSheet = false
                                    showVaultBackupSheet = true
                                },
                            )
                        }
                    }

                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Quick Scorebook JSON Export / Import", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        exportBackupLauncher.launch("diamond-scorekeeper-backup-${ScoreEngine.todayIso()}.json")
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export JSON")
                                }
                                OutlinedButton(
                                    onClick = {
                                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Import JSON")
                                }
                            }
                        }
                    }
                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("500-Game Lossless Compactor & Sub-5ms Indexer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "Compacts finalized game logs losslessly and checkpoints SQLite B-Tree indexes. Drop any .dskbackup file onto the Desktop Web Companion (github.io) to browse multi-year archives & print wide-format scorebooks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.lastVaultCompactionNote.isNotBlank()) {
                                StatusCapsule(
                                    text = state.lastVaultCompactionNote,
                                    containerColor = Gold400,
                                    contentColor = Turf950,
                                )
                            }
                            OutlinedButton(
                                onClick = { vm.compactVaultArchive() },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Compact & Optimize SQLite Vault Now")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickJumpSheet) {
        UniversalQuickJumpSheet(
            teams = state.teams,
            games = state.games,
            passportVisits = state.ballparkPassportVisits,
            meritRecords = state.meritBadgeRecords,
            activeRoleProfile = state.workspaceRoleProfile,
            onSelectRoleProfile = { vm.setWorkspaceRoleProfile(it) },
            onTriggerResult = { item ->
                showQuickJumpSheet = false
                when {
                    item.actionKey == "OPEN_TAB:LIVE" -> vm.selectTab(DiamondTab.LIVE)
                    item.actionKey == "OPEN_TAB:SCOREBOOK" -> vm.selectTab(DiamondTab.SCOREBOOK)
                    item.actionKey == "OPEN_TAB:NEW_GAME" -> vm.selectTab(DiamondTab.NEW_GAME)
                    item.actionKey == "OPEN_TAB:TEAMS" -> vm.selectTab(DiamondTab.TEAMS)
                    item.actionKey == "OPEN_TAB:PRO_HUB" -> {
                        vm.loadProSchedule()
                        vm.selectTab(DiamondTab.PRO_HUB)
                    }
                    item.actionKey == "TOGGLE_PRESSBOX" -> {
                        vm.togglePressBoxThreePaneDesk(true)
                        vm.selectTab(DiamondTab.LIVE)
                    }
                    item.actionKey.startsWith("SCORING_MODE:") -> {
                        vm.setScoringMode(item.actionKey.substringAfter(":"))
                        vm.selectTab(DiamondTab.LIVE)
                    }
                    item.actionKey == "TOGGLE_STADIUM_TV" -> vm.toggleLocalStadiumTvServer()
                    item.actionKey == "OPEN_AUTO_AUDIO" -> showAutoAudioHubSheet = true
                    item.actionKey == "OPEN_VAULT" -> showVaultBackupSheet = true
                    item.actionKey == "OPEN_RULEBOOK" -> vm.handleLauncherShortcut("rules")
                    item.actionKey.startsWith("OPEN_EPOCH2:") -> vm.openEpoch2Sheet(item.actionKey.substringAfter(":"))
                    item.actionKey.startsWith("OPEN_WAVE9:") -> vm.openWave9ProSheet(item.actionKey.substringAfter(":"))
                    item.actionKey.startsWith("OPEN_WAVE10:") -> vm.openWave10StudioSheet(item.actionKey.substringAfter(":"))
                    item.actionKey.startsWith("OPEN_FASTPITCH:") -> vm.openFastpitchSuiteSheet(item.actionKey.substringAfter(":"))
                    item.actionKey.startsWith("OPEN_SCOREBOOK:") -> {
                        vm.selectGame(item.actionKey.substringAfter(":"), DiamondTab.SCOREBOOK)
                    }
                    item.actionKey.startsWith("OPEN_LIVE:") -> {
                        vm.selectGame(item.actionKey.substringAfter(":"), DiamondTab.LIVE)
                    }
                }
            },
            onDismiss = { showQuickJumpSheet = false },
        )
    }

    if (showAutoAudioHubSheet) {
        AndroidAutoAudioHubSheet(
            games = state.games,
            pitchRules = state.pitchRules,
            proGames = state.scheduledProGames,
            favoriteMlbIds = state.favoriteMlbIds,
            onSpeakBriefing = { trk ->
                BallparkAudioController.speak(context, trk.spokenScript)
                vm.showToast("🔊 Playing Drive-Home Audio: ${trk.title}")
            },
            onStopAudio = { BallparkAudioController.stopSpeaking() },
            onDismiss = { showAutoAudioHubSheet = false },
        )
    }

    if (showVaultBackupSheet) {
        VaultBackupSheet(
            teamsCount = state.teams.size,
            gamesCount = state.games.size,
            hasActiveGame = state.activeGame != null,
            lastCompactionNote = state.lastVaultCompactionNote,
            onExportToUri = { uri, pass ->
                vm.exportFullVaultToUri(uri, pass)
                showVaultBackupSheet = false
            },
            onShareVaultFile = { pass ->
                vm.shareFullVaultFile(pass)
                showVaultBackupSheet = false
            },
            onShareActiveGameDelta = { pass ->
                vm.shareActiveGameDeltaFile(pass)
                showVaultBackupSheet = false
            },
            onRestoreVault = { bundle, replaceAll ->
                vm.restoreFullVault(bundle, replaceAll)
                showVaultBackupSheet = false
            },
            onCompactArchive = { vm.compactVaultArchive() },
            onToast = { vm.showToast(it) },
            onDismiss = { showVaultBackupSheet = false },
        )
    }

    state.activeEpoch2SheetTab?.let { tab ->
        Epoch2OpsRecruitingAcademySheet(
            initialTab = tab,
            teams = state.teams,
            games = state.games,
            activeGame = state.activeGame,
            pitchRules = state.pitchRules,
            divisionResults = state.localDivisionResults,
            skillLogs = state.youthSkillProgressLogs,
            complexFields = state.complexFields,
            umpireSlots = state.tournamentUmpireSlots,
            dossiersByPlayerId = state.recruitingDossiersByPlayerId,
            onUpdateComplexField = { vm.updateTournamentComplexField(it) },
            onSaveUmpireSlot = { vm.saveTournamentUmpireSlot(it) },
            onDeleteUmpireSlot = { vm.deleteTournamentUmpireSlot(it) },
            onPushUmpiresToExpenseLedger = { vm.pushUmpireFeesToExpenseLedger(it) },
            onSaveRecruitingDossier = { vm.saveAthleteRecruitingDossier(it) },
            onToast = { vm.showToast(it) },
            onDismiss = { vm.closeEpoch2Sheet() },
        )
    }

    state.activeWave9ProSheetTab?.let { tab ->
        Wave9ProArmchairGmAndMapSheet(
            state = state,
            vm = vm,
            initialTab = tab,
            onDismiss = { vm.closeWave9ProSheet() },
        )
    }

    state.activeWave10StudioTab?.let { tab ->
        MajorWave10StudioSheet(
            state = state,
            vm = vm,
            initialTab = tab,
            onDismiss = { vm.closeWave10StudioSheet() },
        )
    }

    state.activeFastpitchSuiteTab?.let { tab ->
        FastpitchChampionshipSuiteSheet(
            state = state,
            vm = vm,
            initialTab = tab,
            onDismiss = { vm.closeFastpitchSuiteSheet() },
        )
    }

    // =========================================================================
    // END-OF-GAME AUTOPILOT SUMMARY SHEET (AUTO PDF + BACKUP + BAND + CALENDAR)
    // =========================================================================
    state.postGameReport?.let { report ->
        ProBottomSheet(
            title = "Post-Game Autopilot Complete",
            subtitle = report.headline,
            onDismiss = { vm.dismissPostGameReport() },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (report.savedPdfPath != null) {
                    StatusCapsule(
                        text = "✓ PDF Scorebook Saved",
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                    )
                }
                if (report.savedBackupPath != null) {
                    StatusCapsule(
                        text = "✓ JSON Auto-Backup",
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                }
            }

            // BAND Recap Preview + 1-Tap Share/Copy
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Text(
                    text = report.bandRecap,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressivePrimaryButton(
                    text = "Share BAND Recap",
                    icon = Icons.Rounded.Share,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, report.bandRecap)
                        }
                        context.startActivity(Intent.createChooser(send, "Share Game Recap"))
                    },
                )
                SmallActionPill(
                    text = "Copy",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Game Recap", report.bandRecap))
                        vm.showToast("BAND Recap copied!")
                    },
                )
            }

            if (report.savedPdfPath != null) {
                OutlinedButton(
                    onClick = {
                        val f = File(report.savedPdfPath)
                        if (f.exists()) {
                            PdfScorebookExporter.sharePdfFile(context, report.game, f)
                        } else {
                            PdfScorebookExporter.generateAndSharePdf(context, report.game)
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share / Print Auto-Saved PDF Scorebook")
                }
            }

            OutlinedButton(
                onClick = {
                    HighlightCardExporter.generateAndShareHighlightPng(context, report.game)
                        .onFailure { vm.showToast("Highlight card error: ${it.message}") }
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Share Stadium MVP Highlight Card (.PNG)")
            }

            OutlinedButton(
                enabled = !exportingPostGameStoryMp4,
                onClick = {
                    exportingPostGameStoryMp4 = true
                    vm.showToast("Rendering 20-second Animated Game Story (.MP4)...")
                    scope.launch {
                        val res = AnimatedGameStoryMp4Exporter.generateAndShareGameStoryMp4(context, report.game)
                        exportingPostGameStoryMp4 = false
                        res.onFailure { vm.showToast("Story MP4 error: ${it.message}") }
                    }
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (exportingPostGameStoryMp4) "Rendering Animated Story .MP4..." else "Share Animated Game Story Video (.MP4)")
            }

            if (report.pitcherRestAlerts.isNotEmpty()) {
                Text("Pitcher Rest-Day Eligibility", style = MaterialTheme.typography.labelMedium)
                report.pitcherRestAlerts.forEach { row ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PlayerPortraitAvatar(
                                    playerId = row.pitcherId,
                                    number = row.number,
                                    size = 40.dp,
                                )
                                Column {
                                    Text(
                                        text = "${row.name} (${row.actualPitches} P • ${row.restDays}d rest)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Eligible: ${row.eligibleDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ExpressivePrimaryButton(
                text = "Done",
                modifier = Modifier.fillMaxWidth(),
                onClick = { vm.dismissPostGameReport() },
            )
        }
    }
}

@Composable
private fun AutopilotSwitchTile(
    title: String,
    desc: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun HeaderCircleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}
