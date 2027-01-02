package com.chadgeist.diamondscorekeeper.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SportsBaseball
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.BuildConfig
import com.chadgeist.diamondscorekeeper.network.AppUpdater
import com.chadgeist.diamondscorekeeper.ui.DiamondTab
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.components.BallparkPassportSheet
import com.chadgeist.diamondscorekeeper.ui.components.BentoCard
import com.chadgeist.diamondscorekeeper.ui.components.BoxScorePhotoImporterSheet
import com.chadgeist.diamondscorekeeper.ui.components.BullpenAndPracticeLabSheet
import com.chadgeist.diamondscorekeeper.ui.components.FieldOpsToolkitSheet
import com.chadgeist.diamondscorekeeper.ui.components.ModernTextField
import com.chadgeist.diamondscorekeeper.ui.components.ProBottomSheet
import com.chadgeist.diamondscorekeeper.ui.components.SegmentedPillRow
import com.chadgeist.diamondscorekeeper.ui.components.SmallActionPill
import com.chadgeist.diamondscorekeeper.ui.components.StatusCapsule
import com.chadgeist.diamondscorekeeper.ui.components.YouthDiamondClinicSheet
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald

/**
 * v30.0.0 Organized Toolkit & Settings Screen:
 * Tucks all advanced coaching, PDF, Pixel Watch 4 OTA, Vault backup, and broadcast tools
 * into one clean, grouped directory so primary screens stay clutter-free.
 */
