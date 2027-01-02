package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.BallparkAudioController
import com.chadgeist.diamondscorekeeper.util.BoxScoreOcrParser
import com.chadgeist.diamondscorekeeper.util.CommandCenterBridge
import com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer
import com.chadgeist.diamondscorekeeper.util.MajorWave10Systems
import com.chadgeist.diamondscorekeeper.util.MultiSportArmCrossoverEntry
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * v29.0.0 Major Milestone Wave 10 Capstone Hub:
 * - 10.2 Zero-Router Peer-to-Peer AES-256-GCM Encrypted Dugout Mesh
 * - 10.3 Multi-Sport Geist Command Center & BICYFL Fall Youth-Football Arm-Care Crossover
 * - 10.4 Hands-Free Conversational Dugout Voice Q&A
 * - 10.5 Handwritten Paper Scorebook Sheet OCR Reconstructor
 * - 10.6 OBS / YouTube Live Transparent Chroma-Free Broadcast Overlay (:8088/obs)
 * - 10.7 25-Year Standalone Single-File HTML5 Time-Capsule Exporter (.HTML)
 * - 10.8 1,000-Game Ultra-Scale Engine & SHA-256 Vault Checksum Benchmark (<3ms)
 */
@Composable
fun MajorWave10StudioSheet(
    state: DiamondUiState,
    vm: DiamondViewModel,
    initialTab: String = "voice", // "voice" | "mesh" | "bicyfl" | "paper_ocr" | "capsule"
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(initialTab) }

    // 10.4 Dugout Voice Q&A state
    var voiceQuery by remember { mutableStateOf("Who's due up?") }
    var latestAnswer by remember(state.activeGameId, state.activeGame?.events?.size) {
        mutableStateOf(
            MajorWave10Systems.answerDugoutVoiceQuestion(
                rawQuestion = "Who's due up?",
                activeGame = state.activeGame,
                allGames = state.games,
                pitchRules = state.pitchRules,
            )
        )
    }

    // 10.2 Zero-Router Mesh state
    var meshRoomCode by remember { mutableStateOf("DUGOUT-29") }
    var manualPeerIp by remember { mutableStateOf("") }
    var meshStatusNote by remember { mutableStateOf(MajorWave10Systems.DugoutZeroRouterMeshManager.lastMeshEventNote) }
    var meshRunning by remember { mutableStateOf(MajorWave10Systems.DugoutZeroRouterMeshManager.isMeshRunning) }

    // 10.3 BICYFL Multi-Sport Arm-Care Crossover form state
    var bicyflAthleteName by remember { mutableStateOf("") }
    var bicyflClubName by remember { mutableStateOf(state.teams.firstOrNull { it.mlbId <= 0 }?.name.orEmpty()) }
    var playsBicyfl by remember { mutableStateOf(true) }
    var footballRole by remember { mutableStateOf("QB (Dual Overhead)") }
    var restStartIso by remember { mutableStateOf(ScoreEngine.todayIso()) }

    // 10.5 Handwritten Paper Scorebook Sheet OCR state
    var paperTextLines by remember {
        mutableStateOf(
            "#7 Chase Geist SS 1B 6-3 2B\n#12 Aubree Geist CF BB F8 1B\n#4 Mason Miller P K 1B HR"
        )
    }
    var paperOpponent by remember { mutableStateOf("Frontier Rivals") }
    var paperMyRuns by remember { mutableStateOf("4") }
    var paperOppRuns by remember { mutableStateOf("2") }
    var isScanningPaper by remember { mutableStateOf(false) }

    val paperPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                isScanningPaper = true
                runCatching {
                    val img = InputImage.fromFilePath(context, uri)
                    val rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    try {
                        val res = rec.process(img).await()
                        val lines = res.textBlocks.flatMap { it.lines }
                            .sortedBy { it.boundingBox?.top ?: 0 }
                            .map { it.text }
                        if (lines.isNotEmpty()) {
                            paperTextLines = lines.joinToString("\n")
                        }
                    } finally {
                        rec.close()
                    }
                }
                isScanningPaper = false
            }
        }
    }

    // 10.8 Vault SHA-256 & 1,000-Game Scale Benchmark state
    var vaultReport by remember {
        mutableStateOf(MajorWave10Systems.runVaultIntegrityAuditAnd1000GameBenchmark(state.teams, state.games))
    }

    ProBottomSheet(
        title = "Major Wave 10 • v29.0.0 Studio",
        subtitle = "Voice Q&A, Zero-Router Mesh, BICYFL Arm Bridge, Paper OCR, /obs & Time Capsule",
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "voice" to "🎙 Dugout Q&A",
                "mesh" to "📡 P2P Mesh & /obs",
                "bicyfl" to "🏈 BICYFL Arm Bridge",
                "paper_ocr" to "📝 Paper Scorebook OCR",
                "capsule" to "🏛 25-Yr HTML & Audit",
            ).forEach { (key, label) ->
                FilterChip(
                    selected = activeTab == key,
                    onClick = { activeTab = key },
                    label = { Text(label, fontWeight = FontWeight.Bold) },
                )
            }
        }

        when (activeTab) {
            "voice" -> {
                TonalListTile {
                    Text(
                        text = "Hands-Free Conversational Dugout Q&A",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Text(
                        text = "Ask natural dugout questions aloud or tap a 1-tap question pill — answered 100% offline from real ScoreEngine state.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            "Who's due up?",
                            "How many pitches left before next rest tier?",
                            "What's the score and count?",
                            "Who can courtesy run?",
                            "Mandatory play check",
                        ).forEach { presetQ ->
                            SmallActionPill(
                                text = presetQ,
                                onClick = {
                                    voiceQuery = presetQ
                                    val ans = MajorWave10Systems.answerDugoutVoiceQuestion(
                                        rawQuestion = presetQ,
                                        activeGame = state.activeGame,
                                        allGames = state.games,
                                        pitchRules = state.pitchRules,
                                    )
                                    latestAnswer = ans
                                    BallparkAudioController.speak(context, ans.spokenAnswer)
                                },
                            )
                        }
                    }

                    ModernTextField(
                        value = voiceQuery,
                        onValueChange = { voiceQuery = it },
                        label = "Ask Dugout Question (e.g. 'Where did #7 hit last time?')",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallActionPill(
                            text = "Answer & Speak",
                            icon = Icons.Rounded.VolumeUp,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = {
                                val ans = MajorWave10Systems.answerDugoutVoiceQuestion(
                                    rawQuestion = voiceQuery,
                                    activeGame = state.activeGame,
                                    allGames = state.games,
                                    pitchRules = state.pitchRules,
                                )
                                latestAnswer = ans
                                BallparkAudioController.speak(context, ans.spokenAnswer)
                            },
                        )
                        SmallActionPill(
                            text = "Listen Mic",
                            icon = Icons.Rounded.Mic,
                            onClick = {
                                BallparkAudioController.listenOnce(
                                    context = context,
                                    onListeningState = {},
                                    onResult = { heard, _ ->
                                        voiceQuery = heard
                                        val ans = MajorWave10Systems.answerDugoutVoiceQuestion(
                                            rawQuestion = heard,
                                            activeGame = state.activeGame,
                                            allGames = state.games,
                                            pitchRules = state.pitchRules,
                                        )
                                        latestAnswer = ans
                                        BallparkAudioController.speak(context, ans.spokenAnswer)
                                    },
                                    onError = { err -> vm.showToast(err) },
                                )
                            },
                        )
                    }
                }

                TonalListTile {
                    StatusCapsule(
                        text = latestAnswer.categoryBadge,
                        containerColor = BallEmerald.copy(alpha = 0.2f),
                        contentColor = BallEmerald,
                    )
                    Text(
                        text = latestAnswer.spokenAnswer,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            "mesh" -> {
                TonalListTile {
                    Text(
                        text = "Zero-Router Encrypted P2P Dugout Mesh (AES-256-GCM)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Text(
                        text = "Syncs Pitch-Charting Coach & Official Scorebook directly over local link/subnet with zero cell towers and zero cloud servers.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ModernTextField(
                        value = meshRoomCode,
                        onValueChange = { meshRoomCode = it },
                        label = "Shared Dugout AES-256 Room Key",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = manualPeerIp,
                        onValueChange = { manualPeerIp = it },
                        label = "Optional Direct Peer IP (auto-discovered via UDP :48089)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmallActionPill(
                            text = if (meshRunning) "Stop P2P Mesh" else "Start P2P Mesh",
                            icon = Icons.Rounded.WifiTethering,
                            containerColor = if (meshRunning) OutCrimson else Gold400,
                            contentColor = if (meshRunning) MaterialTheme.colorScheme.onError else Turf950,
                            onClick = {
                                if (meshRunning) {
                                    MajorWave10Systems.DugoutZeroRouterMeshManager.stopOfflineMesh()
                                    meshRunning = false
                                } else {
                                    MajorWave10Systems.DugoutZeroRouterMeshManager.startOfflineMesh(meshRoomCode) { incoming ->
                                        vm.importOrMergePeerGameSnapshot(incoming)
                                    }
                                    MajorWave10Systems.DugoutZeroRouterMeshManager.broadcastDiscoveryBeacon()
                                    meshRunning = MajorWave10Systems.DugoutZeroRouterMeshManager.isMeshRunning
                                }
                                meshStatusNote = MajorWave10Systems.DugoutZeroRouterMeshManager.lastMeshEventNote
                            },
                        )
                        SmallActionPill(
                            text = "Beam Active Game",
                            icon = Icons.Rounded.Share,
                            enabled = state.activeGame != null,
                            onClick = {
                                state.activeGame?.let { gm ->
                                    MajorWave10Systems.DugoutZeroRouterMeshManager.broadcastDiscoveryBeacon()
                                    MajorWave10Systems.DugoutZeroRouterMeshManager.pushEncryptedGameToPeers(gm, manualPeerIp)
                                    meshStatusNote = MajorWave10Systems.DugoutZeroRouterMeshManager.lastMeshEventNote
                                }
                            },
                        )
                    }
                    Text(
                        text = "Status: $meshStatusNote • Peers: ${MajorWave10Systems.DugoutZeroRouterMeshManager.getDiscoveredPeers().joinToString().ifBlank { "Scanning local radio..." }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BallEmerald,
                    )
                }

                // 10.6 OBS / YouTube Live Chroma-Free Transparent Browser Source Overlay
                TonalListTile {
                    Text(
                        text = "OBS / YouTube Live Transparent Overlay (:8088/obs)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    val tvUrls = state.localTvServerUrls.ifEmpty { LocalStadiumTvServer.detectLocalLanUrls() }
                    val obsUrl = tvUrls.firstOrNull()?.let { "$it/obs" } ?: "http://192.168.43.1:8088/obs"
                    Text(
                        text = "Paste '$obsUrl' into an OBS 1920x1080 Browser Source for chroma-free rgba(0,0,0,0) live Scorebug + Batter Lower-Third.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SmallActionPill(
                        text = if (state.localTvServerPort > 0) "OBS Server Live (:${state.localTvServerPort}/obs)" else "Start Local :8088/obs Server",
                        containerColor = if (state.localTvServerPort > 0) BallEmerald else Gold400,
                        contentColor = Turf950,
                        onClick = { vm.toggleLocalStadiumTvServer() },
                    )
                }
            }

            "bicyfl" -> {
                TonalListTile {
                    Text(
                        text = "Geist Command Center • BICYFL Football & Baseball Arm-Care Crossover",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Text(
                        text = "Tracks dual-sport athletes playing Spring/Summer Baseball + Fall BICYFL Youth Football (especially Quarterbacks) so annual no-throw rest windows & Protected Days stay aligned.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    ModernTextField(
                        value = bicyflAthleteName,
                        onValueChange = { bicyflAthleteName = it },
                        label = "Athlete Name (matches Baseball Roster & Bullpen Logs)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = bicyflClubName,
                        onValueChange = { bicyflClubName = it },
                        label = "Baseball / Softball Club",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Plays Fall BICYFL Football", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Switch(checked = playsBicyfl, onCheckedChange = { playsBicyfl = it })
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("QB (Dual Overhead)", "WR / DB / RB", "OL / DL / LB").forEach { role ->
                            FilterChip(
                                selected = footballRole == role,
                                onClick = { footballRole = role },
                                label = { Text(role) },
                            )
                        }
                    }
                    DatePickerPillField(
                        label = "Post-Football / Off-Season Rest Start",
                        dateIso = restStartIso,
                        onDateSelected = { restStartIso = it },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallActionPill(
                            text = "Save Multi-Sport Profile",
                            icon = Icons.Rounded.Add,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            enabled = bicyflAthleteName.isNotBlank(),
                            onClick = {
                                vm.saveBicyflArmCrossoverEntry(
                                    MultiSportArmCrossoverEntry(
                                        id = "bicyfl_${System.currentTimeMillis()}",
                                        athleteName = bicyflAthleteName.trim(),
                                        springClubName = bicyflClubName.trim(),
                                        playsFallBicyflFootball = playsBicyfl,
                                        footballRole = footballRole,
                                        offSeasonRestStartIso = restStartIso,
                                    )
                                )
                                bicyflAthleteName = ""
                            },
                        )
                        SmallActionPill(
                            text = "Beam to Command Center",
                            icon = Icons.Rounded.Share,
                            onClick = {
                                CommandCenterBridge.syncToGeistCommandCenter(
                                    context = context,
                                    games = state.games,
                                    pitchRules = state.pitchRules,
                                    activeGame = state.activeGame,
                                    scheduledTeamEvents = state.scheduledTeamEvents,
                                    scheduledProGames = state.scheduledProGames,
                                    favoriteMlbIds = state.favoriteMlbIds,
                                    mlbDirectory = state.mlbDirectory,
                                    bicyflCrossoverEntries = state.bicyflArmCrossoverEntries,
                                    bullpenLogs = state.bullpenLogs,
                                    onToast = { vm.showToast(it) },
                                )
                            },
                        )
                    }
                }

                state.bicyflArmCrossoverEntries.forEach { entry ->
                    val rep = remember(entry, state.games.size, state.bullpenLogs.size) {
                        MajorWave10Systems.evaluateMultiSportArmCrossover(entry, state.games, state.bullpenLogs)
                    }
                    val badgeCol = if (rep.isDualOverheadQb) StrikeAmber else BallEmerald
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.athleteName} • ${entry.footballRole}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "${rep.totalTrackedBaseballPitches} Baseball Pitches • ${rep.recommendedNoThrowWeeks}-Wk Rest -> Open Ramp-Up ${rep.safeRampUpOpenDateIso}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeCol,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = rep.guidanceSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            SmallActionPill(
                                text = "",
                                icon = Icons.Rounded.Delete,
                                onClick = { vm.deleteBicyflArmCrossoverEntry(entry.id) },
                            )
                        }
                    }
                }
            }

            "paper_ocr" -> {
                val draft = remember(paperTextLines) {
                    BoxScoreOcrParser.parseHandwrittenScorebookSheetLines(paperTextLines.lines())
                }
                val myClub = state.teams.firstOrNull { it.mlbId <= 0 } ?: state.teams.firstOrNull()

                TonalListTile {
                    Text(
                        text = "Handwritten Paper Scorebook Page OCR Reconstructor",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Text(
                        text = "Snap a photo of a handwritten scorebook page (#Jersey Name Pos + diamond plays like 1B, 6-3, F8, BB, K, HR) to reconstruct a full GameModel.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallActionPill(
                            text = if (isScanningPaper) "Scanning ML Kit..." else "Scan Scorebook Photo",
                            icon = Icons.Rounded.CameraAlt,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = { paperPhotoLauncher.launch("image/*") },
                        )
                    }
                    ModernTextField(
                        value = paperOpponent,
                        onValueChange = { paperOpponent = it },
                        label = "Opponent Club Name",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(
                            value = paperMyRuns,
                            onValueChange = { paperMyRuns = it },
                            label = "Our Final R",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = paperOppRuns,
                            onValueChange = { paperOppRuns = it },
                            label = "Opp Final R",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    ModernTextField(
                        value = paperTextLines,
                        onValueChange = { paperTextLines = it },
                        label = "Recognized Paper Rows (#Jersey Name Pos 1B 6-3 F8...)",
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Parsed ${draft.rows.size} lineup row(s) • ${draft.totalHitsDetected} Hits detected",
                        style = MaterialTheme.typography.labelSmall,
                        color = BallEmerald,
                        fontWeight = FontWeight.Bold,
                    )
                    if (myClub != null && draft.rows.isNotEmpty()) {
                        SmallActionPill(
                            text = "Reconstruct into Scored Game (${myClub.shortName})",
                            icon = Icons.Rounded.CheckCircle,
                            containerColor = BallEmerald,
                            contentColor = Turf950,
                            onClick = {
                                val gm = BoxScoreOcrParser.reconstructHandwrittenPaperGameModel(
                                    dateIso = ScoreEngine.todayIso(),
                                    location = "Paper Scorebook Import",
                                    myTeam = myClub,
                                    myTeamIsHome = true,
                                    opponentName = paperOpponent,
                                    myRunsFinal = paperMyRuns.toIntOrNull() ?: draft.totalRunsEstimated,
                                    oppRunsFinal = paperOppRuns.toIntOrNull() ?: 0,
                                    draft = draft,
                                )
                                vm.importOrMergePeerGameSnapshot(gm)
                                vm.showToast("Reconstructed paper scorebook game (${draft.rows.size} slots) into Vault!")
                            },
                        )
                    }
                }
            }

            "capsule" -> {
                TonalListTile {
                    Text(
                        text = "25-Year Standalone HTML5 Family & Club Time-Capsule (.HTML)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Text(
                        text = "Exports a single zero-dependency .HTML file containing every club, multi-season stat table, inline SVG spray chart, Trophy Vault plaque, Ballpark Passport stamp, and Merit Badge record.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SmallActionPill(
                        text = "Export & Share 25-Year .HTML Time Capsule",
                        icon = Icons.Rounded.Share,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = {
                            MajorWave10Systems.exportAndShareTimeCapsuleHtml(
                                context = context,
                                teams = state.teams,
                                games = state.games,
                                passportVisits = state.ballparkPassportVisits,
                                meritBadges = state.meritBadgeRecords,
                                onToast = { vm.showToast(it) },
                            )
                        },
                    )
                }

                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "1,000-Game Ultra-Scale Engine & SHA-256 Vault Auditor",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Gold400,
                            )
                            Text(
                                text = vaultReport.summaryHeadline,
                                style = MaterialTheme.typography.labelSmall,
                                color = BallEmerald,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Real Vault: ${vaultReport.realTeamsCount} Clubs • ${vaultReport.realGamesCount} Games • Integrity: ${if (vaultReport.allRealEntitiesValid) "100% VALID" else "CHECK NOTES"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "SHA-256: ${vaultReport.vaultSha256Hex}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SmallActionPill(
                            text = "Re-Run 1,000x",
                            icon = Icons.Rounded.Speed,
                            onClick = {
                                vaultReport = MajorWave10Systems.runVaultIntegrityAuditAnd1000GameBenchmark(
                                    realTeams = state.teams,
                                    realGames = state.games,
                                )
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
