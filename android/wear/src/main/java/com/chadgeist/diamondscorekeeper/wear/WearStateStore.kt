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
    // v11.0.0–v22.0.0: 1B/3B Base-Coach Wrist Glance, Rotary Play Log & Starred Pro MLB/MiLB Ticker
    val batterTendency: String = "Attack Strike 1 • Standard Depth",
    val defenseShiftCue: String = "Standard Alignment • Watch 1B Lead",
    val activeCoachSign: String = "4-Seam In",
    val recentPlays: List<WearPlayLogItem> = emptyList(),
    val proGames: List<WearProTickerGame> = emptyList(),
)

object WearStateStore {

    const val PATH_STATE = "/diamond/state"
    const val PATH_CMD = "/diamond/cmd"
    const val PATH_WATCH_INFO = "/diamond/watch_info"
    private const val PREFS = "diamond_wear_prefs"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(WearLiveState())
    val state: StateFlow<WearLiveState> = _state.asStateFlow()

    private var initialized = false
    private var lastAlertLevel = "ok"

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val standalone = prefs.getBoolean("standalone_mode", false)
        val cachedJson = prefs.getString("last_phone_json", null)
        if (!cachedJson.isNullOrBlank() && !standalone) {
            applyParsedJson(cachedJson, standaloneOverride = false)
        } else if (standalone) {
            loadStandaloneFromPrefs(context)
        }
        requestSyncFromPhone(context)
    }

    fun onPhoneStateJson(context: Context, rawJson: String) {
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("last_phone_json", rawJson)
            .apply()

        val prevLevel = lastAlertLevel
        if (!_state.value.standaloneMode) {
            applyParsedJson(rawJson, standaloneOverride = false)
        }
        val nextLevel = _state.value.pitchLevel
        if (nextLevel != prevLevel && (nextLevel == "warn" || nextLevel == "danger")) {
            buzzWrist(appCtx, strong = nextLevel == "danger")
        }
        lastAlertLevel = nextLevel

        runCatching {
            TileService.getUpdater(appCtx).requestUpdate(DiamondWearTileService::class.java)
        }
        requestComplicationRefresh(appCtx)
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

    private fun applyParsedJson(rawJson: String, standaloneOverride: Boolean) {
        val o = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        val phoneVer = o.optString("phoneVersion", "")
        if (phoneVer.isNotBlank()) {
            WearOtaUpdater.onPairedPhoneVersionReported(phoneVer)
        }
        val parsedPro = parseProTicker(o.optJSONArray("proTicker"))
        val hasGame = o.optBoolean("hasActiveGame", false)
        if (!hasGame) {
            _state.update {
                it.copy(
                    standaloneMode = standaloneOverride,
                    phoneConnected = true,
                    hasActiveGame = false,
                    lastPlay = "No active game on Pixel 10 Pro XL",
                    proGames = if (parsedPro.isNotEmpty()) parsedPro else it.proGames,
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
            )
        }
    }

    fun requestSyncFromPhone(context: Context) {
        val appCtx = context.applicationContext
        scope.launch {
            runCatching {
                // 1. Read cached DataItem from Wear OS DataClient immediately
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

                // 2. Publish installed watch app version to Wear DataClient + ping Pixel 10 Pro XL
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
                    // Automatic graceful fallback to Standalone Wrist Mode if phone is out of Bluetooth range!
                    setStandaloneMode(appCtx, true)
                    applyStandaloneAction(appCtx, cmd, argVal, delta)
                }
                return@launch
            }
            val payload = JSONObject().apply {
                put("cmd", cmd)
                if (argKey.isNotBlank()) put(argKey, argVal)
                put("delta", delta)
            }.toString().toByteArray(Charsets.UTF_8)

            nodes.forEach { node ->
                runCatching { Wearable.getMessageClient(appCtx).sendMessage(node.id, PATH_CMD, payload).await() }
            }
        }
    }

    // ---- Standalone Offline Umpire / Coach Wrist Clicker ----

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
        val reset = WearLiveState(
            standaloneMode = true,
            hasActiveGame = true,
            awayShort = "VIS",
            homeShort = "HOME",
            maxPitches = _state.value.maxPitches.coerceAtLeast(50),
            lastPlay = "Standalone Wrist Indicator Ready",
        )
        _state.value = reset
        saveStandaloneToPrefs(context, reset)
        buzzTick(context)
    }

    private fun applyStandaloneAction(context: Context, cmd: String, argVal: String, delta: Int) {
        val cur = _state.value
        var b = cur.balls
        var s = cur.strikes
        var o = cur.outs
        var inn = cur.inning
        var half = cur.half
        var ar = cur.awayRuns
        var hr = cur.homeRuns
        var p = cur.pitches
        var stThrown = cur.strikesThrown
        var note = cur.lastPlay

        fun nextHalf() {
            b = 0; s = 0; o = 0
            if (half == "top") {
                half = "bottom"
            } else {
                half = "top"
                inn += 1
            }
        }

        when (cmd) {
            "PITCH" -> {
                p += 1
                when (argVal) {
                    "BALL" -> {
                        b += 1
                        note = "Ball $b"
                        if (b >= 4) { b = 0; s = 0; note = "Walk (4 Balls)" }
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
                if (argVal in setOf("GO", "FO", "LO", "K")) {
                    o += 1
                    note = "$argVal ($o Out)"
                    if (o >= 3) nextHalf()
                } else {
                    if (argVal == "HR") {
                        if (half == "top") ar += 1 else hr += 1
                    }
                    note = "Recorded $argVal"
                }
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
            "END_HALF" -> nextHalf()
            "FIRST_PITCH" -> {
                val updated = cur.copy(
                    firstPitchEpochMs = System.currentTimeMillis(),
                    lastPlay = "1st Pitch Clock Started",
                )
                _state.value = updated
                requestComplicationRefresh(context)
                return
            }
            "VOICE" -> {
                val spoken = argVal.trim().lowercase()
                when {
                    spoken.contains("undo") -> applyStandaloneAction(context, "UNDO", "", 1)
                    spoken.contains("inning") || spoken.contains("end half") -> applyStandaloneAction(context, "END_HALF", "", 1)
                    spoken.contains("home run") || spoken.contains("homer") -> applyStandaloneAction(context, "QUICK_PLAY", "HR", 1)
                    spoken.contains("single") || spoken.contains("hit") -> applyStandaloneAction(context, "QUICK_PLAY", "1B", 1)
                    spoken.contains("out") || spoken.contains("6-3") -> applyStandaloneAction(context, "QUICK_PLAY", "GO", 1)
                    spoken.contains("foul") -> applyStandaloneAction(context, "PITCH", "FOUL", 1)
                    spoken.contains("swing") -> applyStandaloneAction(context, "PITCH", "SWINGING_STRIKE", 1)
                    spoken.contains("strike") -> applyStandaloneAction(context, "PITCH", "CALLED_STRIKE", 1)
                    spoken.contains("ball") -> applyStandaloneAction(context, "PITCH", "BALL", 1)
                }
                return
            }
            "UNDO" -> {
                p = (p - 1).coerceAtLeast(0)
                b = 0; s = 0
                note = "Reset count"
            }
        }

        val updatedHistory = if (cmd == "UNDO") {
            cur.recentPlays.drop(1)
        } else if (note.isNotBlank() && note != cur.lastPlay) {
            listOf(WearPlayLogItem("${if (half == "top") "▲" else "▼"}$inn", note)) + cur.recentPlays.take(9)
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
            pitches = p,
            strikesThrown = stThrown,
            lastPlay = note,
            recentPlays = updatedHistory,
        )
        val updated = recalcStandalonePitchAlert(context, candidate)
        _state.value = updated
        saveStandaloneToPrefs(context, updated)
        runCatching {
            TileService.getUpdater(context.applicationContext).requestUpdate(DiamondWearTileService::class.java)
        }
        requestComplicationRefresh(context.applicationContext)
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
            put("inning", st.inning)
            put("half", st.half)
            put("outs", st.outs)
            put("balls", st.balls)
            put("strikes", st.strikes)
            put("pitches", st.pitches)
            put("strikesThrown", st.strikesThrown)
            put("maxPitches", st.maxPitches)
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("standalone_json", o.toString())
            .apply()
    }

    private fun loadStandaloneFromPrefs(context: Context) {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("standalone_json", null)
        if (raw.isNullOrBlank()) {
            _state.update { it.copy(standaloneMode = true, hasActiveGame = true) }
            return
        }
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val loaded = WearLiveState(
            standaloneMode = true,
            hasActiveGame = true,
            awayRuns = o.optInt("awayRuns", 0),
            homeRuns = o.optInt("homeRuns", 0),
            inning = o.optInt("inning", 1),
            half = o.optString("half", "top"),
            outs = o.optInt("outs", 0),
            balls = o.optInt("balls", 0),
            strikes = o.optInt("strikes", 0),
            pitches = o.optInt("pitches", 0),
            strikesThrown = o.optInt("strikesThrown", 0),
            maxPitches = o.optInt("maxPitches", 85),
            lastPlay = "Standalone Wrist Mode",
        )
        _state.value = recalcStandalonePitchAlert(context, loaded)
    }

    fun readSnapshotForTile(context: Context): WearLiveState {
        init(context)
        return _state.value
    }

    private fun requestComplicationRefresh(context: Context) {
        runCatching {
            ComplicationDataSourceUpdateRequester.create(
                context.applicationContext,
                ComponentName(context.applicationContext, DiamondComplicationService::class.java),
            ).requestUpdateAll()
        }
    }

    /**
     * Eyes-Free Umpire & Base-Coach Haptic Feedback:
     * - Ball = 1 crisp tick
     * - Strike / Foul = 2 crisp ticks (or bold double-pulse on 3rd strike / Out!)
     * - Run / Home Run = triple celebration pulse
     */
    fun buzzEyesFreeAction(context: Context, cmd: String, argVal: String, st: WearLiveState) {
        runCatching {
            val vib = getVibrator(context) ?: return
            val pattern: LongArray? = when (cmd) {
                "PITCH" -> when (argVal) {
                    "BALL" -> null // single crisp 30ms tick below
                    "FOUL" -> longArrayOf(0, 26, 55, 26)
                    else -> if (st.strikes >= 2) longArrayOf(0, 85, 65, 130) else longArrayOf(0, 28, 55, 28)
                }
                "QUICK_PLAY" -> when {
                    argVal == "HR" -> longArrayOf(0, 60, 50, 60, 50, 140)
                    argVal in setOf("GO", "FO", "LO", "K") -> longArrayOf(0, 85, 65, 130)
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