@Composable
fun ToolkitMoreScreen(
    state: DiamondUiState,
    vm: DiamondViewModel,
    onOpenSettingsTab: (String) -> Unit,
    onOpenVaultBackup: () -> Unit,
    onOpenAutoAudioHub: () -> Unit,
) {
    var showFieldOpsSheet by remember { mutableStateOf(false) }
    var fieldOpsInitialTab by remember { mutableStateOf("rules") }
    var showBullpenLabSheet by remember { mutableStateOf(false) }
    var showPhotoBoxImporter by remember { mutableStateOf(false) }
    var showYouthMeritClinic by remember { mutableStateOf(false) }
    var showBallparkPassport by remember { mutableStateOf(false) }
    var showCoPilotSheet by remember { mutableStateOf(false) }
    var coPilotCodeInput by remember(state.coPilotJoinedCode) { mutableStateOf(state.coPilotJoinedCode) }

    val watchOutdated = state.pairedWatchVersion.isNotBlank() &&
        AppUpdater.isRemoteVersionNewer(BuildConfig.VERSION_NAME, state.pairedWatchVersion)
    val phoneUpdateReady = state.updateState.latestInfo?.isNewer == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text(
                text = "Toolkit & Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Diamond Scorekeeper v${BuildConfig.VERSION_NAME} • Pixel 10 Pro XL & Watch 4",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 1. Display & Theme Card
        BentoCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Follows your Pixel Light / Carbon-Dark setting automatically by default",
                        style = MaterialTheme.typography.labelSmall,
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

        // 2. App, Pixel Watch 4 & Backup Vault
        BentoCard(contentPadding = PaddingValues(16.dp)) {
            Text(
                text = "APP, PIXEL WATCH 4 & BACKUP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            ToolkitDirectoryRow(
                icon = Icons.Rounded.SystemUpdate,
                title = "App & Pixel Watch 4 Auto-Updater",
                subtitle = when {
                    phoneUpdateReady -> "Update ${state.updateState.latestInfo?.tagName} ready to install"
                    watchOutdated -> "Pixel Watch 4 update ready to push over Bluetooth"
                    state.connectedWatches.isNotEmpty() -> "${state.connectedWatches.first()} synced • v${BuildConfig.VERSION_NAME}"
                    else -> "Check GitHub releases & push Wear OS watch OTA"
                },
                badge = if (phoneUpdateReady || watchOutdated) "UPDATE" else null,
                onClick = { onOpenSettingsTab("updates") },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.Download,
                title = "Backup & Encrypted Vault (.dskbackup)",
                subtitle = "${state.teams.size} teams & ${state.games.size} games stored locally on device",
                onClick = onOpenVaultBackup,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Autopilot, Haptics & Battery Saver",
                subtitle = "${state.autopilot.activeCount}/6 scoring automations active",
                onClick = { onOpenSettingsTab("autopilot") },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.Explore,
                title = "Display, Haptics & Geist Command Center",
                subtitle = "Blind-thumb haptics, Material You & Command Center sync",
                onClick = { onOpenSettingsTab("general") },
            )
        }

        // 3. Gameday, Sync & Broadcast Tools
        BentoCard(contentPadding = PaddingValues(16.dp)) {
            Text(
                text = "GAMEDAY, SYNC & AUDIO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            ToolkitDirectoryRow(
                icon = Icons.Rounded.QrCode2,
                title = "Dugout Co-Pilot (6-Digit Live Phone Sync)",
                subtitle = when {
                    state.coPilotHostCode.isNotBlank() -> "Hosting Room ${state.coPilotHostCode}"
                    state.coPilotJoinedCode.isNotBlank() -> "Joined Room ${state.coPilotJoinedCode}"
                    else -> "Share live game scoring across two phones"
                },
                onClick = { showCoPilotSheet = true },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.LiveTv,
                title = "Local Wi-Fi Stadium TV & OBS Overlay",
                subtitle = if (state.localTvServerPort > 0) {
                    "Live on ${state.localTvServerUrls.firstOrNull() ?: ":${state.localTvServerPort}"} (Tap to stop)"
                } else {
                    "Broadcast live scoreboard over local hotspot (Port 8088)"
                },
                badge = if (state.localTvServerPort > 0) "LIVE" else null,
                onClick = { vm.toggleLocalStadiumTvServer() },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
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
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Column {
                        Text("Stadium PA Voice Announcer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Announces batters automatically during live scoring", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(
                    checked = state.paAnnouncerEnabled,
                    onCheckedChange = { vm.togglePaAnnouncer() },
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = "Drive-Home Audio Briefings",
                subtitle = "Spoken recaps of your games and favorite MLB clubs",
                onClick = onOpenAutoAudioHub,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.PhotoCamera,
                title = "Scan Paper Box Score / Scorebook (OCR)",
                subtitle = "Import a paper scorebook photo offline with pitch counts",
                onClick = { showPhotoBoxImporter = true },
            )
        }

        // 4. Coaching, Rules, Tournaments & Printables
        BentoCard(contentPadding = PaddingValues(16.dp)) {
            Text(
                text = "COACHING, RULES & PRINTABLES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            ToolkitDirectoryRow(
                icon = Icons.Rounded.Gavel,
                title = "Rulebook, Bat Stamp Checker & Lightning Timer",
                subtitle = "MLB, Little League, USSSA, NFHS & Fastpitch rules offline",
                onClick = {
                    fieldOpsInitialTab = "rules"
                    showFieldOpsSheet = true
                },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.MenuBook,
                title = "50-Scenario Umpire & Rules Quiz",
                subtitle = "Interactive casebook quiz + offline P2P dugout mesh",
                onClick = { vm.openWave10StudioSheet("quiz") },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.Timer,
                title = "Bullpen, Pop-Time, Speed & Practice Timer",
                subtitle = "Track bullpens, 60-yd / H-to-1B splits, cage BP & practice blocks",
                onClick = { showBullpenLabSheet = true },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.Videocam,
                title = "Swing & Pitching Mechanics Video Lab",
                subtitle = "Frame-by-frame telestrator & joint-angle comparison",
                onClick = { vm.openWave10StudioSheet("mechanics") },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.AccountTree,
                title = "Tournament Multi-Field Ops & Pitch Affidavits",
                subtitle = "6-field board, umpire crew schedule & printable PDF affidavits",
                onClick = { vm.openEpoch2Sheet("tourney") },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.PictureAsPdf,
                title = "Recruiting Dossiers & Athlete Trading Cards",
                subtitle = "Printable 1-page college dossiers & baseball cards (.PDF)",
                onClick = { vm.openEpoch2Sheet("recruiting") },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.SportsBaseball,
                title = "Fastpitch Softball DP/FLEX & Windmill Suite",
                subtitle = "DP/FLEX linkage validator, slap defense & rise/drop chart",
                onClick = { vm.openFastpitchSuiteSheet("dpflex") },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.Groups,
                title = "Full Roster Studio & MLB 30-Org Roster Sync",
                subtitle = "Advanced player profiles, walk-up MP3s, CSV exports & yearbooks",
                onClick = { vm.selectTab(DiamondTab.TEAMS) },
            )
        }

        // 5. Scouting America & Family Extras
        BentoCard(contentPadding = PaddingValues(16.dp)) {
            Text(
                text = "SCOUTING & BALLPARK EXTRAS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold,
            )
            ToolkitDirectoryRow(
                icon = Icons.Rounded.EmojiEvents,
                title = "Scouting America Merit Badge Workbook",
                subtitle = "Sports & Athletics Merit Badge tracker (.PDF) • Protected-Day aware",
                onClick = { showYouthMeritClinic = true },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.Place,
                title = "Family MLB & PA MiLB Ballpark Passport",
                subtitle = "${state.ballparkPassportVisits.size} stadium visits stamped offline",
                onClick = { showBallparkPassport = true },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ToolkitDirectoryRow(
                icon = Icons.Rounded.Bolt,
                title = "Pro Farm Prospect Map & Armchair GM Lab",
                subtitle = "MLB -> AAA -> AA -> A+ affiliate map & trade simulator",
                onClick = { vm.openWave9ProSheet("map") },
            )
        }

        Spacer(Modifier.height(92.dp))
    }

    // ---- Tucked-Away Tool Bottom Sheets ----
    if (showFieldOpsSheet) {
        FieldOpsToolkitSheet(
            initialTab = fieldOpsInitialTab,
            activeGame = state.activeGame,
            activeDerived = state.activeDerived,
            currentNoNewInningMin = state.activeGame?.rules?.noNewInningMin ?: 0,
            currentDropDeadMin = state.activeGame?.rules?.dropDeadMin ?: 0,
            firstPitchEpochMs = state.activeDerived?.firstPitchEpochMs ?: 0L,
            onTriggerGameLightningDelay = if (state.activeGame != null) ({ clear -> vm.triggerLightningDelay(clear) }) else null,
            onApplyTimeLimitsAndStamp = if (state.activeGame != null) ({ nni, dd, restamp ->
                vm.updateActiveGameTimeLimits(nni, dd, restamp)
            }) else null,
            onDismiss = { showFieldOpsSheet = false },
        )
    }

    if (showBullpenLabSheet) {
        BullpenAndPracticeLabSheet(
            teams = state.teams,
            games = state.games,
            bullpenLogs = state.bullpenLogs,
            cageLogs = state.cageLogs,
            practicePlans = state.practicePlans,
            onSaveBullpen = { vm.saveBullpenSession(it) },
            onDeleteBullpen = { vm.deleteBullpenSession(it) },
            onSaveCage = { vm.saveCageSession(it) },
            onDeleteCage = { vm.deleteCageSession(it) },
            onRecordPlayerPopTime = { tid, pid, sec -> vm.recordPlayerPopTime(tid, pid, sec) },
            onRecordPlayerSlideStep = { tid, pid, sec -> vm.recordPlayerSlideStepTime(tid, pid, sec) },
            onRecordPlayerBaseRunningSplit = { tid, pid, kind, sec, clinic ->
                vm.recordPlayerBaseRunningSplit(tid, pid, kind, sec, clinic)
            },
            onSavePracticePlan = { vm.savePracticePlan(it) },
            onDeletePracticePlan = { vm.deletePracticePlan(it) },
            onDismiss = { showBullpenLabSheet = false },
        )
    }

    if (showPhotoBoxImporter) {
        BoxScorePhotoImporterSheet(
            teams = state.teams,
            favoriteMlbIds = state.favoriteMlbIds,
            onImportGame = { gm ->
                showPhotoBoxImporter = false
                vm.saveImportedBoxScoreGame(gm)
            },
            onToast = { vm.showToast(it) },
            onDismiss = { showPhotoBoxImporter = false },
        )
    }

    if (showYouthMeritClinic) {
        YouthDiamondClinicSheet(
            progressLogs = state.youthSkillProgressLogs,
            meritRecords = state.meritBadgeRecords,
            onSaveProgress = { vm.saveYouthSkillProgress(it) },
            onDeleteProgress = { vm.deleteYouthSkillProgress(it) },
            onSaveMeritRecord = { vm.saveMeritBadgeRecord(it) },
            onDeleteMeritRecord = { vm.deleteMeritBadgeRecord(it) },
            onToast = { vm.showToast(it) },
            onDismiss = { showYouthMeritClinic = false },
        )
    }

    if (showBallparkPassport) {
        BallparkPassportSheet(
            visits = state.ballparkPassportVisits,
            pinnedOfflineBoxes = state.pinnedOfflineProBoxes,
            onSaveVisit = { vm.saveBallparkPassportVisit(it) },
            onDeleteVisit = { vm.deleteBallparkPassportVisit(it) },
            onOpenOfficialSlateForDate = { dateIso ->
                showBallparkPassport = false
                vm.loadProSchedule(dateIso)
                vm.selectTab(DiamondTab.PRO_HUB)
            },
            onOpenPinnedOfflineBox = { pk ->
                showBallparkPassport = false
                vm.openProGameCenter(pk)
                vm.selectTab(DiamondTab.PRO_HUB)
            },
            onDeletePinnedOfflineBox = { pk -> vm.unpinOfflineProBoxScore(pk) },
            onDismiss = { showBallparkPassport = false },
        )
    }

    if (showCoPilotSheet) {
        ProBottomSheet(
            title = "Dugout Co-Pilot Live Sync",
            subtitle = "Broadcast your active game or follow another phone with a 6-digit room code.",
            onDismiss = { showCoPilotSheet = false },
        ) {
            if (state.coPilotLastSyncNote.isNotBlank()) {
                Text(
                    text = state.coPilotLastSyncNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (state.coPilotHostCode.isBlank()) {
                    SmallActionPill(
                        text = "Host Active Game",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = { vm.startHostingCoPilot() },
                    )
                } else {
                    SmallActionPill(
                        text = "Stop Hosting (${state.coPilotHostCode})",
                        onClick = { vm.stopHostingCoPilot() },
                    )
                }
                if (state.coPilotJoinedCode.isNotBlank()) {
                    SmallActionPill(
                        text = "Leave Room ${state.coPilotJoinedCode}",
                        onClick = { vm.leaveCoPilotRoom() },
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModernTextField(
                    value = coPilotCodeInput,
                    onValueChange = { coPilotCodeInput = it.filter(Char::isDigit).take(6) },
                    label = "6-Digit Room Code",
                    modifier = Modifier.weight(1f),
                )
                SmallActionPill(
                    text = "Join",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        vm.joinCoPilotRoom(coPilotCodeInput)
                        showCoPilotSheet = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ToolkitDirectoryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!badge.isNullOrBlank()) {
                StatusCapsule(
                    text = badge,
                    containerColor = BallEmerald.copy(alpha = 0.18f),
                    contentColor = BallEmerald,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
