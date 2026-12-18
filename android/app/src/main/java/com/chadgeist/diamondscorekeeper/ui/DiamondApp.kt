package com.chadgeist.diamondscorekeeper.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Scoreboard
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import com.chadgeist.diamondscorekeeper.domain.PitcherRestRow
import com.chadgeist.diamondscorekeeper.network.AppUpdater
import com.chadgeist.diamondscorekeeper.ui.components.ExpressivePrimaryButton
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.TonalListTile
import com.chadgeist.diamondscorekeeper.ui.components.rememberHapticTap
import com.chadgeist.diamondscorekeeper.ui.screens.GamesHomeScreen
import com.chadgeist.diamondscorekeeper.ui.screens.LiveScoringScreen
import com.chadgeist.diamondscorekeeper.ui.screens.NewGameScreen
import com.chadgeist.diamondscorekeeper.ui.screens.ScorebookScreen
import com.chadgeist.diamondscorekeeper.ui.screens.TeamsScreen
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Gold500
import com.chadgeist.diamondscorekeeper.ui.theme.Turf700
import com.chadgeist.diamondscorekeeper.ui.theme.Turf800
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.HighlightCardExporter
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

private data class NavTabMeta(
    val tab: DiamondTab,
    val label: String,
    val icon: ImageVector,
)

