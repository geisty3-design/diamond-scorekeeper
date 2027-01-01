package com.chadgeist.diamondscorekeeper.wearsync

import android.content.Context
import com.chadgeist.diamondscorekeeper.BuildConfig
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.data.PitchRulesJson
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream

object WearSyncBridge {

    const val PATH_STATE = "/diamond/state"
    const val PATH_CMD = "/diamond/cmd"
    const val PATH_WATCH_INFO = "/diamond/watch_info"
    const val PATH_WATCH_APK_OTA = "/diamond/watch_apk_ota"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedProSlate: List<ScheduledProGame> = emptyList()

    @Volatile
    private var cachedFavoriteIds: Set<Int> = MlbStatsClient.DEFAULT_FAVORITE_CLUB_IDS

    @Volatile
    private var cachedAllGames: List<GameModel> = emptyList()

    @Volatile
    private var cachedPitchRules: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES

    fun updateCachedProSlate(games: List<ScheduledProGame>, favoriteIds: Set<Int>) {
        cachedProSlate = games
        cachedFavoriteIds = favoriteIds
    }

    fun peekFeaturedProGame(): ScheduledProGame? {
        val favs = cachedFavoriteIds
        return cachedProSlate.sortedWith(
            compareByDescending<ScheduledProGame> { (it.awayMlbId in favs || it.homeMlbId in favs) && it.isLive }
                .thenByDescending { it.awayMlbId in favs || it.homeMlbId in favs }
                .thenByDescending { it.isLive }
                .thenBy { if (it.levelCode == "MLB") 0 else 1 }
        ).firstOrNull()
    }

    fun pushGameStateToWatch(
        context: Context,
        st: DerivedGameState?,
        pitchRules: PitchRulesConfig = cachedPitchRules,
        allGames: List<GameModel> = emptyList(),
        ackedWatchBatchId: String = "",
    ) {
        if (allGames.isNotEmpty()) {
            cachedAllGames = allGames
        }
        cachedPitchRules = pitchRules
        val effectiveGames = if (allGames.isNotEmpty()) allGames else cachedAllGames
        val appCtx = context.applicationContext
        scope.launch {
            runCatching {
                val payloadStr = encodeStateJson(st, pitchRules, effectiveGames, ackedWatchBatchId)
                val bytes = payloadStr.toByteArray(Charsets.UTF_8)

                // 1. Persist in Wearable DataClient so watch & tile read latest state upon wake
                val putReq = PutDataMapRequest.create(PATH_STATE).apply {
                    dataMap.putString("json", payloadStr)
                    dataMap.putLong("ts", System.currentTimeMillis())
                }.asPutDataRequest().setUrgent()
                Wearable.getDataClient(appCtx).putDataItem(putReq).await()

                // 2. Also fire real-time MessageClient packet to all connected watch nodes (<50ms latency)
                val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
                val msgClient = Wearable.getMessageClient(appCtx)
                nodes.forEach { node ->
                    runCatching { msgClient.sendMessage(node.id, PATH_STATE, bytes).await() }
                }
            }
        }
    }

    suspend fun queryConnectedWatchNames(context: Context): List<String> = runCatching {
        Wearable.getNodeClient(context.applicationContext)
            .connectedNodes
            .await()
            .map { it.displayName }
    }.getOrDefault(emptyList())

    suspend fun queryPairedWatchVersion(context: Context): String {
        val appCtx = context.applicationContext
        val fromDataLayer = runCatching {
            val items = Wearable.getDataClient(appCtx).getDataItems().await()
            try {
                var found = ""
                for (item in items) {
                    if (item.uri.path == PATH_WATCH_INFO) {
                        val ver = DataMapItem.fromDataItem(item).dataMap.getString("versionName").orEmpty()
                        if (ver.isNotBlank()) found = ver
                    }
                }
                found
            } finally {
                items.release()
            }
        }.getOrDefault("")

        val dao = DiamondDatabase.get(appCtx).dao()
        if (fromDataLayer.isNotBlank()) {
            dao.setSetting(com.chadgeist.diamondscorekeeper.data.SettingEntity("paired_watch_version", fromDataLayer))
            return fromDataLayer
        }
        return dao.getSetting("paired_watch_version").orEmpty()
    }

