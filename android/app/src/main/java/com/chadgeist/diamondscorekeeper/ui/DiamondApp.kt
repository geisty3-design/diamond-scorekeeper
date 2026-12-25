package com.chadgeist.diamondscorekeeper.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Scoreboard
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chadgeist.diamondscorekeeper.BuildConfig
import com.chadgeist.diamondscorekeeper.network.AppUpdater
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.PlayerPortraitAvatar
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.rememberHapticTap
import com.chadgeist.diamondscorekeeper.ui.screens.GamesHomeScreen
import com.chadgeist.diamondscorekeeper.ui.screens.LiveScoringScreen
import com.chadgeist.diamondscorekeeper.ui.screens.NewGameScreen
import com.chadgeist.diamondscorekeeper.ui.screens.ProBaseballHubScreen
import com.chadgeist.diamondscorekeeper.ui.screens.ScorebookScreen
import com.chadgeist.diamondscorekeeper.ui.screens.TeamsScreen
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Gold500
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf700
import com.chadgeist.diamondscorekeeper.ui.theme.Turf800
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.HighlightCardExporter
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter
import java.io.File

private data class NavTabMeta(
    val tab: DiamondTab,
    val label: String,
    val icon: ImageVector,
)

private val NAV_TABS = listOf(
    NavTabMeta(DiamondTab.GAMES, "Games", Icons.Rounded.Scoreboard),
    NavTabMeta(DiamondTab.PRO_HUB, "Pro", Icons.Rounded.LiveTv),
    NavTabMeta(DiamondTab.NEW_GAME, "New", Icons.Rounded.AddCircle),
    NavTabMeta(DiamondTab.LIVE, "Live", Icons.Rounded.SportsBaseball),
    NavTabMeta(DiamondTab.SCOREBOOK, "Book", Icons.Rounded.MenuBook),
    NavTabMeta(DiamondTab.TEAMS, "Teams", Icons.Rounded.Groups),
)

