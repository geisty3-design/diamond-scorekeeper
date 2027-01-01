package com.chadgeist.diamondscorekeeper.wear

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

data class WearPlayLogItem(
    val inningBadge: String,
    val summary: String,
    val playCode: String = "",
)

data class WearProTickerGame(
    val awayAbbr: String,
    val awayScore: Int,
    val homeAbbr: String,
    val homeScore: Int,
    val statusText: String,
    val levelCode: String,
    val isLive: Boolean,
    val isStarred: Boolean,
    val base1: Boolean = false,
    val base2: Boolean = false,
    val base3: Boolean = false,
)

data class WearLiveState(
    val standaloneMode: Boolean = false,
    val phoneConnected: Boolean = false,
    val hasActiveGame: Boolean = false,
    val isOver: Boolean = false,
    val endReason: String = "",
    val awayShort: String = "VIS",
    val awayRuns: Int = 0,
    val awayHits: Int = 0,
    val homeShort: String = "HOME",
    val homeRuns: Int = 0,
    val homeHits: Int = 0,
    val inning: Int = 1,
    val half: String = "top",
    val outs: Int = 0,
    val balls: Int = 0,
    val strikes: Int = 0,
    val base1: Boolean = false,
    val base2: Boolean = false,
    val base3: Boolean = false,
    val runner1Text: String = "",
    val runner2Text: String = "",
    val runner3Text: String = "",
    val batterText: String = "—",
    val batterH2hText: String = "",
    val dueUpText: String = "",
    val pitcherText: String = "—",
    val pitches: Int = 0,
    val strikesThrown: Int = 0,
    val maxPitches: Int = 85,
    val pitchLevel: String = "ok", // "ok" | "warn" | "danger"
    val pitchAlert: String = "0d rest",
    val pitchClockSec: Int = 15,
    val firstPitchEpochMs: Long = 0L,
    val noNewInningMin: Int = 0,
    val dropDeadMin: Int = 0,
    val isClutch: Boolean = false,
    val lastPlay: String = "Tap Sync or use Standalone Mode",
    val batterTendency: String = "Attack Strike 1 • Standard Depth",
    val defenseShiftCue: String = "Standard Alignment • Watch 1B Lead",
    val activeCoachSign: String = "4-Seam In",
    val recentPlays: List<WearPlayLogItem> = emptyList(),
    val proGames: List<WearProTickerGame> = emptyList(),
    // v28.0.0 Major Wave 5: Untethered Full-Game Event Queue + Watch Complications 2.0
    val pendingOfflineEventsCount: Int = 0,
    val nextOpenPracticeIso: String = "",
    val featuredProSummary: String = "",
)

object WearStateStore {

    const val PATH_STATE = "/diamond/state"
    const val PATH_CMD = "/diamond/cmd"
    const val PATH_WATCH_INFO = "/diamond/watch_info"
    private const val PREFS = "diamond_wear_prefs"
    private const val KEY_PENDING_QUEUE = "standalone_pending_queue_json"
    private const val KEY_PENDING_BATCH_ID = "standalone_pending_batch_id"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(WearLiveState())
    val state: StateFlow<WearLiveState> = _state.asStateFlow()