    /**
     * v15.0.0: Streams `DiamondScorekeeper-pixelwatch4.apk` directly over Bluetooth `ChannelClient`
     * (`/diamond/watch_apk_ota`) to all connected Pixel Watch 4 nodes so the watch's built-in
     * `WearOtaUpdater` installs the update without needing Wear Installer 2 or a PC!
     */
    suspend fun pushWatchApkOverBluetoothChannel(
        context: Context,
        apkFile: File,
        onProgress: (Int) -> Unit = {},
    ): Result<Int> = runCatching {
        val appCtx = context.applicationContext
        val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
        require(nodes.isNotEmpty()) { "No Pixel Watch 4 connected over Bluetooth." }
        val channelClient = Wearable.getChannelClient(appCtx)
        val totalLen = apkFile.length().coerceAtLeast(1L)
        var pushedNodes = 0

        for (node in nodes) {
            val channel = channelClient.openChannel(node.id, PATH_WATCH_APK_OTA).await()
            try {
                val out = channelClient.getOutputStream(channel).await()
                var sent = 0L
                out.use { outs ->
                    FileInputStream(apkFile).use { ins ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val r = ins.read(buf)
                            if (r <= 0) break
                            outs.write(buf, 0, r)
                            sent += r
                            onProgress(((sent * 100L) / totalLen).toInt().coerceIn(0, 100))
                        }
                        outs.flush()
                    }
                }
                pushedNodes++
            } finally {
                runCatching { channelClient.close(channel).await() }
            }
        }
        pushedNodes
    }

    suspend fun pushLatestDatabaseGameToWatch(context: Context, refreshProIfEmpty: Boolean = false) {
        val dao = DiamondDatabase.get(context).dao()
        val activeId = dao.getSetting("active_game_id")
        val pitchRules = PitchRulesJson.decode(dao.getSetting("pitch_rules_json"))
        val favRaw = dao.getSetting("favorite_mlb_ids")
        val favIds = favRaw?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.toSet()
            ?.takeIf { it.isNotEmpty() } ?: MlbStatsClient.DEFAULT_FAVORITE_CLUB_IDS
        cachedFavoriteIds = favIds

        if (refreshProIfEmpty || cachedProSlate.isEmpty()) {
            runCatching {
                cachedProSlate = MlbStatsClient.fetchScheduleForDate(ScoreEngine.todayIso(), favIds).getOrDefault(emptyList())
            }
        }

        val games = dao.getAllGames().map { it.toModel() }
        val active = games.find { it.id == activeId } ?: games.firstOrNull()
        val derived = active?.let { ScoreEngine.deriveGameState(it) }
        pushGameStateToWatch(context, derived, pitchRules, games)
    }

    private fun buildProTickerArray(): JSONArray {
        val favs = cachedFavoriteIds
        val sorted = cachedProSlate.sortedWith(
            compareByDescending<ScheduledProGame> { it.awayMlbId in favs || it.homeMlbId in favs }
                .thenByDescending { it.isLive }
                .thenBy { if (it.levelCode == "MLB") 0 else 1 }
        ).take(8)

        return JSONArray().apply {
            sorted.forEach { g ->
                val isStar = g.awayMlbId in favs || g.homeMlbId in favs
                val stText = when {
                    g.isLive && g.currentInning > 0 -> "${if (g.inningHalf.startsWith("T", true)) "▲" else "▼"}${g.currentInning} (${g.outs}O)"
                    g.isFinal -> "FINAL"
                    else -> g.startTimeLocal.ifBlank { g.statusText }.take(10)
                }
                put(
                    JSONObject().apply {
                        put("away", g.awayAbbr)
                        put("aR", g.awayScore)
                        put("home", g.homeAbbr)
                        put("hR", g.homeScore)
                        put("st", stText)
                        put("lvl", g.levelCode)
                        put("live", g.isLive)
                        put("star", isStar)
                        put("b1", g.onFirst)
                        put("b2", g.onSecond)
                        put("b3", g.onThird)
                    }
                )
            }
        }
    }

    fun encodeStateJson(
        st: DerivedGameState?,
        pitchRules: PitchRulesConfig,
        allGames: List<GameModel> = emptyList(),
        ackedWatchBatchId: String = "",
    ): String {
        val proArr = buildProTickerArray()
        val nextOpenIso = ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())
        val featuredProLine = peekFeaturedProGame()?.let { g ->
            val stTxt = when {
                g.isLive && g.currentInning > 0 -> "${if (g.inningHalf.startsWith("T", true)) "▲" else "▼"}${g.currentInning}"
                g.isFinal -> "FIN"
                else -> g.startTimeLocal.ifBlank { g.statusText }.take(8)
            }
            "★ ${g.awayAbbr} ${g.awayScore}-${g.homeScore} ${g.homeAbbr} ($stTxt)"
        }.orEmpty()
        if (st == null) {
            return JSONObject().apply {
                put("hasActiveGame", false)
                put("phoneVersion", BuildConfig.VERSION_NAME)
                put("proTicker", proArr)
                put("nextOpenPracticeIso", nextOpenIso)
                put("featuredProSummary", featuredProLine)
                if (ackedWatchBatchId.isNotBlank()) put("ackedWatchBatchId", ackedWatchBatchId)
            }.toString()
        }

        val pitcher = st.currentPitcher
        val pStats = st.currentPitcherStats
        val pitchStatus = if (st.sport == "baseball" && pitcher != null && pStats != null) {
            ScoreEngine.computePitchStatus(
                pitches = pStats.pitches,
                leagueAge = pitcher.age,
                config = pitchRules,
                officialOverride = pStats.officialPitchOverride,
            )
        } else null

        val anyRunners = st.bases.values.any { it != null }
        val clockSec = if (anyRunners) st.rules.pitchClockRunnersSec else st.rules.pitchClockEmptySec
        val (batterTendency, defenseShiftCue) = ScoreEngine.computeBatterWristTendencyCue(st, allGames)
        val h2hSummary = ScoreEngine.computeCareerHeadToHeadMatchup(st.currentBatter, st.currentPitcher, allGames)

        fun formatRunnerLine(baseNum: Int): String {
            val occ = st.bases[baseNum] ?: return ""
            val pl = st.offense.findPlayer(occ.playerId) ?: return "Runner"
            val bs = st.offense.batterStats[pl.playerId]
            val sbTag = if (bs != null && (bs.sb > 0 || bs.cs > 0)) " (${bs.sb}SB)" else ""
            return "#${pl.number} ${pl.name.substringAfterLast(' ')}$sbTag"
        }

        val dueUpLine = run {
            val lu = st.offense.lineup
            if (lu.size <= 1) "" else {
                val onDeck = lu[(st.offense.batterIdx + 1) % lu.size]
                val inHole = if (lu.size >= 3) lu[(st.offense.batterIdx + 2) % lu.size] else null
                buildString {
                    append("OD: #${onDeck.number} ${onDeck.name.substringAfterLast(' ')}")
                    if (inHole != null) {
                        append(" • Hole: #${inHole.number} ${inHole.name.substringAfterLast(' ')}")
                    }
                }
            }
        }

        val recentPlaysArr = JSONArray().apply {
            st.playLog.takeLast(10).asReversed().forEach { entry ->
                put(
                    JSONObject().apply {
                        put("inn", "${if (entry.half == "top") "▲" else "▼"}${entry.inning}")
                        put("txt", entry.summary)
                        put("code", entry.playCode)
                    }
                )
            }
        }

        return JSONObject().apply {
            put("hasActiveGame", true)
            put("phoneVersion", BuildConfig.VERSION_NAME)
            put("sport", st.sport)
            put("isOver", st.isOver)
            put("endReason", st.endReason)
            put("awayShort", st.away.shortName)
            put("awayName", st.away.name)
            put("awayRuns", st.away.runs)
            put("awayHits", st.away.hits)
            put("awayErrors", st.away.errors)
            put("homeShort", st.home.shortName)
            put("homeName", st.home.name)
            put("homeRuns", st.home.runs)
            put("homeHits", st.home.hits)
            put("homeErrors", st.home.errors)
            put("inning", st.inning)
            put("half", st.half)
            put("outs", st.outs)
            put("balls", st.balls)
            put("strikes", st.strikes)
            put("base1", st.bases[1] != null)
            put("base2", st.bases[2] != null)
            put("base3", st.bases[3] != null)
            put("runner1Text", formatRunnerLine(1))
            put("runner2Text", formatRunnerLine(2))
            put("runner3Text", formatRunnerLine(3))
            put("batterText", st.currentBatter?.let { "#${it.number} ${it.name}" } ?: "—")
            put("batterH2hText", h2hSummary.badgeText)
            put("dueUpText", dueUpLine)
            put("pitcherText", pitcher?.let { "#${it.number} ${it.name}" } ?: "—")
            put("pitches", pStats?.pitches ?: 0)
            put("strikesThrown", pStats?.strikes ?: 0)
            put("maxPitches", pitchStatus?.maxPitches ?: 0)
            put("pitchLevel", pitchStatus?.level ?: "ok")
            put("pitchAlert", pitchStatus?.alertText ?: "")
            put("proRules", st.rules.proRules)
            put("pitchClockSec", clockSec)
            put("firstPitchEpochMs", st.firstPitchEpochMs)
            put("noNewInningMin", st.rules.noNewInningMin)
            put("dropDeadMin", st.rules.dropDeadMin)
            put("awayWp", st.awayWinProbPct)
            put("homeWp", st.homeWinProbPct)
            put("isClutch", st.isHighLeverage)
            put("lastPlay", st.playLog.lastOrNull()?.summary ?: "Ready for first pitch")
            put("batterTendency", batterTendency)
            put("defenseShiftCue", defenseShiftCue)
            put("recentPlays", recentPlaysArr)
            put("proTicker", proArr)
            put("nextOpenPracticeIso", nextOpenIso)
            put("featuredProSummary", featuredProLine)
            if (ackedWatchBatchId.isNotBlank()) put("ackedWatchBatchId", ackedWatchBatchId)
        }.toString()
    }
}
