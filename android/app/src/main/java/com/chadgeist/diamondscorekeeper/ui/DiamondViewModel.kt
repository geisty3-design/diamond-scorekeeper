package com.chadgeist.diamondscorekeeper.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chadgeist.diamondscorekeeper.BuildConfig
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.data.GameEntity
import com.chadgeist.diamondscorekeeper.data.PitchRulesJson
import com.chadgeist.diamondscorekeeper.data.SeedData
import com.chadgeist.diamondscorekeeper.data.SettingEntity
import com.chadgeist.diamondscorekeeper.data.TeamEntity
import com.chadgeist.diamondscorekeeper.domain.AgePitchMax
import com.chadgeist.diamondscorekeeper.domain.AthleteRecruitingDossierMeta
import com.chadgeist.diamondscorekeeper.domain.BallparkDimensionsCatalog
import com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit
import com.chadgeist.diamondscorekeeper.domain.BroadcastScorebugSkin
import com.chadgeist.diamondscorekeeper.domain.PrivateFirstAidIncidentEntry
import com.chadgeist.diamondscorekeeper.domain.StarredProspectWatchEntry
import com.chadgeist.diamondscorekeeper.domain.TournamentFieldSlotState
import com.chadgeist.diamondscorekeeper.domain.TournamentUmpireSlot
import com.chadgeist.diamondscorekeeper.domain.BracketMatchupNode
import com.chadgeist.diamondscorekeeper.domain.BullpenSessionLog
import com.chadgeist.diamondscorekeeper.domain.CageHittingSessionLog
import com.chadgeist.diamondscorekeeper.domain.ClassicMlbReplayGame
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.DraftedTeamBucket
import com.chadgeist.diamondscorekeeper.domain.EquipmentCheckoutItem
import com.chadgeist.diamondscorekeeper.domain.FairPlayStats
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GameRules
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.GamedayScrapbookPhoto
import com.chadgeist.diamondscorekeeper.domain.GamedayVolunteerRoster
import com.chadgeist.diamondscorekeeper.domain.HighlightBookmarkEntry
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import com.chadgeist.diamondscorekeeper.domain.LocalDivisionGameResult
import com.chadgeist.diamondscorekeeper.domain.MeritBadgeWorkbookRecord
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.PitcherRestRow
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.PracticePlanScript
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ProAlertPrefs
import com.chadgeist.diamondscorekeeper.domain.ScheduledTeamEvent
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamExpenseEntry
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry
import com.chadgeist.diamondscorekeeper.domain.WorkspaceRoleProfile
import com.chadgeist.diamondscorekeeper.domain.YouthSkillProgressEntry
import com.chadgeist.diamondscorekeeper.network.AppUpdater
import com.chadgeist.diamondscorekeeper.network.BallparkWeatherClient
import com.chadgeist.diamondscorekeeper.network.BallparkWeatherSnapshot
import com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.network.PinnedOfflineProBoxScore
import com.chadgeist.diamondscorekeeper.network.ProClubRosterStatusReport
import com.chadgeist.diamondscorekeeper.network.ProDivisionStandings
import com.chadgeist.diamondscorekeeper.network.ProFarmStandoutPlayer
import com.chadgeist.diamondscorekeeper.network.ProGameCenterDetail
import com.chadgeist.diamondscorekeeper.network.ProOrgUnifiedLeaders
import com.chadgeist.diamondscorekeeper.network.ProPlayerProfileDetail
import com.chadgeist.diamondscorekeeper.network.ProPostseasonBracket
import com.chadgeist.diamondscorekeeper.network.ProProbableMatchupPreview
import com.chadgeist.diamondscorekeeper.network.ProProspectWatchLiveLine
import com.chadgeist.diamondscorekeeper.network.ProStatLeaderCategory
import com.chadgeist.diamondscorekeeper.network.ProTransactionItem
import com.chadgeist.diamondscorekeeper.network.ReleaseUpdateInfo
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import com.chadgeist.diamondscorekeeper.network.ScheduledProLineupEntry
import com.chadgeist.diamondscorekeeper.util.AutopilotSyncScheduler
import com.chadgeist.diamondscorekeeper.util.StarredClubAlertScheduler
import com.chadgeist.diamondscorekeeper.util.BallparkAudioController
import com.chadgeist.diamondscorekeeper.util.BallparkDjController
import com.chadgeist.diamondscorekeeper.util.BlindThumbCue
import com.chadgeist.diamondscorekeeper.util.BlindThumbFeedbackController
import com.chadgeist.diamondscorekeeper.util.CommandCenterBridge
import com.chadgeist.diamondscorekeeper.util.DecodedVaultBundle
import com.chadgeist.diamondscorekeeper.util.DecodedTapPacket
import com.chadgeist.diamondscorekeeper.util.DugoutCoPilotSync
import com.chadgeist.diamondscorekeeper.util.GameHandoffManager
import com.chadgeist.diamondscorekeeper.util.GamedayCastPublisher
import com.chadgeist.diamondscorekeeper.util.LiveScoreNotifier
import com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer
import com.chadgeist.diamondscorekeeper.util.MultiSportArmCrossoverEntry
import com.chadgeist.diamondscorekeeper.util.NfcLineupTapManager
import com.chadgeist.diamondscorekeeper.util.PdfScorebookExporter
import com.chadgeist.diamondscorekeeper.util.VaultBackupManager
import com.chadgeist.diamondscorekeeper.util.VaultCompactor
import com.chadgeist.diamondscorekeeper.wearsync.WearSyncBridge
import com.chadgeist.diamondscorekeeper.widget.DiamondScoreWidgetProvider
import com.chadgeist.diamondscorekeeper.widget.PitchSmartArmWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class DiamondTab {
    GAMES,
    PRO_HUB,
    NEW_GAME,
    LIVE,
    SCOREBOOK,
    TEAMS,
    TOOLKIT,
}

data class UpdateUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Int = 0,
    val latestInfo: ReleaseUpdateInfo? = null,
    val statusMessage: String = "",
    val downloadedApkPath: String? = null,
)

data class AutopilotSettings(
    val oneTapRoutinePlays: Boolean = true,
    val autoStartPitchClock: Boolean = true,
    val autoLockPitchThresholds: Boolean = true,
    val autoFairPlayDefense: Boolean = true,
    val backgroundWifiSync: Boolean = true,
    val postGamePackage: Boolean = true,
) {
    val activeCount: Int
        get() = listOf(
            oneTapRoutinePlays,
            autoStartPitchClock,
            autoLockPitchThresholds,
            autoFairPlayDefense,
            backgroundWifiSync,
            postGamePackage,
        ).count { it }
}

data class PostGameAutopilotReport(
    val game: GameModel,
    val headline: String,
    val bandRecap: String,
    val savedPdfPath: String?,
    val savedBackupPath: String?,
    val pitcherRestAlerts: List<PitcherRestRow>,
)

data class DiamondUiState(
    val isReady: Boolean = false,
    val currentTab: DiamondTab = DiamondTab.GAMES,
    val teams: List<TeamModel> = emptyList(),
    val games: List<GameModel> = emptyList(),
    val activeGameId: String? = null,
    val scoringMode: String = "pitch", // "pitch" | "quick" | "clicker" | "booth"
    val themeMode: String = "system", // "system" | "light" | "dark" | "bleacher"
    val hapticProfile: String = BlindThumbFeedbackController.PROFILE_HAPTIC, // "off" | "haptic" | "haptic_tone"
    val dynamicColor: Boolean = false,
    val githubRepo: String = AppUpdater.DEFAULT_REPO,
    val autoCheckUpdates: Boolean = true,
    val autopilot: AutopilotSettings = AutopilotSettings(),
    val favoriteMlbIds: Set<Int> = MlbStatsClient.DEFAULT_FAVORITE_CLUB_IDS,
    val lastAutopilotSyncNote: String = "",
    val pitchRules: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
    val mlbDirectory: List<MlbDirectoryClub> = MlbStatsClient.offlineMlbDirectory(),
    val isLoadingDirectory: Boolean = false,
    val syncingClubIds: Set<Int> = emptySet(),
    val syncStatusMessage: String? = null,
    val scheduleDate: String = ScoreEngine.todayIso(),
    val scheduledProGames: List<ScheduledProGame> = emptyList(),
    val isLoadingSchedule: Boolean = false,
    val scheduleStatusNote: String = "",
    val isAutoLaunchingProGame: Boolean = false,
    val isSyncingLiveMlbFeed: Boolean = false,
    // v10.0.0 ESPN-Killer Pro Baseball Broadcast Hub State
    val proStandings: List<ProDivisionStandings> = emptyList(),
    val proStatLeaders: List<ProStatLeaderCategory> = emptyList(),
    val proTransactions: List<ProTransactionItem> = emptyList(),
    val isLoadingProHubExtras: Boolean = false,
    val activeProGameCenter: ProGameCenterDetail? = null,
    val isLoadingProGameCenter: Boolean = false,
    val activeProPlayerProfile: ProPlayerProfileDetail? = null,
    val isLoadingProPlayerProfile: Boolean = false,
    val pinnedProGamePk: Long = 0L,
    // v11.0.0–v20.0.0: MLB Organization Farm-System Radar (MLB -> AAA -> AA -> A+ -> A) & Wave 3 Pro Hub State
    val selectedFarmOrgId: Int = 143, // Default: Philadelphia Phillies (143), 1-tap switchable to Pirates (134) & all 30 orgs
    val farmStandouts: List<ProFarmStandoutPlayer> = emptyList(),
    val unifiedOrgLeaders: ProOrgUnifiedLeaders? = null,
    val isLoadingFarmStandouts: Boolean = false,
    val milbStandingsByLevel: Map<String, List<ProDivisionStandings>> = emptyMap(),
    val isLoadingMiLbStandings: Boolean = false,
    val activeClubRosterStatus: ProClubRosterStatusReport? = null,
    val isLoadingClubRosterStatus: Boolean = false,
    val activeProbableMatchup: ProProbableMatchupPreview? = null,
    val isLoadingProbableMatchup: Boolean = false,
    val lastStarredAlertWorkerNote: String = "",
    val paAnnouncerEnabled: Boolean = false,
    val djAutoWalkupEnabled: Boolean = true,
    val walkupFadeIntoPaEnabled: Boolean = false,
    val inningBreakMusicEnabled: Boolean = false,
    val liveCastEnabled: Boolean = false,
    val activeRecordingUri: String = "",
    val activeRecordingStartEpochMs: Long = 0L,
    val scheduledTeamEvents: List<ScheduledTeamEvent> = emptyList(),
    // v12.0.0–v14.0.0: 100% Real-Data Bullpen Logs, Cage BP Logs, Timed Practice Plans, Pro Alerts & Ballpark Passport
    val bullpenLogs: List<BullpenSessionLog> = emptyList(),
    val cageLogs: List<CageHittingSessionLog> = emptyList(),
    val practicePlans: List<PracticePlanScript> = emptyList(),
    val ballparkPassportVisits: List<BallparkPassportVisit> = emptyList(),
    val tryoutCandidates: List<TryoutCandidateEntry> = emptyList(),
    val teamExpenses: List<TeamExpenseEntry> = emptyList(),
    val youthSkillProgressLogs: List<YouthSkillProgressEntry> = emptyList(),
    val highlightBookmarks: List<HighlightBookmarkEntry> = emptyList(),
    val gameScrapbookPhotos: List<GamedayScrapbookPhoto> = emptyList(),
    val crossTeamAthleteLinks: List<Set<String>> = emptyList(),
    val localDivisionResults: List<LocalDivisionGameResult> = emptyList(),
    val meritBadgeRecords: List<MeritBadgeWorkbookRecord> = emptyList(),
    val volunteerRosters: List<GamedayVolunteerRoster> = emptyList(),
    val equipmentItems: List<EquipmentCheckoutItem> = emptyList(),
    val proAlertPrefs: ProAlertPrefs = ProAlertPrefs(),
    val coPilotHostCode: String = "",
    val coPilotJoinedCode: String = "",
    val coPilotLastSyncNote: String = "",
    // v27.0.0 Wave 10: Triple-Header Battery Saver, Command Center Bridge, Local Wi-Fi TV & Classic Replayer
    val batterySaverMode: Boolean = false,
    val commandCenterAutoBridge: Boolean = true,
    val localTvServerPort: Int = 0,
    val localTvServerUrls: List<String> = emptyList(),
    val lastVaultCompactionNote: String = "",
    val activeClassicReplay: ClassicMlbReplayGame? = null,
    val isLoadingClassicReplay: Boolean = false,
    // v27.3.0 Phase II Wave 3: Quad-Box 2x2 Live Scoreboard, Starred Prospect Watchlist, Postseason Bracket & Offline Pinned Pro Box Scores
    val quadBoxGamePks: List<Long> = emptyList(),
    val quadBoxLiveDetails: Map<Long, ProGameCenterDetail> = emptyMap(),
    val starredProspectWatchlist: List<StarredProspectWatchEntry> = emptyList(),
    val prospectWatchLiveLines: List<ProProspectWatchLiveLine> = emptyList(),
    val isLoadingProspectWatch: Boolean = false,
    val proPostseasonBracket: ProPostseasonBracket? = null,
    val isLoadingPostseasonBracket: Boolean = false,
    val pinnedOfflineProBoxes: List<PinnedOfflineProBoxScore> = emptyList(),
    // v27.4.0 Phase II Wave 4: 4 Broadcast Scorebug Visual Themes & Private On-Device CCMA First-Aid Vault
    val broadcastScorebugSkin: String = BroadcastScorebugSkin.EMERALD_CLASSIC,
    val privateFirstAidLogs: List<PrivateFirstAidIncidentEntry> = emptyList(),
    // v28.0.0 Major Wave 5: Progressive Role Workspace Profiles & 3-Pane Press-Box Master Desk
    val workspaceRoleProfile: String = WorkspaceRoleProfile.ALL_TOOLS,
    val pressBoxThreePaneEnabled: Boolean = false,
    val requestOpenRulebookSheet: Boolean = false,
    // v28.1.0 -> v29.4.0 Waves 6-14: Complex Ops, Umpire Grid, Recruiting Dossiers, BICYFL Arm Bridge & Suite Modals
    val complexFields: List<TournamentFieldSlotState> = TournamentFieldSlotState.defaultSixFields(),
    val tournamentUmpireSlots: List<TournamentUmpireSlot> = emptyList(),
    val recruitingDossiersByPlayerId: Map<String, AthleteRecruitingDossierMeta> = emptyMap(),
    val bicyflArmCrossoverEntries: List<MultiSportArmCrossoverEntry> = emptyList(),
    val activeEpoch2SheetTab: String? = null,
    val activeWave9ProSheetTab: String? = null,
    val activeWave10StudioTab: String? = null,
    val activeFastpitchSuiteTab: String? = null,
    val useAdvancedScorekeeperDesk: Boolean = false,
    val connectedWatches: List<String> = emptyList(),
    val pairedWatchVersion: String = "",
    val postGameReport: PostGameAutopilotReport? = null,
    val updateState: UpdateUiState = UpdateUiState(),
    val toastMessage: String? = null,
) {
    val activeGame: GameModel?
        get() = games.find { it.id == activeGameId } ?: games.firstOrNull()

    val activeDerived: DerivedGameState?
        get() = activeGame?.let { ScoreEngine.deriveGameState(it) }
}

class DiamondViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = DiamondDatabase.get(app).dao()

    private val _state = MutableStateFlow(DiamondUiState())
    val state: StateFlow<DiamondUiState> = _state.asStateFlow()

    private var startupBgRefreshDone = false
    private var autoWatchOtaAttemptedTag: String = ""
    private var coPilotPollJob: Job? = null

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val seeded = dao.getSetting("seeded_v5")
                if (seeded == null && dao.getAllTeams().isEmpty()) {
                    val starterEntities = SeedData.starterTeams().map { TeamEntity.fromModel(it) }
                    dao.upsertTeams(starterEntities)
                    dao.setSetting(SettingEntity("seeded_v5", "true"))
                }

                // v11.1.0: Automatically purge artificial seeded schedule events & unused fictional sample youth rosters
                if (dao.getSetting("purged_artificial_seeds_v11_1") == null) {
                    val existingGames = dao.getAllGames().map { it.toModel() }
                    val usedTeamIds = existingGames.flatMap { listOfNotNull(it.away.teamId, it.home.teamId) }.toSet()
                    listOf("tm_hawks_11u", "tm_ridge_11u", "tm_storm_12u", "tm_blazers_12u").forEach { demoId ->
                        if (demoId !in usedTeamIds) {
                            dao.deleteTeam(demoId)
                        }
                    }
                    val rawSched = dao.getSetting("team_schedule_json")
                    if (!rawSched.isNullOrBlank()) {
                        runCatching {
                            val arr = JSONArray(rawSched)
                            val manualOnly = (0 until arr.length())
                                .mapNotNull { arr.optJSONObject(it)?.let(ScheduledTeamEvent::fromJson) }
                                .filterNot { it.id.startsWith("sched_seed_") }
                            val cleanedJson = JSONArray().apply { manualOnly.forEach { put(it.toJson()) } }.toString()
                            dao.setSetting(SettingEntity("team_schedule_json", cleanedJson))
                        }
                    }
                    dao.setSetting(SettingEntity("purged_artificial_seeds_v11_1", "true"))
                }
            }

            combine(
                dao.observeTeams(),
                dao.observeGames(),
                dao.observeSettings(),
            ) { teamEntities, gameEntities, settingEntities ->
                Triple(teamEntities, gameEntities, settingEntities.associate { it.key to it.value })
            }.collect { (teamEntities, gameEntities, settingsMap) ->
                val teams = teamEntities.map { it.toModel() }
                val games = gameEntities.map { it.toModel() }
                val savedActiveId = settingsMap["active_game_id"]
                val resolvedActiveId = when {
                    _state.value.activeGameId != null && games.any { it.id == _state.value.activeGameId } -> _state.value.activeGameId
                    savedActiveId != null && games.any { it.id == savedActiveId } -> savedActiveId
                    else -> games.firstOrNull()?.id
                }
                val autopilotCfg = AutopilotSettings(
                    oneTapRoutinePlays = (settingsMap["autopilot_one_tap"] ?: "true") != "false",
                    autoStartPitchClock = (settingsMap["autopilot_pitch_clock"] ?: "true") != "false",
                    autoLockPitchThresholds = (settingsMap["autopilot_pitch_lock"] ?: "true") != "false",
                    autoFairPlayDefense = (settingsMap["autopilot_fair_play"] ?: "true") != "false",
                    backgroundWifiSync = (settingsMap["autopilot_bg_sync"] ?: "true") != "false",
                    postGamePackage = (settingsMap["autopilot_post_game"] ?: "true") != "false",
                )
                val favIds = settingsMap["favorite_mlb_ids"]
                    ?.split(",")
                    ?.mapNotNull { it.trim().toIntOrNull() }
                    ?.toSet()
                    ?.takeIf { it.isNotEmpty() }
                    ?: MlbStatsClient.DEFAULT_FAVORITE_CLUB_IDS
                val lastSyncNote = settingsMap["autopilot_last_roster_sync"]
                    ?.substringAfter("|", "")
                    .orEmpty()

                val schedEvents = decodeScheduleJson(settingsMap["team_schedule_json"], teams)
                val decodedBullpens = decodeBullpenLogsJson(settingsMap["bullpen_logs_json"])
                val decodedCages = decodeCageLogsJson(settingsMap["cage_logs_json"])
                val decodedPractices = decodePracticePlansJson(settingsMap["practice_plans_json"])
                val decodedPassport = decodePassportJson(settingsMap["ballpark_passport_json"])
                val decodedTryouts = decodeTryoutCandidatesJson(settingsMap["tryout_candidates_json"])
                val decodedExpenses = decodeTeamExpensesJson(settingsMap["team_expenses_json"])
                val decodedYouthSkills = decodeYouthSkillsJson(settingsMap["youth_skill_progress_json"])
                val decodedBookmarks = decodeHighlightBookmarksJson(settingsMap["highlight_bookmarks_json"])
                val decodedGamePhotos = decodeGameScrapbookJson(settingsMap["game_scrapbook_photos_json"])
                val decodedAthleteLinks = decodeCrossTeamLinksJson(settingsMap["cross_team_athlete_links_json"])
                val decodedDivisionResults = decodeLocalDivisionResultsJson(settingsMap["local_division_results_json"])
                val decodedMeritRecords = decodeMeritBadgeRecordsJson(settingsMap["merit_badge_records_json"])
                val decodedVolunteerRosters = decodeVolunteerRostersJson(settingsMap["volunteer_rosters_json"])
                val decodedEquipmentItems = decodeEquipmentItemsJson(settingsMap["equipment_inventory_json"])
                val decodedProAlerts = ProAlertPrefs.fromJson(settingsMap["pro_alert_prefs_json"])
                val decodedQuadPks = settingsMap["quad_box_game_pks"]
                    ?.split(",")
                    ?.mapNotNull { it.trim().toLongOrNull()?.takeIf { pk -> pk > 0L } }
                    ?.distinct()
                    ?.take(4)
                    .orEmpty()
                val decodedProspectWatch = decodeStarredProspectsJson(settingsMap["starred_prospects_json"])
                val decodedPinnedBoxes = decodePinnedOfflineProBoxesJson(settingsMap["pinned_offline_pro_boxes_json"])
                val resolvedSkin = BroadcastScorebugSkin.normalize(settingsMap["broadcast_scorebug_skin"])
                LocalStadiumTvServer.activeBroadcastSkin = resolvedSkin
                val decodedFirstAid = decodePrivateFirstAidJson(settingsMap["private_first_aid_logs_json"])
                val resolvedRoleProfile = WorkspaceRoleProfile.normalize(settingsMap["workspace_role_profile"])
                val resolvedPressBox3Pane = (settingsMap["pressbox_three_pane"] ?: "false") == "true"
                val decodedComplexFields = decodeComplexFieldsJson(settingsMap["complex_fields_json"])
                val decodedUmpireSlots = decodeTournamentUmpireSlotsJson(settingsMap["tournament_umpire_slots_json"])
                val decodedRecruitingDossiers = decodeRecruitingDossiersJson(settingsMap["recruiting_dossiers_json"])
                val decodedBicyflCrossovers = decodeBicyflCrossoverJson(settingsMap["bicyfl_arm_crossover_json"])

                _state.update { prev ->
                    prev.copy(
                        isReady = true,
                        teams = teams,
                        games = games,
                        activeGameId = resolvedActiveId,
                        scoringMode = settingsMap["scoring_mode"] ?: prev.scoringMode,
                        themeMode = settingsMap["theme_mode"] ?: prev.themeMode,
                        hapticProfile = BlindThumbFeedbackController.normalizeProfile(settingsMap["haptic_profile"] ?: prev.hapticProfile),
                        dynamicColor = (settingsMap["dynamic_color"] ?: "false") == "true",
                        githubRepo = settingsMap["github_repo"]?.ifBlank { AppUpdater.DEFAULT_REPO } ?: AppUpdater.DEFAULT_REPO,
                        autoCheckUpdates = (settingsMap["auto_check_updates"] ?: "true") != "false",
                        autopilot = autopilotCfg,
                        favoriteMlbIds = favIds,
                        lastAutopilotSyncNote = lastSyncNote,
                        paAnnouncerEnabled = (settingsMap["pa_announcer"] ?: "false") == "true",
                        djAutoWalkupEnabled = (settingsMap["dj_auto_walkup"] ?: "true") != "false",
                        walkupFadeIntoPaEnabled = (settingsMap["walkup_fade_into_pa"] ?: "false") == "true",
                        inningBreakMusicEnabled = (settingsMap["inning_break_music"] ?: "false") == "true",
                        liveCastEnabled = (settingsMap["live_cast_enabled"] ?: "false") == "true",
                        scheduledTeamEvents = schedEvents,
                        bullpenLogs = decodedBullpens,
                        cageLogs = decodedCages,
                        practicePlans = decodedPractices,
                        ballparkPassportVisits = decodedPassport,
                        tryoutCandidates = decodedTryouts,
                        teamExpenses = decodedExpenses,
                        youthSkillProgressLogs = decodedYouthSkills,
                        highlightBookmarks = decodedBookmarks,
                        gameScrapbookPhotos = decodedGamePhotos,
                        crossTeamAthleteLinks = decodedAthleteLinks,
                        localDivisionResults = decodedDivisionResults,
                        meritBadgeRecords = decodedMeritRecords,
                        volunteerRosters = decodedVolunteerRosters,
                        equipmentItems = decodedEquipmentItems,
                        proAlertPrefs = decodedProAlerts,
                        quadBoxGamePks = decodedQuadPks,
                        starredProspectWatchlist = decodedProspectWatch,
                        pinnedOfflineProBoxes = decodedPinnedBoxes,
                        broadcastScorebugSkin = resolvedSkin,
                        privateFirstAidLogs = decodedFirstAid,
                        workspaceRoleProfile = resolvedRoleProfile,
                        pressBoxThreePaneEnabled = resolvedPressBox3Pane,
                        complexFields = decodedComplexFields,
                        tournamentUmpireSlots = decodedUmpireSlots,
                        recruitingDossiersByPlayerId = decodedRecruitingDossiers,
                        bicyflArmCrossoverEntries = decodedBicyflCrossovers,
                        lastStarredAlertWorkerNote = settingsMap["pro_alerts_last_worker_check"]?.substringAfter("|", "").orEmpty(),
                        coPilotHostCode = settingsMap["copilot_host_code"].orEmpty(),
                        batterySaverMode = (settingsMap["battery_saver_mode"] ?: "false") == "true",
                        commandCenterAutoBridge = (settingsMap["command_center_auto_bridge"] ?: "true") != "false",
                        lastVaultCompactionNote = settingsMap["last_vault_compaction_note"].orEmpty(),
                        pairedWatchVersion = settingsMap["paired_watch_version"].orEmpty().ifBlank { prev.pairedWatchVersion },
                        pitchRules = PitchRulesJson.decode(settingsMap["pitch_rules_json"]),
                    )
                }

                // Keep both Pixel Home-Screen Widgets synchronized with 100% real data
                val curPitchRules = PitchRulesJson.decode(settingsMap["pitch_rules_json"])
                val activeModel = games.find { it.id == resolvedActiveId } ?: games.firstOrNull()
                DiamondScoreWidgetProvider.pushLiveState(getApplication(), activeModel?.let { ScoreEngine.deriveGameState(it) })
                PitchSmartArmWidgetProvider.pushArmBoard(getApplication(), games, curPitchRules)

                if (!startupBgRefreshDone) {
                    startupBgRefreshDone = true
                    AutopilotSyncScheduler.syncSchedule(getApplication(), autopilotCfg.backgroundWifiSync)
                    StarredClubAlertScheduler.syncSchedule(getApplication(), decodedProAlerts.enabled)
                    if (autopilotCfg.backgroundWifiSync) {
                        silentRefreshFavoriteClubs(favIds)
                    }
                }
            }
        }
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _state.update { it.copy(toastMessage = msg) }
    }

    fun dismissPostGameReport() {
        _state.update { it.copy(postGameReport = null) }
    }

    fun selectTab(tab: DiamondTab) {
        _state.update { it.copy(currentTab = tab) }
    }

    fun consumeRulebookRequest() {
        _state.update { it.copy(requestOpenRulebookSheet = false) }
    }

    fun handleLauncherShortcut(cmd: String) {
        val raw = cmd.trim()
        val verb = raw.substringBefore(":").lowercase()
        val argId = raw.substringAfter(":", "").trim()
        when (verb) {
            "clicker" -> {
                setScoringMode("clicker")
                val hasLive = _state.value.activeGame != null
                _state.update {
                    it.copy(currentTab = if (hasLive) DiamondTab.LIVE else DiamondTab.NEW_GAME)
                }
                if (hasLive) showToast("Sunlight Backstop Clicker Ready")
            }
            "new_game", "new-game" -> _state.update { it.copy(currentTab = DiamondTab.NEW_GAME) }
            "pro_hub", "pro" -> {
                loadProSchedule()
                _state.update { it.copy(currentTab = DiamondTab.PRO_HUB) }
            }
            "scorebook" -> {
                if (argId.isNotBlank() && _state.value.games.any { it.id == argId }) {
                    selectGame(argId, DiamondTab.SCOREBOOK)
                } else {
                    _state.update { it.copy(currentTab = DiamondTab.SCOREBOOK) }
                }
            }
            "live" -> {
                if (argId.isNotBlank() && _state.value.games.any { it.id == argId }) {
                    selectGame(argId, DiamondTab.LIVE)
                } else {
                    _state.update { it.copy(currentTab = DiamondTab.LIVE) }
                }
            }
            "clubhouse", "teams" -> _state.update { it.copy(currentTab = DiamondTab.TEAMS) }
            "games", "home" -> _state.update { it.copy(currentTab = DiamondTab.GAMES) }
            "rules" -> _state.update {
                it.copy(
                    currentTab = DiamondTab.GAMES,
                    requestOpenRulebookSheet = true,
                )
            }
        }
    }

    // ---- v16.0.0: Live Dugout Co-Pilot Mode (6-Digit Room Code Native Phone-to-Phone Sync) ----

    fun startHostingCoPilot() {
        val g = _state.value.activeGame
        if (g == null) {
            showToast("Start or select a game first to host Dugout Co-Pilot")
            return
        }
        val code = _state.value.coPilotHostCode.takeIf { it.length == 6 }
            ?: DugoutCoPilotSync.generateSixDigitCode(g.id)
        _state.update {
            it.copy(
                coPilotHostCode = code,
                coPilotJoinedCode = "",
                coPilotLastSyncNote = "Hosting Room $code • Broadcasting live events",
            )
        }
        coPilotPollJob?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("copilot_host_code", code))
            val awayTm = _state.value.teams.find { it.id == g.away.teamId }
            val homeTm = _state.value.teams.find { it.id == g.home.teamId }
            DugoutCoPilotSync.publishNow(code, g, awayTm, homeTm)
                .onSuccess {
                    _state.update { st -> st.copy(coPilotLastSyncNote = "Room $code live (${g.events.size} events synced)") }
                }
                .onFailure { err ->
                    _state.update { st -> st.copy(coPilotLastSyncNote = "Offline — will sync when connected (${err.message})") }
                }
        }
        showToast("Dugout Co-Pilot Room $code active!")
    }

    fun stopHostingCoPilot() {
        _state.update { it.copy(coPilotHostCode = "", coPilotLastSyncNote = "") }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("copilot_host_code", ""))
        }
        showToast("Dugout Co-Pilot hosting stopped")
    }

    fun joinCoPilotRoom(rawCode: String) {
        val clean = DugoutCoPilotSync.normalizeCode(rawCode)
        if (clean.length != 6) {
            showToast("Enter all 6 digits of the Dugout Co-Pilot code")
            return
        }
        coPilotPollJob?.cancel()
        _state.update {
            it.copy(
                coPilotHostCode = "",
                coPilotJoinedCode = clean,
                coPilotLastSyncNote = "Connecting to Dugout Room $clean...",
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("copilot_host_code", ""))
        }
        coPilotPollJob = viewModelScope.launch {
            var firstPull = true
            while (_state.value.coPilotJoinedCode == clean) {
                val res = DugoutCoPilotSync.fetchLatestRoomPacket(clean)
                res.onSuccess { pair ->
                    if (pair != null) {
                        val (gameEntity, teamEntities) = pair
                        withContext(Dispatchers.IO) {
                            if (teamEntities.isNotEmpty()) dao.upsertTeams(teamEntities)
                            dao.upsertGame(gameEntity)
                            dao.setSetting(SettingEntity("active_game_id", gameEntity.id))
                        }
                        val gm = gameEntity.toModel()
                        _state.update { st ->
                            st.copy(
                                activeGameId = gm.id,
                                currentTab = if (firstPull) DiamondTab.LIVE else st.currentTab,
                                coPilotLastSyncNote = "Live Co-Pilot $clean • ${gm.away.shortName} @ ${gm.home.shortName} (${gm.events.size} events)",
                            )
                        }
                        if (firstPull) {
                            showToast("Joined Co-Pilot $clean — ${gm.away.shortName} @ ${gm.home.shortName}!")
                            firstPull = false
                        }
                    } else if (firstPull) {
                        _state.update { st ->
                            st.copy(coPilotLastSyncNote = "Room $clean waiting for primary scorekeeper's first pitch...")
                        }
                    }
                }.onFailure { err ->
                    _state.update { st ->
                        st.copy(coPilotLastSyncNote = "Room $clean retry: ${err.message}")
                    }
                }
                delay(6000L)
            }
        }
    }

    fun leaveCoPilotRoom() {
        coPilotPollJob?.cancel()
        coPilotPollJob = null
        _state.update { it.copy(coPilotJoinedCode = "", coPilotLastSyncNote = "") }
        showToast("Left Dugout Co-Pilot live feed")
    }

    fun setScoringMode(mode: String) {
        _state.update { it.copy(scoringMode = mode) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("scoring_mode", mode))
        }
    }

    fun setThemeMode(mode: String) {
        val clean = when (mode) {
            "dark", "light", "bleacher" -> mode
            else -> "system"
        }
        _state.update { it.copy(themeMode = clean) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("theme_mode", clean))
        }
        val label = when (clean) {
            "bleacher" -> "Sunlight High-Contrast"
            "dark" -> "Carbon Dark"
            "light" -> "Crisp Light"
            else -> "Follow Pixel System"
        }
        showToast("Theme: $label")
    }

    fun cycleThemeMode() {
        val next = when (_state.value.themeMode) {
            "system" -> "dark"
            "dark" -> "light"
            "light" -> "bleacher"
            else -> "system"
        }
        setThemeMode(next)
    }

    fun setHapticProfile(profile: String) {
        val clean = BlindThumbFeedbackController.normalizeProfile(profile)
        _state.update { it.copy(hapticProfile = clean) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("haptic_profile", clean))
        }
        BlindThumbFeedbackController.triggerCue(getApplication(), clean, BlindThumbCue.STRIKE_DOUBLE_TAP)
        val label = when (clean) {
            BlindThumbFeedbackController.PROFILE_OFF -> "Blind-Thumb Feedback Off"
            BlindThumbFeedbackController.PROFILE_HAPTIC_TONE -> "Haptics + Crisp Confirm Tones"
            else -> "Blind-Thumb Haptics Active"
        }
        showToast(label)
    }

    fun toggleDynamicColor() {
        val next = !_state.value.dynamicColor
        _state.update { it.copy(dynamicColor = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("dynamic_color", next.toString()))
        }
        showToast(if (next) "Pixel Material You Wallpaper Palette ON" else "Ballpark Emerald Palette ON")
    }

    fun setAdvancedScorekeeperDesk(enabled: Boolean) {
        _state.update { it.copy(useAdvancedScorekeeperDesk = enabled) }
    }

    fun selectGame(gameId: String, goToTab: DiamondTab = DiamondTab.LIVE) {
        _state.update { it.copy(activeGameId = gameId, currentTab = goToTab) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("active_game_id", gameId))
            WearSyncBridge.pushLatestDatabaseGameToWatch(getApplication())
        }
    }

    fun refreshWatchConnectionAndSync(silent: Boolean = true) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val (names, watchVer) = withContext(Dispatchers.IO) {
                WearSyncBridge.pushLatestDatabaseGameToWatch(app)
                val n = WearSyncBridge.queryConnectedWatchNames(app)
                val v = WearSyncBridge.queryPairedWatchVersion(app)
                n to v
            }
            _state.update {
                it.copy(
                    connectedWatches = names,
                    pairedWatchVersion = watchVer.ifBlank { it.pairedWatchVersion },
                )
            }
            // v15.0.0: Automatic Bluetooth Watch OTA Push whenever phone updates ahead of a v15.0.0+ watch!
            val watchSupportsBuiltInOta = watchVer.isNotBlank() && !AppUpdater.isRemoteVersionNewer("15.0.0", watchVer)
            if (
                _state.value.autoCheckUpdates &&
                names.isNotEmpty() &&
                watchSupportsBuiltInOta &&
                AppUpdater.isRemoteVersionNewer(BuildConfig.VERSION_NAME, watchVer) &&
                autoWatchOtaAttemptedTag != BuildConfig.VERSION_NAME
            ) {
                autoWatchOtaAttemptedTag = BuildConfig.VERSION_NAME
                pushWatchOtaOverBluetooth(silent = true)
            }
            if (!silent) {
                if (names.isNotEmpty()) {
                    val verNote = if (watchVer.isNotBlank()) " (Watch v$watchVer)" else ""
                    showToast("Synced live score to ${names.joinToString(", ")}$verNote!")
                } else {
                    showToast("Broadcasted state — ensure Pixel Watch 4 Bluetooth is paired & Diamond Watch APK installed.")
                }
            }
        }
    }

    // ---- Autopilot Settings & Starred Favorite Clubs ----

    fun updateAutopilotToggle(key: String, enabled: Boolean) {
        val settingKey = when (key) {
            "oneTap" -> "autopilot_one_tap"
            "pitchClock" -> "autopilot_pitch_clock"
            "pitchLock" -> "autopilot_pitch_lock"
            "fairPlay" -> "autopilot_fair_play"
            "bgSync" -> "autopilot_bg_sync"
            "postGame" -> "autopilot_post_game"
            else -> return
        }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity(settingKey, enabled.toString()))
        }
        if (key == "bgSync") {
            AutopilotSyncScheduler.syncSchedule(getApplication(), enabled)
            if (enabled) silentRefreshFavoriteClubs(_state.value.favoriteMlbIds)
        }
    }

    fun setAllAutopilot(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            listOf(
                "autopilot_one_tap",
                "autopilot_pitch_clock",
                "autopilot_pitch_lock",
                "autopilot_fair_play",
                "autopilot_bg_sync",
                "autopilot_post_game",
            ).forEach { k ->
                dao.setSetting(SettingEntity(k, enabled.toString()))
            }
        }
        AutopilotSyncScheduler.syncSchedule(getApplication(), enabled)
        showToast(if (enabled) "All 6 Autopilot systems enabled!" else "Autopilot paused — full manual mode")
    }

    fun toggleFavoriteMlbClub(mlbId: Int) {
        if (mlbId <= 0) return
        val cur = _state.value.favoriteMlbIds.toMutableSet()
        val added = if (cur.contains(mlbId)) {
            cur.remove(mlbId)
            false
        } else {
            cur.add(mlbId)
            true
        }
        _state.update { it.copy(favoriteMlbIds = cur) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("favorite_mlb_ids", cur.joinToString(",")))
        }
        showToast(if (added) "Starred for background Wi-Fi Autopilot sync" else "Removed from starred auto-sync")
    }

    private fun silentRefreshFavoriteClubs(favIds: Set<Int>) {
        if (favIds.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dir = MlbStatsClient.fetchClubDirectory().getOrNull() ?: return@launch
            _state.update { it.copy(mlbDirectory = dir) }
            val targets = dir.filter { it.mlbId in favIds }.take(8)
            var refreshed = 0
            targets.forEach { club ->
                MlbStatsClient.fetchTeamRoster(club, "active").onSuccess { tm ->
                    dao.upsertTeam(TeamEntity.fromModel(tm))
                    refreshed++
                }
            }
            if (refreshed > 0) {
                dao.setSetting(
                    SettingEntity(
                        "autopilot_last_roster_sync",
                        "${System.currentTimeMillis()}|Auto-synced $refreshed starred clubs",
                    )
                )
            }
        }
    }

    // ---- Pre-Game Autopilot: Live MLB/MiLB Schedule & 1-Tap Matchup Builder ----

    fun loadProSchedule(dateIso: String = _state.value.scheduleDate) {
        if (_state.value.isLoadingSchedule) return
        val cleanDate = dateIso.trim().ifBlank { ScoreEngine.todayIso() }
        _state.update {
            it.copy(
                scheduleDate = cleanDate,
                isLoadingSchedule = true,
                scheduleStatusNote = "Checking live MLB & MiLB slate for $cleanDate...",
            )
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                MlbStatsClient.fetchScheduleForDate(cleanDate, _state.value.favoriteMlbIds)
            }
            res.onSuccess { list ->
                val pinnedPk = _state.value.pinnedProGamePk
                if (pinnedPk > 0L) {
                    list.find { it.gamePk == pinnedPk }?.let { pinnedGame ->
                        LiveScoreNotifier.updatePinnedProGame(getApplication(), pinnedGame)
                    }
                }
                LiveScoreNotifier.evaluateOptInProAlerts(
                    context = getApplication(),
                    games = list,
                    favoriteIds = _state.value.favoriteMlbIds,
                    prefs = _state.value.proAlertPrefs,
                )
                val note = if (list.isEmpty()) {
                    "No games on $cleanDate — tap a Gameday Date pill or check Standings, Leaders & Wire!"
                } else {
                    "${list.size} MLB & MiLB games on $cleanDate"
                }
                _state.update {
                    it.copy(
                        scheduledProGames = list,
                        isLoadingSchedule = false,
                        scheduleStatusNote = note,
                    )
                }
                WearSyncBridge.updateCachedProSlate(list, _state.value.favoriteMlbIds)
                WearSyncBridge.pushGameStateToWatch(getApplication(), _state.value.activeDerived, _state.value.pitchRules, _state.value.games)
                if (_state.value.quadBoxGamePks.isNotEmpty()) {
                    refreshQuadBoxLiveDetails()
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoadingSchedule = false,
                        scheduleStatusNote = "Offline (${err.message})",
                    )
                }
            }
        }
    }

    fun stepProScheduleDate(daysDelta: Int) {
        val cur = runCatching { java.time.LocalDate.parse(_state.value.scheduleDate) }
            .getOrElse { java.time.LocalDate.now() }
        loadProSchedule(cur.plusDays(daysDelta.toLong()).toString())
    }

    fun loadProHubStandingsLeadersAndWire(force: Boolean = false) {
        val st = _state.value
        if (st.isLoadingProHubExtras) return
        if (!force && st.proStandings.isNotEmpty() && st.proStatLeaders.isNotEmpty()) return
        _state.update { it.copy(isLoadingProHubExtras = true) }
        viewModelScope.launch {
            val (standings, leaders, tx) = withContext(Dispatchers.IO) {
                val s = MlbStatsClient.fetchMlbStandings().getOrDefault(emptyList())
                val awardLeaders = MlbStatsClient.fetchMlbAwardRaceLeaderboards().getOrDefault(emptyList())
                val rawLeaders = MlbStatsClient.fetchMlbStatLeaders().getOrDefault(emptyList())
                val t = MlbStatsClient.fetchRecentTransactions().getOrDefault(emptyList())
                Triple(s, awardLeaders + rawLeaders, t)
            }
            _state.update {
                it.copy(
                    proStandings = standings,
                    proStatLeaders = leaders,
                    proTransactions = tx,
                    isLoadingProHubExtras = false,
                )
            }
        }
    }

    fun loadMiLbStandingsForLevel(levelCode: String, force: Boolean = false) {
        val st = _state.value
        if (st.isLoadingMiLbStandings) return
        if (!force && !st.milbStandingsByLevel[levelCode].isNullOrEmpty()) return
        _state.update { it.copy(isLoadingMiLbStandings = true) }
        viewModelScope.launch {
            val (fullDir, divs) = withContext(Dispatchers.IO) {
                val dir = _state.value.mlbDirectory.takeIf { it.size > 30 }
                    ?: MlbStatsClient.fetchClubDirectory().getOrElse { _state.value.mlbDirectory }
                val res = MlbStatsClient.fetchMiLbStandings(levelCode, dir).getOrDefault(emptyList())
                dir to res
            }
            _state.update { prev ->
                prev.copy(
                    mlbDirectory = fullDir,
                    milbStandingsByLevel = prev.milbStandingsByLevel + (levelCode to divs),
                    isLoadingMiLbStandings = false,
                )
            }
        }
    }

    fun loadFarmSystemRadar(parentOrgId: Int = _state.value.selectedFarmOrgId, force: Boolean = false) {
        val st = _state.value
        if (st.isLoadingFarmStandouts && st.selectedFarmOrgId == parentOrgId && !force) return
        _state.update {
            it.copy(
                selectedFarmOrgId = parentOrgId,
                isLoadingFarmStandouts = true,
            )
        }
        viewModelScope.launch {
            val (fullDir, unified) = withContext(Dispatchers.IO) {
                val dir = _state.value.mlbDirectory.takeIf { it.size > 30 }
                    ?: MlbStatsClient.fetchClubDirectory().getOrElse { _state.value.mlbDirectory }
                val orgClubs = dir.filter { it.mlbId == parentOrgId || it.parentOrgId == parentOrgId }
                val leaders = MlbStatsClient.fetchUnifiedOrgSystemLeaders(orgClubs).getOrNull()
                dir to leaders
            }
            val combinedFarm = unified?.let { u ->
                (u.battingLeaders.filter { it.levelCode != "MLB" } + u.pitchingLeaders.filter { it.levelCode != "MLB" })
                    .sortedByDescending { it.impactScore }
                    .take(14)
            }.orEmpty()
            _state.update {
                it.copy(
                    mlbDirectory = fullDir,
                    unifiedOrgLeaders = unified,
                    farmStandouts = combinedFarm,
                    isLoadingFarmStandouts = false,
                )
            }
            if (_state.value.starredProspectWatchlist.isNotEmpty()) {
                loadStarredProspectWatchlist(force = force)
            }
        }
    }

    fun openClubRosterStatus(club: MlbDirectoryClub) {
        _state.update { it.copy(isLoadingClubRosterStatus = true) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { MlbStatsClient.fetchClubRosterStatus(club) }
            res.onSuccess { report ->
                _state.update { it.copy(activeClubRosterStatus = report, isLoadingClubRosterStatus = false) }
            }.onFailure { err ->
                _state.update { it.copy(isLoadingClubRosterStatus = false) }
                showToast("Roster & IL status: ${err.message}")
            }
        }
    }

    fun closeClubRosterStatus() {
        _state.update { it.copy(activeClubRosterStatus = null, isLoadingClubRosterStatus = false) }
    }

    fun openProbablePitcherMatchup(game: ScheduledProGame) {
        _state.update { it.copy(isLoadingProbableMatchup = true) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { MlbStatsClient.fetchProbablePitcherMatchup(game) }
            res.onSuccess { preview ->
                _state.update { it.copy(activeProbableMatchup = preview, isLoadingProbableMatchup = false) }
            }.onFailure { err ->
                _state.update { it.copy(isLoadingProbableMatchup = false) }
                showToast("Probable matchup: ${err.message}")
            }
        }
    }

    fun closeProbablePitcherMatchup() {
        _state.update { it.copy(activeProbableMatchup = null, isLoadingProbableMatchup = false) }
    }

    fun openProGameCenter(gamePk: Long) {
        if (gamePk <= 0L) return
        val savedOffline = _state.value.pinnedOfflineProBoxes.find { it.gamePk == gamePk }?.detail
        _state.update {
            it.copy(
                activeProGameCenter = savedOffline ?: it.activeProGameCenter,
                isLoadingProGameCenter = true,
            )
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { MlbStatsClient.fetchProGameCenter(gamePk) }
            res.onSuccess { detail ->
                _state.update { it.copy(activeProGameCenter = detail, isLoadingProGameCenter = false) }
            }.onFailure { err ->
                _state.update { it.copy(isLoadingProGameCenter = false) }
                if (savedOffline != null) {
                    showToast("Opened Offline Vault Box Score (${savedOffline.awayAbbr} @ ${savedOffline.homeAbbr})")
                } else {
                    showToast("Game Center: ${err.message}")
                }
            }
        }
    }

    // ---- v27.3.0 Phase II Wave 3: Quad-Box 2x2 Live Scoreboard, Prospect Watchlist, Postseason Bracket & Offline Pinned Pro Box Scores ----

    fun toggleQuadBoxGame(gamePk: Long) {
        if (gamePk <= 0L) return
        val cur = _state.value.quadBoxGamePks
        val next = if (gamePk in cur) {
            cur.filterNot { it == gamePk }
        } else {
            (cur + gamePk).distinct().takeLast(4)
        }
        _state.update { it.copy(quadBoxGamePks = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("quad_box_game_pks", next.joinToString(",")))
        }
        if (gamePk !in cur) {
            refreshQuadBoxLiveDetails()
            showToast("Pinned to 2×2 Quad-Box Live Scoreboard (${next.size}/4)")
        }
    }

    fun autoFillQuadBoxWithBestFour() {
        val slate = _state.value.scheduledProGames
        if (slate.isEmpty()) {
            showToast("Load a gameday slate first to populate Quad-Box")
            return
        }
        val favs = _state.value.favoriteMlbIds
        val picked = slate
            .sortedWith(
                compareByDescending<ScheduledProGame> { it.isLive && MlbStatsClient.isKeystoneStateProGame(it) }
                    .thenByDescending { it.isLive && (it.awayMlbId in favs || it.homeMlbId in favs) }
                    .thenByDescending { it.isLive }
                    .thenByDescending { MlbStatsClient.isKeystoneStateProGame(it) }
                    .thenByDescending { it.awayMlbId in favs || it.homeMlbId in favs }
            )
            .take(4)
            .map { it.gamePk }
        _state.update { it.copy(quadBoxGamePks = picked) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("quad_box_game_pks", picked.joinToString(",")))
        }
        refreshQuadBoxLiveDetails()
        showToast("Loaded ${picked.size} games into 2×2 Quad-Box Live Scoreboard!")
    }

    fun clearQuadBox() {
        _state.update { it.copy(quadBoxGamePks = emptyList(), quadBoxLiveDetails = emptyMap()) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("quad_box_game_pks", ""))
        }
    }

    fun refreshQuadBoxLiveDetails() {
        val pks = _state.value.quadBoxGamePks.take(4)
        if (pks.isEmpty()) return
        viewModelScope.launch {
            val fetched = withContext(Dispatchers.IO) {
                pks.mapNotNull { pk ->
                    MlbStatsClient.fetchProGameCenter(pk).getOrNull()?.let { pk to it }
                }.toMap()
            }
            if (fetched.isNotEmpty()) {
                _state.update { prev ->
                    prev.copy(quadBoxLiveDetails = prev.quadBoxLiveDetails + fetched)
                }
            }
        }
    }

    private fun decodeStarredProspectsJson(raw: String?): List<StarredProspectWatchEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(StarredProspectWatchEntry::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun toggleStarredProspect(
        prospect: ProFarmStandoutPlayer,
        parentOrgId: Int = _state.value.selectedFarmOrgId,
    ) {
        if (prospect.mlbPersonId <= 0) return
        val cur = _state.value.starredProspectWatchlist
        val exists = cur.any { it.mlbPersonId == prospect.mlbPersonId }
        val next = if (exists) {
            cur.filterNot { it.mlbPersonId == prospect.mlbPersonId }
        } else {
            listOf(
                StarredProspectWatchEntry(
                    mlbPersonId = prospect.mlbPersonId,
                    fullName = prospect.fullName,
                    pos = prospect.pos,
                    levelCode = prospect.levelCode,
                    affiliateAbbr = prospect.affiliateAbbr,
                    affiliateName = prospect.affiliateName,
                    parentOrgId = parentOrgId,
                    colorHex = prospect.colorHex,
                    addedDate = ScoreEngine.todayIso(),
                )
            ) + cur
        }
        _state.update {
            it.copy(
                starredProspectWatchlist = next,
                prospectWatchLiveLines = if (exists) it.prospectWatchLiveLines.filterNot { l -> l.entry.mlbPersonId == prospect.mlbPersonId } else it.prospectWatchLiveLines,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("starred_prospects_json", json))
        }
        if (!exists) {
            loadStarredProspectWatchlist(force = true)
            showToast("★ Added ${prospect.fullName} (${prospect.affiliateAbbr}) to Prospect Call-Up Watchlist!")
        } else {
            showToast("Removed ${prospect.fullName} from Prospect Watchlist")
        }
    }

    fun loadStarredProspectWatchlist(force: Boolean = false) {
        val watch = _state.value.starredProspectWatchlist
        if (watch.isEmpty()) {
            _state.update { it.copy(prospectWatchLiveLines = emptyList(), isLoadingProspectWatch = false) }
            return
        }
        if (_state.value.isLoadingProspectWatch && !force) return
        _state.update { it.copy(isLoadingProspectWatch = true) }
        val targetDate = _state.value.scheduleDate
        viewModelScope.launch {
            val lines = withContext(Dispatchers.IO) {
                MlbStatsClient.fetchStarredProspectWatchlistLines(watch, targetDate).getOrDefault(emptyList())
            }
            _state.update {
                it.copy(
                    prospectWatchLiveLines = lines,
                    isLoadingProspectWatch = false,
                )
            }
        }
    }

    fun loadPostseasonBracket(force: Boolean = false) {
        val st = _state.value
        if (st.isLoadingPostseasonBracket) return
        if (!force && st.proPostseasonBracket != null) return
        _state.update { it.copy(isLoadingPostseasonBracket = true) }
        val targetYear = st.scheduleDate.take(4).toIntOrNull() ?: java.time.LocalDate.now().year
        viewModelScope.launch {
            val bracket = withContext(Dispatchers.IO) {
                MlbStatsClient.fetchMlbPostseasonBracket(targetYear).getOrNull()
            }
            _state.update {
                it.copy(
                    proPostseasonBracket = bracket,
                    isLoadingPostseasonBracket = false,
                )
            }
        }
    }

    private fun decodePinnedOfflineProBoxesJson(raw: String?): List<PinnedOfflineProBoxScore> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(PinnedOfflineProBoxScore::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun pinProGameBoxScoreOfflineForever(
        detail: ProGameCenterDetail,
        alsoStampPassport: Boolean = true,
    ) {
        val existing = _state.value.pinnedOfflineProBoxes.any { it.gamePk == detail.gamePk }
        if (existing) {
            unpinOfflineProBoxScore(detail.gamePk)
            return
        }
        val dateStr = detail.dateIso.ifBlank { _state.value.scheduleDate.ifBlank { ScoreEngine.todayIso() } }
        val scoreSummary = "${detail.awayAbbr} ${detail.awayRuns}, ${detail.homeAbbr} ${detail.homeRuns} (${detail.statusLabel})"
        val entry = PinnedOfflineProBoxScore(
            gamePk = detail.gamePk,
            dateIso = dateStr,
            venueName = detail.venue,
            awayAbbr = detail.awayAbbr,
            homeAbbr = detail.homeAbbr,
            headlineScore = scoreSummary,
            pinnedAtIso = ScoreEngine.todayIso(),
            detail = detail.copy(dateIso = dateStr),
        )
        val nextPinned = listOf(entry) + _state.value.pinnedOfflineProBoxes.filterNot { it.gamePk == detail.gamePk }
        _state.update { it.copy(pinnedOfflineProBoxes = nextPinned) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { nextPinned.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("pinned_offline_pro_boxes_json", json))
        }

        if (alsoStampPassport) {
            val matchedWall = BallparkDimensionsCatalog.lookupByVenueOrClub(detail.venue, detail.homeMlbId)
            val curVisits = _state.value.ballparkPassportVisits
            val matchedVisit = curVisits.firstOrNull { v ->
                (matchedWall != null && v.venueId == matchedWall.venueId) ||
                    (detail.venue.isNotBlank() && v.ballparkName.equals(detail.venue, ignoreCase = true))
            }
            if (matchedVisit != null) {
                val updatedVisit = matchedVisit.copy(
                    visitedDate = matchedVisit.visitedDate.ifBlank { dateStr },
                    matchupAndScore = matchedVisit.matchupAndScore.ifBlank { scoreSummary },
                    pinnedGamePk = detail.gamePk,
                )
                val nextVisits = listOf(updatedVisit) + curVisits.filterNot { it.venueId == matchedVisit.venueId }
                _state.update { it.copy(ballparkPassportVisits = nextVisits) }
                viewModelScope.launch(Dispatchers.IO) {
                    val vJson = JSONArray().apply { nextVisits.forEach { put(it.toJson()) } }.toString()
                    dao.setSetting(SettingEntity("ballpark_passport_json", vJson))
                }
            } else if (matchedWall != null) {
                val levelTag = if (matchedWall.venueId.startsWith("milb_")) "PA MiLB" else "MLB"
                val newVisit = BallparkPassportVisit(
                    venueId = matchedWall.venueId,
                    levelBadge = levelTag,
                    clubName = matchedWall.clubName,
                    ballparkName = matchedWall.ballparkName,
                    cityState = matchedWall.cityState,
                    visitedDate = dateStr,
                    matchupAndScore = scoreSummary,
                    memoryNotes = "Pinned official box score offline forever",
                    pinnedGamePk = detail.gamePk,
                )
                val nextVisits = listOf(newVisit) + curVisits
                _state.update { it.copy(ballparkPassportVisits = nextVisits) }
                viewModelScope.launch(Dispatchers.IO) {
                    val vJson = JSONArray().apply { nextVisits.forEach { put(it.toJson()) } }.toString()
                    dao.setSetting(SettingEntity("ballpark_passport_json", vJson))
                }
            }
        }
        showToast("📌 Pinned ${detail.awayAbbr} @ ${detail.homeAbbr} Box Score offline forever in Room SQLite!")
    }

    fun unpinOfflineProBoxScore(gamePk: Long) {
        val next = _state.value.pinnedOfflineProBoxes.filterNot { it.gamePk == gamePk }
        _state.update { it.copy(pinnedOfflineProBoxes = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("pinned_offline_pro_boxes_json", json))
        }
        showToast("Removed pinned offline box score")
    }

    fun closeProGameCenter() {
        _state.update { it.copy(activeProGameCenter = null, isLoadingProGameCenter = false) }
    }

    fun openProPlayerProfile(mlbPersonId: Int) {
        if (mlbPersonId <= 0) return
        _state.update { it.copy(isLoadingProPlayerProfile = true) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { MlbStatsClient.fetchProPlayerProfile(mlbPersonId) }
            res.onSuccess { prof ->
                _state.update { it.copy(activeProPlayerProfile = prof, isLoadingProPlayerProfile = false) }
            }.onFailure { err ->
                _state.update { it.copy(isLoadingProPlayerProfile = false) }
                showToast("Player profile: ${err.message}")
            }
        }
    }

    fun closeProPlayerProfile() {
        _state.update { it.copy(activeProPlayerProfile = null, isLoadingProPlayerProfile = false) }
    }

    fun togglePinProGameToLockScreen(game: ScheduledProGame) {
        val curPinned = _state.value.pinnedProGamePk
        if (curPinned == game.gamePk) {
            _state.update { it.copy(pinnedProGamePk = 0L) }
            LiveScoreNotifier.cancelPinnedProGame(getApplication())
            showToast("Unpinned ${game.awayAbbr} @ ${game.homeAbbr} from lock screen")
        } else {
            _state.update { it.copy(pinnedProGamePk = game.gamePk) }
            LiveScoreNotifier.updatePinnedProGame(getApplication(), game)
            showToast("Pinned ${game.awayAbbr} @ ${game.homeAbbr} live score to Pixel lock screen!")
        }
    }

    fun autoSetupAndLaunchProGame(sched: ScheduledProGame) {
        if (_state.value.isAutoLaunchingProGame) return
        _state.update { it.copy(isAutoLaunchingProGame = true) }
        showToast("Autopilot building ${sched.awayAbbr} @ ${sched.homeAbbr} lineups...")

        viewModelScope.launch {
            val (awayTeam, homeTeam) = withContext(Dispatchers.IO) {
                val dir = _state.value.mlbDirectory.takeIf { it.size > 30 }
                    ?: MlbStatsClient.fetchClubDirectory().getOrElse { _state.value.mlbDirectory }
                val awayTm = ensureTeamSyncedOrLocal(sched.awayMlbId, sched.awayName, sched.awayAbbr, sched.sportId, sched.levelCode, dir)
                val homeTm = ensureTeamSyncedOrLocal(sched.homeMlbId, sched.homeName, sched.homeAbbr, sched.sportId, sched.levelCode, dir)
                awayTm to homeTm
            }

            val presetId = sched.recommendedPresetId()
            val rules = Presets.RULE_PRESETS.find { it.id == presetId }?.rules
                ?: Presets.RULE_PRESETS.first().rules

            val awaySpId = resolvePitcherId(awayTeam, sched.awayProbablePitcherMlbId, sched.awayProbablePitcherName)
            val homeSpId = resolvePitcherId(homeTeam, sched.homeProbablePitcherMlbId, sched.homeProbablePitcherName)

            val awaySetup = applyPostedProLineup(
                base = buildDefaultSideSetup(awayTeam, rules, awaySpId),
                posted = sched.awayPostedLineup,
            )
            val homeSetup = applyPostedProLineup(
                base = buildDefaultSideSetup(homeTeam, rules, homeSpId),
                posted = sched.homePostedLineup,
            )

            _state.update { it.copy(isAutoLaunchingProGame = false) }
            createAndStartGame(
                sport = "baseball",
                presetId = presetId,
                rules = rules,
                date = sched.dateIso,
                location = sched.venueName.ifBlank { "${homeTeam.name} Ballpark" },
                awaySetup = awaySetup,
                homeSetup = homeSetup,
                mlbGamePk = sched.gamePk,
            )
            showToast("Play Ball! ${sched.awayAbbr} @ ${sched.homeAbbr} auto-configured!")
        }
    }

    fun quickLaunchStarredMatchup(awayTeamId: String, homeTeamId: String) {
        val awayTm = _state.value.teams.find { it.id == awayTeamId } ?: return
        val homeTm = _state.value.teams.find { it.id == homeTeamId } ?: return
        val sport = homeTm.sport
        val presetId = when {
            sport == "softball" -> "sb-12u-plus"
            homeTm.proLevel == "MLB" || awayTm.proLevel == "MLB" -> "mlb-regular"
            homeTm.proLevel.isNotBlank() || awayTm.proLevel.isNotBlank() -> "milb-9inn"
            else -> "bb-ll-majors"
        }
        val rules = Presets.RULE_PRESETS.find { it.id == presetId }?.rules ?: Presets.RULE_PRESETS.first().rules
        val awaySetup = buildDefaultSideSetup(awayTm, rules, null, useSeasonFairPlay = _state.value.autopilot.autoFairPlayDefense)
        val homeSetup = buildDefaultSideSetup(homeTm, rules, null, useSeasonFairPlay = _state.value.autopilot.autoFairPlayDefense)
        createAndStartGame(
            sport = sport,
            presetId = presetId,
            rules = rules,
            date = ScoreEngine.todayIso(),
            location = "${homeTm.shortName} Field",
            awaySetup = awaySetup,
            homeSetup = homeSetup,
        )
        showToast("Autopilot launched ${awayTm.shortName} @ ${homeTm.shortName}!")
    }

    private suspend fun ensureTeamSyncedOrLocal(
        mlbId: Int,
        fallbackName: String,
        fallbackAbbr: String,
        sportId: Int,
        levelCode: String,
        dir: List<MlbDirectoryClub>,
    ): TeamModel {
        val existing = _state.value.teams.find { it.mlbId == mlbId }
        val club = dir.find { it.mlbId == mlbId } ?: MlbDirectoryClub(
            mlbId = mlbId,
            sportId = sportId,
            levelCode = levelCode,
            name = fallbackName,
            abbreviation = fallbackAbbr,
            divisionName = levelCode,
            parentOrgId = mlbId,
            parentOrgName = fallbackName,
            colorHex = existing?.colorHex ?: "#183829",
        )
        val synced = MlbStatsClient.fetchTeamRoster(club, "active").getOrNull()
        if (synced != null) {
            dao.upsertTeam(TeamEntity.fromModel(synced))
            return synced
        }
        return existing ?: TeamModel(
            id = "mlb_$mlbId",
            mlbId = mlbId,
            sportId = sportId,
            proLevel = levelCode,
            name = fallbackName,
            shortName = fallbackAbbr,
            sport = "baseball",
            division = levelCode,
        )
    }

    private fun resolvePitcherId(team: TeamModel, mlbPersonId: Int, fullName: String): String? {
        if (mlbPersonId > 0) {
            team.players.find { it.id == "mlb_pl_$mlbPersonId" }?.let { return it.id }
        }
        if (fullName.isNotBlank()) {
            team.players.find { it.name.equals(fullName, ignoreCase = true) }?.let { return it.id }
        }
        return team.players.firstOrNull { it.primaryPos == "P" }?.id
    }

    private fun applyPostedProLineup(
        base: GameSideSetup,
        posted: List<ScheduledProLineupEntry>,
    ): GameSideSetup {
        if (posted.size < 9) return base
        val rosterById = base.roster.associateBy { it.playerId }.toMutableMap()
        val builtLineup = posted.take(9).map { entry ->
            val pid = "mlb_pl_${entry.mlbPersonId}"
            val match = rosterById[pid]
                ?: base.roster.find { it.name.equals(entry.fullName, ignoreCase = true) }
                ?: LineupSlot(
                    playerId = pid,
                    number = entry.jerseyNumber.ifBlank { "0" },
                    name = entry.fullName,
                    age = 26,
                    primaryPos = entry.posCode,
                ).also { rosterById[pid] = it }
            match.copy(startPos = entry.posCode)
        }
        val nextDef = base.defense.toMutableMap()
        builtLineup.forEach { slot ->
            if (slot.startPos !in setOf("DH", "BN", "DP")) {
                nextDef[slot.startPos] = slot.playerId
            }
        }
        return base.copy(
            lineup = builtLineup,
            roster = rosterById.values.toList(),
            defense = nextDef,
        )
    }

    // ---- Default & Season Fair-Play Lineup Builder ----

    fun buildDefaultSideSetup(
        team: TeamModel,
        rules: GameRules,
        selectedPitcherId: String? = null,
        useSeasonFairPlay: Boolean = _state.value.autopilot.autoFairPlayDefense,
    ): GameSideSetup {
        val allSlots = team.players.map { LineupSlot.fromPlayer(it) }
        if (allSlots.isEmpty()) {
            val fallback = (1..9).map { idx ->
                val pos = Presets.POSITIONS[idx - 1].code
                LineupSlot("pl_${team.id}_$idx", "$idx", "Player $idx", 12, "R", "R", pos, pos)
            }
            val def = fallback.associate { it.startPos to it.playerId }
            return GameSideSetup(team.id, team.name, team.shortName, team.colorHex, fallback, fallback, def)
        }

        val sp = allSlots.find { it.playerId == selectedPitcherId }
            ?: allSlots.find { it.primaryPos == "P" }
            ?: allSlots.first()

        val fieldPositions = if (rules.fourOutfielders) {
            listOf("C", "1B", "2B", "3B", "SS", "LF", "CF", "RF", "SF")
        } else {
            listOf("C", "1B", "2B", "3B", "SS", "LF", "CF", "RF")
        }

        // For youth continuous games with Fair-Play Autopilot ON, balance starting defense & order using season Fair-Play data!
        if (useSeasonFairPlay && rules.lineupMode == "continuous" && team.mlbId == 0) {
            val seasonFpMap = buildSeasonFairPlayMap(team)
            val seedDef = mapOf("P" to sp.playerId)
            val fairDef = ScoreEngine.buildFairPlayDefenseRotation(
                roster = allSlots,
                currentDefense = seedDef,
                fairPlayMap = seasonFpMap,
                fourOutfielders = rules.fourOutfielders,
                keepPitcher = true,
                keepCatcher = false,
            )
            val posByPlayer = fairDef.entries.associate { (pos, pid) -> pid to pos }
            // Put kids with fewer season plate appearances higher in the continuous batting order too!
            val summary = ScoreEngine.aggregateTeamSeasonStats(team, _state.value.games)
            val paByPlayer = summary.battingRows.associate { it.playerId to it.pa }
            val balancedOrder = allSlots.sortedBy { paByPlayer[it.playerId] ?: 0 }.map { slot ->
                slot.copy(startPos = posByPlayer[slot.playerId] ?: "BN")
            }
            return GameSideSetup(
                teamId = team.id,
                name = team.name,
                shortName = team.shortName,
                colorHex = team.colorHex,
                lineup = balancedOrder,
                roster = allSlots,
                defense = fairDef,
            )
        }

        val lineup: List<LineupSlot>
        val defense = mutableMapOf<String, String>()
        defense["P"] = sp.playerId

        when (rules.lineupMode) {
            "continuous" -> {
                val usedPos = mutableSetOf("P")
                lineup = allSlots.map { slot ->
                    val assigned = when {
                        slot.playerId == sp.playerId -> "P"
                        slot.primaryPos in fieldPositions && usedPos.add(slot.primaryPos) -> slot.primaryPos
                        else -> fieldPositions.firstOrNull { usedPos.add(it) } ?: "BN"
                    }
                    if (assigned != "BN" && assigned != "DH") defense[assigned] = slot.playerId
                    slot.copy(startPos = assigned)
                }
            }

            "dpflex" -> {
                val nonSp = allSlots.filter { it.playerId != sp.playerId || it.isTwoWay }
                val nineBatters = nonSp.take(9).toMutableList()
                while (nineBatters.size < 9 && allSlots.size > nineBatters.size) {
                    val extra = allSlots.firstOrNull { cand -> nineBatters.none { it.playerId == cand.playerId } } ?: break
                    nineBatters.add(extra)
                }
                val usedPos = mutableSetOf("P")
                val mappedBatters = nineBatters.mapIndexed { idx, slot ->
                    val assigned = when {
                        idx == 8 && sp.playerId != slot.playerId -> "DP"
                        slot.primaryPos in fieldPositions && usedPos.add(slot.primaryPos) -> slot.primaryPos
                        else -> fieldPositions.firstOrNull { usedPos.add(it) } ?: "DP"
                    }
                    if (assigned in fieldPositions) defense[assigned] = slot.playerId
                    slot.copy(startPos = assigned)
                }.toMutableList()
                if (mappedBatters.none { it.playerId == sp.playerId }) {
                    mappedBatters.add(sp.copy(startPos = "P", isFlexOnly = true))
                }
                lineup = mappedBatters
            }

            "dh" -> {
                val battersPool = allSlots.filter { it.playerId != sp.playerId || (rules.twoWayDH && it.isTwoWay) }
                val nine = battersPool.take(9).toMutableList()
                if (nine.size < 9 && nine.none { it.playerId == sp.playerId }) {
                    nine.add(sp)
                }
                val usedPos = mutableSetOf("P")
                lineup = nine.map { slot ->
                    val assigned = when {
                        slot.playerId == sp.playerId && rules.twoWayDH -> "P/DH"
                        slot.playerId == sp.playerId -> "P"
                        slot.primaryPos in fieldPositions && usedPos.add(slot.primaryPos) -> slot.primaryPos
                        else -> fieldPositions.firstOrNull { usedPos.add(it) } ?: "DH"
                    }
                    if (assigned in fieldPositions) defense[assigned] = slot.playerId
                    slot.copy(startPos = assigned)
                }
            }

            else -> { // standard9
                val nine = (listOf(sp) + allSlots.filter { it.playerId != sp.playerId }).take(9)
                val usedPos = mutableSetOf("P")
                lineup = nine.map { slot ->
                    val assigned = when {
                        slot.playerId == sp.playerId -> "P"
                        slot.primaryPos in fieldPositions && usedPos.add(slot.primaryPos) -> slot.primaryPos
                        else -> fieldPositions.firstOrNull { usedPos.add(it) } ?: "BN"
                    }
                    if (assigned in fieldPositions) defense[assigned] = slot.playerId
                    slot.copy(startPos = assigned)
                }
            }
        }

        fieldPositions.forEach { pos ->
            if (!defense.containsKey(pos)) {
                val fill = lineup.firstOrNull { !defense.values.contains(it.playerId) }
                    ?: allSlots.firstOrNull { !defense.values.contains(it.playerId) }
                if (fill != null) defense[pos] = fill.playerId
            }
        }

        return GameSideSetup(
            teamId = team.id,
            name = team.name,
            shortName = team.shortName,
            colorHex = team.colorHex,
            lineup = lineup,
            roster = allSlots,
            defense = defense,
        )
    }

    /**
     * v7.0.0: 1-Tap Sabermetric Smart Lineup Optimizer ordering 1-9+ by season OBP, QAB%, OPS & SLG.
     */
    fun buildSmartOptimizedSideSetup(
        team: TeamModel,
        rules: GameRules,
        selectedPitcherId: String? = null,
    ): GameSideSetup {
        val optimizedPlayers = ScoreEngine.optimizeLineupFromSeasonStats(team, _state.value.games)
        return buildDefaultSideSetup(
            team = team.copy(players = optimizedPlayers),
            rules = rules,
            selectedPitcherId = selectedPitcherId,
            useSeasonFairPlay = false,
        )
    }

    private fun buildSeasonFairPlayMap(team: TeamModel): Map<String, FairPlayStats> {
        val summary = ScoreEngine.aggregateTeamSeasonStats(team, _state.value.games)
        return summary.fairPlayRows.associate { row ->
            row.playerId to FairPlayStats(
                infieldInnings = row.infieldInnings,
                outfieldInnings = row.outfieldInnings,
                benchInnings = row.benchInnings,
            )
        }
    }

    /**
     * 1-Tap manual trigger to rotate the current fielding team's positions fairly mid-game.
     */
    fun autoRotateCurrentDefense() {
        val st = _state.value.activeDerived ?: return
        val defSide = st.defense
        val rotated = ScoreEngine.buildFairPlayDefenseRotation(
            roster = defSide.lineup.ifEmpty { defSide.roster },
            currentDefense = defSide.defense,
            fairPlayMap = defSide.fairPlay,
            fourOutfielders = st.rules.fourOutfielders,
            keepPitcher = true,
            keepCatcher = true,
        )
        pushEvent(
            GameEvent(
                type = "DEF_SUB",
                side = st.defenseKey,
                defenseMap = rotated,
                note = "Fair-Play Auto-Rotation",
            )
        )
        showToast("Rotated ${defSide.shortName} defense for balanced Fair-Play innings!")
    }

    fun togglePaAnnouncer() {
        val next = !_state.value.paAnnouncerEnabled
        _state.update { it.copy(paAnnouncerEnabled = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("pa_announcer", next.toString()))
        }
        if (next) {
            val st = _state.value.activeDerived
            val b = st?.currentBatter
            if (st != null && b != null && !st.isOver) {
                BallparkAudioController.announceBatter(getApplication(), st.offense.name, b)
            } else {
                BallparkAudioController.ensureTts(getApplication())
            }
        }
        showToast(if (next) "Stadium PA Announcer ON" else "Stadium PA Announcer OFF")
    }

    fun toggleDjAutoWalkup() {
        val next = !_state.value.djAutoWalkupEnabled
        _state.update { it.copy(djAutoWalkupEnabled = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("dj_auto_walkup", next.toString()))
        }
        if (!next) {
            BallparkDjController.fadeOutAndStop()
        }
        showToast(if (next) "Auto Walk-Up Music ON" else "Auto Walk-Up Music OFF")
    }

    fun toggleInningBreakMusic() {
        val next = !_state.value.inningBreakMusicEnabled
        _state.update { it.copy(inningBreakMusicEnabled = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("inning_break_music", next.toString()))
        }
        if (!next) {
            BallparkDjController.autoFadeIfInningBreak()
        }
        showToast(if (next) "Between-Innings Dugout Bumper ON (Auto-fades on 1st pitch)" else "Between-Innings Bumper OFF")
    }

    fun toggleWalkupFadeIntoPa() {
        val next = !_state.value.walkupFadeIntoPaEnabled
        _state.update { it.copy(walkupFadeIntoPaEnabled = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("walkup_fade_into_pa", next.toString()))
        }
        showToast(if (next) "Walk-Up Song will fade smoothly into PA Intro" else "Walk-Up Song will duck under PA Intro")
    }

    fun assignActiveBatterCustomWalkup(
        uriStr: String,
        startSec: Int = 0,
        durationSec: Int = 10,
    ) {
        val game = _state.value.activeGame ?: return
        val st = _state.value.activeDerived ?: return
        val cb = st.currentBatter ?: return

        fun patchSetup(setup: com.chadgeist.diamondscorekeeper.domain.GameSideSetup): com.chadgeist.diamondscorekeeper.domain.GameSideSetup {
            return setup.copy(
                lineup = setup.lineup.map { sl ->
                    if (sl.playerId == cb.playerId) sl.copy(walkupTheme = "custom", walkupUri = uriStr, walkupStartSec = startSec, walkupDurationSec = durationSec) else sl
                },
                roster = setup.roster.map { sl ->
                    if (sl.playerId == cb.playerId) sl.copy(walkupTheme = "custom", walkupUri = uriStr, walkupStartSec = startSec, walkupDurationSec = durationSec) else sl
                },
            )
        }

        val updatedGame = if (st.offenseKey == "away") {
            game.copy(away = patchSetup(game.away), updatedAt = System.currentTimeMillis())
        } else {
            game.copy(home = patchSetup(game.home), updatedAt = System.currentTimeMillis())
        }
        val derived = ScoreEngine.deriveGameState(updatedGame)
        saveActiveGame(updatedGame, derived)

        val teamId = if (st.offenseKey == "away") game.away.teamId else game.home.teamId
        val savedTeam = _state.value.teams.find { it.id == teamId }
        if (savedTeam != null) {
            val updatedPlayers = savedTeam.players.map { pl ->
                if (pl.id == cb.playerId) {
                    pl.copy(walkupTheme = "custom", walkupUri = uriStr, walkupStartSec = startSec, walkupDurationSec = durationSec)
                } else pl
            }
            viewModelScope.launch(Dispatchers.IO) {
                dao.upsertTeam(TeamEntity.fromModel(savedTeam.copy(players = updatedPlayers)))
            }
        }
        showToast("Attached custom .MP3/.M4A walk-up to #${cb.number} ${cb.name}!")
    }

    fun toggleLiveCast() {
        val next = !_state.value.liveCastEnabled
        _state.update { it.copy(liveCastEnabled = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("live_cast_enabled", next.toString()))
        }
        if (next) {
            val g = _state.value.activeGame
            val st = _state.value.activeDerived
            if (g != null && st != null) {
                GamedayCastPublisher.publishSnapshotAsync(g, st)
            }
        }
        showToast(if (next) "Live Parent Gameday Cast Streaming ON" else "Live Parent Cast Paused")
    }

    fun stampFirstPitch(reset: Boolean = false) {
        val ts = if (reset) 0L else System.currentTimeMillis()
        pushEvent(GameEvent(type = "FIRST_PITCH_STAMP", epochMs = ts))
        showToast(if (reset) "Official Game Clock cleared" else "Official First Pitch stamped!")
    }

    fun updateActiveGameTimeLimits(
        noNewInningMin: Int,
        dropDeadMin: Int,
        forceRestampFirstPitch: Boolean = false,
    ) {
        val cur = _state.value.activeGame ?: return
        val curDerived = _state.value.activeDerived
        val nextRules = cur.rules.copy(
            noNewInningMin = noNewInningMin.coerceAtLeast(0),
            dropDeadMin = dropDeadMin.coerceAtLeast(0),
        )
        val shouldStamp = forceRestampFirstPitch || (curDerived?.firstPitchEpochMs ?: 0L) == 0L
        val nextEvents = if (shouldStamp) {
            cur.events + GameEvent(type = "FIRST_PITCH_STAMP", epochMs = System.currentTimeMillis())
        } else {
            cur.events
        }
        val updated = cur.copy(
            rules = nextRules,
            events = nextEvents,
            updatedAt = System.currentTimeMillis(),
        )
        val derived = ScoreEngine.deriveGameState(updated)
        saveActiveGame(updated, derived)
        val limitSummary = buildList {
            if (noNewInningMin > 0) add("NNI ${noNewInningMin / 60}h %02dm".format(noNewInningMin % 60))
            if (dropDeadMin > 0) add("Drop-Dead ${dropDeadMin / 60}h %02dm".format(dropDeadMin % 60))
        }.joinToString(" • ").ifBlank { "Untimed" }
        showToast(if (shouldStamp) "First Pitch stamped ($limitSummary)" else "Time limit updated ($limitSummary)")
    }

    fun recordPlayerPopTime(teamId: String?, playerId: String, popTimeSec: Double) {
        if (playerId.isBlank() || popTimeSec <= 0.0) return
        val tm = _state.value.teams.find { it.id == teamId }
            ?: _state.value.teams.find { t -> t.players.any { it.id == playerId } }
            ?: return
        val target = tm.players.find { it.id == playerId } ?: return
        val nextBest = if (target.bestPopTimeSec <= 0.0 || popTimeSec < target.bestPopTimeSec) {
            popTimeSec
        } else {
            target.bestPopTimeSec
        }
        val nextPlayers = tm.players.map {
            if (it.id == playerId) it.copy(bestPopTimeSec = nextBest) else it
        }
        saveTeam(tm.copy(players = nextPlayers))
        showToast("Saved #${target.number} ${target.name} 2B Pop Time: %.2fs (Best %.2fs)".format(java.util.Locale.US, popTimeSec, nextBest))
    }

    /**
     * v27.1.0 Phase II Wave 1: Pitcher First-Move-to-Mitt Slide-Step Stopwatch Saver.
     */
    fun recordPlayerSlideStepTime(teamId: String?, playerId: String, slideStepSec: Double) {
        if (playerId.isBlank() || slideStepSec <= 0.0) return
        val tm = _state.value.teams.find { it.id == teamId }
            ?: _state.value.teams.find { t -> t.players.any { it.id == playerId } }
            ?: return
        val target = tm.players.find { it.id == playerId } ?: return
        val nextBest = if (target.bestSlideStepSec <= 0.0 || slideStepSec < target.bestSlideStepSec) {
            slideStepSec
        } else {
            target.bestSlideStepSec
        }
        val nextPlayers = tm.players.map {
            if (it.id == playerId) it.copy(bestSlideStepSec = nextBest) else it
        }
        saveTeam(tm.copy(players = nextPlayers))
        showToast("Saved #${target.number} ${target.name} Slide-Step to Plate: %.2fs (Best %.2fs)".format(java.util.Locale.US, slideStepSec, nextBest))
    }

    /**
     * v27.1.0 Phase II Wave 1: Launches a pre-built Doubleheader Game 2 model straight into Live Scoring.
     */
    fun launchDoubleheaderGame2(game2: GameModel) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertGame(GameEntity.fromModel(game2))
            dao.setSetting(SettingEntity("active_game_id", game2.id))
        }
        _state.update { it.copy(activeGameId = game2.id, currentTab = DiamondTab.LIVE) }
        val derived = ScoreEngine.deriveGameState(game2)
        LiveScoreNotifier.update(getApplication(), derived)
        showToast("Doubleheader Game 2 ready: ${game2.away.shortName} at ${game2.home.shortName}!")
    }

    /**
     * v26.0.0 Wave 9: Multi-Split Base-Running Stopwatch Saver (`H2F`, `1B_3B`, `H2H`, `60YD`).
     * Logs personal bests directly onto the athlete's PlayerModel AND optionally appends a real
     * Protected-Day-safe entry to Youth Diamond & Merit Badge Clinic skill progress logs!
     */
    fun recordPlayerBaseRunningSplit(
        teamId: String?,
        playerId: String,
        splitKind: String, // "H2F" | "1B_3B" | "H2H" | "60YD"
        splitSec: Double,
        alsoLogToYouthClinic: Boolean = true,
    ) {
        if (playerId.isBlank() || splitSec <= 0.0) return
        val tm = _state.value.teams.find { it.id == teamId }
            ?: _state.value.teams.find { t -> t.players.any { it.id == playerId } }
            ?: return
        val target = tm.players.find { it.id == playerId } ?: return

        fun minBest(cur: Double, cand: Double): Double = if (cur <= 0.0 || cand < cur) cand else cur

        val (updatedPl, splitLabel, bestVal) = when (splitKind) {
            "1B_3B" -> {
                val nb = minBest(target.bestFirstToThirdSec, splitSec)
                Triple(target.copy(bestFirstToThirdSec = nb), "1B→3B Split", nb)
            }
            "H2H" -> {
                val nb = minBest(target.bestHomeToHomeSec, splitSec)
                Triple(target.copy(bestHomeToHomeSec = nb), "Home→Home 4-Base", nb)
            }
            "60YD" -> {
                val nb = minBest(target.bestSixtyYdSec, splitSec)
                Triple(target.copy(bestSixtyYdSec = nb), "60-Yd Dash", nb)
            }
            else -> {
                val nb = minBest(target.bestHomeToFirstSec, splitSec)
                Triple(target.copy(bestHomeToFirstSec = nb), "Home→1B Split", nb)
            }
        }

        val nextPlayers = tm.players.map { if (it.id == playerId) updatedPl else it }
        saveTeam(tm.copy(players = nextPlayers))

        if (alsoLogToYouthClinic) {
            val openDate = ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())
            val fmtNow = String.format(java.util.Locale.US, "%.2fs", splitSec)
            val existing = _state.value.youthSkillProgressLogs.firstOrNull {
                it.athleteName.equals(target.name, ignoreCase = true) && it.skillCategory == splitLabel
            }
            val progressEntry = if (existing != null) {
                existing.copy(
                    latestDate = openDate,
                    latestValue = fmtNow,
                )
            } else {
                YouthSkillProgressEntry(
                    id = "sk_spd_${System.currentTimeMillis()}",
                    athleteName = target.name,
                    skillCategory = splitLabel,
                    baselineDate = openDate,
                    baselineValue = fmtNow,
                    latestDate = openDate,
                    latestValue = fmtNow,
                    goalNote = "Logged from Base-Running Split Stopwatch Lab",
                )
            }
            val nextLogs = listOf(progressEntry) + _state.value.youthSkillProgressLogs.filterNot { it.id == progressEntry.id }
            _state.update { it.copy(youthSkillProgressLogs = nextLogs) }
            viewModelScope.launch(Dispatchers.IO) {
                val json = JSONArray().apply { nextLogs.forEach { put(it.toJson()) } }.toString()
                dao.setSetting(SettingEntity("youth_skill_progress_json", json))
            }
        }

        showToast(
            "Saved #${target.number} ${target.name} $splitLabel: %.2fs (Best %.2fs)".format(
                java.util.Locale.US,
                splitSec,
                bestVal,
            )
        )
    }

    fun triggerLightningDelay(clear: Boolean = false) {
        val ts = if (clear) 0L else System.currentTimeMillis()
        pushEvent(GameEvent(type = "WEATHER_DELAY", epochMs = ts))
        showToast(if (clear) "All-Clear — Play resumed" else "30:00 Lightning Delay Countdown started!")
    }

    fun fetchBallparkWeather(
        locationQuery: String,
        onResult: (BallparkWeatherSnapshot) -> Unit,
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                BallparkWeatherClient.fetchCurrentBallparkWeather(locationQuery)
            }
            res.onSuccess { snap ->
                onResult(snap)
                showToast("${snap.summaryStamp} • Wind ${snap.windMph} mph ${snap.windDirLabel}")
            }.onFailure {
                showToast("Weather unavailable offline")
            }
        }
    }

    fun stampWeatherOnActiveGame() {
        val g = _state.value.activeGame ?: return
        fetchBallparkWeather(g.location) { snap ->
            val updated = g.copy(
                rules = g.rules.copy(
                    weatherSummary = snap.summaryStamp,
                    windMph = snap.windMph,
                    windDirLabel = snap.windDirLabel,
                    windAngleDeg = snap.windAngleDeg,
                ),
                updatedAt = System.currentTimeMillis(),
            )
            saveActiveGame(updated, ScoreEngine.deriveGameState(updated))
        }
    }

    fun saveScannedOpposingTeam(
        teamName: String,
        sport: String,
        colorHex: String,
        players: List<PlayerModel>,
        onCreated: (TeamModel) -> Unit,
    ) {
        val cleanName = teamName.trim().ifBlank { "Scanned Opponent" }
        val short = cleanName.filter(Char::isLetterOrDigit).take(4).uppercase().ifBlank { "OPP" }
        val newTeam = TeamModel(
            id = "tm_ocr_${System.currentTimeMillis()}",
            name = cleanName,
            shortName = short,
            sport = sport,
            division = "Scanned Lineup",
            colorHex = colorHex,
            players = players,
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertTeam(TeamEntity.fromModel(newTeam))
        }
        showToast("Imported ${players.size} players for $cleanName!")
        onCreated(newTeam)
    }

    fun launchBracketMatchup(node: BracketMatchupNode, seasonTag: String) {
        if (node.linkedGameId != null) {
            selectGame(node.linkedGameId, DiamondTab.LIVE)
            return
        }
        val top = node.topSeed
        val bot = node.bottomSeed
        if (top == null || bot == null) {
            showToast("Waiting on prior bracket round winner")
            return
        }
        // Higher seed (smaller seed number) gets Home last-ups!
        val homeSeed = if (top.seed <= bot.seed) top else bot
        val awaySeed = if (homeSeed === top) bot else top
        val homeTm = _state.value.teams.find { it.id == homeSeed.teamId || it.name == homeSeed.name }
        val awayTm = _state.value.teams.find { it.id == awaySeed.teamId || it.name == awaySeed.name }
        if (homeTm == null || awayTm == null) {
            showToast("Roster not found for bracket seed")
            return
        }
        val sport = homeTm.sport
        val presetId = if (sport == "softball") "sb-12u-plus" else "bb-ll-majors"
        val baseRules = Presets.RULE_PRESETS.find { it.id == presetId }?.rules ?: Presets.RULE_PRESETS.first().rules
        val rules = baseRules.copy(
            seasonTag = seasonTag.ifBlank { "Championship Bracket" },
            bracketRound = node.roundCode,
        )
        val awaySetup = buildSmartOptimizedSideSetup(awayTm, rules)
        val homeSetup = buildSmartOptimizedSideSetup(homeTm, rules)
        createAndStartGame(
            sport = sport,
            presetId = presetId,
            rules = rules,
            date = ScoreEngine.todayIso(),
            location = node.roundTitle,
            awaySetup = awaySetup,
            homeSetup = homeSetup,
        )
    }

    /**
     * Live MLB / MiLB Play-by-Play "Catch-Up" Feed Sync:
     * Pulls official pitch-by-pitch & Statcast spray coordinates from MLB Stats API for the active game!
     */
    fun syncLiveMlbPlayByPlay() {
        val game = _state.value.activeGame ?: return
        if (_state.value.isSyncingLiveMlbFeed) return
        _state.update { it.copy(isSyncingLiveMlbFeed = true) }
        showToast("Syncing official MLB/MiLB play-by-play feed...")

        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                var pk = game.mlbGamePk
                if (pk <= 0L) {
                    val awayMlb = _state.value.teams.find { it.id == game.away.teamId }?.mlbId ?: 0
                    val homeMlb = _state.value.teams.find { it.id == game.home.teamId }?.mlbId ?: 0
                    if (awayMlb > 0 && homeMlb > 0) {
                        val slate = MlbStatsClient.fetchScheduleForDate(game.date).getOrDefault(emptyList())
                        pk = slate.firstOrNull { it.awayMlbId == awayMlb && it.homeMlbId == homeMlb }?.gamePk ?: 0L
                    }
                }
                if (pk <= 0L) {
                    Result.failure(IllegalStateException("Launch a scheduled game from the Live MLB/MiLB Slate first to link a live gamePk."))
                } else {
                    MlbStatsClient.fetchLivePlayByPlayEvents(pk, game).map { pk to it }
                }
            }

            _state.update { it.copy(isSyncingLiveMlbFeed = false) }
            res.onSuccess { (resolvedPk, events) ->
                if (events.isEmpty()) {
                    showToast("Game hasn't recorded completed plays on the live MLB feed yet.")
                } else {
                    val candidate = game.copy(
                        mlbGamePk = resolvedPk,
                        events = events,
                        redoStack = emptyList(),
                        updatedAt = System.currentTimeMillis(),
                    )
                    val derived = ScoreEngine.deriveGameState(candidate)
                    val updated = if (derived.isOver) candidate.copy(status = "final") else candidate
                    saveActiveGame(updated, derived)
                    showToast("Synced ${events.size} official MLB/MiLB plays & Statcast spray points!")
                }
            }.onFailure { err ->
                showToast("Live feed: ${err.message}")
            }
        }
    }

    fun createAndStartGame(
        sport: String,
        presetId: String,
        rules: GameRules,
        date: String,
        location: String,
        awaySetup: GameSideSetup,
        homeSetup: GameSideSetup,
        mlbGamePk: Long = 0L,
    ) {
        val newGame = GameModel(
            id = "gm_${System.currentTimeMillis()}",
            sport = sport,
            presetId = presetId,
            rules = rules,
            date = date.ifBlank { ScoreEngine.todayIso() },
            location = location.trim(),
            status = "live",
            away = awaySetup,
            home = homeSetup,
            events = emptyList(),
            redoStack = emptyList(),
            updatedAt = System.currentTimeMillis(),
            mlbGamePk = mlbGamePk,
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertGame(GameEntity.fromModel(newGame))
            dao.setSetting(SettingEntity("active_game_id", newGame.id))
        }
        _state.update { it.copy(activeGameId = newGame.id, currentTab = DiamondTab.LIVE) }
        val derived = ScoreEngine.deriveGameState(newGame)
        LiveScoreNotifier.update(getApplication(), derived)
        if (_state.value.paAnnouncerEnabled) {
            derived.currentBatter?.let { b ->
                BallparkAudioController.announceBatter(getApplication(), derived.offense.name, b)
            }
        }
    }

    fun updateActiveRecordingSession(uriStr: String, startEpochMs: Long) {
        _state.update {
            it.copy(
                activeRecordingUri = uriStr,
                activeRecordingStartEpochMs = startEpochMs,
            )
        }
    }

    /**
     * Links an existing game video (.mp4 from Scorebug Cam, Fence Cam, or GoPro) to the active game,
     * retroactively stamping highlight clip windows across scored hits, HRs, and strikeouts!
     */
    fun linkGameVideoToPlays(videoUriStr: String) {
        val game = _state.value.activeGame ?: return
        if (videoUriStr.isBlank()) return
        var clipIdx = 0
        val taggedEvents = game.events.map { ev ->
            if (ev.type in setOf("PLAY", "RUNNER_EVENT") && ev.videoUri.isBlank()) {
                val startMs = (clipIdx * 18_000L)
                clipIdx++
                ev.copy(
                    videoUri = videoUriStr,
                    videoStartMs = startMs,
                    videoEndMs = startMs + 16_000L,
                )
            } else ev
        }
        val updated = game.copy(events = taggedEvents, updatedAt = System.currentTimeMillis())
        saveActiveGame(updated, ScoreEngine.deriveGameState(updated))
        showToast("Linked video & tagged $clipIdx play highlights!")
    }

    private fun decodeScheduleJson(raw: String?, @Suppress("UNUSED_PARAMETER") teams: List<TeamModel>): List<ScheduledTeamEvent> {
        if (raw.isNullOrBlank()) return emptyList()
        val parsed = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(ScheduledTeamEvent::fromJson) }
                .filterNot { it.id.startsWith("sched_seed_") }
        }.getOrNull()
        return parsed?.sortedBy { it.date } ?: emptyList()
    }

    fun clearAllScheduledTeamEvents() {
        persistScheduledEvents(emptyList())
        showToast("Cleared all scheduled events")
    }

    private fun persistScheduledEvents(list: List<ScheduledTeamEvent>) {
        val sorted = list.sortedWith(compareBy<ScheduledTeamEvent> { it.date }.thenBy { it.timeLabel })
        _state.update { it.copy(scheduledTeamEvents = sorted) }
        val json = JSONArray().apply { sorted.forEach { put(it.toJson()) } }.toString()
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("team_schedule_json", json))
        }
    }

    fun saveScheduledTeamEvent(ev: ScheduledTeamEvent) {
        val cur = _state.value.scheduledTeamEvents.toMutableList()
        val idx = cur.indexOfFirst { it.id == ev.id }
        if (idx >= 0) cur[idx] = ev else cur.add(ev)
        persistScheduledEvents(cur)
        showToast("Saved ${ev.title} (${ev.date})")
    }

    fun deleteScheduledTeamEvent(eventId: String) {
        persistScheduledEvents(_state.value.scheduledTeamEvents.filterNot { it.id == eventId })
        showToast("Removed from schedule")
    }

    fun toggleScheduledPlayerAbsence(eventId: String, playerId: String) {
        val cur = _state.value.scheduledTeamEvents.map { ev ->
            if (ev.id != eventId) ev else {
                val nextAbs = if (playerId in ev.absentPlayerIds) ev.absentPlayerIds - playerId else ev.absentPlayerIds + playerId
                ev.copy(absentPlayerIds = nextAbs)
            }
        }
        persistScheduledEvents(cur)
    }

    fun launchScheduledEventGame(ev: ScheduledTeamEvent) {
        val teams = _state.value.teams
        val myTmRaw = teams.find { it.id == ev.myTeamId } ?: teams.firstOrNull()
        if (myTmRaw == null) {
            showToast("Create a team first")
            return
        }
        // Filter out RSVP absent players automatically so Smart Lineup & Fair-Play skip them!
        val activeRoster = myTmRaw.players.filterNot { it.id in ev.absentPlayerIds }.ifEmpty { myTmRaw.players }
        val filteredMyTeam = myTmRaw.copy(players = activeRoster)

        val oppTm = teams.find { it.id == ev.opponentTeamId && it.id != myTmRaw.id }
            ?: teams.firstOrNull { it.sport == myTmRaw.sport && it.id != myTmRaw.id }
            ?: TeamModel(
                id = "tm_sched_${System.currentTimeMillis()}",
                name = ev.opponentName.ifBlank { "Opponent" },
                shortName = ev.opponentName.filter(Char::isLetterOrDigit).take(4).uppercase().ifBlank { "OPP" },
                sport = myTmRaw.sport,
                colorHex = "#1E3A8A",
                players = (1..9).map { idx ->
                    PlayerModel("opp_pl_$idx", "$idx", "Player $idx", 12, "R", "R", Presets.POSITIONS[idx - 1].code)
                },
            )

        val preset = Presets.RULE_PRESETS.find { it.id == ev.presetId }
            ?: Presets.RULE_PRESETS.first { it.sport == myTmRaw.sport }
        val rules = preset.rules.copy(seasonTag = ev.title)
        val homeSetup = buildSmartOptimizedSideSetup(
            team = filteredMyTeam,
            rules = rules,
            selectedPitcherId = ev.plannedPitcherId.ifBlank { null },
        )
        val awaySetup = buildSmartOptimizedSideSetup(team = oppTm, rules = rules)
        createAndStartGame(
            sport = myTmRaw.sport,
            presetId = preset.id,
            rules = rules,
            date = ev.date.ifBlank { ScoreEngine.todayIso() },
            location = ev.location,
            awaySetup = awaySetup,
            homeSetup = homeSetup,
        )
    }

    fun pushEvent(rawEvent: GameEvent) {
        val game = _state.value.activeGame ?: return
        if (rawEvent.type in setOf("PITCH", "PLAY")) {
            BallparkDjController.autoFadeIfInningBreak()
        }
        val recUri = _state.value.activeRecordingUri
        val recStart = _state.value.activeRecordingStartEpochMs
        val event = if (
            recUri.isNotBlank() &&
            recStart > 0L &&
            rawEvent.videoUri.isBlank() &&
            rawEvent.type in setOf("PLAY", "RUNNER_EVENT", "PITCH")
        ) {
            val elapsedMs = (System.currentTimeMillis() - recStart).coerceAtLeast(0L)
            rawEvent.copy(
                videoUri = recUri,
                videoStartMs = (elapsedMs - 12_000L).coerceAtLeast(0L),
                videoEndMs = elapsedMs + 4_500L,
            )
        } else {
            rawEvent
        }
        val prevDerived = ScoreEngine.deriveGameState(game)
        val wasAlreadyOver = prevDerived.isOver || game.status == "final"

        val mutEvents = (game.events + event).toMutableList()
        var candidate = game.copy(
            events = mutEvents,
            redoStack = emptyList(),
            updatedAt = System.currentTimeMillis(),
        )
        var derived = ScoreEngine.deriveGameState(candidate)
        val autoCfg = _state.value.autopilot

        // Autopilot 1: Little League Reg VI(c) Auto Pitch-Smart Threshold Lock when crossing tier mid-batter
        if (autoCfg.autoLockPitchThresholds && event.type in setOf("PITCH", "PLAY")) {
            val lockHit = ScoreEngine.detectAutoPitchThresholdLock(prevDerived, derived, _state.value.pitchRules)
            if (lockHit != null) {
                val (pid, tierMax) = lockHit
                mutEvents.add(GameEvent(type = "FINISH_BATTER_LOCK", pitcherId = pid, lockedCount = tierMax))
                candidate = candidate.copy(events = mutEvents.toList())
                derived = ScoreEngine.deriveGameState(candidate)
                val pName = prevDerived.defense.findPlayer(pid)?.name ?: "Pitcher"
                showToast("Autopilot locked $pName at ${tierMax}P rest tier (finishing batter)")
            }
        }

        // Autopilot 2: Automatic Youth Fair-Play Defensive Rotation on Half-Inning Change
        val halfChanged = prevDerived.inning != derived.inning || prevDerived.half != derived.half
        if (autoCfg.autoFairPlayDefense &&
            halfChanged &&
            !derived.isOver &&
            event.type != "DEF_SUB" &&
            derived.rules.lineupMode == "continuous" &&
            derived.rules.freeDefensiveSubs &&
            derived.defense.lineup.size > 9
        ) {
            val newDefSide = derived.defense
            val rotated = ScoreEngine.buildFairPlayDefenseRotation(
                roster = newDefSide.lineup,
                currentDefense = newDefSide.defense,
                fairPlayMap = newDefSide.fairPlay,
                fourOutfielders = derived.rules.fourOutfielders,
                keepPitcher = true,
                keepCatcher = true,
            )
            if (rotated != newDefSide.defense) {
                mutEvents.add(
                    GameEvent(
                        type = "DEF_SUB",
                        side = derived.defenseKey,
                        defenseMap = rotated,
                        note = "Autopilot Fair-Play Rotation",
                    )
                )
                candidate = candidate.copy(events = mutEvents.toList())
                derived = ScoreEngine.deriveGameState(candidate)
            }
        }

        val finalGame = if (derived.isOver && candidate.status != "final") {
            candidate.copy(status = "final")
        } else {
            candidate
        }
        saveActiveGame(finalGame, derived)
        BlindThumbFeedbackController.triggerForEvent(
            context = getApplication(),
            profile = _state.value.hapticProfile,
            prev = prevDerived,
            next = derived,
            event = event,
        )

        val batterChanged = !derived.isOver &&
            (prevDerived.currentBatter?.playerId != derived.currentBatter?.playerId || prevDerived.offenseKey != derived.offenseKey)

        // Ballpark DJ + Between-Innings Bumper + Auto-Ducking PA Announcer
        if (halfChanged && !derived.isOver && _state.value.inningBreakMusicEnabled) {
            BallparkDjController.playInningBreakMix(getApplication())
        } else if (event.type == "PLAY" && event.code == "HR" && _state.value.djAutoWalkupEnabled) {
            BallparkDjController.playStinger(getApplication(), "hr_horn", "🚨 HOME RUN!")
        } else if (batterChanged) {
            val nextBatter = derived.currentBatter
            if (nextBatter != null) {
                when {
                    _state.value.djAutoWalkupEnabled && _state.value.paAnnouncerEnabled && nextBatter.walkupTheme.isNotBlank() -> {
                        BallparkDjController.playFullWalkupWithPaIntro(
                            context = getApplication(),
                            teamName = derived.offense.name,
                            batter = nextBatter,
                            fadeThenPa = _state.value.walkupFadeIntoPaEnabled,
                        )
                    }
                    _state.value.djAutoWalkupEnabled && nextBatter.walkupTheme.isNotBlank() -> {
                        BallparkDjController.playBatterWalkup(getApplication(), nextBatter)
                    }
                    _state.value.paAnnouncerEnabled -> {
                        BallparkAudioController.announceBatter(getApplication(), derived.offense.name, nextBatter)
                    }
                }
            }
        }

        if (_state.value.paAnnouncerEnabled && !wasAlreadyOver && derived.isOver) {
            BallparkAudioController.speak(
                getApplication(),
                "Ballgame! Final score, ${derived.away.name} ${derived.away.runs}, ${derived.home.name} ${derived.home.runs}.",
            )
        }

        // Autopilot 3: End-of-Game Autopilot Package (PDF Scorebook + Rolling Backup + BAND Recap & Rest Alerts)
        if (!wasAlreadyOver && derived.isOver && autoCfg.postGamePackage) {
            runPostGameAutopilot(finalGame, derived)
        }
    }

    private fun runPostGameAutopilot(finalGame: GameModel, finalDerived: DerivedGameState) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val (pdfPath, backupPath) = withContext(Dispatchers.IO) {
                val pdfFile = PdfScorebookExporter.generatePdfFile(app, finalGame, persistent = true).getOrNull()
                val backupFile = runCatching {
                    val json = exportBackupJson()
                    val dir = File(app.filesDir, "backups").apply { mkdirs() }
                    val f = File(dir, "diamond-autobackup-latest.json")
                    f.writeText(json, Charsets.UTF_8)
                    // v28.0.0 Major Wave 5: Also save lightweight <50 KB incremental post-game delta snapshot!
                    val awayEnt = finalGame.away.teamId?.let { tid -> dao.getAllTeams().find { it.id == tid } }
                    val homeEnt = finalGame.home.teamId?.let { tid -> dao.getAllTeams().find { it.id == tid } }
                    val deltaJson = VaultBackupManager.encodePostGameDeltaJson(
                        game = GameEntity.fromModel(finalGame),
                        awayTeam = awayEnt,
                        homeTeam = homeEnt,
                    )
                    File(dir, "diamond-last-game-delta.dskdelta").writeText(deltaJson, Charsets.UTF_8)
                    f
                }.getOrNull()
                pdfFile?.absolutePath to backupFile?.absolutePath
            }

            val recap = ScoreEngine.formatBandRecap(finalGame, finalDerived)
            val gamePitcherRest = ScoreEngine.buildPitcherRestBoard(
                games = listOf(finalGame),
                config = _state.value.pitchRules,
            )

            _state.update {
                it.copy(
                    postGameReport = PostGameAutopilotReport(
                        game = finalGame,
                        headline = "${finalDerived.away.name} ${finalDerived.away.runs}, ${finalDerived.home.name} ${finalDerived.home.runs} (${finalDerived.endReason.ifBlank { "Final" }})",
                        bandRecap = recap,
                        savedPdfPath = pdfPath,
                        savedBackupPath = backupPath,
                        pitcherRestAlerts = gamePitcherRest,
                    )
                )
            }
        }
    }

    fun undo() {
        val game = _state.value.activeGame ?: return
        if (game.events.isEmpty()) return
        val popped = game.events.last()
        val updated = game.copy(
            status = "live",
            events = game.events.dropLast(1),
            redoStack = game.redoStack + popped,
            updatedAt = System.currentTimeMillis(),
        )
        saveActiveGame(updated, ScoreEngine.deriveGameState(updated))
        BlindThumbFeedbackController.triggerCue(
            context = getApplication(),
            profile = _state.value.hapticProfile,
            cue = BlindThumbCue.UNDO_REVERSE,
        )
    }

    fun redo() {
        val game = _state.value.activeGame ?: return
        if (game.redoStack.isEmpty()) return
        val restored = game.redoStack.last()
        val candidate = game.copy(
            events = game.events + restored,
            redoStack = game.redoStack.dropLast(1),
            updatedAt = System.currentTimeMillis(),
        )
        val derived = ScoreEngine.deriveGameState(candidate)
        val updated = if (derived.isOver) candidate.copy(status = "final") else candidate
        saveActiveGame(updated, derived)
    }

    fun flipLastPitchForAbs(challengingSide: String) {
        val game = _state.value.activeGame ?: return
        val lastPitchIdx = game.events.indexOfLast { it.type == "PITCH" }
        val mutEvents = game.events.toMutableList()
        if (lastPitchIdx >= 0) {
            val prev = mutEvents[lastPitchIdx]
            val flippedCall = if (prev.call == "BALL") "CALLED_STRIKE" else "BALL"
            mutEvents[lastPitchIdx] = prev.copy(call = flippedCall)
        }
        mutEvents.add(
            GameEvent(
                type = "PRO_EVENT",
                action = "ABS_CHALLENGE",
                side = challengingSide,
                overturned = true,
            )
        )
        val candidate = game.copy(
            events = mutEvents,
            redoStack = emptyList(),
            updatedAt = System.currentTimeMillis(),
        )
        val derived = ScoreEngine.deriveGameState(candidate)
        saveActiveGame(if (derived.isOver) candidate.copy(status = "final") else candidate, derived)
        showToast("ABS Overturned — Last pitch flipped & challenge retained!")
    }

    fun markGameFinal(reason: String = "Final") {
        pushEvent(GameEvent(type = "END_GAME", note = reason))
    }

    fun reopenGame(gameId: String) {
        val game = _state.value.games.find { it.id == gameId } ?: return
        val filteredEvents = if (game.events.lastOrNull()?.type == "END_GAME") {
            game.events.dropLast(1)
        } else {
            game.events
        }
        val updated = game.copy(status = "live", events = filteredEvents, updatedAt = System.currentTimeMillis())
        saveActiveGame(updated, ScoreEngine.deriveGameState(updated))
        selectGame(updated.id, DiamondTab.LIVE)
    }

    fun deleteGame(gameId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteGame(gameId)
        }
        if (_state.value.activeGameId == gameId) {
            LiveScoreNotifier.cancel(getApplication())
        }
        showToast("Game deleted")
    }

    private fun saveActiveGame(updated: GameModel, derived: DerivedGameState) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertGame(GameEntity.fromModel(updated))
        }
        LiveScoreNotifier.update(getApplication(), derived)
        val mergedGames = _state.value.games.filterNot { it.id == updated.id } + updated
        PitchSmartArmWidgetProvider.pushArmBoard(getApplication(), mergedGames, _state.value.pitchRules)
        WearSyncBridge.pushGameStateToWatch(getApplication(), derived, _state.value.pitchRules, mergedGames)
        if (_state.value.liveCastEnabled) {
            GamedayCastPublisher.publishSnapshotAsync(updated, derived)
        }
        if (LocalStadiumTvServer.isRunning) {
            LocalStadiumTvServer.updateLiveSnapshot(updated, derived, _state.value.broadcastScorebugSkin)
        }
        if (_state.value.commandCenterAutoBridge) {
            val pkt = CommandCenterBridge.buildLiveStatusBridge(
                games = mergedGames,
                pitchRules = _state.value.pitchRules,
                activeGame = updated,
                scheduledTeamEvents = _state.value.scheduledTeamEvents,
                scheduledProGames = _state.value.scheduledProGames,
                favoriteMlbIds = _state.value.favoriteMlbIds,
                mlbDirectory = _state.value.mlbDirectory,
            )
            CommandCenterBridge.broadcastSilentStatusToCommandCenter(getApplication(), pkt)
        }
        val hostCode = _state.value.coPilotHostCode
        if (hostCode.length == 6) {
            val awayTm = _state.value.teams.find { it.id == updated.away.teamId }
            val homeTm = _state.value.teams.find { it.id == updated.home.teamId }
            DugoutCoPilotSync.publishRoomPacketAsync(hostCode, updated, awayTm, homeTm)
        }
    }

    // ---- Team & Roster Management ----

    fun saveTeam(team: TeamModel) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertTeam(TeamEntity.fromModel(team))
        }
        showToast("Saved ${team.name}")
    }

    fun deleteTeam(teamId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteTeam(teamId)
        }
        showToast("Team removed")
    }

    // ---- 150-Club MLB & MiLB Live Roster Sync ----

    fun loadMlbDirectory() {
        if (_state.value.isLoadingDirectory) return
        _state.update { it.copy(isLoadingDirectory = true, syncStatusMessage = "Loading 150 MLB & MiLB clubs...") }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { MlbStatsClient.fetchClubDirectory() }
            res.onSuccess { clubs ->
                _state.update {
                    it.copy(
                        mlbDirectory = clubs.ifEmpty { MlbStatsClient.offlineMlbDirectory() },
                        isLoadingDirectory = false,
                        syncStatusMessage = "Loaded ${clubs.size} official MLB & MiLB clubs",
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoadingDirectory = false,
                        syncStatusMessage = "Offline mode (${it.mlbDirectory.size} MLB clubs ready): ${err.message}",
                    )
                }
            }
        }
    }

    fun syncMlbClub(club: MlbDirectoryClub, rosterType: String = "active") {
        if (_state.value.syncingClubIds.contains(club.mlbId)) return
        _state.update { it.copy(syncingClubIds = it.syncingClubIds + club.mlbId) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { MlbStatsClient.fetchTeamRoster(club, rosterType) }
            res.onSuccess { teamModel ->
                withContext(Dispatchers.IO) { dao.upsertTeam(TeamEntity.fromModel(teamModel)) }
                _state.update {
                    it.copy(
                        syncingClubIds = it.syncingClubIds - club.mlbId,
                        syncStatusMessage = "Synced ${teamModel.name} (${teamModel.players.size} players)",
                    )
                }
                showToast("Synced ${teamModel.shortName} (${teamModel.players.size} players)")
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        syncingClubIds = it.syncingClubIds - club.mlbId,
                        syncStatusMessage = "Failed to sync ${club.name}: ${err.message}",
                    )
                }
                showToast("Sync failed: ${err.message}")
            }
        }
    }

    fun syncBulkMlbClubs(clubs: List<MlbDirectoryClub>, rosterType: String = "active") {
        if (clubs.isEmpty()) return
        val capped = clubs.take(30)
        _state.update {
            it.copy(
                syncingClubIds = it.syncingClubIds + capped.map { c -> c.mlbId },
                syncStatusMessage = "Syncing 0/${capped.size} clubs...",
            )
        }
        viewModelScope.launch {
            var okCount = 0
            capped.forEachIndexed { index, club ->
                val res = withContext(Dispatchers.IO) { MlbStatsClient.fetchTeamRoster(club, rosterType) }
                res.onSuccess { tm ->
                    withContext(Dispatchers.IO) { dao.upsertTeam(TeamEntity.fromModel(tm)) }
                    okCount++
                }
                _state.update {
                    it.copy(
                        syncingClubIds = it.syncingClubIds - club.mlbId,
                        syncStatusMessage = "Synced ${index + 1}/${capped.size} clubs ($okCount saved offline)",
                    )
                }
            }
            showToast("Synced $okCount MLB/MiLB rosters for offline ballpark use!")
        }
    }

    // ---- Pitch Smart / Little League Pitch Rules ----

    fun savePitchRules(config: PitchRulesConfig) {
        _state.update { it.copy(pitchRules = config) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("pitch_rules_json", PitchRulesJson.encode(config)))
        }
        showToast("Pitch count & rest rules updated")
    }

    fun resetPitchRules() {
        savePitchRules(Presets.DEFAULT_PITCH_RULES)
    }

    // ---- v12.0.0: Bullpen Logger, Timed Practice Plans, Pro Alerts & Mid-Game Handoff Merge ----

    private fun decodeBullpenLogsJson(raw: String?): List<BullpenSessionLog> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(BullpenSessionLog::fromJson) }
                .sortedByDescending { it.date }
        }.getOrDefault(emptyList())
    }

    private fun decodePracticePlansJson(raw: String?): List<PracticePlanScript> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(PracticePlanScript::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveBullpenSession(session: BullpenSessionLog) {
        val next = listOf(session) + _state.value.bullpenLogs.filterNot { it.id == session.id }
        _state.update { it.copy(bullpenLogs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("bullpen_logs_json", json))
        }
        showToast("Saved bullpen (${session.pitcherName} • ${session.pitches}P)")
    }

    fun deleteBullpenSession(sessionId: String) {
        val next = _state.value.bullpenLogs.filterNot { it.id == sessionId }
        _state.update { it.copy(bullpenLogs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("bullpen_logs_json", json))
        }
        showToast("Bullpen log removed")
    }

    fun savePracticePlan(plan: PracticePlanScript) {
        val next = listOf(plan) + _state.value.practicePlans.filterNot { it.id == plan.id }
        _state.update { it.copy(practicePlans = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("practice_plans_json", json))
        }
        showToast("Saved practice plan (${plan.totalMinutes} min)")
    }

    fun deletePracticePlan(planId: String) {
        val next = _state.value.practicePlans.filterNot { it.id == planId }
        _state.update { it.copy(practicePlans = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("practice_plans_json", json))
        }
        showToast("Practice plan deleted")
    }

    fun updateProAlertPrefs(prefs: ProAlertPrefs) {
        _state.update { it.copy(proAlertPrefs = prefs) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("pro_alert_prefs_json", prefs.toJson().toString()))
        }
        StarredClubAlertScheduler.syncSchedule(getApplication(), prefs.enabled)
        if (prefs.enabled) {
            StarredClubAlertScheduler.runImmediateCheckNow(getApplication())
        }
        showToast(if (prefs.enabled) "Starred Pro Alerts ON (15-min background check active)" else "Pro Alerts muted (Zero Spam)")
    }

    fun triggerStarredAlertCheckNow() {
        StarredClubAlertScheduler.runImmediateCheckNow(getApplication())
        showToast("Checking live MLB & MiLB slate for your ★ Starred Clubs...")
    }

    private fun decodeCageLogsJson(raw: String?): List<CageHittingSessionLog> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(CageHittingSessionLog::fromJson) }
                .sortedByDescending { it.date }
        }.getOrDefault(emptyList())
    }

    private fun decodePassportJson(raw: String?): List<BallparkPassportVisit> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(BallparkPassportVisit::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveCageSession(session: CageHittingSessionLog) {
        val next = listOf(session) + _state.value.cageLogs.filterNot { it.id == session.id }
        _state.update { it.copy(cageLogs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("cage_logs_json", json))
        }
        showToast("Saved cage round (${session.batterName} • ${session.lineDrivePct}% LD)")
    }

    fun deleteCageSession(sessionId: String) {
        val next = _state.value.cageLogs.filterNot { it.id == sessionId }
        _state.update { it.copy(cageLogs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("cage_logs_json", json))
        }
        showToast("Cage round deleted")
    }

    fun saveBallparkPassportVisit(visit: BallparkPassportVisit) {
        val next = listOf(visit) + _state.value.ballparkPassportVisits.filterNot { it.venueId == visit.venueId }
        _state.update { it.copy(ballparkPassportVisits = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("ballpark_passport_json", json))
        }
        showToast("Stamped ${visit.ballparkName} in Family Passport!")
    }

    fun deleteBallparkPassportVisit(venueId: String) {
        val next = _state.value.ballparkPassportVisits.filterNot { it.venueId == venueId }
        _state.update { it.copy(ballparkPassportVisits = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("ballpark_passport_json", json))
        }
        showToast("Passport stamp removed")
    }

    // ---- v21.0.0 Wave 4: Scorebug Highlight Bookmarks & Local Gameday Photo Scrapbook ----

    private fun decodeHighlightBookmarksJson(raw: String?): List<HighlightBookmarkEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(HighlightBookmarkEntry::fromJson) }
                .sortedByDescending { it.createdAtEpochMs }
        }.getOrDefault(emptyList())
    }

    private fun decodeGameScrapbookJson(raw: String?): List<GamedayScrapbookPhoto> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(GamedayScrapbookPhoto::fromJson) }
                .sortedByDescending { it.addedAtEpochMs }
        }.getOrDefault(emptyList())
    }

    fun saveHighlightBookmark(entry: HighlightBookmarkEntry) {
        val next = listOf(entry) + _state.value.highlightBookmarks.filterNot { it.id == entry.id }
        _state.update { it.copy(highlightBookmarks = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("highlight_bookmarks_json", json))
        }
    }

    fun deleteHighlightBookmark(bookmarkId: String) {
        val next = _state.value.highlightBookmarks.filterNot { it.id == bookmarkId }
        _state.update { it.copy(highlightBookmarks = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("highlight_bookmarks_json", json))
        }
    }

    fun addGameScrapbookPhoto(gameId: String, photoUri: String, caption: String = "") {
        val entry = GamedayScrapbookPhoto(
            id = "scrap_${System.currentTimeMillis()}",
            gameId = gameId,
            photoUri = photoUri,
            caption = caption,
        )
        val next = listOf(entry) + _state.value.gameScrapbookPhotos
        _state.update { it.copy(gameScrapbookPhotos = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("game_scrapbook_photos_json", json))
        }
        showToast("Photo added to Gameday Scrapbook!")
    }

    fun removeGameScrapbookPhotoByPath(gameId: String, photoUri: String) {
        val next = _state.value.gameScrapbookPhotos.filterNot { it.gameId == gameId && it.photoUri == photoUri }
        _state.update { it.copy(gameScrapbookPhotos = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("game_scrapbook_photos_json", json))
        }
        showToast("Scrapbook photo removed")
    }

    // ---- v16.0.0: Offline Tryout Clipboard, Snake-Draft Balancer & Umpire/Tournament Fee Ledger ----

    private fun decodeTryoutCandidatesJson(raw: String?): List<TryoutCandidateEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(TryoutCandidateEntry::fromJson) }
        }.getOrDefault(emptyList())
    }

    private fun decodeTeamExpensesJson(raw: String?): List<TeamExpenseEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(TeamExpenseEntry::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveTryoutCandidate(candidate: TryoutCandidateEntry) {
        val existingIdx = _state.value.tryoutCandidates.indexOfFirst { it.id == candidate.id }
        val next = if (existingIdx >= 0) {
            _state.value.tryoutCandidates.map { if (it.id == candidate.id) candidate else it }
        } else {
            _state.value.tryoutCandidates + candidate
        }
        _state.update { it.copy(tryoutCandidates = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("tryout_candidates_json", json))
        }
    }

    fun deleteTryoutCandidate(candidateId: String) {
        val next = _state.value.tryoutCandidates.filterNot { it.id == candidateId }
        _state.update { it.copy(tryoutCandidates = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("tryout_candidates_json", json))
        }
        showToast("Removed tryout entry")
    }

    fun commitDraftedTeamsToRosters(buckets: List<DraftedTeamBucket>, sport: String) {
        val nonEmpty = buckets.filter { it.players.isNotEmpty() }
        if (nonEmpty.isEmpty()) {
            showToast("No drafted players to save")
            return
        }
        val ts = System.currentTimeMillis()
        val entities = nonEmpty.mapIndexed { idx, bucket ->
            val short = bucket.teamName.split(" ")
                .lastOrNull()
                ?.filter(Char::isLetterOrDigit)
                ?.take(4)
                ?.uppercase()
                ?.ifBlank { "DR${idx + 1}" }
                ?: "DR${idx + 1}"
            val players = bucket.players.mapIndexed { pIdx, cand ->
                PlayerModel(
                    id = "pl_draft_${ts}_${idx}_$pIdx",
                    number = cand.bibNumber.ifBlank { "${pIdx + 1}" },
                    name = cand.name,
                    age = cand.age,
                    bats = cand.bats,
                    throwsHand = cand.throwsHand,
                    primaryPos = cand.primaryPos,
                    secondaryPos = when {
                        cand.pitcherReady && cand.primaryPos != "P" -> "P"
                        cand.catcherReady && cand.primaryPos != "C" -> "C"
                        else -> cand.secondaryPos
                    },
                    isTwoWay = cand.pitcherReady && cand.primaryPos != "P",
                    bestHomeToFirstSec = cand.homeToFirstSec,
                    bestSixtyYdSec = cand.sixtyYdSec,
                    bestPopTimeSec = cand.popTimeSec,
                )
            }
            TeamEntity.fromModel(
                TeamModel(
                    id = "tm_draft_${ts}_$idx",
                    name = bucket.teamName,
                    shortName = short,
                    sport = sport,
                    division = "Snake Draft ${ScoreEngine.todayIso()}",
                    colorHex = bucket.colorHex,
                    players = players,
                )
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertTeams(entities)
        }
        showToast("Created ${entities.size} balanced snake-draft clubs in Teams!")
    }

    fun saveTeamExpense(entry: TeamExpenseEntry) {
        val exists = _state.value.teamExpenses.any { it.id == entry.id }
        val next = if (exists) {
            _state.value.teamExpenses.map { if (it.id == entry.id) entry else it }
        } else {
            listOf(entry) + _state.value.teamExpenses
        }
        _state.update { it.copy(teamExpenses = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("team_expenses_json", json))
        }
        if (!exists) {
            showToast("Logged ${ScoreEngine.formatCentsUsd(entry.amountCents)} (${entry.category})")
        }
    }

    fun deleteTeamExpense(expenseId: String) {
        val next = _state.value.teamExpenses.filterNot { it.id == expenseId }
        _state.update { it.copy(teamExpenses = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("team_expenses_json", json))
        }
        showToast("Expense entry removed")
    }

    // ---- v17.0.0: Offline Box-Score Photo Import & Youth Diamond Clinic Skill Log ----

    private fun decodeYouthSkillsJson(raw: String?): List<YouthSkillProgressEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(YouthSkillProgressEntry::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveYouthSkillProgress(entry: YouthSkillProgressEntry) {
        val next = listOf(entry) + _state.value.youthSkillProgressLogs.filterNot { it.id == entry.id }
        _state.update { it.copy(youthSkillProgressLogs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("youth_skill_progress_json", json))
        }
        showToast("Saved ${entry.athleteName} skill progress!")
    }

    fun deleteYouthSkillProgress(entryId: String) {
        val next = _state.value.youthSkillProgressLogs.filterNot { it.id == entryId }
        _state.update { it.copy(youthSkillProgressLogs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("youth_skill_progress_json", json))
        }
        showToast("Removed progress entry")
    }

    fun saveImportedBoxScoreGame(game: GameModel) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertGame(GameEntity.fromModel(game))
            dao.setSetting(SettingEntity("active_game_id", game.id))
        }
        val merged = listOf(game) + _state.value.games.filterNot { it.id == game.id }
        PitchSmartArmWidgetProvider.pushArmBoard(getApplication(), merged, _state.value.pitchRules)
        _state.update {
            it.copy(
                activeGameId = game.id,
                currentTab = DiamondTab.SCOREBOOK,
            )
        }
        showToast("Imported ${game.away.shortName} @ ${game.home.shortName} box score & updated Pitch Smart!")
    }

    // ---- v18.0.0 (Wave 1): Non-Destructive Play Editor, Tournament Tagging & Full-Vault .dskbackup ----

    fun editHistoricalPlayEvent(
        evIndex: Int,
        newCode: String,
        newNotation: String,
        newLocation: String,
        newNote: String,
        awardRbi: Boolean?,
        newContactQuality: String? = null,
        newShortGameStyle: String? = null,
        newHomeToFirstSec: Double? = null,
    ) {
        val game = _state.value.activeGame ?: return
        val updated = ScoreEngine.applyNonDestructivePlayEdit(
            game = game,
            evIndex = evIndex,
            newCode = newCode,
            newNotation = newNotation,
            newLocation = newLocation,
            newNote = newNote,
            awardRbiOnScoredRuns = awardRbi,
            newContactQuality = newContactQuality,
            newShortGameStyle = newShortGameStyle,
            newHomeToFirstSec = newHomeToFirstSec,
        )
        val derived = ScoreEngine.deriveGameState(updated)
        saveActiveGame(updated, derived)
        showToast("Updated Play #${evIndex + 1} — box score & fielding stats recalculated!")
    }

    private fun decodeCrossTeamLinksJson(raw: String?): List<Set<String>> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val sub = arr.optJSONArray(idx) ?: return@mapNotNull null
                val ids = (0 until sub.length()).mapNotNull { j -> sub.optString(j).takeIf { it.isNotBlank() } }.toSet()
                ids.takeIf { it.size >= 2 }
            }
        }.getOrDefault(emptyList())
    }

    fun linkAthletesAcrossTeams(playerIdA: String, playerIdB: String) {
        if (playerIdA.isBlank() || playerIdB.isBlank() || playerIdA == playerIdB) return
        val existing = _state.value.crossTeamAthleteLinks.toMutableList()
        val matchingGroups = existing.filter { playerIdA in it || playerIdB in it }
        existing.removeAll(matchingGroups)
        val merged = (matchingGroups.flatten() + listOf(playerIdA, playerIdB)).toSet()
        val next = listOf(merged) + existing
        _state.update { it.copy(crossTeamAthleteLinks = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply {
                next.forEach { grp ->
                    put(JSONArray().apply { grp.forEach { id -> put(id) } })
                }
            }.toString()
            dao.setSetting(SettingEntity("cross_team_athlete_links_json", json))
        }
        showToast("Linked multi-team pitcher across clubs for 7-day Pitch Smart safety!")
    }

    fun unlinkCrossTeamAthleteGroup(groupIds: Set<String>) {
        val next = _state.value.crossTeamAthleteLinks.filterNot { it == groupIds }
        _state.update { it.copy(crossTeamAthleteLinks = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply {
                next.forEach { grp ->
                    put(JSONArray().apply { grp.forEach { id -> put(id) } })
                }
            }.toString()
            dao.setSetting(SettingEntity("cross_team_athlete_links_json", json))
        }
        showToast("Removed manual cross-team athlete link")
    }

    // ---- v25.0.0 (Wave 8): Offline Local Division Standings Ledger & Umpire Crew Persistence ----

    private fun decodeLocalDivisionResultsJson(raw: String?): List<LocalDivisionGameResult> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(LocalDivisionGameResult::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveLocalDivisionResult(entry: LocalDivisionGameResult) {
        val next = listOf(entry) + _state.value.localDivisionResults.filterNot { it.id == entry.id }
        _state.update { it.copy(localDivisionResults = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("local_division_results_json", json))
        }
        showToast("Added ${entry.awayTeamName} ${entry.awayRuns} @ ${entry.homeTeamName} ${entry.homeRuns} to ${entry.divisionName}!")
    }

    fun deleteLocalDivisionResult(entryId: String) {
        val next = _state.value.localDivisionResults.filterNot { it.id == entryId }
        _state.update { it.copy(localDivisionResults = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("local_division_results_json", json))
        }
        showToast("Removed division ledger score")
    }

    fun updateActiveGameUmpireCrew(plateUmpire: String, baseUmpires: String) {
        val cur = _state.value.activeGame ?: return
        val updated = cur.copy(
            rules = cur.rules.copy(
                plateUmpire = plateUmpire.trim(),
                baseUmpires = baseUmpires.trim(),
            ),
            updatedAt = System.currentTimeMillis(),
        )
        val derived = ScoreEngine.deriveGameState(updated)
        saveActiveGame(updated, derived)
        showToast("Saved Umpire Crew on ${updated.away.shortName} @ ${updated.home.shortName}!")
    }

    // ---- v26.0.0 (Wave 9): Merit Badge Workbooks, Volunteer Duty Rosters & Equipment Inventory ----

    private fun decodeMeritBadgeRecordsJson(raw: String?): List<MeritBadgeWorkbookRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(MeritBadgeWorkbookRecord::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveMeritBadgeRecord(record: MeritBadgeWorkbookRecord) {
        val safeDate = ScoreEngine.nextOpenPracticeDate(record.updatedDate.ifBlank { ScoreEngine.todayIso() })
        val clean = record.copy(updatedDate = safeDate)
        val next = listOf(clean) + _state.value.meritBadgeRecords.filterNot { it.id == clean.id }
        _state.update { it.copy(meritBadgeRecords = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("merit_badge_records_json", json))
        }
        showToast("Saved ${clean.badgeType} Merit Badge workbook for ${clean.scoutName}!")
    }

    fun deleteMeritBadgeRecord(recordId: String) {
        val next = _state.value.meritBadgeRecords.filterNot { it.id == recordId }
        _state.update { it.copy(meritBadgeRecords = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("merit_badge_records_json", json))
        }
        showToast("Removed Merit Badge workbook")
    }

    private fun decodeVolunteerRostersJson(raw: String?): List<GamedayVolunteerRoster> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(GamedayVolunteerRoster::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveVolunteerRoster(roster: GamedayVolunteerRoster) {
        val next = listOf(roster) + _state.value.volunteerRosters.filterNot { it.id == roster.id }
        _state.update { it.copy(volunteerRosters = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("volunteer_rosters_json", json))
        }
        showToast("Saved gameday volunteer crew (${roster.gameDate}) — zero calendar writes!")
    }

    fun deleteVolunteerRoster(rosterId: String) {
        val next = _state.value.volunteerRosters.filterNot { it.id == rosterId }
        _state.update { it.copy(volunteerRosters = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("volunteer_rosters_json", json))
        }
        showToast("Removed volunteer duty roster")
    }

    private fun decodeEquipmentItemsJson(raw: String?): List<EquipmentCheckoutItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(EquipmentCheckoutItem::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveEquipmentItem(item: EquipmentCheckoutItem) {
        val next = listOf(item) + _state.value.equipmentItems.filterNot { it.id == item.id }
        _state.update { it.copy(equipmentItems = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("equipment_inventory_json", json))
        }
        showToast("Checked out ${item.itemLabel} to ${item.assignedToName}!")
    }

    fun toggleEquipmentReturned(itemId: String) {
        val next = _state.value.equipmentItems.map { item ->
            if (item.id == itemId) {
                item.copy(returnedDate = if (item.isReturned) "" else ScoreEngine.todayIso())
            } else item
        }
        _state.update { it.copy(equipmentItems = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("equipment_inventory_json", json))
        }
    }

    fun deleteEquipmentItem(itemId: String) {
        val next = _state.value.equipmentItems.filterNot { it.id == itemId }
        _state.update { it.copy(equipmentItems = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("equipment_inventory_json", json))
        }
        showToast("Removed equipment entry")
    }

    fun assignGameTournamentTag(
        gameId: String,
        seasonTag: String,
        bracketRound: String,
    ) {
        val target = _state.value.games.find { it.id == gameId } ?: return
        val updated = target.copy(
            rules = target.rules.copy(
                seasonTag = seasonTag.trim(),
                bracketRound = bracketRound.trim(),
            ),
            updatedAt = System.currentTimeMillis(),
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertGame(GameEntity.fromModel(updated))
        }
        showToast("Tagged ${updated.away.shortName} @ ${updated.home.shortName} → ${seasonTag.ifBlank { "Pool" }} ${bracketRound.ifBlank { "(Pool)" }}")
    }

    fun exportFullVaultToUri(targetUri: android.net.Uri, passphrase: String = "") {
        viewModelScope.launch {
            val app = getApplication<Application>()
            runCatching {
                withContext(Dispatchers.IO) {
                    val teams = dao.getAllTeams()
                    val games = dao.getAllGames()
                    val settings = dao.getAllSettings()
                    val json = VaultBackupManager.encodeFullVaultJson(
                        teams = teams,
                        games = games,
                        settings = settings,
                        passphrase = passphrase,
                    )
                    VaultBackupManager.writeVaultToUri(app, targetUri, json).getOrThrow()
                    Triple(teams.size, games.size, passphrase.isNotBlank())
                }
            }.onSuccess { (tCnt, gCnt, encrypted) ->
                val encBadge = if (encrypted) " [AES-256-GCM Encrypted]" else ""
                showToast("Saved Full Vault (.dskbackup)$encBadge: $tCnt clubs & $gCnt games!")
            }.onFailure { err ->
                showToast("Vault export failed: ${err.message}")
            }
        }
    }

    fun shareFullVaultFile(passphrase: String = "") {
        viewModelScope.launch {
            val app = getApplication<Application>()
            runCatching {
                withContext(Dispatchers.IO) {
                    val teams = dao.getAllTeams()
                    val games = dao.getAllGames()
                    val settings = dao.getAllSettings()
                    VaultBackupManager.encodeFullVaultJson(
                        teams = teams,
                        games = games,
                        settings = settings,
                        passphrase = passphrase,
                    )
                }
            }.onSuccess { json ->
                VaultBackupManager.shareVaultFile(
                    context = app,
                    vaultJson = json,
                    dateIso = ScoreEngine.todayIso(),
                    isDelta = false,
                    isEncrypted = passphrase.isNotBlank(),
                ).onFailure { showToast("Share failed: ${it.message}") }
            }.onFailure { err ->
                showToast("Vault export failed: ${err.message}")
            }
        }
    }

    fun shareActiveGameDeltaFile(passphrase: String = "") {
        val active = _state.value.activeGame ?: run {
            showToast("Select or score a game first to export a .dskdelta snapshot")
            return
        }
        viewModelScope.launch {
            val app = getApplication<Application>()
            runCatching {
                withContext(Dispatchers.IO) {
                    val allTeams = dao.getAllTeams()
                    val awayEnt = active.away.teamId?.let { tid -> allTeams.find { it.id == tid } }
                    val homeEnt = active.home.teamId?.let { tid -> allTeams.find { it.id == tid } }
                    VaultBackupManager.encodePostGameDeltaJson(
                        game = GameEntity.fromModel(active),
                        awayTeam = awayEnt,
                        homeTeam = homeEnt,
                        passphrase = passphrase,
                    )
                }
            }.onSuccess { deltaJson ->
                val kb = "%.1f".format(java.util.Locale.US, deltaJson.toByteArray(Charsets.UTF_8).size / 1024.0)
                showToast("Exported $kb KB Post-Game Delta (.dskdelta)!")
                VaultBackupManager.shareVaultFile(
                    context = app,
                    vaultJson = deltaJson,
                    dateIso = active.date.ifBlank { ScoreEngine.todayIso() },
                    isDelta = true,
                    isEncrypted = passphrase.isNotBlank(),
                ).onFailure { showToast("Delta share error: ${it.message}") }
            }.onFailure { err ->
                showToast("Delta export failed: ${err.message}")
            }
        }
    }

    fun restoreFullVault(bundle: DecodedVaultBundle, replaceEntireVault: Boolean) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            runCatching {
                withContext(Dispatchers.IO) {
                    if (replaceEntireVault) {
                        dao.deleteAllTeams()
                        dao.deleteAllGames()
                        if (bundle.teams.isNotEmpty()) dao.upsertTeams(bundle.teams)
                        if (bundle.games.isNotEmpty()) dao.upsertGames(bundle.games)
                        if (bundle.settings.isNotEmpty()) dao.upsertSettings(bundle.settings)
                    } else {
                        if (bundle.teams.isNotEmpty()) dao.upsertTeams(bundle.teams)
                        val localGamesById = dao.getAllGames().associateBy { it.id }
                        val gamesToUpsert = bundle.games.filter { inc ->
                            val cur = localGamesById[inc.id]
                            cur == null || inc.updatedAt >= cur.updatedAt || inc.eventsJson.length >= cur.eventsJson.length
                        }
                        if (gamesToUpsert.isNotEmpty()) dao.upsertGames(gamesToUpsert)
                        val localSettingKeys = dao.getAllSettings().map { it.key }.toSet()
                        val safeSettings = bundle.settings.filter { it.key !in localSettingKeys || it.value.isNotBlank() }
                        if (safeSettings.isNotEmpty()) dao.upsertSettings(safeSettings)
                    }
                    val refreshedGames = dao.getAllGames().map { it.toModel() }
                    val rules = PitchRulesJson.decode(dao.getSetting("pitch_rules_json"))
                    PitchSmartArmWidgetProvider.pushArmBoard(app, refreshedGames, rules)
                    WearSyncBridge.pushLatestDatabaseGameToWatch(app)
                }
            }.onSuccess {
                showToast(
                    if (replaceEntireVault) {
                        "Restored Full Vault: ${bundle.teams.size} clubs & ${bundle.games.size} games!"
                    } else {
                        "Smart-merged ${bundle.teams.size} clubs & ${bundle.games.size} games from .dskbackup!"
                    }
                )
            }.onFailure { err ->
                showToast("Vault restore error: ${err.message}")
            }
        }
    }

    fun importIncomingTapPayload(rawPayload: String) {
        NfcLineupTapManager.decodeTapPayload(rawPayload)
            .onSuccess { packet ->
                when (packet) {
                    is DecodedTapPacket.StartingLineup -> {
                        viewModelScope.launch(Dispatchers.IO) {
                            dao.upsertTeam(TeamEntity.fromModel(packet.team))
                        }
                        _state.update { it.copy(currentTab = DiamondTab.NEW_GAME) }
                        showToast("NFC Tap received ${packet.team.name} starting lineup (${packet.setup.lineup.size} batters)!")
                    }
                    is DecodedTapPacket.ScorekeeperHandoff -> {
                        importOrMergeGameHandoff(packet.rawHandoffJson)
                    }
                }
            }
            .onFailure { err ->
                showToast("Tap packet error: ${err.message}")
            }
    }

    fun importOrMergeGameHandoff(rawJson: String) {
        val rootCheck = runCatching { JSONObject(rawJson) }.getOrNull()
        if (rootCheck != null && rootCheck.has("games") && !rootCheck.has("game")) {
            importBackupJson(rawJson)
            return
        }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val (gameEntity, teamEntities) = GameHandoffManager.parseHandoffJson(rawJson)
                    val existingTeamIds = dao.getAllTeams().map { it.id }.toSet()
                    val newTeams = teamEntities.filter { it.id !in existingTeamIds }
                    if (newTeams.isNotEmpty()) {
                        dao.upsertTeams(newTeams)
                    }
                    val incomingModel = gameEntity.toModel()
                    val existingModel = dao.getAllGames().find { it.id == gameEntity.id }?.toModel()
                    val shouldApply = existingModel == null ||
                        incomingModel.events.size >= existingModel.events.size ||
                        incomingModel.updatedAt >= existingModel.updatedAt
                    if (shouldApply) {
                        dao.upsertGame(gameEntity)
                    }
                    dao.setSetting(SettingEntity("active_game_id", incomingModel.id))
                    WearSyncBridge.pushLatestDatabaseGameToWatch(getApplication())
                    Triple(incomingModel, shouldApply, newTeams.size)
                }
            }.onSuccess { (incoming, applied, addedTeams) ->
                _state.update { it.copy(activeGameId = incoming.id, currentTab = DiamondTab.LIVE) }
                if (applied) {
                    val teamSuffix = if (addedTeams > 0) " (+$addedTeams rosters)" else ""
                    showToast("Merged handoff: ${incoming.away.shortName} @ ${incoming.home.shortName} (${incoming.events.size} events)$teamSuffix")
                } else {
                    showToast("Local copy already has more scored plays than handoff file — opened local game.")
                }
            }.onFailure { err ->
                showToast("Handoff merge error: ${err.message}")
            }
        }
    }

    // ---- Season JSON Backup Export & Import ----

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val teams = dao.getAllTeams()
        val games = dao.getAllGames()
        JSONObject().apply {
            put("app", "DiamondScorekeeper-NativeAndroid")
            put("version", BuildConfig.VERSION_NAME)
            put("exportedAt", System.currentTimeMillis())
            put("pitchRules", JSONObject(PitchRulesJson.encode(_state.value.pitchRules)))
            put("teams", JSONArray().apply { teams.forEach { put(it.toBackupJson()) } })
            put("games", JSONArray().apply { games.forEach { put(it.toBackupJson()) } })
        }.toString(2)
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val root = JSONObject(rawJson)
                    val tArr = root.optJSONArray("teams") ?: JSONArray()
                    val gArr = root.optJSONArray("games") ?: JSONArray()
                    val teams = (0 until tArr.length()).mapNotNull { tArr.optJSONObject(it)?.let(TeamEntity::fromBackupJson) }
                    val games = (0 until gArr.length()).mapNotNull { gArr.optJSONObject(it)?.let(GameEntity::fromBackupJson) }
                    if (teams.isNotEmpty()) dao.upsertTeams(teams)
                    if (games.isNotEmpty()) dao.upsertGames(games)
                    root.optJSONObject("pitchRules")?.let { pr ->
                        dao.setSetting(SettingEntity("pitch_rules_json", pr.toString()))
                    }
                    Pair(teams.size, games.size)
                }
            }.onSuccess { (tCnt, gCnt) ->
                showToast("Imported $tCnt teams and $gCnt games!")
            }.onFailure { err ->
                showToast("Import failed: ${err.message}")
            }
        }
    }

    // ---- GitHub Releases OTA Auto-Updater (Geist Command Center Parity) ----

    private var lastSilentUpdateCheckMs: Long = 0L

    fun saveGithubRepo(repoSlug: String) {
        val clean = repoSlug.trim().ifBlank { AppUpdater.DEFAULT_REPO }
        _state.update { it.copy(githubRepo = clean) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("github_repo", clean))
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        _state.update { it.copy(autoCheckUpdates = enabled) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("auto_check_updates", enabled.toString()))
        }
    }

    fun onAppResumed() {
        val app = getApplication<Application>()
        val pendingPath = _state.value.updateState.downloadedApkPath
        if (!pendingPath.isNullOrBlank()) {
            val f = File(pendingPath)
            if (f.exists() && (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O || app.packageManager.canRequestPackageInstalls())) {
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloadedApkPath = null,
                            statusMessage = "Opening Android package installer...",
                        )
                    )
                }
                AppUpdater.promptInstallApk(app, f)
                return
            }
        }

        if (!_state.value.autoCheckUpdates) return
        refreshWatchConnectionAndSync(silent = true)
        val now = System.currentTimeMillis()
        if (now - lastSilentUpdateCheckMs >= 10 * 60 * 1000L) {
            lastSilentUpdateCheckMs = now
            checkForUpdates(repoSlug = _state.value.githubRepo, silentIfUpToDate = true)
        }
    }

    fun checkForUpdates(
        repoSlug: String = _state.value.githubRepo,
        silentIfUpToDate: Boolean = false,
    ) {
        if (_state.value.updateState.checking) return
        val cleanSlug = repoSlug.trim().ifBlank { AppUpdater.DEFAULT_REPO }
        saveGithubRepo(cleanSlug)

        _state.update {
            it.copy(
                updateState = it.updateState.copy(
                    checking = true,
                    statusMessage = if (silentIfUpToDate) it.updateState.statusMessage else "Checking GitHub Releases...",
                )
            )
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                AppUpdater.checkLatestRelease(cleanSlug, BuildConfig.VERSION_NAME)
            }
            res.onSuccess { info ->
                val msg = if (info.isNewer) {
                    "Update ${info.tagName} is ready to install!"
                } else {
                    "You're on the latest version (v${BuildConfig.VERSION_NAME})."
                }
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            checking = false,
                            latestInfo = info,
                            statusMessage = if (silentIfUpToDate && !info.isNewer) "" else msg,
                        )
                    )
                }
                if (info.isNewer && !silentIfUpToDate) {
                    showToast(msg)
                }
            }.onFailure { err ->
                val errMsg = err.message ?: "Unable to check GitHub Releases."
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            checking = false,
                            statusMessage = if (silentIfUpToDate) "" else errMsg,
                        )
                    )
                }
                if (!silentIfUpToDate) showToast("Update check: $errMsg")
            }
        }
    }

    fun downloadAndInstallUpdate(downloadUrlOverride: String? = null) {
        if (_state.value.updateState.downloading) return
        val info = _state.value.updateState.latestInfo
        val url = downloadUrlOverride ?: info?.apkDownloadUrl.orEmpty()
        if (url.isBlank()) {
            _state.update {
                it.copy(
                    updateState = it.updateState.copy(
                        statusMessage = "Release ${info?.tagName ?: ""} does not contain an .apk asset yet.",
                    )
                )
            }
            return
        }
        _state.update {
            it.copy(
                updateState = it.updateState.copy(
                    downloading = true,
                    downloadProgress = 0,
                    statusMessage = "Downloading signed Pixel APK...",
                )
            )
        }
        viewModelScope.launch {
            val app = getApplication<Application>()
            val res = withContext(Dispatchers.IO) {
                AppUpdater.downloadApkToCache(
                    context = app,
                    downloadUrl = url,
                    targetFileName = "DiamondScorekeeper-pixel10.apk",
                ) { pct ->
                    _state.update {
                        it.copy(updateState = it.updateState.copy(downloadProgress = pct))
                    }
                }
            }
            res.onSuccess { file ->
                val needsUnknownSourcesPerm = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                    !app.packageManager.canRequestPackageInstalls()
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            downloadProgress = 100,
                            downloadedApkPath = if (needsUnknownSourcesPerm) file.absolutePath else null,
                            statusMessage = if (needsUnknownSourcesPerm) {
                                "Allow 'Install unknown apps' in Android Settings — installation will start automatically when you return!"
                            } else {
                                "Opening Android installer..."
                            },
                        )
                    )
                }
                AppUpdater.promptInstallApk(app, file)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            statusMessage = err.message ?: "APK download failed.",
                        )
                    )
                }
            }
        }
    }

    fun downloadAndBeamWatchApk() {
        if (_state.value.updateState.downloading) return
        _state.update {
            it.copy(
                updateState = it.updateState.copy(
                    downloading = true,
                    downloadProgress = 0,
                    statusMessage = "Downloading signed Pixel Watch 4 APK...",
                )
            )
        }
        viewModelScope.launch {
            val app = getApplication<Application>()
            val repoSlug = _state.value.githubRepo.trim().ifBlank { AppUpdater.DEFAULT_REPO }
            val resolvedInfo = _state.value.updateState.latestInfo?.takeIf { it.watchApkDownloadUrl.isNotBlank() }
                ?: withContext(Dispatchers.IO) {
                    AppUpdater.checkLatestRelease(repoSlug, BuildConfig.VERSION_NAME).getOrNull()
                }
            val watchUrl = resolvedInfo?.watchApkDownloadUrl.orEmpty()
            if (watchUrl.isBlank()) {
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            statusMessage = "Latest GitHub Release does not contain DiamondScorekeeper-pixelwatch4.apk.",
                        )
                    )
                }
                return@launch
            }
            val res = withContext(Dispatchers.IO) {
                AppUpdater.downloadApkToCache(
                    context = app,
                    downloadUrl = watchUrl,
                    targetFileName = "DiamondScorekeeper-pixelwatch4.apk",
                ) { pct ->
                    _state.update {
                        it.copy(updateState = it.updateState.copy(downloadProgress = pct))
                    }
                }
            }
            res.onSuccess { file ->
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            downloadProgress = 100,
                            latestInfo = resolvedInfo,
                            statusMessage = "Ready to beam ${resolvedInfo?.tagName ?: ""} Watch APK to Pixel Watch 4!",
                        )
                    )
                }
                AppUpdater.shareWatchApkForBeam(app, file)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            statusMessage = err.message ?: "Watch APK download failed.",
                        )
                    )
                }
            }
        }
    }

    fun pushWatchOtaOverBluetooth(silent: Boolean = false) {
        if (_state.value.updateState.downloading) return
        if (!silent) {
            _state.update {
                it.copy(
                    updateState = it.updateState.copy(
                        downloading = true,
                        downloadProgress = 0,
                        statusMessage = "Downloading Watch OTA & streaming over Bluetooth...",
                    )
                )
            }
        }
        viewModelScope.launch {
            val app = getApplication<Application>()
            val repoSlug = _state.value.githubRepo.trim().ifBlank { AppUpdater.DEFAULT_REPO }
            val resolvedInfo = _state.value.updateState.latestInfo?.takeIf { it.watchApkDownloadUrl.isNotBlank() }
                ?: withContext(Dispatchers.IO) {
                    AppUpdater.checkLatestRelease(repoSlug, BuildConfig.VERSION_NAME).getOrNull()
                }
            val watchUrl = resolvedInfo?.watchApkDownloadUrl.orEmpty()
            if (watchUrl.isBlank()) {
                if (!silent) {
                    _state.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                downloading = false,
                                statusMessage = "Release does not contain DiamondScorekeeper-pixelwatch4.apk.",
                            )
                        )
                    }
                }
                return@launch
            }

            val dlRes = withContext(Dispatchers.IO) {
                AppUpdater.downloadApkToCache(
                    context = app,
                    downloadUrl = watchUrl,
                    targetFileName = "DiamondScorekeeper-pixelwatch4.apk",
                ) { pct ->
                    if (!silent) {
                        _state.update {
                            it.copy(updateState = it.updateState.copy(downloadProgress = (pct * 55) / 100))
                        }
                    }
                }
            }

            val apkFile = dlRes.getOrNull()
            if (apkFile == null) {
                if (!silent) {
                    _state.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                downloading = false,
                                statusMessage = dlRes.exceptionOrNull()?.message ?: "Watch APK download failed.",
                            )
                        )
                    }
                }
                return@launch
            }

            val pushRes = withContext(Dispatchers.IO) {
                WearSyncBridge.pushWatchApkOverBluetoothChannel(app, apkFile) { btPct ->
                    if (!silent) {
                        _state.update {
                            it.copy(updateState = it.updateState.copy(downloadProgress = 55 + (btPct * 45) / 100))
                        }
                    }
                }
            }
            pushRes.onSuccess { count ->
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            downloadProgress = 100,
                            latestInfo = resolvedInfo,
                            statusMessage = "Streamed ${resolvedInfo?.tagName ?: ""} Watch OTA over Bluetooth to $count watch!",
                        )
                    )
                }
                showToast("Watch OTA streamed over Bluetooth to Pixel Watch 4!")
            }.onFailure { err ->
                if (!silent) {
                    _state.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                downloading = false,
                                statusMessage = "Bluetooth Watch OTA: ${err.message}",
                            )
                        )
                    }
                }
            }
        }
    }

    // ---- v27.0.0 Wave 10: Battery Saver, Command Center Auto-Bridge, Local Wi-Fi TV, Compactor & Classic Replayer ----

    fun toggleBatterySaverMode() {
        val next = !_state.value.batterySaverMode
        _state.update { it.copy(batterySaverMode = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("battery_saver_mode", next.toString()))
        }
        showToast(
            if (next) "🔋 Triple-Header Battery Saver ON (True-Black OLED & Low-Draw Ticker)"
            else "Triple-Header Battery Saver OFF"
        )
    }

    fun toggleCommandCenterAutoBridge() {
        val next = !_state.value.commandCenterAutoBridge
        _state.update { it.copy(commandCenterAutoBridge = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("command_center_auto_bridge", next.toString()))
        }
        if (next) {
            val pkt = CommandCenterBridge.buildLiveStatusBridge(
                games = _state.value.games,
                pitchRules = _state.value.pitchRules,
                activeGame = _state.value.activeGame,
                scheduledTeamEvents = _state.value.scheduledTeamEvents,
                scheduledProGames = _state.value.scheduledProGames,
                favoriteMlbIds = _state.value.favoriteMlbIds,
                mlbDirectory = _state.value.mlbDirectory,
            )
            CommandCenterBridge.broadcastSilentStatusToCommandCenter(getApplication(), pkt)
        }
        showToast(if (next) "Geist Command Center Live Bridge ON" else "Geist Command Center Auto-Bridge Paused")
    }

    fun toggleLocalStadiumTvServer() {
        if (LocalStadiumTvServer.isRunning) {
            LocalStadiumTvServer.stop()
            _state.update { it.copy(localTvServerPort = 0, localTvServerUrls = emptyList()) }
            showToast("Local Wi-Fi Stadium TV Server stopped")
        } else {
            val curGame = _state.value.activeGame
            val curDerived = _state.value.activeDerived
            LocalStadiumTvServer.activeBroadcastSkin = _state.value.broadcastScorebugSkin
            LocalStadiumTvServer.start(curGame, curDerived, LocalStadiumTvServer.DEFAULT_PORT)
                .onSuccess { port ->
                    val urls = LocalStadiumTvServer.detectLocalLanUrls(port)
                    _state.update { it.copy(localTvServerPort = port, localTvServerUrls = urls) }
                    showToast("📺 Local Wi-Fi Stadium TV Live at ${urls.firstOrNull() ?: ":$port"}!")
                }
                .onFailure { err ->
                    showToast("Local TV Server failed: ${err.message}")
                }
        }
    }

    fun compactVaultArchive() {
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                val allGames = dao.getAllGames()
                val (compactedList, rep) = VaultCompactor.compactArchive(allGames)
                if (rep.gamesCompacted > 0) {
                    dao.upsertGames(compactedList)
                }
                DiamondDatabase.optimizeAndVacuum(getApplication())
                val note = rep.summaryText()
                dao.setSetting(SettingEntity("last_vault_compaction_note", note))
                rep
            }
            val note = report.summaryText()
            _state.update { it.copy(lastVaultCompactionNote = note) }
            showToast(note)
        }
    }

    fun openClassicMlbReplay(classic: ClassicMlbReplayGame) {
        _state.update { it.copy(activeClassicReplay = classic, isLoadingClassicReplay = false) }
    }

    fun closeClassicMlbReplay() {
        _state.update { it.copy(activeClassicReplay = null, isLoadingClassicReplay = false) }
    }

    fun openHistoricalMlbReplayByGamePk(gamePk: Long) {
        if (gamePk <= 0L || _state.value.isLoadingClassicReplay) return
        _state.update { it.copy(isLoadingClassicReplay = true) }
        showToast("Loading official MLB play-by-play diamond replay...")
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                MlbStatsClient.fetchHistoricalGameReplay(gamePk)
            }
            res.onSuccess { replay ->
                _state.update {
                    it.copy(
                        activeClassicReplay = replay,
                        isLoadingClassicReplay = false,
                        activeProGameCenter = null,
                    )
                }
            }.onFailure { err ->
                _state.update { it.copy(isLoadingClassicReplay = false) }
                showToast("Replay unavailable: ${err.message}")
            }
        }
    }

    // ---- v27.4.0 Phase II Wave 4: Broadcast Scorebug Skins & Private On-Device CCMA First-Aid Vault ----

    private fun decodePrivateFirstAidJson(raw: String?): List<PrivateFirstAidIncidentEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(PrivateFirstAidIncidentEntry::fromJson) }
                .sortedByDescending { it.dateIso }
        }.getOrDefault(emptyList())
    }

    fun setBroadcastScorebugSkin(rawSkin: String) {
        val clean = BroadcastScorebugSkin.normalize(rawSkin)
        _state.update { it.copy(broadcastScorebugSkin = clean) }
        LocalStadiumTvServer.activeBroadcastSkin = clean
        val curGame = _state.value.activeGame
        val curDerived = _state.value.activeDerived
        if (LocalStadiumTvServer.isRunning && curGame != null && curDerived != null) {
            LocalStadiumTvServer.updateLiveSnapshot(curGame, curDerived, clean)
        }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("broadcast_scorebug_skin", clean))
        }
        val label = BroadcastScorebugSkin.ALL_SKINS.firstOrNull { it.first == clean }?.second ?: "Emerald Classic"
        showToast("Broadcast Scorebug Theme: $label")
    }

    fun savePrivateFirstAidLog(entry: PrivateFirstAidIncidentEntry) {
        val next = listOf(entry) + _state.value.privateFirstAidLogs.filterNot { it.id == entry.id }
        _state.update { it.copy(privateFirstAidLogs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("private_first_aid_logs_json", json))
        }
        showToast("Saved private on-device First-Aid log (${entry.playerName})")
    }

    fun markPrivateFirstAidCleared(incidentId: String, clearedDateIso: String) {
        val resolvedDate = clearedDateIso.trim().ifBlank { ScoreEngine.todayIso() }
        val next = _state.value.privateFirstAidLogs.map { item ->
            if (item.id == incidentId) item.copy(clearedReturnDate = resolvedDate) else item
        }
        _state.update { it.copy(privateFirstAidLogs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("private_first_aid_logs_json", json))
        }
        showToast("Marked cleared for return to play ($resolvedDate)")
    }

    fun deletePrivateFirstAidLog(incidentId: String) {
        val next = _state.value.privateFirstAidLogs.filterNot { it.id == incidentId }
        _state.update { it.copy(privateFirstAidLogs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("private_first_aid_logs_json", json))
        }
        showToast("Removed private First-Aid entry")
    }

    // ---- v28.0.0 Major Wave 5: Progressive Workspace Role Profiles & 3-Pane Press-Box Desk ----

    fun setWorkspaceRoleProfile(rawRole: String) {
        val clean = WorkspaceRoleProfile.normalize(rawRole)
        _state.update { it.copy(workspaceRoleProfile = clean) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("workspace_role_profile", clean))
        }
        showToast("Workspace Role: ${WorkspaceRoleProfile.labelFor(clean)}")
    }

    fun togglePressBoxThreePaneDesk(explicit: Boolean? = null) {
        val next = explicit ?: !_state.value.pressBoxThreePaneEnabled
        _state.update { it.copy(pressBoxThreePaneEnabled = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("pressbox_three_pane", next.toString()))
        }
        showToast(
            if (next) "🖥 3-Pane Press-Box Master Desk ON (Lineups + Diamond + Paper Book)"
            else "Switched to Standard Adaptive Cockpit"
        )
    }

    // ---- v28.1.0 -> v29.4.0 Waves 6-14 State Persistence & Global Categorized Sheet Triggers ----

    fun openEpoch2Sheet(tab: String = "tourney") {
        _state.update { it.copy(activeEpoch2SheetTab = tab) }
    }

    fun closeEpoch2Sheet() {
        _state.update { it.copy(activeEpoch2SheetTab = null) }
    }

    fun openWave9ProSheet(tab: String = "armchair") {
        _state.update { it.copy(activeWave9ProSheetTab = tab) }
    }

    fun closeWave9ProSheet() {
        _state.update { it.copy(activeWave9ProSheetTab = null) }
    }

    fun openWave10StudioSheet(tab: String = "voice") {
        _state.update { it.copy(activeWave10StudioTab = tab) }
    }

    fun closeWave10StudioSheet() {
        _state.update { it.copy(activeWave10StudioTab = null) }
    }

    fun openFastpitchSuiteSheet(tab: String = "dpflex") {
        _state.update { it.copy(activeFastpitchSuiteTab = tab) }
    }

    fun closeFastpitchSuiteSheet() {
        _state.update { it.copy(activeFastpitchSuiteTab = null) }
    }

    fun appendLiveGameEvent(event: GameEvent) {
        pushEvent(event)
    }

    fun importOrMergePeerGameSnapshot(incoming: GameModel) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertGame(GameEntity.fromModel(incoming))
            dao.setSetting(SettingEntity("active_game_id", incoming.id))
        }
        _state.update { st ->
            val updatedGames = listOf(incoming) + st.games.filterNot { it.id == incoming.id }
            st.copy(games = updatedGames, activeGameId = incoming.id)
        }
    }

    fun openProClubRosterStatusById(mlbTeamId: Int) {
        val dirClub = _state.value.mlbDirectory.firstOrNull { it.mlbId == mlbTeamId }
            ?: Presets.OFFLINE_MLB_30.firstOrNull { it.mlbId == mlbTeamId }?.let { off ->
                MlbDirectoryClub(
                    mlbId = off.mlbId,
                    sportId = 1,
                    levelCode = "MLB",
                    name = off.name,
                    abbreviation = off.abbr,
                    divisionName = off.div,
                    parentOrgId = off.mlbId,
                    parentOrgName = off.name,
                    colorHex = off.colorHex,
                )
            }
        if (dirClub != null) {
            openClubRosterStatus(dirClub)
        }
    }

    private fun decodeComplexFieldsJson(raw: String?): List<TournamentFieldSlotState> {
        if (raw.isNullOrBlank()) return TournamentFieldSlotState.defaultSixFields()
        return runCatching {
            val arr = JSONArray(raw)
            val parsed = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(TournamentFieldSlotState::fromJson) }
            parsed.ifEmpty { TournamentFieldSlotState.defaultSixFields() }
        }.getOrElse { TournamentFieldSlotState.defaultSixFields() }
    }

    fun updateTournamentComplexField(updated: TournamentFieldSlotState) {
        val next = _state.value.complexFields.map {
            if (it.fieldNumber == updated.fieldNumber) updated else it
        }
        _state.update { it.copy(complexFields = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("complex_fields_json", json))
        }
    }

    private fun decodeTournamentUmpireSlotsJson(raw: String?): List<TournamentUmpireSlot> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(TournamentUmpireSlot::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveTournamentUmpireSlot(slot: TournamentUmpireSlot) {
        val next = listOf(slot) + _state.value.tournamentUmpireSlots.filterNot { it.id == slot.id }
        _state.update { it.copy(tournamentUmpireSlots = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("tournament_umpire_slots_json", json))
        }
    }

    fun deleteTournamentUmpireSlot(slotId: String) {
        val next = _state.value.tournamentUmpireSlots.filterNot { it.id == slotId }
        _state.update { it.copy(tournamentUmpireSlots = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("tournament_umpire_slots_json", json))
        }
    }

    fun pushUmpireFeesToExpenseLedger(entries: List<TeamExpenseEntry>) {
        if (entries.isEmpty()) return
        entries.forEach { saveTeamExpense(it) }
        val updatedSlots = _state.value.tournamentUmpireSlots.map { it.copy(pushedToLedger = true) }
        _state.update { it.copy(tournamentUmpireSlots = updatedSlots) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { updatedSlots.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("tournament_umpire_slots_json", json))
        }
        showToast("Pushed ${entries.size} umpire assignment fee(s) to Expense Ledger!")
    }

    private fun decodeRecruitingDossiersJson(raw: String?): Map<String, AthleteRecruitingDossierMeta> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(AthleteRecruitingDossierMeta::fromJson) }
                .filter { it.playerId.isNotBlank() }
                .associateBy { it.playerId }
        }.getOrDefault(emptyMap())
    }

    fun saveAthleteRecruitingDossier(dossier: AthleteRecruitingDossierMeta) {
        if (dossier.playerId.isBlank()) return
        val next = _state.value.recruitingDossiersByPlayerId + (dossier.playerId to dossier)
        _state.update { it.copy(recruitingDossiersByPlayerId = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.values.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("recruiting_dossiers_json", json))
        }
        showToast("Saved Verified Recruiting Dossier!")
    }

    private fun decodeBicyflCrossoverJson(raw: String?): List<MultiSportArmCrossoverEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(MultiSportArmCrossoverEntry::fromJson) }
        }.getOrDefault(emptyList())
    }

    fun saveBicyflArmCrossoverEntry(entry: MultiSportArmCrossoverEntry) {
        val next = listOf(entry) + _state.value.bicyflArmCrossoverEntries.filterNot { it.id == entry.id }
        _state.update { it.copy(bicyflArmCrossoverEntries = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("bicyfl_arm_crossover_json", json))
        }
        showToast("Saved Multi-Sport BICYFL Arm-Care Profile (${entry.athleteName})!")
    }

    fun deleteBicyflArmCrossoverEntry(entryId: String) {
        val next = _state.value.bicyflArmCrossoverEntries.filterNot { it.id == entryId }
        _state.update { it.copy(bicyflArmCrossoverEntries = next) }
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONArray().apply { next.forEach { put(it.toJson()) } }.toString()
            dao.setSetting(SettingEntity("bicyfl_arm_crossover_json", json))
        }
        showToast("Removed Multi-Sport profile")
    }

    override fun onCleared() {
        LocalStadiumTvServer.stop()
        super.onCleared()
    }
}