@Composable
fun DiamondApp(
    state: DiamondUiState,
    vm: DiamondViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tap = rememberHapticTap()
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showAutopilotDialog by remember { mutableStateOf(false) }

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
            // ANDROID 18 EDGE-TO-EDGE TRANSLUCENT EXPRESSIVE HEADER
            // =================================================================
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Brand Crest
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    tap()
                                    vm.selectTab(DiamondTab.GAMES)
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.linearGradient(listOf(Turf800, Turf700))),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.SportsBaseball,
                                    contentDescription = "Diamond Scorekeeper",
                                    tint = Gold400,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "Diamond",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "Scorekeeper · v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Spatial Circular Tonal Action Pills
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Autopilot Control Hub Button
                            HeaderCircleButton(
                                icon = Icons.Rounded.AutoAwesome,
                                contentDescription = "Autopilot Controls",
                                active = state.autopilot.activeCount > 0,
                                onClick = {
                                    tap()
                                    showAutopilotDialog = true
                                },
                            )

                            // Cross-launch Geist Command Center
                            HeaderCircleButton(
                                icon = Icons.Rounded.Explore,
                                contentDescription = "Open Geist Command Center",
                                onClick = {
                                    tap()
                                    val launchIntent = context.packageManager.getLaunchIntentForPackage("com.geist.commandcenter")
                                    if (launchIntent != null) {
                                        context.startActivity(launchIntent)
                                    } else {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://geisty3-design.github.io/geist-command-center/"))
                                        )
                                    }
                                },
                            )

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                HeaderCircleButton(
                                    icon = Icons.Rounded.Palette,
                                    contentDescription = "Toggle Pixel Material You Wallpaper Palette",
                                    active = state.dynamicColor,
                                    onClick = {
                                        tap()
                                        vm.toggleDynamicColor()
                                    },
                                )
                            }

                            HeaderCircleButton(
                                icon = Icons.Rounded.SystemUpdate,
                                contentDescription = "OTA Auto-Update & Sync",
                                active = latestRelease?.isNewer == true,
                                onClick = {
                                    tap()
                                    showUpdateDialog = true
                                },
                            )

                            HeaderCircleButton(
                                icon = if (currentlyDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Cycle Theme",
                                onClick = {
                                    tap()
                                    vm.cycleThemeMode()
                                },
                            )
                        }
                    }

                    // Live Game Return Capsule when browsing away from LIVE tab
                    val activeDerived = state.activeDerived
                    if (state.currentTab != DiamondTab.LIVE && activeDerived != null && !activeDerived.isOver) {
                        Surface(
                            shape = CircleShape,
                            color = BallEmerald.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .clickable {
                                    tap()
                                    vm.selectTab(DiamondTab.LIVE)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "LIVE: ${activeDerived.away.shortName} ${activeDerived.away.runs} — ${activeDerived.home.shortName} ${activeDerived.home.runs} (${if (activeDerived.half == "top") "▲" else "▼"}${activeDerived.inning} • ${activeDerived.balls}-${activeDerived.strikes})",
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

                    // Floating Capsule Update Banner matching Geist Command Center
                    if (latestRelease != null && latestRelease.isNewer) {
                        Surface(
                            shape = CircleShape,
                            color = Gold500,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .clickable { showUpdateDialog = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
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
                                        tint = Turf950,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text(
                                        text = "Update ${latestRelease.tagName} ready to install",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Turf950,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "Install →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Turf950,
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
                            DiamondTab.GAMES -> GamesHomeScreen(
                                state = state,
                                vm = vm,
                                onOpenUpdater = { showUpdateDialog = true },
                                onOpenAutopilot = { showAutopilotDialog = true },
                            )
                            DiamondTab.PRO_HUB -> ProBaseballHubScreen(state = state, vm = vm)
                            DiamondTab.NEW_GAME -> NewGameScreen(state = state, vm = vm)
                            DiamondTab.LIVE -> LiveScoringScreen(state = state, vm = vm)
                            DiamondTab.SCOREBOOK -> ScorebookScreen(state = state, vm = vm)
                            DiamondTab.TEAMS -> TeamsScreen(state = state, vm = vm)
                        }
                    }
                }
            }
        }

        // =====================================================================
        // ANDROID 18 FLOATING SPATIAL CAPSULE NAVIGATION DOCK
        // =====================================================================
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(36.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
                shadowElevation = 14.dp,
                tonalElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NAV_TABS.forEach { meta ->
                        val isSelected = state.currentTab == meta.tab
                        val pillBg by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "navPillBg",
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "navIconTint",
                        )

                        Row(
                            modifier = Modifier
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(pillBg)
                                .clickable {
                                    tap()
                                    vm.selectTab(meta.tab)
                                }
                                .padding(horizontal = if (isSelected) 13.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = meta.icon,
                                contentDescription = meta.label,
                                tint = iconTint,
                                modifier = Modifier.size(21.dp),
                            )
                            AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn() + expandHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium,
                                    )
                                ),
                                exit = fadeOut() + shrinkHorizontally(),
                            ) {
                                Row {
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = meta.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = iconTint,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // AUTOPILOT CONTROL HUB BOTTOM SHEET (ALL 4 AUTOMATION PILLARS)
    // =========================================================================
    if (showAutopilotDialog) {
        val ap = state.autopilot
        ProBottomSheet(
            title = "Ballpark Autopilot Hub",
            subtitle = "Zero-friction automations from pre-game lineups to post-game exports.",
            onDismiss = { showAutopilotDialog = false },
        ) {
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

            ExpressivePrimaryButton(
                text = "Done",
                modifier = Modifier.fillMaxWidth(),
                onClick = { showAutopilotDialog = false },
            )
        }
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

    // =========================================================================
    // GEIST COMMAND CENTER STYLE OTA AUTO-UPDATE & SYNC BOTTOM SHEET
    // =========================================================================
    if (showUpdateDialog) {
        var repoInput by remember(state.githubRepo) {
            mutableStateOf(state.githubRepo.ifBlank { AppUpdater.DEFAULT_REPO })
        }

        ProBottomSheet(
            title = "OTA Auto-Update & Sync",
            subtitle = "Signed Pixel 10 Pro XL updates & Pixel Watch 4 Bluetooth sync.",
            onDismiss = {
                vm.saveGithubRepo(repoInput)
                showUpdateDialog = false
            },
        ) {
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

            val watchOutdated = state.pairedWatchVersion.isNotBlank() &&
                AppUpdater.isRemoteVersionNewer(BuildConfig.VERSION_NAME, state.pairedWatchVersion)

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
