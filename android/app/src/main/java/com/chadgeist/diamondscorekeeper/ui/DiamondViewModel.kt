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
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GameRules
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.network.AppUpdater
import com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.network.ReleaseUpdateInfo
import com.chadgeist.diamondscorekeeper.util.LiveScoreNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

enum class DiamondTab {
    GAMES,
    NEW_GAME,
    LIVE,
    SCOREBOOK,
    TEAMS,
}

data class UpdateUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Int = 0,
    val latestInfo: ReleaseUpdateInfo? = null,
    val statusMessage: String = "",
    val downloadedApkPath: String? = null,
)

data class DiamondUiState(
    val isReady: Boolean = false,
    val currentTab: DiamondTab = DiamondTab.GAMES,
    val teams: List<TeamModel> = emptyList(),
    val games: List<GameModel> = emptyList(),
    val activeGameId: String? = null,
    val scoringMode: String = "pitch", // "pitch" | "quick" | "booth"
    val themeMode: String = "system", // "system" | "light" | "dark"
    val dynamicColor: Boolean = false,
    val githubRepo: String = AppUpdater.DEFAULT_REPO,
    val autoCheckUpdates: Boolean = true,
    val pitchRules: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
    val mlbDirectory: List<MlbDirectoryClub> = MlbStatsClient.offlineMlbDirectory(),
    val isLoadingDirectory: Boolean = false,
    val syncingClubIds: Set<Int> = emptySet(),
    val syncStatusMessage: String? = null,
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

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val seeded = dao.getSetting("seeded_v5")
                if (seeded == null && dao.getAllTeams().isEmpty()) {
                    val starterEntities = SeedData.starterTeams().map { TeamEntity.fromModel(it) }
                    dao.upsertTeams(starterEntities)
                    dao.setSetting(SettingEntity("seeded_v5", "true"))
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
                _state.update { prev ->
                    prev.copy(
                        isReady = true,
                        teams = teams,
                        games = games,
                        activeGameId = resolvedActiveId,
                        scoringMode = settingsMap["scoring_mode"] ?: prev.scoringMode,
                        themeMode = settingsMap["theme_mode"] ?: prev.themeMode,
                        dynamicColor = (settingsMap["dynamic_color"] ?: "false") == "true",
                        githubRepo = settingsMap["github_repo"]?.ifBlank { AppUpdater.DEFAULT_REPO } ?: AppUpdater.DEFAULT_REPO,
                        autoCheckUpdates = (settingsMap["auto_check_updates"] ?: "true") != "false",
                        pitchRules = PitchRulesJson.decode(settingsMap["pitch_rules_json"]),
                    )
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

    fun selectTab(tab: DiamondTab) {
        _state.update { it.copy(currentTab = tab) }
    }

    fun setScoringMode(mode: String) {
        _state.update { it.copy(scoringMode = mode) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("scoring_mode", mode))
        }
    }

    fun cycleThemeMode() {
        val next = when (_state.value.themeMode) {
            "system" -> "dark"
            "dark" -> "light"
            else -> "system"
        }
        _state.update { it.copy(themeMode = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("theme_mode", next))
        }
        showToast("Theme: ${next.replaceFirstChar { it.uppercase() }}")
    }

    fun toggleDynamicColor() {
        val next = !_state.value.dynamicColor
        _state.update { it.copy(dynamicColor = next) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("dynamic_color", next.toString()))
        }
        showToast(if (next) "Pixel Material You Wallpaper Palette ON" else "Ballpark Emerald Palette ON")
    }

    fun selectGame(gameId: String, goToTab: DiamondTab = DiamondTab.LIVE) {
        _state.update { it.copy(activeGameId = gameId, currentTab = goToTab) }
        viewModelScope.launch(Dispatchers.IO) {
            dao.setSetting(SettingEntity("active_game_id", gameId))
        }
    }

    fun buildDefaultSideSetup(
        team: TeamModel,
        rules: GameRules,
        selectedPitcherId: String? = null,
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

        // Fill any unoccupied defensive spot from remaining roster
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

    fun createAndStartGame(
        sport: String,
        presetId: String,
        rules: GameRules,
        date: String,
        location: String,
        awaySetup: GameSideSetup,
        homeSetup: GameSideSetup,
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
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertGame(GameEntity.fromModel(newGame))
            dao.setSetting(SettingEntity("active_game_id", newGame.id))
        }
        _state.update { it.copy(activeGameId = newGame.id, currentTab = DiamondTab.LIVE) }
        LiveScoreNotifier.update(getApplication(), ScoreEngine.deriveGameState(newGame))
    }

    fun pushEvent(event: GameEvent) {
        val game = _state.value.activeGame ?: return
        val nextEvents = game.events + event
        val candidate = game.copy(
            events = nextEvents,
            redoStack = emptyList(),
            updatedAt = System.currentTimeMillis(),
        )
        val derived = ScoreEngine.deriveGameState(candidate)
        val finalGame = if (derived.isOver && candidate.status != "final") {
            candidate.copy(status = "final")
        } else {
            candidate
        }
        saveActiveGame(finalGame, derived)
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
        val capped = clubs.take(30) // Keep single batch snappy & courteous to MLB API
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
        // If user just granted "Install unknown apps" permission in Settings, finish installing cached APK!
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
                AppUpdater.downloadApkToCache(app, url) { pct ->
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
}