private val NAV_TABS = listOf(
    NavTabMeta(DiamondTab.GAMES, "Games", Icons.Rounded.Scoreboard),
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
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                                .padding(horizontal = if (isSelected) 15.dp else 12.dp),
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
    // AUTOPILOT CONTROL HUB DIALOG (ALL 4 AUTOMATION PILLARS)
    // =========================================================================
    if (showAutopilotDialog) {
        val ap = state.autopilot
        AlertDialog(
            onDismissRequest = { showAutopilotDialog = false },
            shape = RoundedCornerShape(30.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Ballpark Autopilot Hub", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        desc = "Records routine bases-empty hits/outs, HRs, walks, Ks, and 2-out grounders/flyouts in 1 tap—only asks about runners on real judgment calls.",
                        checked = ap.oneTapRoutinePlays,
                        onToggle = { vm.updateAutopilotToggle("oneTap", it) },
                    )
                    AutopilotSwitchTile(
                        title = "Auto-Start 15s / 18s Pitch Clock",
                        desc = "Automatically resets and starts ticking the MLB/MiLB pitch clock after every pitch and plate appearance.",
                        checked = ap.autoStartPitchClock,
                        onToggle = { vm.updateAutopilotToggle("pitchClock", it) },
                    )
                    AutopilotSwitchTile(
                        title = "Auto Pitch-Smart Threshold Lock",
                        desc = "Automatically locks a youth pitcher's rest-day tier when they cross a threshold while finishing the current batter (Reg VI(c)).",
                        checked = ap.autoLockPitchThresholds,
                        onToggle = { vm.updateAutopilotToggle("pitchLock", it) },
                    )
                    AutopilotSwitchTile(
                        title = "Auto Youth Fair-Play Lineup & Rotation",
                        desc = "Balances starting lineups from season Fair-Play stats and rotates continuous-order defense between innings so nobody sits twice.",
                        checked = ap.autoFairPlayDefense,
                        onToggle = { vm.updateAutopilotToggle("fairPlay", it) },
                    )
                    AutopilotSwitchTile(
                        title = "Background Wi-Fi Starred Club Sync",
                        desc = "Silently keeps your ${state.favoriteMlbIds.size} starred MLB/MiLB rosters fresh in local SQLite over Wi-Fi.${if (state.lastAutopilotSyncNote.isNotBlank()) " (${state.lastAutopilotSyncNote})" else ""}",
                        checked = ap.backgroundWifiSync,
                        onToggle = { vm.updateAutopilotToggle("bgSync", it) },
                    )
                    AutopilotSwitchTile(
                        title = "End-of-Game Autopilot Package",
                        desc = "On Final, automatically saves the PDF Paper Scorebook, writes a rolling Season JSON backup, and opens your BAND Recap & Pitcher Rest alerts.",
                        checked = ap.postGamePackage,
                        onToggle = { vm.updateAutopilotToggle("postGame", it) },
                    )
                }
            },
            confirmButton = {
                ExpressivePrimaryButton(
                    text = "Done",
                    onClick = { showAutopilotDialog = false },
                )
            },
        )
    }

    // =========================================================================
    // END-OF-GAME AUTOPILOT SUMMARY SHEET (AUTO PDF + BACKUP + BAND + CALENDAR)
    // =========================================================================
    state.postGameReport?.let { report ->
        AlertDialog(
            onDismissRequest = { vm.dismissPostGameReport() },
            shape = RoundedCornerShape(30.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Post-Game Autopilot Complete", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = report.headline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )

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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "#${row.number} ${row.name} (${row.actualPitches} P • ${row.restDays}d rest)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Eligible: ${row.eligibleDate}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    SmallActionPill(
                                        text = "Add to Calendar",
                                        icon = Icons.Rounded.CalendarMonth,
                                        onClick = { openPitcherEligibilityCalendarEvent(context, row) },
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.dismissPostGameReport() }) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // =========================================================================
    // GEIST COMMAND CENTER STYLE OTA AUTO-UPDATE & SYNC DIALOG
    // =========================================================================
    if (showUpdateDialog) {
        var repoInput by remember(state.githubRepo) {
            mutableStateOf(state.githubRepo.ifBlank { AppUpdater.DEFAULT_REPO })
        }

        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            shape = RoundedCornerShape(30.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("OTA Auto-Update & Sync", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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

                    Text(
                        text = "Checks GitHub Releases automatically on launch & resume and installs signed Pixel updates while preserving all Room SQLite rosters & scored games.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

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

                    OutlinedButton(
                        onClick = { vm.refreshWatchConnectionAndSync(silent = false) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Watch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        val watchTxt = if (state.connectedWatches.isNotEmpty()) {
                            "Sync to ${state.connectedWatches.first()} (Connected ✓)"
                        } else {
                            "Sync Live Score to Pixel Watch 4"
                        }
                        Text(watchTxt)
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
                }
            },
            confirmButton = {
                Button(
                    onClick = { vm.checkForUpdates(repoSlug = repoInput, silentIfUpToDate = false) },
                    enabled = !updateState.checking && !updateState.downloading,
                    shape = CircleShape,
                ) {
                    Text(if (updateState.checking) "Checking..." else "Check Updates")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        vm.saveGithubRepo(repoInput)
                        showUpdateDialog = false
                    },
                ) {
                    Text("Close")
                }
            },
        )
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

/**
 * Opens an all-day Pixel Calendar reminder for a pitcher's Pitch Smart eligibility return date,
 * shifting any active bullpen check off Chad's protected days (Wed Roundtable, Thu Scouts, Fri Rest, Sun Family).
 */
private fun openPitcherEligibilityCalendarEvent(context: Context, row: PitcherRestRow) {
    val rawDate = runCatching { LocalDate.parse(row.eligibleDate) }.getOrElse { LocalDate.now().plusDays(1) }
    val protectedDays = setOf(DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY)
    var checkDate = rawDate
    while (checkDate.dayOfWeek in protectedDays) {
        checkDate = checkDate.plusDays(1)
    }
    val startMillis = checkDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val shiftNote = if (checkDate != rawDate) {
        " (Official baseball rest eligibility: ${row.eligibleDate}; reminder placed on next open non-protected day $checkDate.)"
    } else ""

    val calIntent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + 86_400_000L)
        putExtra(CalendarContract.Events.TITLE, "Pitching Eligible: #${row.number} ${row.name} (${row.teamName})")
        putExtra(
            CalendarContract.Events.DESCRIPTION,
            "Threw ${row.actualPitches} pitches on ${row.gameDate} (${row.restDays} mandatory rest days).$shiftNote",
        )
    }
    runCatching { context.startActivity(calIntent) }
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