    private val standaloneUndoStack = ArrayDeque<WearLiveState>()
    private var initialized = false
    private var lastAlertLevel = "ok"
    private var eventSeq = 0L

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val standalone = prefs.getBoolean("standalone_mode", false)
        val pendingCnt = readPendingQueueArray(appCtx).length()
        val cachedJson = prefs.getString("last_phone_json", null)
        if (!cachedJson.isNullOrBlank() && !standalone) {
            applyParsedJson(appCtx, cachedJson, standaloneOverride = false)
        } else if (standalone || pendingCnt > 0) {
            loadStandaloneFromPrefs(appCtx)
        }
        _state.update { it.copy(pendingOfflineEventsCount = pendingCnt) }
        requestSyncFromPhone(appCtx)
    }

    fun onPhoneStateJson(context: Context, rawJson: String) {
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("last_phone_json", rawJson)
            .apply()

        // Check whether Pixel 10 Pro XL acknowledged our queued untethered watch batch!
        val parsed = runCatching { JSONObject(rawJson) }.getOrNull()
        val ackedBatch = parsed?.optString("ackedWatchBatchId", "").orEmpty()
        val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val localBatchId = prefs.getString(KEY_PENDING_BATCH_ID, "").orEmpty()
        if (ackedBatch.isNotBlank() && ackedBatch == localBatchId) {
            prefs.edit()
                .remove(KEY_PENDING_QUEUE)
                .remove(KEY_PENDING_BATCH_ID)
                .putBoolean("standalone_mode", false)
                .apply()
            standaloneUndoStack.clear()
            _state.update { it.copy(standaloneMode = false, pendingOfflineEventsCount = 0) }
        }

        val prevLevel = lastAlertLevel
        val stillStandaloneWithUnflushed = _state.value.standaloneMode && readPendingQueueArray(appCtx).length() > 0
        if (!stillStandaloneWithUnflushed) {
            applyParsedJson(appCtx, rawJson, standaloneOverride = _state.value.standaloneMode)
        } else {
            // Even while untethered events are flushing, update pro scores & open practice metadata
            if (parsed != null) {
                val pro = parseProTicker(parsed.optJSONArray("proTicker"))
                val nextOpen = parsed.optString("nextOpenPracticeIso", "")
                val featPro = parsed.optString("featuredProSummary", "")
                _state.update { cur ->
                    cur.copy(
                        phoneConnected = true,
                        proGames = if (pro.isNotEmpty()) pro else cur.proGames,
                        nextOpenPracticeIso = nextOpen.ifBlank { cur.nextOpenPracticeIso },
                        featuredProSummary = featPro.ifBlank { cur.featuredProSummary },
                    )
                }
            }
            flushPendingStandaloneQueueToPhone(appCtx)
        }

        val nextLevel = _state.value.pitchLevel
        if (nextLevel != prevLevel && (nextLevel == "warn" || nextLevel == "danger")) {
            buzzWrist(appCtx, strong = nextLevel == "danger")
        }
        lastAlertLevel = nextLevel

        refreshTileAndComplications(appCtx)
    }

    private fun parseProTicker(arr: JSONArray?): List<WearProTickerGame> {
        if (arr == null) return emptyList()
        val list = mutableListOf<WearProTickerGame>()
        for (i in 0 until arr.length()) {
            val g = arr.optJSONObject(i) ?: continue
            list.add(
                WearProTickerGame(
                    awayAbbr = g.optString("away", "AWY"),
                    awayScore = g.optInt("aR", 0),
                    homeAbbr = g.optString("home", "HOM"),
                    homeScore = g.optInt("hR", 0),
                    statusText = g.optString("st", ""),
                    levelCode = g.optString("lvl", "MLB"),
                    isLive = g.optBoolean("live", false),
                    isStarred = g.optBoolean("star", false),
                    base1 = g.optBoolean("b1", false),
                    base2 = g.optBoolean("b2", false),
                    base3 = g.optBoolean("b3", false),
                )
            )
        }
        return list
    }

    private fun parseRecentPlays(arr: JSONArray?): List<WearPlayLogItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<WearPlayLogItem>()
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            val txt = p.optString("txt", "").trim()
            if (txt.isNotBlank()) {
                list.add(
                    WearPlayLogItem(
                        inningBadge = p.optString("inn", "▲1"),
                        summary = txt,
                        playCode = p.optString("code", ""),
                    )
                )
            }
        }
        return list
    }

    fun selectCoachWristSign(context: Context, sign: String) {
        buzzTick(context)
        _state.update { it.copy(activeCoachSign = sign) }
    }

    private fun applyParsedJson(context: Context, rawJson: String, standaloneOverride: Boolean) {
        val o = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        val phoneVer = o.optString("phoneVersion", "")
        if (phoneVer.isNotBlank()) {
            WearOtaUpdater.onPairedPhoneVersionReported(phoneVer)
        }
        val parsedPro = parseProTicker(o.optJSONArray("proTicker"))
        val nextOpen = o.optString("nextOpenPracticeIso", "")
        val featPro = o.optString("featuredProSummary", "").ifBlank {
            parsedPro.firstOrNull()?.let { "★ ${it.awayAbbr} ${it.awayScore}-${it.homeScore} ${it.homeAbbr}" }.orEmpty()
        }
        val pendingCnt = readPendingQueueArray(context).length()
        val hasGame = o.optBoolean("hasActiveGame", false)
        if (!hasGame) {
            _state.update {
                it.copy(
                    standaloneMode = standaloneOverride,
                    phoneConnected = true,
                    hasActiveGame = false,
                    lastPlay = "No active game on Pixel 10 Pro XL",
                    proGames = if (parsedPro.isNotEmpty()) parsedPro else it.proGames,
                    pendingOfflineEventsCount = pendingCnt,
                    nextOpenPracticeIso = nextOpen.ifBlank { it.nextOpenPracticeIso },
                    featuredProSummary = featPro.ifBlank { it.featuredProSummary },
                )
            }
            return
        }
        _state.update {
            it.copy(
                standaloneMode = standaloneOverride,
                phoneConnected = true,
                hasActiveGame = true,
                isOver = o.optBoolean("isOver", false),
                endReason = o.optString("endReason", ""),
                awayShort = o.optString("awayShort", "VIS"),
                awayRuns = o.optInt("awayRuns", 0),
                awayHits = o.optInt("awayHits", 0),
                homeShort = o.optString("homeShort", "HOME"),
                homeRuns = o.optInt("homeRuns", 0),
                homeHits = o.optInt("homeHits", 0),
                inning = o.optInt("inning", 1),
                half = o.optString("half", "top"),
                outs = o.optInt("outs", 0),
                balls = o.optInt("balls", 0),
                strikes = o.optInt("strikes", 0),
                base1 = o.optBoolean("base1", false),
                base2 = o.optBoolean("base2", false),
                base3 = o.optBoolean("base3", false),
                runner1Text = o.optString("runner1Text", ""),
                runner2Text = o.optString("runner2Text", ""),
                runner3Text = o.optString("runner3Text", ""),
                batterText = o.optString("batterText", "—"),
                batterH2hText = o.optString("batterH2hText", ""),
                dueUpText = o.optString("dueUpText", ""),
                pitcherText = o.optString("pitcherText", "—"),
                pitches = o.optInt("pitches", 0),
                strikesThrown = o.optInt("strikesThrown", 0),
                maxPitches = o.optInt("maxPitches", 85).let { m -> if (m <= 0) 85 else m },
                pitchLevel = o.optString("pitchLevel", "ok"),
                pitchAlert = o.optString("pitchAlert", ""),
                pitchClockSec = o.optInt("pitchClockSec", 15),
                firstPitchEpochMs = o.optLong("firstPitchEpochMs", 0L),
                noNewInningMin = o.optInt("noNewInningMin", 0),
                dropDeadMin = o.optInt("dropDeadMin", 0),
                isClutch = o.optBoolean("isClutch", false),
                lastPlay = o.optString("lastPlay", ""),
                batterTendency = o.optString("batterTendency", "Attack Strike 1 • Standard Depth"),
                defenseShiftCue = o.optString("defenseShiftCue", "Standard Alignment"),
                recentPlays = parseRecentPlays(o.optJSONArray("recentPlays")),
                proGames = if (parsedPro.isNotEmpty()) parsedPro else it.proGames,
                pendingOfflineEventsCount = pendingCnt,
                nextOpenPracticeIso = nextOpen.ifBlank { it.nextOpenPracticeIso },
                featuredProSummary = featPro.ifBlank { it.featuredProSummary },
            )
        }
    }

    fun requestSyncFromPhone(context: Context) {
        val appCtx = context.applicationContext
        scope.launch {
            runCatching {
                val dataItems = Wearable.getDataClient(appCtx).getDataItems().await()
                try {
                    for (item in dataItems) {
                        if (item.uri.path == PATH_STATE) {
                            val json = DataMapItem.fromDataItem(item).dataMap.getString("json")
                            if (!json.isNullOrBlank()) {
                                onPhoneStateJson(appCtx, json)
                            }
                        }
                    }
                } finally {
                    dataItems.release()
                }

                runCatching {
                    val infoReq = PutDataMapRequest.create(PATH_WATCH_INFO).apply {
                        dataMap.putString("versionName", BuildConfig.VERSION_NAME)
                        dataMap.putInt("versionCode", BuildConfig.VERSION_CODE)
                        dataMap.putLong("ts", System.currentTimeMillis())
                    }.asPutDataRequest().setUrgent()
                    Wearable.getDataClient(appCtx).putDataItem(infoReq).await()
                }

                val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
                _state.update { it.copy(phoneConnected = nodes.isNotEmpty()) }

                if (nodes.isNotEmpty() && readPendingQueueArray(appCtx).length() > 0) {
                    flushPendingStandaloneQueueToPhone(appCtx)
                } else {
                    val reqBytes = JSONObject()
                        .put("cmd", "REQUEST_SYNC")
                        .put("watchVersion", BuildConfig.VERSION_NAME)
                        .toString()
                        .toByteArray(Charsets.UTF_8)
                    nodes.forEach { node ->
                        runCatching { Wearable.getMessageClient(appCtx).sendMessage(node.id, PATH_CMD, reqBytes).await() }
                    }
                }
            }
        }
    }

    fun flushPendingStandaloneQueueToPhone(context: Context) {
        val appCtx = context.applicationContext
        scope.launch {
            runCatching {
                val queueArr = readPendingQueueArray(appCtx)
                if (queueArr.length() == 0) return@launch
                val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
                if (nodes.isEmpty()) return@launch
                val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val batchId = prefs.getString(KEY_PENDING_BATCH_ID, null)
                    ?.takeIf { it.isNotBlank() }
                    ?: "wb_${System.currentTimeMillis()}".also {
                        prefs.edit().putString(KEY_PENDING_BATCH_ID, it).apply()
                    }
                val cur = _state.value
                val payloadBytes = JSONObject().apply {
                    put("cmd", "STANDALONE_BATCH_SYNC")
                    put("batchId", batchId)
                    put("watchVersion", BuildConfig.VERSION_NAME)
                    put("awayShort", cur.awayShort)
                    put("homeShort", cur.homeShort)
                    put("events", queueArr)
                }.toString().toByteArray(Charsets.UTF_8)
                nodes.forEach { node ->
                    runCatching { Wearable.getMessageClient(appCtx).sendMessage(node.id, PATH_CMD, payloadBytes).await() }
                }
            }
        }
    }

    private fun readPendingQueueArray(context: Context): JSONArray {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_QUEUE, null)
        if (raw.isNullOrBlank()) return JSONArray()
        return runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
    }

    private fun enqueueOfflineWatchEvent(context: Context, cmd: String, argVal: String, delta: Int): Int {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = readPendingQueueArray(appCtx)
        eventSeq += 1L
        val now = System.currentTimeMillis()
        arr.put(
            JSONObject().apply {
                put("id", "w_${now}_$eventSeq")
                put("cmd", cmd)
                put("val", argVal)
                put("delta", delta)
                put("ts", now)
            }
        )
        val batchId = prefs.getString(KEY_PENDING_BATCH_ID, null)?.takeIf { it.isNotBlank() }
            ?: "wb_$now"
        prefs.edit()
            .putString(KEY_PENDING_BATCH_ID, batchId)
            .putString(KEY_PENDING_QUEUE, arr.toString())
            .apply()
        return arr.length()
    }

    fun dispatchAction(context: Context, cmd: String, argKey: String = "", argVal: String = "", delta: Int = 1) {
        val appCtx = context.applicationContext
        buzzEyesFreeAction(appCtx, cmd, argVal, _state.value)
        if (_state.value.standaloneMode && cmd != "DJ_TRIGGER") {
            applyStandaloneAction(appCtx, cmd, argVal, delta)
            return
        }

        scope.launch {
            val nodes = runCatching { Wearable.getNodeClient(appCtx).connectedNodes.await() }.getOrDefault(emptyList())
            if (nodes.isEmpty()) {
                if (cmd != "DJ_TRIGGER") {
                    // Phone is left in the gear bag out of Bluetooth range — seamlessly switch to Untethered Full-Game Scoring!
                    setStandaloneMode(appCtx, true)
                    applyStandaloneAction(appCtx, cmd, argVal, delta)
                }
                return@launch
            }
            val payload = JSONObject().apply {
                put("cmd", cmd)
                if (argKey.isNotBlank()) put(argKey, argVal)
                put("delta", delta)
                put("watchVersion", BuildConfig.VERSION_NAME)
            }.toString().toByteArray(Charsets.UTF_8)

            nodes.forEach { node ->
                runCatching { Wearable.getMessageClient(appCtx).sendMessage(node.id, PATH_CMD, payload).await() }
            }
        }
    }

    // ---- v28.0.0 Major Wave 5: Untethered Standalone Pixel Watch 4 Full-Game Scorer ----

    fun setStandaloneMode(context: Context, enabled: Boolean) {
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("standalone_mode", enabled)
            .apply()
        if (enabled) {
            loadStandaloneFromPrefs(appCtx)
        } else {
            _state.update { it.copy(standaloneMode = false) }
            flushPendingStandaloneQueueToPhone(appCtx)
            requestSyncFromPhone(appCtx)
        }
    }

    fun setStandaloneMaxPitches(context: Context, maxP: Int) {
        _state.update { cur ->
            val next = cur.copy(maxPitches = maxP)
            recalcStandalonePitchAlert(context, next)
        }
    }

    fun resetStandaloneGame(context: Context) {
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING_QUEUE)
            .remove(KEY_PENDING_BATCH_ID)
            .apply()
        standaloneUndoStack.clear()
        val reset = WearLiveState(
            standaloneMode = true,
            hasActiveGame = true,
            awayShort = "VIS",
            homeShort = "HOME",
            maxPitches = _state.value.maxPitches.coerceAtLeast(50),
            lastPlay = "Untethered Full-Game Scorer Ready",
            proGames = _state.value.proGames,
            nextOpenPracticeIso = _state.value.nextOpenPracticeIso,
            featuredProSummary = _state.value.featuredProSummary,
            pendingOfflineEventsCount = 0,
        )
        _state.value = reset
        saveStandaloneToPrefs(appCtx, reset)
        refreshTileAndComplications(appCtx)
        buzzTick(appCtx)
    }

    private fun applyStandaloneAction(context: Context, cmd: String, argVal: String, delta: Int) {
        val cur = _state.value

        if (cmd == "VOICE") {
            val spoken = argVal.trim().lowercase()
            when {
                spoken.contains("undo") -> applyStandaloneAction(context, "UNDO", "", 1)
                spoken.contains("inning") || spoken.contains("end half") -> applyStandaloneAction(context, "END_HALF", "", 1)
                spoken.contains("double play") -> applyStandaloneAction(context, "QUICK_PLAY", "DP", 1)
                spoken.contains("home run") || spoken.contains("homer") -> applyStandaloneAction(context, "QUICK_PLAY", "HR", 1)
                spoken.contains("triple") -> applyStandaloneAction(context, "QUICK_PLAY", "3B", 1)
                spoken.contains("double") -> applyStandaloneAction(context, "QUICK_PLAY", "2B", 1)
                spoken.contains("single") || spoken.contains("hit") -> applyStandaloneAction(context, "QUICK_PLAY", "1B", 1)
                spoken.contains("walk") -> applyStandaloneAction(context, "QUICK_PLAY", "BB", 1)
                spoken.contains("steal") -> applyStandaloneAction(context, "STEAL_LEAD", "", 1)
                spoken.contains("out") || spoken.contains("6-3") -> applyStandaloneAction(context, "QUICK_PLAY", "GO", 1)
                spoken.contains("foul") -> applyStandaloneAction(context, "PITCH", "FOUL", 1)
                spoken.contains("swing") -> applyStandaloneAction(context, "PITCH", "SWINGING_STRIKE", 1)
                spoken.contains("strike") -> applyStandaloneAction(context, "PITCH", "CALLED_STRIKE", 1)
                spoken.contains("ball") -> applyStandaloneAction(context, "PITCH", "BALL", 1)
            }
            return
        }

        if (cmd == "UNDO") {
            val queuedCount = enqueueOfflineWatchEvent(context, "UNDO", "", 1)
            val prevSnap = if (standaloneUndoStack.isNotEmpty()) standaloneUndoStack.removeLast() else null
            val restored = (prevSnap ?: cur.copy(balls = 0, strikes = 0, pitches = (cur.pitches - 1).coerceAtLeast(0)))
                .copy(
                    standaloneMode = true,
                    pendingOfflineEventsCount = queuedCount,
                    lastPlay = "↶ Undid last wrist play",
                )
            _state.value = restored
            saveStandaloneToPrefs(context, restored)
            refreshTileAndComplications(context)
            return
        }

        // Push current state onto 25-deep local wrist undo stack before mutating
        if (standaloneUndoStack.size >= 25) standaloneUndoStack.removeFirst()
        standaloneUndoStack.addLast(cur)

        var b = cur.balls
        var s = cur.strikes
        var o = cur.outs
        var inn = cur.inning
        var half = cur.half
        var ar = cur.awayRuns
        var hr = cur.homeRuns
        var ah = cur.awayHits
        var hh = cur.homeHits
        var r1 = cur.base1
        var r2 = cur.base2
        var r3 = cur.base3
        var p = cur.pitches
        var stThrown = cur.strikesThrown
        var note = cur.lastPlay

        fun addOffenseRuns(runs: Int) {
            if (runs <= 0) return
            if (half == "top") ar += runs else hr += runs
        }

        fun addOffenseHit() {
            if (half == "top") ah += 1 else hh += 1
        }

        fun nextHalf() {
            b = 0; s = 0; o = 0
            r1 = false; r2 = false; r3 = false
            if (half == "top") {
                half = "bottom"
            } else {
                half = "top"
                inn += 1
            }
        }

        fun forceWalkAdvance() {
            var runs = 0
            if (r1 && r2 && r3) runs += 1
            val nr3 = r3 || (r1 && r2)
            val nr2 = r2 || r1
            r1 = true; r2 = nr2; r3 = nr3
            addOffenseRuns(runs)
        }

        when (cmd) {
            "PITCH" -> {
                p += 1
                when (argVal) {
                    "BALL" -> {
                        b += 1
                        note = "Ball $b"
                        if (b >= 4) {
                            b = 0; s = 0
                            forceWalkAdvance()
                            note = "Walk (BB)"
                        }
                    }
                    "FOUL" -> {
                        stThrown += 1
                        if (s < 2) s += 1
                        note = "Foul ($b-$s)"
                    }
                    else -> {
                        stThrown += 1
                        s += 1
                        note = "Strike $s"
                        if (s >= 3) {
                            b = 0; s = 0; o += 1; note = "Strikeout ($o Out)"
                            if (o >= 3) nextHalf()
                        }
                    }
                }
            }
            "QUICK_PLAY" -> {
                p += 1
                b = 0; s = 0
                when (argVal) {
                    "1B" -> {
                        addOffenseHit()
                        var runs = 0
                        if (r3) runs += 1
                        r3 = r2; r2 = r1; r1 = true
                        addOffenseRuns(runs)
                        note = if (runs > 0) "1B (+${runs}R)" else "Single (1B)"
                    }
                    "2B" -> {
                        addOffenseHit()
                        var runs = 0
                        if (r3) runs += 1
                        if (r2) runs += 1
                        r3 = r1; r2 = true; r1 = false
                        addOffenseRuns(runs)
                        note = if (runs > 0) "2B (+${runs}R)" else "Double (2B)"
                    }
                    "3B" -> {
                        addOffenseHit()
                        val runs = listOf(r1, r2, r3).count { it }
                        r3 = true; r2 = false; r1 = false
                        addOffenseRuns(runs)
                        note = if (runs > 0) "3B (+${runs}R)" else "Triple (3B)"
                    }
                    "HR" -> {
                        addOffenseHit()
                        val runs = 1 + listOf(r1, r2, r3).count { it }
                        r1 = false; r2 = false; r3 = false
                        addOffenseRuns(runs)
                        note = if (runs == 4) "GRAND SLAM (+4R)!" else "HOME RUN (+${runs}R)!"
                    }
                    "BB", "HBP" -> {
                        forceWalkAdvance()
                        note = argVal
                    }
                    "ROE" -> {
                        var runs = 0
                        if (r3) runs += 1
                        r3 = r2; r2 = r1; r1 = true
                        addOffenseRuns(runs)
                        note = "Reached on Error"
                    }
                    "DP" -> {
                        o += 2
                        when {
                            r1 -> r1 = false
                            r2 -> r2 = false
                            r3 -> r3 = false
                        }
                        note = "Double Play (${o.coerceAtMost(3)} Outs)"
                        if (o >= 3) nextHalf()
                    }
                    else -> {
                        o += 1
                        note = "$argVal ($o Out)"
                        if (o >= 3) nextHalf()
                    }
                }
            }
            "STEAL_LEAD" -> {
                when {
                    r3 -> { r3 = false; addOffenseRuns(1); note = "Stole Home (+1R)!" }
                    r2 -> { r2 = false; r3 = true; note = "Stole 3B" }
                    r1 -> { r1 = false; r2 = true; note = "Stole 2B" }
                    else -> { r1 = true; note = "Runner on 1B" }
                }
            }
            "ADVANCE_RUNNERS" -> {
                var runs = 0
                if (r3) runs += 1
                r3 = r2; r2 = r1; r1 = false
                addOffenseRuns(runs)
                note = if (runs > 0) "WP/PB (+${runs}R)" else "Runners Advanced"
            }
            "PITCHER_SUB" -> {
                p = 0
                stThrown = 0
                note = "New Pitcher (0P)"
            }
            "BOOTH" -> {
                when (argVal) {
                    "AWAY_RUN" -> ar = (ar + delta).coerceAtLeast(0)
                    "HOME_RUN" -> hr = (hr + delta).coerceAtLeast(0)
                    "OUT" -> {
                        o = (o + delta).coerceAtLeast(0)
                        if (o >= 3) nextHalf()
                    }
                }
            }
            "END_HALF" -> {
                nextHalf()
                note = "End Half → ${if (half == "top") "▲" else "▼"}$inn"
            }
            "FIRST_PITCH" -> {
                val qCnt = enqueueOfflineWatchEvent(context, "FIRST_PITCH", "", 1)
                val updated = cur.copy(
                    firstPitchEpochMs = System.currentTimeMillis(),
                    pendingOfflineEventsCount = qCnt,
                    lastPlay = "1st Pitch Clock Started",
                )
                _state.value = updated
                saveStandaloneToPrefs(context, updated)
                refreshTileAndComplications(context)
                return
            }
        }

        val queuedCount = enqueueOfflineWatchEvent(context, cmd, argVal, delta)
        val updatedHistory = if (note.isNotBlank() && note != cur.lastPlay) {
            listOf(WearPlayLogItem("${if (half == "top") "▲" else "▼"}$inn", note)) + cur.recentPlays.take(11)
        } else {
            cur.recentPlays
        }

        val candidate = cur.copy(
            standaloneMode = true,
            hasActiveGame = true,
            balls = b,
            strikes = s,
            outs = o,
            inning = inn,
            half = half,
            awayRuns = ar,
            homeRuns = hr,
            awayHits = ah,
            homeHits = hh,
            base1 = r1,
            base2 = r2,
            base3 = r3,
            runner1Text = if (r1) "Runner on 1B" else "",
            runner2Text = if (r2) "Runner on 2B" else "",
            runner3Text = if (r3) "Runner on 3B" else "",
            pitches = p,
            strikesThrown = stThrown,
            pendingOfflineEventsCount = queuedCount,
            lastPlay = note,
            recentPlays = updatedHistory,
        )
        val updated = recalcStandalonePitchAlert(context, candidate)
        _state.value = updated
        saveStandaloneToPrefs(context, updated)
        refreshTileAndComplications(context)

        // Opportunistically attempt auto-sync in background if Pixel 10 Pro XL walked back into Bluetooth range!
        flushPendingStandaloneQueueToPhone(context)
    }

    private fun recalcStandalonePitchAlert(context: Context, st: WearLiveState): WearLiveState {
        val rem = st.maxPitches - st.pitches
        val restDays = when {
            st.pitches <= 20 -> 0
            st.pitches <= 35 -> 1
            st.pitches <= 50 -> 2
            st.pitches <= 65 -> 3
            else -> 4
        }
        val level = when {
            rem <= 0 -> "danger"
            rem <= 5 -> "warn"
            else -> "ok"
        }
        val alert = when {
            rem <= 0 -> "MAX (${st.maxPitches})!"
            rem <= 5 -> "$rem P to Max (${st.maxPitches})"
            else -> "${restDays}d rest"
        }
        if (level != st.pitchLevel && (level == "warn" || level == "danger")) {
            buzzWrist(context, strong = level == "danger")
        }
        return st.copy(pitchLevel = level, pitchAlert = alert)
    }

    private fun saveStandaloneToPrefs(context: Context, st: WearLiveState) {
        val o = JSONObject().apply {
            put("awayRuns", st.awayRuns)
            put("homeRuns", st.homeRuns)
            put("awayHits", st.awayHits)
            put("homeHits", st.homeHits)
            put("inning", st.inning)
            put("half", st.half)
            put("outs", st.outs)
            put("balls", st.balls)
            put("strikes", st.strikes)
            put("base1", st.base1)
            put("base2", st.base2)
            put("base3", st.base3)
            put("pitches", st.pitches)
            put("strikesThrown", st.strikesThrown)
            put("maxPitches", st.maxPitches)
            put("nextOpenPracticeIso", st.nextOpenPracticeIso)
            put("featuredProSummary", st.featuredProSummary)
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("standalone_json", o.toString())
            .apply()
    }

    private fun loadStandaloneFromPrefs(context: Context) {
        val appCtx = context.applicationContext
        val pendingCnt = readPendingQueueArray(appCtx).length()
        val raw = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("standalone_json", null)
        if (raw.isNullOrBlank()) {
            _state.update { it.copy(standaloneMode = true, hasActiveGame = true, pendingOfflineEventsCount = pendingCnt) }
            return
        }
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val loaded = WearLiveState(
            standaloneMode = true,
            hasActiveGame = true,
            awayRuns = o.optInt("awayRuns", 0),
            homeRuns = o.optInt("homeRuns", 0),
            awayHits = o.optInt("awayHits", 0),
            homeHits = o.optInt("homeHits", 0),
            inning = o.optInt("inning", 1),
            half = o.optString("half", "top"),
            outs = o.optInt("outs", 0),
            balls = o.optInt("balls", 0),
            strikes = o.optInt("strikes", 0),
            base1 = o.optBoolean("base1", false),
            base2 = o.optBoolean("base2", false),
            base3 = o.optBoolean("base3", false),
            pitches = o.optInt("pitches", 0),
            strikesThrown = o.optInt("strikesThrown", 0),
            maxPitches = o.optInt("maxPitches", 85),
            pendingOfflineEventsCount = pendingCnt,
            nextOpenPracticeIso = o.optString("nextOpenPracticeIso", _state.value.nextOpenPracticeIso),
            featuredProSummary = o.optString("featuredProSummary", _state.value.featuredProSummary),
            proGames = _state.value.proGames,
            lastPlay = if (pendingCnt > 0) "Untethered (+$pendingCnt queued)" else "Untethered Wrist Scorer",
        )
        _state.value = recalcStandalonePitchAlert(appCtx, loaded)
    }

    fun readSnapshotForTile(context: Context): WearLiveState {
        init(context)
        return _state.value
    }

    private fun refreshTileAndComplications(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            TileService.getUpdater(appCtx).requestUpdate(DiamondWearTileService::class.java)
        }
        runCatching {
            ComplicationDataSourceUpdateRequester.create(
                appCtx,
                ComponentName(appCtx, DiamondComplicationService::class.java),
            ).requestUpdateAll()
        }
        runCatching {
            ComplicationDataSourceUpdateRequester.create(
                appCtx,
                ComponentName(appCtx, DiamondScheduleProComplicationService::class.java),
            ).requestUpdateAll()
        }
    }

    fun buzzEyesFreeAction(context: Context, cmd: String, argVal: String, st: WearLiveState) {
        runCatching {
            val vib = getVibrator(context) ?: return
            val pattern: LongArray? = when (cmd) {
                "PITCH" -> when (argVal) {
                    "BALL" -> null
                    "FOUL" -> longArrayOf(0, 26, 55, 26)
                    else -> if (st.strikes >= 2) longArrayOf(0, 85, 65, 130) else longArrayOf(0, 28, 55, 28)
                }
                "QUICK_PLAY" -> when {
                    argVal == "HR" -> longArrayOf(0, 60, 50, 60, 50, 140)
                    argVal in setOf("GO", "FO", "LO", "K", "DP") -> longArrayOf(0, 85, 65, 130)
                    else -> longArrayOf(0, 45)
                }
                "BOOTH" -> if (argVal.contains("RUN") && st.awayRuns >= 0) longArrayOf(0, 55, 45, 95) else null
                "UNDO" -> longArrayOf(0, 42, 45, 22)
                "REDO" -> longArrayOf(0, 22, 40, 42)
                else -> null
            }
            if (pattern != null) {
                vib.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                vib.vibrate(VibrationEffect.createOneShot(28L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    fun buzzTick(context: Context) {
        runCatching {
            val vib = getVibrator(context) ?: return
            vib.vibrate(VibrationEffect.createOneShot(22L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun buzzWrist(context: Context, strong: Boolean) {
        runCatching {
            val vib = getVibrator(context) ?: return
            val timings = if (strong) longArrayOf(0, 180, 90, 220) else longArrayOf(0, 110, 70, 110)
            vib.vibrate(VibrationEffect.createWaveform(timings, -1))
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
