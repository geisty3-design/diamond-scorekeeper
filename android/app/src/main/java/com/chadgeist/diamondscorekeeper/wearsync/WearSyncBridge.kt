package com.chadgeist.diamondscorekeeper.wearsync

import android.content.Context
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.data.PitchRulesJson
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

object WearSyncBridge {

    const val PATH_STATE = "/diamond/state"
    const val PATH_CMD = "/diamond/cmd"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun pushGameStateToWatch(
        context: Context,
        st: DerivedGameState?,
        pitchRules: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
    ) {
        val appCtx = context.applicationContext
        scope.launch {
            runCatching {
                val payloadStr = encodeStateJson(st, pitchRules)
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

    suspend fun pushLatestDatabaseGameToWatch(context: Context) {
        val dao = DiamondDatabase.get(context).dao()
        val activeId = dao.getSetting("active_game_id")
        val pitchRules = PitchRulesJson.decode(dao.getSetting("pitch_rules_json"))
        val games = dao.getAllGames().map { it.toModel() }
        val active = games.find { it.id == activeId } ?: games.firstOrNull()
        val derived = active?.let { ScoreEngine.deriveGameState(it) }
        pushGameStateToWatch(context, derived, pitchRules)
    }

    fun encodeStateJson(
        st: DerivedGameState?,
        pitchRules: PitchRulesConfig,
    ): String {
        if (st == null) {
            return JSONObject().apply {
                put("hasActiveGame", false)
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

        return JSONObject().apply {
            put("hasActiveGame", true)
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
            put("batterText", st.currentBatter?.let { "#${it.number} ${it.name}" } ?: "—")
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
        }.toString()
    }
}
