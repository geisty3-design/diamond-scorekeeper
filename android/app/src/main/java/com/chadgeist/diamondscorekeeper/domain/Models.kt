package com.chadgeist.diamondscorekeeper.domain

import org.json.JSONArray
import org.json.JSONObject

data class PlayerModel(
    val id: String,
    val number: String,
    val name: String,
    val age: Int = 11,
    val bats: String = "R",
    val throwsHand: String = "R",
    val primaryPos: String = "SS",
    val secondaryPos: String = "",
    val isTwoWay: Boolean = false,
    val walkupTheme: String = "", // "", "charge", "organ_rally", "hype_beat", "walkup_brass", "power_chime", "custom"
    val walkupUri: String = "",
    val walkupStartSec: Int = 0,
    val walkupDurationSec: Int = 12,
    // v8.0.0: Photographic Portrait & Combine / Showcase Split Personal Bests
    val photoUri: String = "",
    val bestHomeToFirstSec: Double = 0.0,
    val bestPopTimeSec: Double = 0.0,
    val bestSixtyYdSec: Double = 0.0,
    // v26.0.0 Wave 9: Multi-Split Base-Running Personal Bests (1B->3B & Home->Home)
    val bestFirstToThirdSec: Double = 0.0,
    val bestHomeToHomeSec: Double = 0.0,
    // v27.1.0 Phase II Wave 1: Pitcher First-Move-to-Mitt Delivery / Slide-Step Personal Best
    val bestSlideStepSec: Double = 0.0,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("number", number)
        put("name", name)
        put("age", age)
        put("bats", bats)
        put("throwsHand", throwsHand)
        put("primaryPos", primaryPos)
        put("secondaryPos", secondaryPos)
        put("isTwoWay", isTwoWay)
        if (walkupTheme.isNotEmpty()) put("walkupTheme", walkupTheme)
        if (walkupUri.isNotEmpty()) put("walkupUri", walkupUri)
        if (walkupStartSec > 0) put("walkupStartSec", walkupStartSec)
        if (walkupDurationSec != 12) put("walkupDurationSec", walkupDurationSec)
        if (photoUri.isNotEmpty()) put("photoUri", photoUri)
        if (bestHomeToFirstSec > 0.0) put("bestHomeToFirstSec", bestHomeToFirstSec)
        if (bestPopTimeSec > 0.0) put("bestPopTimeSec", bestPopTimeSec)
        if (bestSixtyYdSec > 0.0) put("bestSixtyYdSec", bestSixtyYdSec)
        if (bestFirstToThirdSec > 0.0) put("bestFirstToThirdSec", bestFirstToThirdSec)
        if (bestHomeToHomeSec > 0.0) put("bestHomeToHomeSec", bestHomeToHomeSec)
        if (bestSlideStepSec > 0.0) put("bestSlideStepSec", bestSlideStepSec)
    }

    companion object {
        fun fromJson(o: JSONObject): PlayerModel = PlayerModel(
            id = o.optString("id", "pl_${System.nanoTime()}"),
            number = o.optString("number", "0"),
            name = o.optString("name", "Player"),
            age = o.optInt("age", 11),
            bats = o.optString("bats", "R"),
            throwsHand = o.optString("throwsHand", o.optString("throws", "R")),
            primaryPos = o.optString("primaryPos", ""),
            secondaryPos = o.optString("secondaryPos", ""),
            isTwoWay = o.optBoolean("isTwoWay", false),
            walkupTheme = o.optString("walkupTheme", ""),
            walkupUri = o.optString("walkupUri", ""),
            walkupStartSec = o.optInt("walkupStartSec", 0),
            walkupDurationSec = o.optInt("walkupDurationSec", 12).coerceIn(6, 25),
            photoUri = o.optString("photoUri", ""),
            bestHomeToFirstSec = o.optDouble("bestHomeToFirstSec", 0.0),
            bestPopTimeSec = o.optDouble("bestPopTimeSec", 0.0),
            bestSixtyYdSec = o.optDouble("bestSixtyYdSec", 0.0),
            bestFirstToThirdSec = o.optDouble("bestFirstToThirdSec", 0.0),
            bestHomeToHomeSec = o.optDouble("bestHomeToHomeSec", 0.0),
            bestSlideStepSec = o.optDouble("bestSlideStepSec", 0.0),
        )
    }
}

data class TeamModel(
    val id: String,
    val mlbId: Int = 0,
    val sportId: Int = 0,
    val proLevel: String = "",
    val parentOrgName: String = "",
    val name: String,
    val shortName: String,
    val sport: String = "baseball", // "baseball" | "softball"
    val division: String = "",
    val colorHex: String = "#183829",
    val players: List<PlayerModel> = emptyList(),
)

data class MercyRule(
    val inning: Int,
    val diff: Int,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("inning", inning)
        put("diff", diff)
    }

    companion object {
        fun fromJson(o: JSONObject) = MercyRule(
            inning = o.optInt("inning", 4),
            diff = o.optInt("diff", 10),
        )
    }
}

data class GameRules(
    val innings: Int = 6,
    val lineupMode: String = "continuous", // "dh" | "standard9" | "continuous" | "dpflex"
    val twoWayDH: Boolean = true,
    val allowReEntry: Boolean = true,
    val freeDefensiveSubs: Boolean = true,
    val fourOutfielders: Boolean = false,
    val runCapPerInning: Int = 0,
    val uncappedFinalInning: Boolean = true,
    val coachPitch: Boolean = false,
    val coachPitchMaxPitches: Int = 5,
    val allowWalks: Boolean = true,
    val allowSteals: Boolean = true,
    val droppedThirdStrike: Boolean = true,
    val infieldFly: Boolean = true,
    val courtesyRunner: Boolean = true,
    val tiebreakerRunnerOn2nd: Boolean = true,
    val mercyRules: List<MercyRule> = emptyList(),
    val trackPitchLimits: Boolean = true,
    val proRules: Boolean = false,
    val threeBatterMinimum: Boolean = false,
    val autoIBBZeroPitches: Boolean = true,
    val disengagementLimit: Int = 0,
    val moundVisitLimit: Int = 0,
    val absChallengeLimit: Int = 0,
    val replayChallengeLimit: Int = 0,
    val pitchClockEmptySec: Int = 15,
    val pitchClockRunnersSec: Int = 18,
    // v7.0.0: Season/Tournament Grouping + Official Game Clock Cutoffs
    val seasonTag: String = "",
    val noNewInningMin: Int = 0, // e.g., 105 = No new inning after 1h 45m
    val dropDeadMin: Int = 0,    // e.g., 120 = Drop-dead at 2h 00m
    // v8.0.0: Ballpark Weather Stamp, Outfield Wind Vector & Championship Bracket Round
    val weatherSummary: String = "",
    val windMph: Int = 0,
    val windDirLabel: String = "",
    val windAngleDeg: Float = 0f,
    val bracketRound: String = "", // "", "SF1", "SF2", "CHAMP"
    // v25.0.0 Wave 8: Official Umpire Crew Assignment
    val plateUmpire: String = "",
    val baseUmpires: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("innings", innings)
        put("lineupMode", lineupMode)
        put("twoWayDH", twoWayDH)
        put("allowReEntry", allowReEntry)
        put("freeDefensiveSubs", freeDefensiveSubs)
        put("fourOutfielders", fourOutfielders)
        put("runCapPerInning", runCapPerInning)
        put("uncappedFinalInning", uncappedFinalInning)
        put("coachPitch", coachPitch)
        put("coachPitchMaxPitches", coachPitchMaxPitches)
        put("allowWalks", allowWalks)
        put("allowSteals", allowSteals)
        put("droppedThirdStrike", droppedThirdStrike)
        put("infieldFly", infieldFly)
        put("courtesyRunner", courtesyRunner)
        put("tiebreakerRunnerOn2nd", tiebreakerRunnerOn2nd)
        put("mercyRules", JSONArray().apply { mercyRules.forEach { put(it.toJson()) } })
        put("trackPitchLimits", trackPitchLimits)
        put("proRules", proRules)
        put("threeBatterMinimum", threeBatterMinimum)
        put("autoIBBZeroPitches", autoIBBZeroPitches)
        put("disengagementLimit", disengagementLimit)
        put("moundVisitLimit", moundVisitLimit)
        put("absChallengeLimit", absChallengeLimit)
        put("replayChallengeLimit", replayChallengeLimit)
        put("pitchClockEmptySec", pitchClockEmptySec)
        put("pitchClockRunnersSec", pitchClockRunnersSec)
        if (seasonTag.isNotEmpty()) put("seasonTag", seasonTag)
        if (noNewInningMin > 0) put("noNewInningMin", noNewInningMin)
        if (dropDeadMin > 0) put("dropDeadMin", dropDeadMin)
        if (weatherSummary.isNotEmpty()) put("weatherSummary", weatherSummary)
        if (windMph > 0) put("windMph", windMph)
        if (windDirLabel.isNotEmpty()) put("windDirLabel", windDirLabel)
        if (windAngleDeg != 0f) put("windAngleDeg", windAngleDeg.toDouble())
        if (bracketRound.isNotEmpty()) put("bracketRound", bracketRound)
        if (plateUmpire.isNotEmpty()) put("plateUmpire", plateUmpire)
        if (baseUmpires.isNotEmpty()) put("baseUmpires", baseUmpires)
    }

    companion object {
        fun fromJson(o: JSONObject): GameRules {
            val mrArr = o.optJSONArray("mercyRules") ?: JSONArray()
            val mrList = mutableListOf<MercyRule>()
            for (i in 0 until mrArr.length()) {
                mrArr.optJSONObject(i)?.let { mrList.add(MercyRule.fromJson(it)) }
            }
            return GameRules(
                innings = o.optInt("innings", 6),
                lineupMode = o.optString("lineupMode", "continuous"),
                twoWayDH = o.optBoolean("twoWayDH", true),
                allowReEntry = o.optBoolean("allowReEntry", true),
                freeDefensiveSubs = o.optBoolean("freeDefensiveSubs", true),
                fourOutfielders = o.optBoolean("fourOutfielders", false),
                runCapPerInning = o.optInt("runCapPerInning", 0),
                uncappedFinalInning = o.optBoolean("uncappedFinalInning", true),
                coachPitch = o.optBoolean("coachPitch", false),
                coachPitchMaxPitches = o.optInt("coachPitchMaxPitches", 5).coerceIn(3, 10),
                allowWalks = o.optBoolean("allowWalks", true),
                allowSteals = o.optBoolean("allowSteals", true),
                droppedThirdStrike = o.optBoolean("droppedThirdStrike", true),
                infieldFly = o.optBoolean("infieldFly", true),
                courtesyRunner = o.optBoolean("courtesyRunner", true),
                tiebreakerRunnerOn2nd = o.optBoolean("tiebreakerRunnerOn2nd", true),
                mercyRules = mrList,
                trackPitchLimits = o.optBoolean("trackPitchLimits", false),
                proRules = o.optBoolean("proRules", false),
                threeBatterMinimum = o.optBoolean("threeBatterMinimum", false),
                autoIBBZeroPitches = o.optBoolean("autoIBBZeroPitches", true),
                disengagementLimit = o.optInt("disengagementLimit", 0),
                moundVisitLimit = o.optInt("moundVisitLimit", 0),
                absChallengeLimit = o.optInt("absChallengeLimit", 0),
                replayChallengeLimit = o.optInt("replayChallengeLimit", 0),
                pitchClockEmptySec = o.optInt("pitchClockEmptySec", 15),
                pitchClockRunnersSec = o.optInt("pitchClockRunnersSec", 18),
                seasonTag = o.optString("seasonTag", ""),
                noNewInningMin = o.optInt("noNewInningMin", 0),
                dropDeadMin = o.optInt("dropDeadMin", 0),
                weatherSummary = o.optString("weatherSummary", ""),
                windMph = o.optInt("windMph", 0),
                windDirLabel = o.optString("windDirLabel", ""),
                windAngleDeg = o.optDouble("windAngleDeg", 0.0).toFloat(),
                bracketRound = o.optString("bracketRound", ""),
                plateUmpire = o.optString("plateUmpire", ""),
                baseUmpires = o.optString("baseUmpires", ""),
            )
        }
    }
}

data class LineupSlot(
    val playerId: String,
    val number: String,
    val name: String,
    val age: Int = 11,
    val bats: String = "R",
    val throwsHand: String = "R",
    val primaryPos: String = "",
    val startPos: String = "",
    val isFlexOnly: Boolean = false,
    val isTwoWay: Boolean = false,
    val walkupTheme: String = "",
    val walkupUri: String = "",
    val walkupStartSec: Int = 0,
    val walkupDurationSec: Int = 12,
    val photoUri: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("playerId", playerId)
        put("number", number)
        put("name", name)
        put("age", age)
        put("bats", bats)
        put("throwsHand", throwsHand)
        put("primaryPos", primaryPos)
        put("startPos", startPos)
        put("isFlexOnly", isFlexOnly)
        put("isTwoWay", isTwoWay)
        if (walkupTheme.isNotEmpty()) put("walkupTheme", walkupTheme)
        if (walkupUri.isNotEmpty()) put("walkupUri", walkupUri)
        if (walkupStartSec > 0) put("walkupStartSec", walkupStartSec)
        if (walkupDurationSec != 12) put("walkupDurationSec", walkupDurationSec)
        if (photoUri.isNotEmpty()) put("photoUri", photoUri)
    }

    companion object {
        fun fromJson(o: JSONObject) = LineupSlot(
            playerId = o.optString("playerId"),
            number = o.optString("number", "0"),
            name = o.optString("name", "Player"),
            age = o.optInt("age", 11),
            bats = o.optString("bats", "R"),
            throwsHand = o.optString("throwsHand", "R"),
            primaryPos = o.optString("primaryPos", ""),
            startPos = o.optString("startPos", ""),
            isFlexOnly = o.optBoolean("isFlexOnly", false),
            isTwoWay = o.optBoolean("isTwoWay", false),
            walkupTheme = o.optString("walkupTheme", ""),
            walkupUri = o.optString("walkupUri", ""),
            walkupStartSec = o.optInt("walkupStartSec", 0),
            walkupDurationSec = o.optInt("walkupDurationSec", 12).coerceIn(6, 25),
            photoUri = o.optString("photoUri", ""),
        )

        fun fromPlayer(p: PlayerModel, startPos: String = p.primaryPos, isFlexOnly: Boolean = false) = LineupSlot(
            playerId = p.id,
            number = p.number,
            name = p.name,
            age = p.age,
            bats = p.bats,
            throwsHand = p.throwsHand,
            primaryPos = p.primaryPos,
            startPos = startPos,
            isFlexOnly = isFlexOnly,
            isTwoWay = p.isTwoWay,
            walkupTheme = p.walkupTheme,
            walkupUri = p.walkupUri,
            walkupStartSec = p.walkupStartSec,
            walkupDurationSec = p.walkupDurationSec,
            photoUri = p.photoUri,
        )
    }
}

data class GameSideSetup(
    val teamId: String? = null,
    val name: String,
    val shortName: String,
    val colorHex: String = "#183829",
    val lineup: List<LineupSlot>,
    val roster: List<LineupSlot>,
    val defense: Map<String, String>,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("teamId", teamId ?: "")
        put("name", name)
        put("shortName", shortName)
        put("colorHex", colorHex)
        put("lineup", JSONArray().apply { lineup.forEach { put(it.toJson()) } })
        put("roster", JSONArray().apply { roster.forEach { put(it.toJson()) } })
        put("defense", JSONObject().apply { defense.forEach { (k, v) -> put(k, v) } })
    }

    companion object {
        fun fromJson(o: JSONObject): GameSideSetup {
            val lArr = o.optJSONArray("lineup") ?: JSONArray()
            val lineup = (0 until lArr.length()).mapNotNull { lArr.optJSONObject(it)?.let(LineupSlot::fromJson) }
            val rArr = o.optJSONArray("roster") ?: JSONArray()
            val rosterRaw = (0 until rArr.length()).mapNotNull { rArr.optJSONObject(it)?.let(LineupSlot::fromJson) }
            val roster = if (rosterRaw.isNotEmpty()) rosterRaw else lineup
            val defObj = o.optJSONObject("defense") ?: JSONObject()
            val defMap = mutableMapOf<String, String>()
            defObj.keys().forEach { k ->
                val v = defObj.optString(k, "")
                if (v.isNotBlank()) defMap[k] = v
            }
            return GameSideSetup(
                teamId = o.optString("teamId", "").takeIf { it.isNotBlank() },
                name = o.optString("name", "Team"),
                shortName = o.optString("shortName", "TEAM"),
                colorHex = o.optString("colorHex", "#183829"),
                lineup = lineup,
                roster = roster,
                defense = defMap,
            )
        }
    }
}

data class RunnerMove(
    val from: Int,
    val to: Int,
    val out: Boolean = false,
    val scored: Boolean = false,
    val rbi: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("from", from)
        put("to", to)
        put("out", out)
        put("scored", scored)
        put("rbi", rbi)
    }

    companion object {
        fun fromJson(o: JSONObject) = RunnerMove(
            from = o.optInt("from", 1),
            to = o.optInt("to", 1),
            out = o.optBoolean("out", false),
            scored = o.optBoolean("scored", false),
            rbi = o.optBoolean("rbi", false),
        )
    }
}

data class GameEvent(
    val type: String,
    val call: String = "", // PITCH: BALL, CALLED_STRIKE, SWINGING_STRIKE, FOUL, FOUL_BUNT
    val code: String = "", // PLAY: 1B, 2B, 3B, HR, BB, IBB, HBP, K, KC, D3K, GO, FO, LO, PO, IFF, DP, SAC, SF, ROE, FC, CI
    val notation: String = "",
    val location: String = "",
    val fromQuickMode: Boolean = false,
    val pitchesAdded: Int = 1,
    val strikesAdded: Int = 1,
    val batterTo: Int = 0,
    val batterOut: Boolean = false,
    val runnerMoves: List<RunnerMove> = emptyList(),
    val action: String = "", // RUNNER_EVENT or PRO_EVENT
    val base: Int = 0,
    val replacementPlayerId: String = "",
    val side: String = "", // "away" | "home"
    val defenseMap: Map<String, String> = emptyMap(),
    val mode: String = "", // "sub" | "add"
    val slotIdx: Int = 0,
    val subPlayer: LineupSlot? = null,
    val pitcherId: String = "",
    val lockedCount: Int = 0,
    val overturned: Boolean = false,
    val violator: String = "", // "pitcher" | "batter"
    val target: String = "", // BOOTH_ADJUST
    val delta: Int = 1,
    val overrideBalls: Int? = null,
    val overrideStrikes: Int? = null,
    val overrideOuts: Int? = null,
    val overrideBatterIdx: Int? = null,
    val overrideBases: Map<Int, String>? = null,
    val awayRunsDelta: Int = 0,
    val homeRunsDelta: Int = 0,
    val note: String = "",
    // v5.3.0: Spray Chart coordinates (0f..1f on field canvas), 9-zone Strike Box (1..13), Pitch Type & MPH
    val sprayX: Float? = null,
    val sprayY: Float? = null,
    val pitchZone: Int = 0, // 0=unset, 1..9=strike zone 3x3, 10..13=outer chase quadrants
    val pitchType: String = "", // "4SFB", "SL", "CB", "CH", "RISE", "DROP", etc.
    val velocityMph: Int = 0,
    val contactQuality: String = "", // "", "BARREL", "LINER", "MEDIUM", "SOFT" (v23.0.0 Wave 6)
    // v24.0.0 Wave 7: Fastpitch Short-Game / Slap-Hitting Tagging & Home-to-1B Beat-Time
    val shortGameStyle: String = "", // "", "BOUNCE_SLAP", "POWER_SLAP", "DRAG", "SLASH", "PUSH_BUNT"
    val homeToFirstSec: Double = 0.0,
    // v27.1.0 Phase II Wave 1: Per-Play Defensive Alignment Stamp
    val defensiveAlignment: String = "", // "", "STANDARD", "INFIELD_IN", "DP_DEPTH", "CORNERS_IN", "NO_DOUBLES", "SHIFT_PULL"
    val epochMs: Long = 0L, // v7.0.0: Official First Pitch Timestamp (FIRST_PITCH_STAMP)
    // v9.0.0: Auto-Clipped Highlight Video Reference & Timestamp Window
    val videoUri: String = "",
    val videoStartMs: Long = 0L,
    val videoEndMs: Long = 0L,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("type", type)
        if (call.isNotEmpty()) put("call", call)
        if (code.isNotEmpty()) put("code", code)
        if (notation.isNotEmpty()) put("notation", notation)
        if (location.isNotEmpty()) put("location", location)
        put("fromQuickMode", fromQuickMode)
        put("pitchesAdded", pitchesAdded)
        put("strikesAdded", strikesAdded)
        put("batterTo", batterTo)
        put("batterOut", batterOut)
        if (runnerMoves.isNotEmpty()) {
            put("runnerMoves", JSONArray().apply { runnerMoves.forEach { put(it.toJson()) } })
        }
        if (action.isNotEmpty()) put("action", action)
        if (base != 0) put("base", base)
        if (replacementPlayerId.isNotEmpty()) put("replacementPlayerId", replacementPlayerId)
        if (side.isNotEmpty()) put("side", side)
        if (defenseMap.isNotEmpty()) {
            put("defenseMap", JSONObject().apply { defenseMap.forEach { (k, v) -> put(k, v) } })
        }
        if (mode.isNotEmpty()) put("mode", mode)
        put("slotIdx", slotIdx)
        if (subPlayer != null) put("subPlayer", subPlayer.toJson())
        if (pitcherId.isNotEmpty()) put("pitcherId", pitcherId)
        if (lockedCount != 0) put("lockedCount", lockedCount)
        put("overturned", overturned)
        if (violator.isNotEmpty()) put("violator", violator)
        if (target.isNotEmpty()) put("target", target)
        put("delta", delta)
        if (overrideBalls != null) put("overrideBalls", overrideBalls)
        if (overrideStrikes != null) put("overrideStrikes", overrideStrikes)
        if (overrideOuts != null) put("overrideOuts", overrideOuts)
        if (overrideBatterIdx != null) put("overrideBatterIdx", overrideBatterIdx)
        if (overrideBases != null) {
            put("overrideBases", JSONObject().apply { overrideBases.forEach { (k, v) -> put(k.toString(), v) } })
        }
        if (awayRunsDelta != 0) put("awayRunsDelta", awayRunsDelta)
        if (homeRunsDelta != 0) put("homeRunsDelta", homeRunsDelta)
        if (note.isNotEmpty()) put("note", note)
        if (sprayX != null) put("sprayX", sprayX.toDouble())
        if (sprayY != null) put("sprayY", sprayY.toDouble())
        if (pitchZone != 0) put("pitchZone", pitchZone)
        if (pitchType.isNotEmpty()) put("pitchType", pitchType)
        if (velocityMph > 0) put("velocityMph", velocityMph)
        if (contactQuality.isNotEmpty()) put("contactQuality", contactQuality)
        if (shortGameStyle.isNotEmpty()) put("shortGameStyle", shortGameStyle)
        if (homeToFirstSec > 0.0) put("homeToFirstSec", homeToFirstSec)
        if (defensiveAlignment.isNotEmpty()) put("defensiveAlignment", defensiveAlignment)
        if (epochMs > 0L) put("epochMs", epochMs)
        if (videoUri.isNotEmpty()) put("videoUri", videoUri)
        if (videoStartMs > 0L) put("videoStartMs", videoStartMs)
        if (videoEndMs > 0L) put("videoEndMs", videoEndMs)
    }

    companion object {
        fun fromJson(o: JSONObject): GameEvent {
            val rmArr = o.optJSONArray("runnerMoves") ?: JSONArray()
            val moves = (0 until rmArr.length()).mapNotNull { rmArr.optJSONObject(it)?.let(RunnerMove::fromJson) }
            val defObj = o.optJSONObject("defenseMap")
            val defMap = mutableMapOf<String, String>()
            defObj?.keys()?.forEach { k ->
                val v = defObj.optString(k, "")
                if (v.isNotBlank()) defMap[k] = v
            }
            val ovBasesObj = o.optJSONObject("overrideBases")
            val ovBases = ovBasesObj?.let { obj ->
                val m = mutableMapOf<Int, String>()
                for (b in listOf(1, 2, 3)) {
                    val v = obj.optString(b.toString(), "")
                    if (v.isNotBlank()) m[b] = v
                }
                m
            }
            return GameEvent(
                type = o.optString("type"),
                call = o.optString("call"),
                code = o.optString("code"),
                notation = o.optString("notation"),
                location = o.optString("location"),
                fromQuickMode = o.optBoolean("fromQuickMode", false),
                pitchesAdded = o.optInt("pitchesAdded", 1),
                strikesAdded = o.optInt("strikesAdded", 1),
                batterTo = o.optInt("batterTo", 0),
                batterOut = o.optBoolean("batterOut", false),
                runnerMoves = moves,
                action = o.optString("action"),
                base = o.optInt("base", 0),
                replacementPlayerId = o.optString("replacementPlayerId"),
                side = o.optString("side"),
                defenseMap = defMap,
                mode = o.optString("mode"),
                slotIdx = o.optInt("slotIdx", 0),
                subPlayer = o.optJSONObject("subPlayer")?.let(LineupSlot::fromJson),
                pitcherId = o.optString("pitcherId"),
                lockedCount = o.optInt("lockedCount", 0),
                overturned = o.optBoolean("overturned", false),
                violator = o.optString("violator"),
                target = o.optString("target"),
                delta = o.optInt("delta", 1),
                overrideBalls = if (o.has("overrideBalls")) o.optInt("overrideBalls") else null,
                overrideStrikes = if (o.has("overrideStrikes")) o.optInt("overrideStrikes") else null,
                overrideOuts = if (o.has("overrideOuts")) o.optInt("overrideOuts") else null,
                overrideBatterIdx = if (o.has("overrideBatterIdx")) o.optInt("overrideBatterIdx") else null,
                overrideBases = ovBases,
                awayRunsDelta = o.optInt("awayRunsDelta", 0),
                homeRunsDelta = o.optInt("homeRunsDelta", 0),
                note = o.optString("note"),
                sprayX = if (o.has("sprayX")) o.optDouble("sprayX", 0.5).toFloat() else null,
                sprayY = if (o.has("sprayY")) o.optDouble("sprayY", 0.5).toFloat() else null,
                pitchZone = o.optInt("pitchZone", 0),
                pitchType = o.optString("pitchType"),
                velocityMph = o.optInt("velocityMph", 0),
                contactQuality = o.optString("contactQuality"),
                shortGameStyle = o.optString("shortGameStyle"),
                homeToFirstSec = o.optDouble("homeToFirstSec", 0.0),
                defensiveAlignment = o.optString("defensiveAlignment", ""),
                epochMs = o.optLong("epochMs", 0L),
                videoUri = o.optString("videoUri", ""),
                videoStartMs = o.optLong("videoStartMs", 0L),
                videoEndMs = o.optLong("videoEndMs", 0L),
            )
        }
    }
}

data class GameModel(
    val id: String,
    val sport: String, // "baseball" | "softball"
    val presetId: String,
    val rules: GameRules,
    val date: String,
    val location: String = "",
    val status: String = "live", // "live" | "final"
    val away: GameSideSetup,
    val home: GameSideSetup,
    val events: List<GameEvent> = emptyList(),
    val redoStack: List<GameEvent> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
    val mlbGamePk: Long = 0L,
)

data class BatterStats(
    val playerId: String,
    val number: String,
    val name: String,
    var pa: Int = 0,
    var ab: Int = 0,
    var r: Int = 0,
    var h: Int = 0,
    var singles: Int = 0,
    var doubles: Int = 0,
    var triples: Int = 0,
    var hr: Int = 0,
    var rbi: Int = 0,
    var bb: Int = 0,
    var ibb: Int = 0,
    var hbp: Int = 0,
    var k: Int = 0,
    var kc: Int = 0,
    var sac: Int = 0,
    var sf: Int = 0,
    var roe: Int = 0,
    var fc: Int = 0,
    var sb: Int = 0,
    var cs: Int = 0,
    var pitchesSeen: Int = 0,
    var qab: Int = 0,
)

data class PitcherStats(
    val playerId: String,
    val number: String,
    val name: String,
    val age: Int = 11,
    val throwsHand: String = "R",
    var outsRecorded: Int = 0,
    var bf: Int = 0,
    var pitches: Int = 0,
    var strikes: Int = 0,
    var balls: Int = 0,
    var h: Int = 0,
    var r: Int = 0,
    var er: Int = 0,
    var bb: Int = 0,
    var ibb: Int = 0,
    var hbp: Int = 0,
    var k: Int = 0,
    var hr: Int = 0,
    var wp: Int = 0,
    var bk: Int = 0,
    var officialPitchOverride: Int? = null,
    var firstPitchStrikes: Int = 0,
    var maxVelocityMph: Int = 0,
    var veloSamples: Int = 0,
    var veloSum: Int = 0,
    var pickoffAttempts: Int = 0,
    var pickoffOuts: Int = 0,
    val pitchTypeCounts: MutableMap<String, Int> = mutableMapOf(),
)

data class FairPlayStats(
    var infieldInnings: Int = 0,
    var outfieldInnings: Int = 0,
    var benchInnings: Int = 0,
    val positions: MutableMap<String, Int> = mutableMapOf(),
)

data class ScorebookCell(
    val code: String,
    val notation: String,
    var maxBase: Int = 0,
    var scored: Boolean = false,
    var outNum: Int = 0,
    val balls: Int = 0,
    val strikes: Int = 0,
)

data class BaseOccupant(
    val playerId: String,
    val slotIdx: Int,
    val pitcherId: String?,
    val earnedPossible: Boolean = true,
)

data class PlayLogEntry(
    val evIndex: Int,
    val inning: Int,
    val half: String,
    val summary: String,
    val playCode: String = "",
    val notation: String = "",
    val sprayX: Float? = null,
    val sprayY: Float? = null,
    val batterTo: Int = 0,
    val batterPlayerId: String = "",
    val pitcherPlayerId: String = "",
    val videoUri: String = "",
    val videoStartMs: Long = 0L,
    val videoEndMs: Long = 0L,
)

data class PaPitchDot(
    val seqNum: Int,
    val call: String, // "BALL" | "CALLED_STRIKE" | "SWINGING_STRIKE" | "FOUL"
    val zone: Int, // 0=auto, 1..9=strike box, 10..13=chase
    val pitchType: String,
    val velocityMph: Int,
)

data class ThreeBatterStatus(
    val bf: Int,
    val completedHalf: Boolean,
    val met: Boolean,
)

data class SideDerivedState(
    val teamId: String?,
    val name: String,
    val shortName: String,
    val colorHex: String,
    val lineup: List<LineupSlot>,
    val roster: List<LineupSlot>,
    val defense: Map<String, String>,
    val runs: Int,
    val hits: Int,
    val errors: Int,
    val inningRuns: Map<Int, Int>,
    val batterIdx: Int,
    val batterStats: Map<String, BatterStats>,
    val pitcherStats: Map<String, PitcherStats>,
    val pitcherOrder: List<String>,
    val fairPlay: Map<String, FairPlayStats>,
    val scorebook: Map<Int, Map<Int, List<ScorebookCell>>>,
    val burnedIds: Set<String>,
    val burnedPitcherIds: Set<String>,
    val moundVisitsLeft: Int,
    val moundVisitsUsed: Int,
    val absChallengesLeft: Int,
    val replayChallengesLeft: Int,
) {
    fun findPlayer(playerId: String?): LineupSlot? {
        if (playerId.isNullOrBlank()) return null
        return lineup.find { it.playerId == playerId } ?: roster.find { it.playerId == playerId }
    }
}

data class DerivedGameState(
    val sport: String,
    val rules: GameRules,
    val regInnings: Int,
    val maxInning: Int,
    val inning: Int,
    val half: String, // "top" | "bottom"
    val outs: Int,
    val balls: Int,
    val strikes: Int,
    val halfRuns: Int,
    val disengagements: Int,
    val bases: Map<Int, BaseOccupant?>,
    val isOver: Boolean,
    val endReason: String,
    val d3kEligible: Boolean,
    val infieldFlyActive: Boolean,
    val awayWinProbPct: Int,
    val homeWinProbPct: Int,
    val isHighLeverage: Boolean,
    val threeBatterStatus: ThreeBatterStatus?,
    val away: SideDerivedState,
    val home: SideDerivedState,
    val offenseKey: String,
    val defenseKey: String,
    val offense: SideDerivedState,
    val defense: SideDerivedState,
    val currentBatter: LineupSlot?,
    val onDeckBatter: LineupSlot?,
    val currentPitcher: LineupSlot?,
    val currentPitcherStats: PitcherStats?,
    val currentPaPitches: List<PaPitchDot> = emptyList(),
    val coachPitchCountInPa: Int = 0,
    val firstPitchEpochMs: Long = 0L,
    val lightningDelayEpochMs: Long = 0L,
    val liveCastId: String = "",
    val pitcherScouting: PitcherScoutingReport? = null,
    val playLog: List<PlayLogEntry>,
)

data class PitchRestTier(val min: Int, val max: Int, val restDays: Int)
data class AgePitchMax(val minAge: Int, val maxAge: Int, val maxPitches: Int, val label: String)

data class PitchRulesConfig(
    val ageMaxes: List<AgePitchMax>,
    val restTiers: List<PitchRestTier>,
    val warnBuffer: Int = 5,
)

data class PitchLimitStatus(
    val pitches: Int,
    val effectiveForRest: Int,
    val maxPitches: Int,
    val restDays: Int,
    val currentTierMax: Int,
    val level: String, // "ok" | "warn" | "danger"
    val alertText: String,
)

data class PitcherRestRow(
    val pitcherId: String,
    val number: String,
    val name: String,
    val age: Int,
    val teamName: String,
    val gameDate: String,
    val actualPitches: Int,
    val officialPitches: Int,
    val restDays: Int,
    val eligibleDate: String,
    val isEligibleToday: Boolean,
)

data class SeasonBatterRow(
    val playerId: String,
    val number: String,
    val name: String,
    val gp: Int,
    val pa: Int,
    val ab: Int,
    val r: Int,
    val h: Int,
    val doubles: Int,
    val triples: Int,
    val hr: Int,
    val rbi: Int,
    val bb: Int,
    val k: Int,
    val sb: Int,
    val avg: String,
    val obp: String,
    val slg: String,
    val ops: String,
    val qab: Int = 0,
    val qabPct: String = "0%",
    val woba: String = ".000",
    val babip: String = "—",
    val rispAvg: String = "—",
    val hardHitPct: String = "—",
    val lineDrivePct: String = "—",
    val taggedBipCount: Int = 0,
    val shortGameAb: Int = 0,
    val shortGameHits: Int = 0,
    val shortGameSummary: String = "—",
    val avgHomeToFirstText: String = "—",
)

data class SeasonPitcherRow(
    val playerId: String,
    val number: String,
    val name: String,
    val app: Int,
    val ip: String,
    val pitches: Int,
    val strikePct: String,
    val h: Int,
    val r: Int,
    val er: Int,
    val bb: Int,
    val k: Int,
    val era: String,
    val whip: String,
    val fpsPct: String = "—",
    val maxMph: Int = 0,
    val fip: String = "0.00",
    val kMinusBbPct: String = "0%",
    val hr: Int = 0,
    val babipAgainst: String = "—",
    val hardHitAgainstPct: String = "—",
    val softContactPct: String = "—",
)

data class SeasonCatcherRow(
    val playerId: String,
    val number: String,
    val name: String,
    val inningsCaught: Int,
    val sbAllowed: Int,
    val csRecorded: Int,
    val csPct: String,
    val passedBalls: Int,
    val pbFreePct: String,
    val framingStrikes: Int,
    val framingOpportunities: Int,
    val framingPct: String,
    val bestPopTimeSec: Double = 0.0,
)

data class SeasonFairPlayRow(
    val playerId: String,
    val number: String,
    val name: String,
    val infieldInnings: Int,
    val outfieldInnings: Int,
    val benchInnings: Int,
    val breakdown: String,
)

data class TeamSeasonSummary(
    val record: String,
    val gamesCount: Int,
    val runsFor: Int,
    val runsAgainst: Int,
    val eraBaseInnings: Int,
    val battingRows: List<SeasonBatterRow>,
    val pitchingRows: List<SeasonPitcherRow>,
    val fairPlayRows: List<SeasonFairPlayRow>,
    val catcherRows: List<SeasonCatcherRow> = emptyList(),
    val defensiveRows: List<FielderDefensiveRow> = emptyList(),
)

data class SprayPoint(
    val x: Float,
    val y: Float,
    val code: String,
    val isHit: Boolean,
    val isExtraBase: Boolean,
    val zone: String,
)

data class SprayTendencySummary(
    val points: List<SprayPoint>,
    val pullLeftPct: Int,
    val centerPct: Int,
    val rightPct: Int,
    val shadeAdvice: String,
)

data class TournamentPitchBudgetRow(
    val playerId: String,
    val number: String,
    val name: String,
    val age: Int,
    val eligibleToday: Boolean,
    val eligibleDate: String,
    val zeroDayRestBudget: Int,
    val oneDayRestBudget: Int,
    val dailyMaxBudget: Int,
    val lastOutingSummary: String,
)

data class PitcherScoutingReport(
    val pitcherId: String,
    val pitcherName: String,
    val totalPitches: Int,
    val overallStrikePct: Int,
    val firstPitchStrikes: Int,
    val firstPitchTotal: Int,
    val firstPitchStrikePct: Int,
    val last15Count: Int,
    val last15StrikePct: Int,
    val isFatiguing: Boolean,
    val isCommandDropping: Boolean = false,
    val isVelocityDropping: Boolean = false,
    val firstInningAvgMphText: String = "—",
    val recentAvgMphText: String = "—",
    val velocityDeltaMphText: String = "—",
    val fatigueHeadline: String,
    val twoStrikeZoneCounts: Map<Int, Int>,
    val topPutAwayPitch: String,
    val vsLeftLine: String,
    val vsRightLine: String,
)

data class StandingsClubRow(
    val clubKey: String,
    val teamName: String,
    val shortName: String,
    val colorHex: String,
    val wins: Int,
    val losses: Int,
    val ties: Int,
    val gp: Int,
    val winPct: String,
    val runsFor: Int,
    val runsAgainst: Int,
    val runDiff: Int,
    val raPerGame: String,
    val cappedRunDiff: Int = runDiff,
    val tiebreakNote: String = "",
)

data class PlayerCareerCard(
    val playerId: String,
    val number: String,
    val name: String,
    val teamName: String,
    val teamShort: String,
    val colorHex: String,
    val posSummary: String,
    val batsThrows: String,
    val age: Int,
    val gp: Int,
    val avg: String,
    val obp: String,
    val slg: String,
    val ops: String,
    val hits: Int,
    val hr: Int,
    val rbi: Int,
    val runs: Int,
    val sb: Int,
    val bb: Int,
    val qabPct: String,
    val pitchApp: Int,
    val ip: String,
    val era: String,
    val whip: String,
    val pitchK: Int,
    val maxMph: Int,
    val streakBadge: String,
    val milestones: List<String>,
    val spray: SprayTendencySummary,
    val photoUri: String = "",
    val bestHomeToFirstSec: Double = 0.0,
    val bestPopTimeSec: Double = 0.0,
    val bestSixtyYdSec: Double = 0.0,
    val woba: String = ".000",
    val babip: String = "—",
    val rispAvg: String = "—",
    val hardHitPct: String = "—",
    val lineDrivePct: String = "—",
    val fip: String = "0.00",
    val catcherStats: SeasonCatcherRow? = null,
    val defensiveStats: FielderDefensiveRow? = null,
    val highlightClips: List<TaggedHighlightClip> = emptyList(),
)

data class GameBallAward(
    val awardTitle: String, // "GAME BALL MVP", "QAB SPARKPLUG", "MOUND ACE"
    val playerId: String,
    val number: String,
    val name: String,
    val teamName: String,
    val teamShort: String,
    val colorHex: String,
    val photoUri: String,
    val statLine: String,
)

data class PracticeDrillFocus(
    val category: String,
    val metricBadge: String,
    val drillTitle: String,
)

data class PostGameInsights(
    val firstPitchStrikePct: Int,
    val qualityAtBatPct: Int,
    val cleanDefensePct: Int,
    val drills: List<PracticeDrillFocus>,
    val awards: List<GameBallAward>,
)

data class BracketSeedClub(
    val seed: Int,
    val teamId: String?,
    val name: String,
    val shortName: String,
    val colorHex: String,
)

data class BracketMatchupNode(
    val roundCode: String, // "SF1", "SF2", "CHAMP"
    val roundTitle: String,
    val topSeed: BracketSeedClub?,
    val bottomSeed: BracketSeedClub?,
    val linkedGameId: String? = null,
    val topScore: Int? = null,
    val bottomScore: Int? = null,
    val isFinal: Boolean = false,
    val isLive: Boolean = false,
    val winner: BracketSeedClub? = null,
)

// =============================================================================
// v9.0.0: AUTO-CLIPPED HIGHLIGHTS, OPPONENT SCOUTING, SCHEDULE & ARM PLANNER
// =============================================================================

data class TaggedHighlightClip(
    val gameId: String,
    val gameDate: String,
    val matchupLabel: String,
    val evIndex: Int,
    val playCode: String,
    val summary: String,
    val batterId: String,
    val pitcherId: String,
    val videoUri: String,
    val startMs: Long,
    val endMs: Long,
)

data class LiveOpponentScoutingCue(
    val batterCue: String = "",
    val pitchPlanCue: String = "",
    val firstBaseStealCue: String = "",
    val isHighDangerBatter: Boolean = false,
    val isHighStealThreat: Boolean = false,
) {
    val hasAnyCue: Boolean
        get() = batterCue.isNotBlank() || pitchPlanCue.isNotBlank() || firstBaseStealCue.isNotBlank()
}

data class ScheduledTeamEvent(
    val id: String,
    val kind: String = "game", // "game" | "practice"
    val title: String,
    val date: String,
    val timeLabel: String = "10:00 AM",
    val location: String = "Field 1",
    val myTeamId: String = "",
    val opponentName: String = "",
    val opponentTeamId: String = "",
    val presetId: String = "bb-ll-majors",
    val absentPlayerIds: Set<String> = emptySet(),
    val plannedPitcherId: String = "",
    val plannedPitchBudget: Int = 35,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("kind", kind)
        put("title", title)
        put("date", date)
        put("timeLabel", timeLabel)
        put("location", location)
        put("myTeamId", myTeamId)
        put("opponentName", opponentName)
        put("opponentTeamId", opponentTeamId)
        put("presetId", presetId)
        put("absentPlayerIds", JSONArray().apply { absentPlayerIds.forEach { put(it) } })
        put("plannedPitcherId", plannedPitcherId)
        put("plannedPitchBudget", plannedPitchBudget)
    }

    companion object {
        fun fromJson(o: JSONObject): ScheduledTeamEvent {
            val absArr = o.optJSONArray("absentPlayerIds") ?: JSONArray()
            val absSet = (0 until absArr.length()).mapNotNull { absArr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
            return ScheduledTeamEvent(
                id = o.optString("id", "sched_${System.nanoTime()}"),
                kind = o.optString("kind", "game"),
                title = o.optString("title", "Game"),
                date = o.optString("date", ""),
                timeLabel = o.optString("timeLabel", "10:00 AM"),
                location = o.optString("location", "Field 1"),
                myTeamId = o.optString("myTeamId", ""),
                opponentName = o.optString("opponentName", ""),
                opponentTeamId = o.optString("opponentTeamId", ""),
                presetId = o.optString("presetId", "bb-ll-majors"),
                absentPlayerIds = absSet,
                plannedPitcherId = o.optString("plannedPitcherId", ""),
                plannedPitchBudget = o.optInt("plannedPitchBudget", 35),
            )
        }
    }
}

data class WeekendArmPlanProjection(
    val eventId: String,
    val gameLabel: String,
    val date: String,
    val pitcherId: String,
    val pitcherName: String,
    val plannedPitches: Int,
    val restDaysTriggered: Int,
    val nextEligibleDate: String,
    val conflictWarning: String = "",
)

// =============================================================================
// v11.0.0: SAVANT 9-ZONE + SHADOW HEATMAPS, 6-INNING ROTATION & BEAT-WRITER RECAP
// =============================================================================

data class SavantZoneCell(
    val zone: Int,           // 1..9 core strike zone; 11=Top-Left, 12=Top-Right, 13=Bot-Left, 14=Bot-Right shadow/chase
    val heat: Float,         // 0.0f (ice-blue cold) .. 0.5f (neutral) .. 1.0f (crimson hot)
    val valueLabel: String,  // e.g. ".412", "68%", "1.050"
    val sampleCount: Int = 0,
)

data class SavantZoneHeatmap(
    val title: String,
    val subtitle: String,
    val metricLabel: String,
    val coreZones: List<SavantZoneCell>,   // size 9 (zones 1..9)
    val shadowZones: List<SavantZoneCell>, // size 4 (zones 11, 12, 13, 14)
)

data class RotationPlayerRow(
    val playerId: String,
    val number: String,
    val name: String,
    val primaryPos: String,
    val innings: List<String>, // e.g. ["SS", "P", "1B", "BN", "CF", "3B"]
    val benchInnings: Int,
    val infieldInnings: Int,
)

data class DefensiveRotationPlan(
    val teamName: String,
    val shortName: String,
    val inningCount: Int,
    val positionsUsed: List<String>,
    val rows: List<RotationPlayerRow>,
    val complianceAlerts: List<String>,
    val isRuleCompliant: Boolean,
)

data class BeatWriterGameRecap(
    val headline: String,
    val subheadline: String,
    val dateline: String,
    val paragraphs: List<String>,
    val turningPoint: String,
    val pitchingDecisionLine: String,
    val topStars: List<String>,
)

// =============================================================================
// v12.0.0: BULLPEN LOGGER, PRACTICE PLANNER, PRO ALERTS & COUNT-LEVERAGE MODELS
// =============================================================================

data class BullpenSessionLog(
    val id: String,
    val date: String,
    val teamId: String,
    val teamShort: String,
    val pitcherId: String,
    val pitcherNumber: String,
    val pitcherName: String,
    val pitches: Int,
    val strikes: Int,
    val balls: Int,
    val peakMph: Int = 0,
    val pitchMixSummary: String = "",
    val notes: String = "",
    // v23.0.0 Wave 6: Target-Spot Bullpen Command Grader (Call Spot -> Hit/Miss Accuracy %)
    val targetAttempts: Int = 0,
    val targetHits: Int = 0,
    val spotBreakdownSummary: String = "",
) {
    val strikePct: Int
        get() = if (pitches > 0) (strikes * 100) / pitches else 0

    val commandAccuracyPctText: String
        get() = if (targetAttempts > 0) "${((targetHits * 100) + (targetAttempts / 2)) / targetAttempts}%" else "—"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("date", date)
        put("teamId", teamId)
        put("teamShort", teamShort)
        put("pitcherId", pitcherId)
        put("pitcherNumber", pitcherNumber)
        put("pitcherName", pitcherName)
        put("pitches", pitches)
        put("strikes", strikes)
        put("balls", balls)
        put("peakMph", peakMph)
        put("pitchMixSummary", pitchMixSummary)
        put("notes", notes)
        if (targetAttempts > 0) {
            put("targetAttempts", targetAttempts)
            put("targetHits", targetHits)
        }
        if (spotBreakdownSummary.isNotBlank()) {
            put("spotBreakdownSummary", spotBreakdownSummary)
        }
    }

    companion object {
        fun fromJson(o: JSONObject) = BullpenSessionLog(
            id = o.optString("id", "bp_${System.nanoTime()}"),
            date = o.optString("date", ""),
            teamId = o.optString("teamId", ""),
            teamShort = o.optString("teamShort", ""),
            pitcherId = o.optString("pitcherId", ""),
            pitcherNumber = o.optString("pitcherNumber", ""),
            pitcherName = o.optString("pitcherName", "Pitcher"),
            pitches = o.optInt("pitches", 0),
            strikes = o.optInt("strikes", 0),
            balls = o.optInt("balls", 0),
            peakMph = o.optInt("peakMph", 0),
            pitchMixSummary = o.optString("pitchMixSummary", ""),
            notes = o.optString("notes", ""),
            targetAttempts = o.optInt("targetAttempts", 0),
            targetHits = o.optInt("targetHits", 0),
            spotBreakdownSummary = o.optString("spotBreakdownSummary", ""),
        )
    }
}

data class PracticeStationBlock(
    val id: String,
    val title: String,
    val durationMin: Int,
    val focusNotes: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("durationMin", durationMin)
        put("focusNotes", focusNotes)
    }

    companion object {
        fun fromJson(o: JSONObject) = PracticeStationBlock(
            id = o.optString("id", "blk_${System.nanoTime()}"),
            title = o.optString("title", "Station"),
            durationMin = o.optInt("durationMin", 10).coerceIn(1, 90),
            focusNotes = o.optString("focusNotes", ""),
        )
    }
}

data class PracticePlanScript(
    val id: String,
    val title: String,
    val date: String = "",
    val blocks: List<PracticeStationBlock> = emptyList(),
) {
    val totalMinutes: Int
        get() = blocks.sumOf { it.durationMin }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("date", date)
        put("blocks", JSONArray().apply { blocks.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(o: JSONObject): PracticePlanScript {
            val arr = o.optJSONArray("blocks") ?: JSONArray()
            val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(PracticeStationBlock::fromJson) }
            return PracticePlanScript(
                id = o.optString("id", "prac_${System.nanoTime()}"),
                title = o.optString("title", "Practice Plan"),
                date = o.optString("date", ""),
                blocks = list,
            )
        }
    }
}

data class ProAlertPrefs(
    val enabled: Boolean = false, // Strictly opt-in (zero unsolicited spam!)
    val firstPitchAndFinal: Boolean = true,
    val closeLateGame: Boolean = true, // 8th+ inning within <= 2 runs for starred clubs
    val highLeverageRispAlert: Boolean = true, // v20.0.0: High-Leverage (LI >= 1.85) tying/go-ahead RISP late
    val includeAffiliateOrgs: Boolean = true, // v20.0.0: Cover AAA/AA/A+/A affiliates of starred MLB orgs
    val noHitterWatch: Boolean = true, // 6+ IP with 0 hits
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("firstPitchAndFinal", firstPitchAndFinal)
        put("closeLateGame", closeLateGame)
        put("highLeverageRispAlert", highLeverageRispAlert)
        put("includeAffiliateOrgs", includeAffiliateOrgs)
        put("noHitterWatch", noHitterWatch)
    }

    companion object {
        fun fromJson(raw: String?): ProAlertPrefs {
            if (raw.isNullOrBlank()) return ProAlertPrefs()
            val o = runCatching { JSONObject(raw) }.getOrNull() ?: return ProAlertPrefs()
            return ProAlertPrefs(
                enabled = o.optBoolean("enabled", false),
                firstPitchAndFinal = o.optBoolean("firstPitchAndFinal", true),
                closeLateGame = o.optBoolean("closeLateGame", true),
                highLeverageRispAlert = o.optBoolean("highLeverageRispAlert", true),
                includeAffiliateOrgs = o.optBoolean("includeAffiliateOrgs", true),
                noHitterWatch = o.optBoolean("noHitterWatch", true),
            )
        }
    }
}

data class CountLeverageBucket(
    val label: String,       // "First Pitch (0-0)", "Pitcher Ahead", "Hitter Ahead", "2-Strike Putaway", "Full Count (3-2)"
    val pitchesTracked: Int,
    val strikesTracked: Int,
    val strikePctText: String,
    val ballsInPlayOrPa: Int,
    val hitsAllowed: Int,
    val battingAvgAgainstText: String,
)

data class PitchMixEffectivenessRow(
    val pitchType: String,
    val totalThrown: Int,
    val strikes: Int,
    val whiffs: Int,
    val strikePctText: String,
    val peakMph: Int,
)

data class CountLeverageReport(
    val totalTrackedPitches: Int,
    val firstPitchStrikes: Int,
    val firstPitchOpportunities: Int,
    val buckets: List<CountLeverageBucket>,
    val pitchMixRows: List<PitchMixEffectivenessRow>,
)

data class OpponentPositioningRow(
    val playerId: String,
    val number: String,
    val name: String,
    val bats: String,
    val pa: Int,
    val ab: Int,
    val hits: Int,
    val k: Int,
    val bb: Int,
    val sb: Int,
    val cs: Int,
    val bipCount: Int,
    val leftCount: Int,
    val centerCount: Int,
    val rightCount: Int,
    val positioningNote: String,
)

// =============================================================================
// v13.0.0: CATCHER DEFENSIVE COMMAND SCORECARD & WATCH VERSION SYNC MODELS
// =============================================================================

data class GameCatcherScorecardRow(
    val sideKey: String,
    val teamShort: String,
    val teamId: String?,
    val playerId: String,
    val number: String,
    val name: String,
    val inningsCaught: Int,
    val sbAllowed: Int,
    val csRecorded: Int,
    val csPctText: String,
    val passedBalls: Int,
    val wildPitchesHandled: Int,
    val shadowCalledStrikes: Int,
    val shadowOpportunities: Int,
    val framingPctText: String,
    val batteryPartners: List<String>,
    val bestPopTimeSec: Double = 0.0,
)

// =============================================================================
// v14.0.0: REAL-STATS LINEUP OPTIMIZER, CAREER H2H, CAGE BP LOGGER,
//          WIN-PROBABILITY GRAPH & FAMILY BALLPARK PASSPORT MODELS
// =============================================================================

data class OptimizedSlotExplanation(
    val slotNumber: Int,
    val player: PlayerModel,
    val roleTitle: String,
    val statBadge: String,
    val reason: String,
)

data class LineupOptimizationReport(
    val teamName: String,
    val hasRealStats: Boolean,
    val gamesSampled: Int,
    val totalTeamPa: Int,
    val slots: List<OptimizedSlotExplanation>,
)

data class BatterPitcherH2HSummary(
    val pa: Int,
    val ab: Int,
    val hits: Int,
    val xbh: Int,
    val hr: Int,
    val bb: Int,
    val k: Int,
    val lastResult: String,
    val badgeText: String,
)

data class CageHittingSessionLog(
    val id: String,
    val date: String,
    val teamId: String,
    val teamShort: String,
    val batterId: String,
    val batterNumber: String,
    val batterName: String,
    val totalSwings: Int,
    val lineDrivesBarrels: Int,
    val hardGrounders: Int,
    val popUpsRollOvers: Int,
    val whiffs: Int,
    val peakExitMph: Int = 0,
    val drillMode: String = "Cage BP",
    val notes: String = "",
    // v27.2.0 Phase II Wave 2: 9-Zone Tee & Front-Toss Cage Target Scoring
    val targetZone: Int = 0, // 0 = Mixed/All, 1..9 = Specific Strike-Zone Cell
    val zoneSwings: Map<Int, Int> = emptyMap(),
    val zoneBarrels: Map<Int, Int> = emptyMap(),
) {
    val lineDrivePct: Int
        get() = if (totalSwings > 0) (lineDrivesBarrels * 100) / totalSwings else 0

    val hardContactPct: Int
        get() = if (totalSwings > 0) ((lineDrivesBarrels + hardGrounders) * 100) / totalSwings else 0

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("date", date)
        put("teamId", teamId)
        put("teamShort", teamShort)
        put("batterId", batterId)
        put("batterNumber", batterNumber)
        put("batterName", batterName)
        put("totalSwings", totalSwings)
        put("lineDrivesBarrels", lineDrivesBarrels)
        put("hardGrounders", hardGrounders)
        put("popUpsRollOvers", popUpsRollOvers)
        put("whiffs", whiffs)
        put("peakExitMph", peakExitMph)
        put("drillMode", drillMode)
        put("notes", notes)
        if (targetZone in 1..9) put("targetZone", targetZone)
        if (zoneSwings.isNotEmpty()) {
            put("zoneSwings", JSONObject().apply { zoneSwings.forEach { (z, cnt) -> if (cnt > 0) put(z.toString(), cnt) } })
        }
        if (zoneBarrels.isNotEmpty()) {
            put("zoneBarrels", JSONObject().apply { zoneBarrels.forEach { (z, cnt) -> if (cnt > 0) put(z.toString(), cnt) } })
        }
    }

    companion object {
        fun fromJson(o: JSONObject): CageHittingSessionLog {
            fun parseZoneMap(obj: JSONObject?): Map<Int, Int> {
                if (obj == null) return emptyMap()
                val out = linkedMapOf<Int, Int>()
                obj.keys().forEach { k ->
                    val z = k.toIntOrNull()
                    val v = obj.optInt(k, 0)
                    if (z != null && z in 1..9 && v > 0) out[z] = v
                }
                return out
            }
            return CageHittingSessionLog(
                id = o.optString("id", "cage_${System.nanoTime()}"),
                date = o.optString("date", ""),
                teamId = o.optString("teamId", ""),
                teamShort = o.optString("teamShort", ""),
                batterId = o.optString("batterId", ""),
                batterNumber = o.optString("batterNumber", ""),
                batterName = o.optString("batterName", "Hitter"),
                totalSwings = o.optInt("totalSwings", 0),
                lineDrivesBarrels = o.optInt("lineDrivesBarrels", 0),
                hardGrounders = o.optInt("hardGrounders", 0),
                popUpsRollOvers = o.optInt("popUpsRollOvers", 0),
                whiffs = o.optInt("whiffs", 0),
                peakExitMph = o.optInt("peakExitMph", 0),
                drillMode = o.optString("drillMode", "Cage BP"),
                notes = o.optString("notes", ""),
                targetZone = o.optInt("targetZone", 0),
                zoneSwings = parseZoneMap(o.optJSONObject("zoneSwings")),
                zoneBarrels = parseZoneMap(o.optJSONObject("zoneBarrels")),
            )
        }
    }
}

data class WinProbPoint(
    val stepIndex: Int,
    val inningLabel: String,
    val playSummary: String,
    val homeWinProbPct: Int,
    val swingDeltaPct: Int,
)

data class WinProbGameGraph(
    val awayShort: String,
    val homeShort: String,
    val points: List<WinProbPoint>,
    val biggestSwing: WinProbPoint?,
)

data class BallparkPassportVisit(
    val venueId: String,
    val levelBadge: String, // "MLB" | "AAA" | "AA" | "A+" | "YOUTH"
    val clubName: String,
    val ballparkName: String,
    val cityState: String,
    val visitedDate: String,
    val matchupAndScore: String = "",
    val memoryNotes: String = "",
    val photoUris: List<String> = emptyList(),
    // v27.3.0 Phase II Wave 3: Optional Linked Offline-Pinned Official Pro Box Score gamePk
    val pinnedGamePk: Long = 0L,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("venueId", venueId)
        put("levelBadge", levelBadge)
        put("clubName", clubName)
        put("ballparkName", ballparkName)
        put("cityState", cityState)
        put("visitedDate", visitedDate)
        put("matchupAndScore", matchupAndScore)
        put("memoryNotes", memoryNotes)
        put("photoUris", JSONArray().apply { photoUris.forEach { put(it) } })
        if (pinnedGamePk > 0L) put("pinnedGamePk", pinnedGamePk)
    }

    companion object {
        fun fromJson(o: JSONObject): BallparkPassportVisit {
            val pArr = o.optJSONArray("photoUris") ?: JSONArray()
            val photos = (0 until pArr.length())
                .mapNotNull { pArr.optString(it, "").takeIf { s -> s.isNotBlank() } }
            return BallparkPassportVisit(
                venueId = o.optString("venueId", "pk_${System.nanoTime()}"),
                levelBadge = o.optString("levelBadge", "MLB"),
                clubName = o.optString("clubName", ""),
                ballparkName = o.optString("ballparkName", "Ballpark"),
                cityState = o.optString("cityState", ""),
                visitedDate = o.optString("visitedDate", ""),
                matchupAndScore = o.optString("matchupAndScore", ""),
                memoryNotes = o.optString("memoryNotes", ""),
                photoUris = photos,
                pinnedGamePk = o.optLong("pinnedGamePk", 0L),
            )
        }
    }
}

// =============================================================================
// v16.0.0: MULTI-SEASON CAREER PROGRESSION & PLATOON SPLITS,
//          OFFLINE TRYOUT & SNAKE-DRAFT BALANCER, AND TEAM EXPENSE LEDGER
// =============================================================================

data class PlayerSplitLine(
    val label: String,
    val gp: Int = 0,
    val pa: Int = 0,
    val ab: Int = 0,
    val hits: Int = 0,
    val xbh: Int = 0,
    val hr: Int = 0,
    val rbi: Int = 0,
    val bb: Int = 0,
    val k: Int = 0,
    val sb: Int = 0,
    val avg: String = "—",
    val obp: String = "—",
    val slg: String = "—",
    val ops: String = "—",
)

data class PlayerProgressionAndSplits(
    val vsRhp: PlayerSplitLine,
    val vsLhp: PlayerSplitLine,
    val homeSplit: PlayerSplitLine,
    val awaySplit: PlayerSplitLine,
    val last5GamesSplit: PlayerSplitLine,
    val seasonProgression: List<PlayerSplitLine>,
)

data class TryoutCandidateEntry(
    val id: String,
    val bibNumber: String,
    val name: String,
    val age: Int = 11,
    val bats: String = "R",
    val throwsHand: String = "R",
    val primaryPos: String = "UTIL",
    val secondaryPos: String = "",
    val homeToFirstSec: Double = 0.0,
    val sixtyYdSec: Double = 0.0,
    val popTimeSec: Double = 0.0,
    val armVeloMph: Int = 0,
    val fieldingClean: Int = 0,
    val fieldingTotal: Int = 0,
    val hittingBarrels: Int = 0,
    val hittingSwings: Int = 0,
    val pitcherReady: Boolean = false,
    val catcherReady: Boolean = false,
    val notes: String = "",
    val evalDate: String = "",
) {
    val fieldingPctText: String
        get() = if (fieldingTotal > 0) "${(fieldingClean * 100) / fieldingTotal}% ($fieldingClean/$fieldingTotal)" else "—"

    val hittingPctText: String
        get() = if (hittingSwings > 0) "${(hittingBarrels * 100) / hittingSwings}% ($hittingBarrels/$hittingSwings)" else "—"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("bibNumber", bibNumber)
        put("name", name)
        put("age", age)
        put("bats", bats)
        put("throwsHand", throwsHand)
        put("primaryPos", primaryPos)
        put("secondaryPos", secondaryPos)
        put("homeToFirstSec", homeToFirstSec)
        put("sixtyYdSec", sixtyYdSec)
        put("popTimeSec", popTimeSec)
        put("armVeloMph", armVeloMph)
        put("fieldingClean", fieldingClean)
        put("fieldingTotal", fieldingTotal)
        put("hittingBarrels", hittingBarrels)
        put("hittingSwings", hittingSwings)
        put("pitcherReady", pitcherReady)
        put("catcherReady", catcherReady)
        put("notes", notes)
        put("evalDate", evalDate)
    }

    companion object {
        fun fromJson(o: JSONObject) = TryoutCandidateEntry(
            id = o.optString("id", "try_${System.nanoTime()}"),
            bibNumber = o.optString("bibNumber", "1"),
            name = o.optString("name", "Player"),
            age = o.optInt("age", 11),
            bats = o.optString("bats", "R"),
            throwsHand = o.optString("throwsHand", "R"),
            primaryPos = o.optString("primaryPos", "UTIL"),
            secondaryPos = o.optString("secondaryPos", ""),
            homeToFirstSec = o.optDouble("homeToFirstSec", 0.0),
            sixtyYdSec = o.optDouble("sixtyYdSec", 0.0),
            popTimeSec = o.optDouble("popTimeSec", 0.0),
            armVeloMph = o.optInt("armVeloMph", 0),
            fieldingClean = o.optInt("fieldingClean", 0),
            fieldingTotal = o.optInt("fieldingTotal", 0),
            hittingBarrels = o.optInt("hittingBarrels", 0),
            hittingSwings = o.optInt("hittingSwings", 0),
            pitcherReady = o.optBoolean("pitcherReady", false),
            catcherReady = o.optBoolean("catcherReady", false),
            notes = o.optString("notes", ""),
            evalDate = o.optString("evalDate", ""),
        )
    }
}

data class DraftedTeamBucket(
    val teamIndex: Int,
    val teamName: String,
    val colorHex: String,
    val players: List<TryoutCandidateEntry>,
    val avgCompositeScore: Double,
    val pitcherCount: Int,
    val catcherCount: Int,
)

data class TeamExpenseEntry(
    val id: String,
    val date: String,
    val teamId: String = "",
    val teamShort: String = "",
    val category: String, // "Umpire Fee" | "Tournament Entry" | "Game Balls & Gear" | "Cage / Field Rental" | "Team Travel / Other"
    val description: String,
    val amountCents: Long,
    val paidBy: String = "Team Fund",
    val reimbursed: Boolean = false,
    val linkedGameId: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("date", date)
        put("teamId", teamId)
        put("teamShort", teamShort)
        put("category", category)
        put("description", description)
        put("amountCents", amountCents)
        put("paidBy", paidBy)
        put("reimbursed", reimbursed)
        put("linkedGameId", linkedGameId)
    }

    companion object {
        fun fromJson(o: JSONObject) = TeamExpenseEntry(
            id = o.optString("id", "exp_${System.nanoTime()}"),
            date = o.optString("date", ""),
            teamId = o.optString("teamId", ""),
            teamShort = o.optString("teamShort", ""),
            category = o.optString("category", "Umpire Fee"),
            description = o.optString("description", ""),
            amountCents = o.optLong("amountCents", 0L),
            paidBy = o.optString("paidBy", "Team Fund"),
            reimbursed = o.optBoolean("reimbursed", false),
            linkedGameId = o.optString("linkedGameId", ""),
        )
    }
}

data class TeamExpenseSummary(
    val totalCents: Long,
    val umpireCents: Long,
    val tournamentCents: Long,
    val gearAndBallsCents: Long,
    val cageAndFieldCents: Long,
    val otherCents: Long,
    val unreimbursedCents: Long,
    val costPerScoredGameCents: Long,
)

// =============================================================================
// v16.1.0: DEDICATED ORGANIZATION SECTION GROUPING (ZERO FLAT-LIST CLUTTER)
// =============================================================================

data class TeamOrganizationSection(
    val orgKey: String,
    val orgTitle: String,
    val shortBadge: String,
    val colorHex: String,
    val isProOrg: Boolean,
    val isStarred: Boolean,
    val teams: List<TeamModel>,
)

// =============================================================================
// v17.0.0: AUTOMATIC INDIVIDUAL DEFENSIVE STATS (PO, A, E, DP, FPCT),
//          NUMBERED PITCH-BY-PITCH AT-BAT SEQUENCE REPLAY, AND
//          YOUTH / SCOUTING SPORTS & ATHLETICS SKILL PROGRESS LOG
// =============================================================================

data class FielderDefensiveRow(
    val playerId: String,
    val number: String,
    val name: String,
    val primaryPos: String,
    val po: Int,
    val assists: Int,
    val errors: Int,
    val doublePlays: Int,
    val totalChances: Int,
    val fpct: String,
)

data class AtBatPitchStep(
    val pitchNum: Int,
    val countBefore: String,
    val callLabel: String,
    val pitchType: String,
    val velocityMph: Int,
    val pitchZone: Int, // 1..9 in-zone, 10..13 chase, 0 unset
    val outcomeColorType: String, // "ball" | "strike" | "foul" | "hit" | "out"
)

data class CompletedAtBatSequence(
    val playEvIndex: Int,
    val inningHalfLabel: String,
    val awayShort: String,
    val homeShort: String,
    val batterNumber: String,
    val batterName: String,
    val batterHand: String,
    val pitcherNumber: String,
    val pitcherName: String,
    val pitcherHand: String,
    val resultCode: String,
    val resultNotation: String,
    val resultSummary: String,
    val steps: List<AtBatPitchStep>,
)

data class YouthSkillProgressEntry(
    val id: String,
    val athleteName: String,
    val skillCategory: String, // "Sprint (60-Yd / H-1B)" | "Throwing Accuracy" | "Fielding Clean Reps" | "Conditioning / Push-Ups"
    val baselineDate: String,
    val baselineValue: String,
    val latestDate: String,
    val latestValue: String,
    val goalNote: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("athleteName", athleteName)
        put("skillCategory", skillCategory)
        put("baselineDate", baselineDate)
        put("baselineValue", baselineValue)
        put("latestDate", latestDate)
        put("latestValue", latestValue)
        put("goalNote", goalNote)
    }

    companion object {
        fun fromJson(o: JSONObject) = YouthSkillProgressEntry(
            id = o.optString("id", "sk_${System.nanoTime()}"),
            athleteName = o.optString("athleteName", "Athlete"),
            skillCategory = o.optString("skillCategory", "Sprint (60-Yd / H-1B)"),
            baselineDate = o.optString("baselineDate", ""),
            baselineValue = o.optString("baselineValue", ""),
            latestDate = o.optString("latestDate", ""),
            latestValue = o.optString("latestValue", ""),
            goalNote = o.optString("goalNote", ""),
        )
    }
}

// =============================================================================
// v18.0.0 (WAVE 1): TIME-LIMIT & MERCY LIVE ALERTS, PLATE UMPIRE STRIKE-ZONE
//                   CONSISTENCY REPORT, & SUSPENDED-GAME BOOKMARK SNAPSHOT
// =============================================================================

data class TimeLimitAndMercyStatus(
    val hasActiveTimeAlert: Boolean = false,
    val timeBadgeText: String = "",
    val isNoNewInningReached: Boolean = false,
    val isDropDeadReached: Boolean = false,
    val elapsedMin: Int = 0,
    val remainingNoNewInningMin: Int? = null,
    val hasMercyWatch: Boolean = false,
    val mercyHeadline: String = "",
    val runsNeededToExtend: Int = 0,
    val runsNeededForWalkOffMercy: Int = 0,
) {
    val hasAnyBanner: Boolean
        get() = hasActiveTimeAlert || hasMercyWatch
}

data class UmpireZoneCellStat(
    val zoneId: Int, // 1..9 rulebook box, 10=High, 11=Low, 12=Inside, 13=Outside
    val zoneLabel: String,
    val isRulebookStrikeZone: Boolean,
    val calledStrikes: Int,
    val calledBalls: Int,
) {
    val totalCalled: Int get() = calledStrikes + calledBalls
    val calledStrikePctText: String
        get() = if (totalCalled > 0) "${(calledStrikes * 100) / totalCalled}%" else "—"
}

data class UmpireZoneConsistencyReport(
    val totalChartedCalledPitches: Int,
    val inZoneCalledStrikes: Int,
    val inZoneCalledBalls: Int,
    val inZoneAccuracyPctText: String,
    val shadowExpandedStrikes: Int,
    val shadowCalledBalls: Int,
    val shadowDisciplinePctText: String,
    val awayExpandedStrikesAgainst: Int,
    val homeExpandedStrikesAgainst: Int,
    val absChallengesTotal: Int,
    val absOverturns: Int,
    val headlineTendency: String,
    val zoneCells: List<UmpireZoneCellStat>,
)

data class SuspendedGameBookmark(
    val gameId: String,
    val capturedAtLabel: String,
    val dateIso: String,
    val location: String,
    val awayName: String,
    val homeName: String,
    val awayRuns: Int,
    val homeRuns: Int,
    val inningHalfLabel: String,
    val countAndOutsLabel: String,
    val runnersSummary: String,
    val currentBatterLabel: String,
    val nextDueAwayLabel: String,
    val nextDueHomeLabel: String,
    val pitchingLedgerLines: List<String>,
    val elapsedClockLabel: String,
    val shareableOfficialText: String,
)

// =============================================================================
// v19.0.0 (WAVE 2): REMATCH SCOUTING CARD, OBR 6.03(b) & RE-ENTRY GUARDRAILS,
//                   COURTESY RUNNER TRACKER, & DEFENSIVE SHIFT / DEPTH CARD
// =============================================================================

data class OpponentBatterRematchRow(
    val playerId: String,
    val number: String,
    val name: String,
    val bats: String,
    val primaryPos: String,
    val pa: Int,
    val ab: Int,
    val hits: Int,
    val avgText: String,
    val pullPct: Int,
    val centerPct: Int,
    val oppoPct: Int,
    val sprayDirectionLabel: String,
    val firstPitchSwingPctText: String,
    val twoStrikeWhiffPctText: String,
    val stealGreenLightText: String,
    val dugoutPlanNote: String,
)

data class OpponentRematchScoutingCard(
    val teamId: String,
    val teamName: String,
    val shortName: String,
    val colorHex: String,
    val priorGamesAnalysed: Int,
    val totalTrackedPa: Int,
    val rows: List<OpponentBatterRematchRow>,
)

data class LineupSubLegalityCheck(
    val isAllowed: Boolean,
    val hasRulebookWarning: Boolean,
    val badgeText: String,
    val warningExplanation: String,
)

data class BattingOutOfOrderResolution(
    val properSlotIdx: Int,
    val properBatterLabel: String,
    val improperSlotIdx: Int,
    val improperBatterLabel: String,
    val timing: String, // "DURING_AB" | "APPEALED_BEFORE_NEXT_PITCH" | "AFTER_NEXT_PITCH"
    val recordProperBatterOut: Boolean,
    val nextProperSlotIdx: Int,
    val nextProperBatterLabel: String,
    val rulingHeadline: String,
    val rulingExplanation: String,
)

data class RunnerReplacementCandidate(
    val player: LineupSlot,
    val crEligible: Boolean,
    val isRecommendedCr: Boolean,
    val crBadgeText: String,
    val prEligible: Boolean,
)

data class RunnerReplacementGuidance(
    val runnerOnBase: LineupSlot?,
    val runnerDefensiveRole: String, // "P" | "C" | ""
    val isBatteryCourtesyEligible: Boolean,
    val ruleSummaryBanner: String,
    val candidates: List<RunnerReplacementCandidate>,
)

data class DefensivePositioningCard(
    val batterLabel: String,
    val batterHand: String,
    val situationLabel: String,
    val infieldAlignment: String,
    val outfieldAlignment: String,
    val coachingRationale: String,
    val hasRealSprayHistory: Boolean,
    val spraySummaryText: String,
    val defenderNormalizedCoords: Map<String, Pair<Float, Float>>,
    val historicalSprayPoints: List<SprayPoint>,
)

// =============================================================================
// v21.0.0 (WAVE 4): HIGHLIGHT BOOKMARKS & BURNED-IN SCOREBUG MP4 CLIPS,
//                   FINAL SCORE & TOP PERFORMERS POSTER, PRINTABLE TRADING CARDS,
//                   SPOKEN RADIO BOX-SCORE RECAP, & LOCAL PHOTO SCRAPBOOK
// =============================================================================

data class HighlightBookmarkEntry(
    val id: String,
    val gameId: String,
    val videoUri: String,
    val startMs: Long,
    val endMs: Long,
    val label: String,
    val awayShort: String,
    val awayColorHex: String,
    val awayRuns: Int,
    val homeShort: String,
    val homeColorHex: String,
    val homeRuns: Int,
    val inningLabel: String,
    val countOutsLabel: String,
    val b1: Boolean,
    val b2: Boolean,
    val b3: Boolean,
    val batterPitcherTicker: String,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("gameId", gameId)
        put("videoUri", videoUri)
        put("startMs", startMs)
        put("endMs", endMs)
        put("label", label)
        put("awayShort", awayShort)
        put("awayColorHex", awayColorHex)
        put("awayRuns", awayRuns)
        put("homeShort", homeShort)
        put("homeColorHex", homeColorHex)
        put("homeRuns", homeRuns)
        put("inningLabel", inningLabel)
        put("countOutsLabel", countOutsLabel)
        put("b1", b1)
        put("b2", b2)
        put("b3", b3)
        put("batterPitcherTicker", batterPitcherTicker)
        put("createdAtEpochMs", createdAtEpochMs)
    }

    companion object {
        fun fromJson(o: JSONObject) = HighlightBookmarkEntry(
            id = o.optString("id", "hl_${System.nanoTime()}"),
            gameId = o.optString("gameId", ""),
            videoUri = o.optString("videoUri", ""),
            startMs = o.optLong("startMs", 0L),
            endMs = o.optLong("endMs", 12_000L),
            label = o.optString("label", "Bookmarked Highlight"),
            awayShort = o.optString("awayShort", "AWY"),
            awayColorHex = o.optString("awayColorHex", "#1E3A8A"),
            awayRuns = o.optInt("awayRuns", 0),
            homeShort = o.optString("homeShort", "HOM"),
            homeColorHex = o.optString("homeColorHex", "#183829"),
            homeRuns = o.optInt("homeRuns", 0),
            inningLabel = o.optString("inningLabel", "▲ 1"),
            countOutsLabel = o.optString("countOutsLabel", "0-0 • 0 OUT"),
            b1 = o.optBoolean("b1", false),
            b2 = o.optBoolean("b2", false),
            b3 = o.optBoolean("b3", false),
            batterPitcherTicker = o.optString("batterPitcherTicker", ""),
            createdAtEpochMs = o.optLong("createdAtEpochMs", 0L),
        )
    }
}

data class FinalScorePerformerRow(
    val playerId: String,
    val number: String,
    val name: String,
    val teamShort: String,
    val colorHex: String,
    val photoUri: String,
    val roleBadge: String,
    val statLine: String,
    val impactScore: Int,
)

data class FinalScorePosterSummary(
    val statusBanner: String,
    val dateAndVenue: String,
    val awayName: String,
    val awayShort: String,
    val awayColorHex: String,
    val awayRuns: Int,
    val awayHits: Int,
    val awayErrors: Int,
    val homeName: String,
    val homeShort: String,
    val homeColorHex: String,
    val homeRuns: Int,
    val homeHits: Int,
    val homeErrors: Int,
    val inningNumbers: List<Int>,
    val awayInningRuns: List<String>,
    val homeInningRuns: List<String>,
    val pitchingDecisionLine: String,
    val topPerformers: List<FinalScorePerformerRow>,
)

data class TradingCardData(
    val playerId: String,
    val number: String,
    val name: String,
    val teamName: String,
    val teamShort: String,
    val divisionLabel: String,
    val colorHex: String,
    val posBadge: String,
    val batsThrows: String,
    val ageLabel: String,
    val photoUri: String,
    val gpText: String,
    val avgText: String,
    val obpText: String,
    val slgText: String,
    val opsText: String,
    val hitsText: String,
    val hrText: String,
    val rbiText: String,
    val sbText: String,
    val fpctText: String,
    val ipText: String,
    val eraText: String,
    val pitchKText: String,
    val characterMotto: String,
    val sprayPoints: List<SprayPoint>,
)

data class SpokenRadioRecap(
    val headline: String,
    val estimatedDurationSec: Int,
    val segments: List<String>,
    val fullScript: String,
)

data class GamedayScrapbookPhoto(
    val id: String,
    val gameId: String,
    val photoUri: String,
    val caption: String = "",
    val addedAtEpochMs: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("gameId", gameId)
        put("photoUri", photoUri)
        put("caption", caption)
        put("addedAtEpochMs", addedAtEpochMs)
    }

    companion object {
        fun fromJson(o: JSONObject) = GamedayScrapbookPhoto(
            id = o.optString("id", "scrap_${System.nanoTime()}"),
            gameId = o.optString("gameId", ""),
            photoUri = o.optString("photoUri", ""),
            caption = o.optString("caption", ""),
            addedAtEpochMs = o.optLong("addedAtEpochMs", 0L),
        )
    }
}

// =============================================================================
// v23.0.0 WAVE 6: PITCHING LAB, TUNNEL MATRIX, BULLPEN COMMAND & MULTI-TEAM ARM LOAD
// =============================================================================

data class PitchTunnelPairRow(
    val sequenceLabel: String, // e.g. "4SFB → CH"
    val firstPitchType: String,
    val secondPitchType: String,
    val sampleCount: Int,
    val whiffs: Int,
    val cswCount: Int,
    val bipCount: Int,
    val weakOrOutBipCount: Int,
    val whiffPctText: String,
    val cswPctText: String,
    val weakOutPctText: String,
)

data class BullpenCommandSummary(
    val sessionsCount: Int,
    val totalPitches: Int,
    val targetAttempts: Int,
    val targetHits: Int,
    val commandAccuracyPctText: String, // "—" when 0 target attempts
    val latestSpotNote: String,
)

data class CombinedArmLoadRow(
    val athleteKey: String,
    val athleteName: String,
    val age: Int,
    val primaryPhotoUri: String = "",
    val primaryNumber: String = "",
    val primaryColorHex: String = "#183829",
    val linkedClubNames: List<String>,
    val linkedClubShorts: List<String>,
    val linkedPlayerIds: Set<String>,
    val isMultiTeamLinked: Boolean,
    val gamePitches7d: Int,
    val bullpenPitches7d: Int,
    val combinedPitches7d: Int,
    val sevenDayCap: Int,
    val latestGameDate: String,
    val latestGamePitches: Int,
    val requiredRestDays: Int,
    val eligibleReturnDate: String,
    val isEligibleToday: Boolean,
    val alertLevel: String, // "ok" | "warn" | "danger"
    val statusHeadline: String,
    val clubBreakdownText: String,
)

// =============================================================================
// v24.0.0 WAVE 7: 10-SLOT FASTPITCH DP / FLEX LINKAGE & COMPRESSION STATUS
// =============================================================================

data class DpFlexLinkageStatus(
    val isDpFlexGame: Boolean,
    val activeCountBadge: String, // "10 ACTIVE (DP + FLEX)" | "9 COMPRESSED (FLEX BATS FOR DP)" | "9 COMPRESSED (DP DEFENDS FOR FLEX)"
    val isCompressedToNine: Boolean,
    val compressionMode: String, // "FULL_10" | "FLEX_BATS_FOR_DP" | "DP_DEFENDS_FOR_FLEX" | "DP_ON_DEFENSE_10"
    val dpSlotIdx: Int,
    val flexSlotIdx: Int,
    val originalDp: LineupSlot?,
    val originalFlex: LineupSlot?,
    val activeDpSlotPlayer: LineupSlot?,
    val flexDefensivePos: String,
    val canFlexBatForDp: Boolean,
    val canDpDefendForFlex: Boolean,
    val canRestoreTenSlot: Boolean,
    val ruleSummaryNote: String,
)

// =============================================================================
// v25.0.0 WAVE 8: LEAGUE STANDINGS LEDGER, PA CUE CARDS, UMPIRE PROTEST & AUDIT
// =============================================================================

data class LocalDivisionGameResult(
    val id: String,
    val divisionName: String,
    val date: String,
    val awayTeamName: String,
    val awayRuns: Int,
    val homeTeamName: String,
    val homeRuns: Int,
    val notes: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("divisionName", divisionName)
        put("date", date)
        put("awayTeamName", awayTeamName)
        put("awayRuns", awayRuns)
        put("homeTeamName", homeTeamName)
        put("homeRuns", homeRuns)
        if (notes.isNotEmpty()) put("notes", notes)
    }

    companion object {
        fun fromJson(o: JSONObject) = LocalDivisionGameResult(
            id = o.optString("id", "div_${System.nanoTime()}"),
            divisionName = o.optString("divisionName", ""),
            date = o.optString("date", ""),
            awayTeamName = o.optString("awayTeamName", ""),
            awayRuns = o.optInt("awayRuns", 0),
            homeTeamName = o.optString("homeTeamName", ""),
            homeRuns = o.optInt("homeRuns", 0),
            notes = o.optString("notes", ""),
        )
    }
}

data class DivisionStandingLedgerRow(
    val rank: Int,
    val teamName: String,
    val shortName: String,
    val colorHex: String,
    val wins: Int,
    val losses: Int,
    val ties: Int,
    val gamesPlayed: Int,
    val winPctVal: Double,
    val winPctText: String, // ".750" or "—"
    val gamesBackText: String, // "—", "1.0", "1.5"
    val runsScored: Int,
    val runsAllowed: Int,
    val runDiff: Int,
    val h2hSummaryText: String,
)

data class PressBoxPaCueCard(
    val id: String,
    val category: String,
    val title: String,
    val spokenScript: String,
)

data class ScorebookInningAuditRow(
    val inning: Int,
    val half: String, // "top" | "bottom"
    val halfLabel: String, // "▲ Top 1" | "▼ Bot 1"
    val teamShort: String,
    val runs: Int,
    val hits: Int,
    val outsRecorded: Int,
    val leftOnBase: Int,
    val lastOutSummary: String,
)

data class ScorebookSideProof(
    val teamName: String,
    val teamShort: String,
    val plateAppearances: Int,
    val runsScored: Int,
    val outsRecorded: Int,
    val totalLeftOnBase: Int,
    val activeOnBase: Int,
    val expectedPaSum: Int,
    val isBalanced: Boolean,
    val properNextSlotNumber: Int,
    val properNextBatterLabel: String,
    val proofEquationText: String,
)

data class ScorebookAuditReport(
    val awayProof: ScorebookSideProof,
    val homeProof: ScorebookSideProof,
    val inningRows: List<ScorebookInningAuditRow>,
    val protestMarkers: List<String>,
    val shareableSummaryText: String,
)

// =============================================================================
// v26.0.0 WAVE 9: MERIT BADGE WORKBOOK, VOLUNTEER DUTY ROSTER & GEAR INVENTORY
// =============================================================================

data class MeritBadgeRequirementDef(
    val id: String,
    val code: String,
    val title: String,
    val detail: String,
)

data class MeritBadgeWorkbookRecord(
    val id: String,
    val scoutName: String,
    val unitLabel: String = "Frontier District",
    val badgeType: String = "SPORTS", // "SPORTS" | "ATHLETICS"
    val completedReqIds: Set<String> = emptySet(),
    val counselorName: String = "Chad Geist",
    val counselorNotes: String = "",
    val updatedDate: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("scoutName", scoutName)
        put("unitLabel", unitLabel)
        put("badgeType", badgeType)
        put("completedReqIds", JSONArray().apply { completedReqIds.forEach { put(it) } })
        put("counselorName", counselorName)
        if (counselorNotes.isNotEmpty()) put("counselorNotes", counselorNotes)
        if (updatedDate.isNotEmpty()) put("updatedDate", updatedDate)
    }

    companion object {
        fun fromJson(o: JSONObject): MeritBadgeWorkbookRecord {
            val arr = o.optJSONArray("completedReqIds") ?: JSONArray()
            val reqs = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
            return MeritBadgeWorkbookRecord(
                id = o.optString("id", "mb_${System.nanoTime()}"),
                scoutName = o.optString("scoutName", ""),
                unitLabel = o.optString("unitLabel", "Frontier District"),
                badgeType = o.optString("badgeType", "SPORTS"),
                completedReqIds = reqs,
                counselorName = o.optString("counselorName", "Chad Geist"),
                counselorNotes = o.optString("counselorNotes", ""),
                updatedDate = o.optString("updatedDate", ""),
            )
        }
    }
}

data class GamedayVolunteerRoster(
    val id: String,
    val teamId: String = "",
    val teamName: String,
    val gameDate: String,
    val opponentAndVenue: String,
    val assignments: Map<String, String> = emptyMap(), // role -> volunteer name
    val notes: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("teamId", teamId)
        put("teamName", teamName)
        put("gameDate", gameDate)
        put("opponentAndVenue", opponentAndVenue)
        put("assignments", JSONObject().apply { assignments.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) } })
        if (notes.isNotEmpty()) put("notes", notes)
    }

    companion object {
        val STANDARD_ROLES = listOf(
            "Official Pitch Counter",
            "Diamond App / Scorebook",
            "Press-Box Scoreboard / PA",
            "1B Base Coach",
            "3B Base Coach",
            "Dugout Safety & Bat Rack",
            "Cooler & Hydration",
        )

        fun fromJson(o: JSONObject): GamedayVolunteerRoster {
            val aObj = o.optJSONObject("assignments")
            val map = linkedMapOf<String, String>()
            aObj?.keys()?.forEach { k ->
                val v = aObj.optString(k, "").trim()
                if (v.isNotBlank()) map[k] = v
            }
            return GamedayVolunteerRoster(
                id = o.optString("id", "vol_${System.nanoTime()}"),
                teamId = o.optString("teamId", ""),
                teamName = o.optString("teamName", ""),
                gameDate = o.optString("gameDate", ""),
                opponentAndVenue = o.optString("opponentAndVenue", ""),
                assignments = map,
                notes = o.optString("notes", ""),
            )
        }
    }
}

data class EquipmentCheckoutItem(
    val id: String,
    val teamId: String = "",
    val teamShort: String = "",
    val category: String, // "Jersey / Uniform", "Batting Helmet", "Catcher's Gear", "Team Bat / Bag"
    val itemLabel: String,
    val numberOrSize: String = "",
    val assignedToName: String,
    val checkedOutDate: String,
    val returnedDate: String = "",
    val conditionNote: String = "",
) {
    val isReturned: Boolean
        get() = returnedDate.isNotBlank()

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("teamId", teamId)
        put("teamShort", teamShort)
        put("category", category)
        put("itemLabel", itemLabel)
        if (numberOrSize.isNotEmpty()) put("numberOrSize", numberOrSize)
        put("assignedToName", assignedToName)
        put("checkedOutDate", checkedOutDate)
        if (returnedDate.isNotEmpty()) put("returnedDate", returnedDate)
        if (conditionNote.isNotEmpty()) put("conditionNote", conditionNote)
    }

    companion object {
        fun fromJson(o: JSONObject) = EquipmentCheckoutItem(
            id = o.optString("id", "eq_${System.nanoTime()}"),
            teamId = o.optString("teamId", ""),
            teamShort = o.optString("teamShort", ""),
            category = o.optString("category", "Jersey / Uniform"),
            itemLabel = o.optString("itemLabel", ""),
            numberOrSize = o.optString("numberOrSize", ""),
            assignedToName = o.optString("assignedToName", ""),
            checkedOutDate = o.optString("checkedOutDate", ""),
            returnedDate = o.optString("returnedDate", ""),
            conditionNote = o.optString("conditionNote", ""),
        )
    }
}

data class EquipmentInventorySummary(
    val totalItems: Int,
    val checkedOutActiveCount: Int,
    val returnedCount: Int,
)

// =============================================================================
// v27.0.0 WAVE 10: MULTI-YEAR FAMILY & CLUB TROPHY ROOM / MILESTONE VAULT
//                  & HISTORICAL MLB CLASSIC GAME INTERACTIVE REPLAYER MODELS
// =============================================================================

data class CareerMilestonePlaque(
    val id: String,
    val category: String, // "SCORER" | "CLUB" | "HITTING" | "PITCHING" | "SPEED_DEFENSE"
    val milestoneNumber: Int,
    val title: String,
    val holderName: String,
    val holderPlayerIds: Set<String> = emptySet(),
    val teamName: String = "",
    val teamColorHex: String = "#183829",
    val achievedDate: String,
    val gameId: String,
    val seasonTag: String = "",
    val matchupSummary: String,
    val detailNote: String,
)

data class TrophyVaultSummary(
    val totalScoredGames: Int,
    val seasonsCovered: List<String>,
    val totalCareerHitsLogged: Int,
    val totalCareerStrikeoutsLogged: Int,
    val plaques: List<CareerMilestonePlaque>,
)

data class ClassicMlbReplayStep(
    val stepNum: Int,
    val inning: Int,
    val half: String, // "top" | "bottom"
    val awayRuns: Int,
    val awayHits: Int,
    val awayErrors: Int,
    val homeRuns: Int,
    val homeHits: Int,
    val homeErrors: Int,
    val outsAfter: Int,
    val b1: Boolean,
    val b2: Boolean,
    val b3: Boolean,
    val batterName: String,
    val pitcherName: String,
    val playCode: String,
    val sprayX: Float,
    val sprayY: Float,
    val headlineCall: String,
    val playDescription: String,
)

data class ClassicMlbReplayGame(
    val id: String,
    val dateIso: String,
    val badge: String,
    val title: String,
    val venue: String,
    val awayAbbr: String,
    val awayName: String,
    val awayColorHex: String,
    val homeAbbr: String,
    val homeName: String,
    val homeColorHex: String,
    val steps: List<ClassicMlbReplayStep>,
)

// =============================================================================
// v27.1.0 PHASE II WAVE 1: DOUBLEHEADER GAME 2 INSTANT FLIP, RE24 RUN-EXPECTANCY,
//                         LL REG IV(i) MANDATORY-PLAY ALERT & SHIFT AUDIT MODELS
// =============================================================================

data class DoubleheaderArmCarryoverRow(
    val sideLabel: String,
    val playerId: String,
    val number: String,
    val name: String,
    val game1Pitches: Int,
    val restDaysRequired: Int,
    val eligibleForGame2Mound: Boolean,
    val statusNote: String,
)

data class DoubleheaderCarryoverSummary(
    val game1ScoreHeadline: String,
    val swappedHomeAway: Boolean,
    val rotatedContinuousOrder: Boolean,
    val awayNextStarterName: String,
    val homeNextStarterName: String,
    val armRows: List<DoubleheaderArmCarryoverRow>,
)

data class Re24TacticRow(
    val tacticCode: String,
    val tacticTitle: String,
    val expectedRunsText: String,
    val scoreOnePlusPct: Int,
    val deltaRe24Text: String,
    val coachingNote: String,
    val isRecommendedForOneRun: Boolean,
    val isRecommendedForBigInning: Boolean,
)

data class Re24DecisionReport(
    val baseOutLabel: String,
    val baseRe24: Double,
    val baseScoreOnePlusPct: Int,
    val batterSummaryNote: String,
    val oneRunRecommendation: String,
    val bigInningRecommendation: String,
    val tactics: List<Re24TacticRow>,
)

data class MandatoryPlayPlayerRow(
    val sideKey: String,
    val teamShort: String,
    val playerId: String,
    val number: String,
    val name: String,
    val defensiveOutsPlayed: Int,
    val plateAppearances: Int,
    val defOutsNeeded: Int,
    val atBatsNeeded: Int,
) {
    val isCompliant: Boolean
        get() = defOutsNeeded <= 0 && atBatsNeeded <= 0
}

data class MandatoryPlayComplianceReport(
    val requiredDefOuts: Int,
    val requiredPa: Int,
    val isWarningWindowActive: Boolean,
    val awayPending: List<MandatoryPlayPlayerRow>,
    val homePending: List<MandatoryPlayPlayerRow>,
    val headlineBanner: String,
) {
    val hasPendingPlayers: Boolean
        get() = awayPending.isNotEmpty() || homePending.isNotEmpty()
}

data class DefensiveAlignmentEffectivenessRow(
    val alignmentCode: String,
    val alignmentLabel: String,
    val ballsInPlay: Int,
    val outsRecorded: Int,
    val hitsAllowed: Int,
    val outConversionPctText: String,
)

// =============================================================================
// v27.2.0 PHASE II WAVE 2: HITTER APPROACH LAB, GRANULAR QAB BREAKDOWN,
//                         COUNT-LEVERAGE SPLITS, TRAJECTORY & 9-ZONE DAMAGE GRID
// =============================================================================

data class GranularQabBreakdown(
    val totalPa: Int,
    val totalQab: Int,
    val qabPctText: String,
    val hardContactCount: Int,
    val sixPlusPitchBattles: Int,
    val runnerAdvancedOuts: Int,
    val walksAndHbp: Int,
    val twoOutRbiPlays: Int,
    val sacBuntsAndFlies: Int,
    val encouragingSummaryNote: String,
)

data class CountLeverageSplitRow(
    val bucketCode: String,
    val bucketLabel: String,
    val pa: Int,
    val ab: Int,
    val hits: Int,
    val xbh: Int,
    val bb: Int,
    val k: Int,
    val avgText: String,
    val obpText: String,
    val slgText: String,
    val kPctText: String,
)

data class BattedBallTrajectoryProfile(
    val ballsInPlay: Int,
    val groundBalls: Int,
    val lineDrives: Int,
    val flyBalls: Int,
    val popUps: Int,
    val gbPctText: String,
    val ldPctText: String,
    val fbPctText: String,
    val popUpPctText: String,
    val gbFbRatioText: String,
    val pullPctText: String,
    val centerPctText: String,
    val oppoPctText: String,
    val tendencyHeadline: String,
)

data class HitterApproachLabReport(
    val player: PlayerModel,
    val teamName: String,
    val teamShort: String,
    val colorHex: String,
    val qab: GranularQabBreakdown,
    val countSplits: List<CountLeverageSplitRow>,
    val trajectory: BattedBallTrajectoryProfile,
    val damageZoneGrid: SavantZoneHeatmap,
    val contactZoneGrid: SavantZoneHeatmap,
    val cageZoneGrid: SavantZoneHeatmap,
    val totalInZoneSwings: Int,
    val totalInZonePitches: Int,
    val inZoneSwingPctText: String,
    val totalChaseSwings: Int,
    val totalOutOfZonePitches: Int,
    val chasePctText: String,
    val encouragingFocusCues: List<String>,
)

// =============================================================================
// v27.3.0 PHASE II WAVE 3: KEYSTONE STATE PRO CENTRAL, BALLPARK OUTFIELD WALL
//                         DIMENSIONS & PARK FACTORS, AND PROSPECT WATCHLIST
// =============================================================================

data class BallparkWallDimensions(
    val venueId: String,
    val homeMlbId: Int,
    val ballparkName: String,
    val clubName: String,
    val cityState: String,
    val lfFt: Int,
    val lcfFt: Int,
    val cfFt: Int,
    val rcfFt: Int,
    val rfFt: Int,
    val lfWallHeightFt: Int,
    val cfWallHeightFt: Int,
    val rfWallHeightFt: Int,
    val roofType: String, // "Open Air" | "Retractable Roof" | "Fixed Dome"
    val parkFactorBasic: Int? = null, // Statcast 3-Yr Park Factor (100 = MLB Avg; null for MiLB/Historic -> "—")
    val parkFactorHr: Int? = null,
    val signatureWallNote: String = "",
) {
    val dimensionsStripText: String
        get() = "LF ${lfFt}' • LCF ${lcfFt}' • CF ${cfFt}' • RCF ${rcfFt}' • RF ${rfFt}'"

    val wallHeightsStripText: String
        get() = if (lfWallHeightFt == cfWallHeightFt && cfWallHeightFt == rfWallHeightFt) {
            "Wall Height: ${cfWallHeightFt}' uniform"
        } else {
            "Walls: LF ${lfWallHeightFt}' • CF ${cfWallHeightFt}' • RF ${rfWallHeightFt}'"
        }

    val parkFactorBadgeText: String
        get() = if (parkFactorBasic != null && parkFactorHr != null) {
            val slant = when {
                parkFactorBasic >= 103 -> "Hitter-Friendly"
                parkFactorBasic <= 97 -> "Pitcher-Friendly"
                else -> "Neutral"
            }
            "PF $parkFactorBasic • HR $parkFactorHr ($slant)"
        } else {
            "— (Official Dimensions Verified)"
        }
}

object BallparkDimensionsCatalog {

    val ALL_BALLPARK_DIMENSIONS: List<BallparkWallDimensions> = listOf(
        // Keystone State MLB Parks
        BallparkWallDimensions("mlb_phi", 143, "Citizens Bank Park", "Philadelphia Phillies", "Philadelphia, PA", 329, 374, 401, 369, 330, 10, 6, 13, "Open Air", 101, 114, "13-ft Out-of-Town Scoreboard RF Wall & angled Ashburn Alley power alleys"),
        BallparkWallDimensions("mlb_pit", 134, "PNC Park", "Pittsburgh Pirates", "Pittsburgh, PA", 325, 389, 399, 375, 320, 6, 10, 21, "Open Air", 99, 85, "21-ft Roberto Clemente Wall in RF & 410-ft North Side Notch in deep LCF"),
        // Remaining 28 MLB Parks
        BallparkWallDimensions("mlb_az", 109, "Chase Field", "Arizona Diamondbacks", "Phoenix, AZ", 330, 376, 407, 376, 335, 7, 25, 7, "Retractable Roof", 101, 88, "25-ft center-field batters-eye wall & deep 413-ft LCF/RCF corners"),
        BallparkWallDimensions("mlb_atl", 144, "Truist Park", "Atlanta Braves", "Atlanta, GA", 335, 385, 400, 375, 325, 6, 8, 16, "Open Air", 101, 106, "16-ft brick right-field wall"),
        BallparkWallDimensions("mlb_bal", 110, "Oriole Park at Camden Yards", "Baltimore Orioles", "Baltimore, MD", 333, 384, 400, 373, 318, 12, 7, 21, "Open Air", 99, 98, "21-ft Eutaw Street RF Scoreboard Wall & restructured LF wall"),
        BallparkWallDimensions("mlb_bos", 111, "Fenway Park", "Boston Red Sox", "Boston, MA", 310, 379, 390, 380, 302, 37, 17, 3, "Open Air", 104, 98, "37'2\" Green Monster in LF, 420-ft CF Triangle & 3-ft Pesky's Pole RF wall"),
        BallparkWallDimensions("mlb_chc", 112, "Wrigley Field", "Chicago Cubs", "Chicago, IL", 355, 368, 400, 368, 353, 15, 11, 15, "Open Air", 100, 99, "11.5–15-ft brick ivy walls & Lake Michigan wind-shift tunnel"),
        BallparkWallDimensions("mlb_cws", 145, "Rate Field", "Chicago White Sox", "Chicago, IL", 330, 375, 400, 375, 335, 8, 8, 8, "Open Air", 100, 107, "Symmetrical 8-ft padded power alleys"),
        BallparkWallDimensions("mlb_cin", 113, "Great American Ball Park", "Cincinnati Reds", "Cincinnati, OH", 328, 379, 404, 370, 325, 12, 8, 8, "Open Air", 105, 123, "Ohio River launchpad with MLB-high HR carry"),
        BallparkWallDimensions("mlb_cle", 114, "Progressive Field", "Cleveland Guardians", "Cleveland, OH", 325, 370, 400, 375, 325, 19, 9, 9, "Open Air", 98, 91, "19-ft Home Run Porch wall spanning LF to LCF"),
        BallparkWallDimensions("mlb_col", 115, "Coors Field", "Colorado Rockies", "Denver, CO", 347, 390, 415, 375, 350, 8, 8, 17, "Open Air", 112, 107, "5,280-ft altitude expansive outfield & 17-ft manual RF out-of-town wall"),
        BallparkWallDimensions("mlb_det", 116, "Comerica Park", "Detroit Tigers", "Detroit, MI", 345, 370, 412, 365, 330, 7, 8, 7, "Open Air", 99, 90, "Spacious 412-ft Straightaway CF alley"),
        BallparkWallDimensions("mlb_hou", 117, "Daikin Park", "Houston Astros", "Houston, TX", 315, 362, 409, 373, 326, 19, 9, 7, "Retractable Roof", 100, 105, "315-ft / 19-ft Crawford Boxes in LF"),
        BallparkWallDimensions("mlb_kc", 118, "Kauffman Stadium", "Kansas City Royals", "Kansas City, MO", 330, 387, 410, 387, 330, 9, 9, 9, "Open Air", 102, 87, "Deep 387-ft symmetrical alleys favoring doubles & triples"),
        BallparkWallDimensions("mlb_laa", 108, "Angel Stadium", "Los Angeles Angels", "Anaheim, CA", 347, 390, 396, 370, 350, 5, 8, 8, "Open Air", 101, 113, "8-ft RF home-run line above out-of-town board"),
        BallparkWallDimensions("mlb_lad", 119, "Dodger Stadium", "Los Angeles Dodgers", "Los Angeles, CA", 330, 385, 395, 385, 330, 4, 8, 4, "Open Air", 100, 115, "Classic symmetrical Chavez Ravine geometry"),
        BallparkWallDimensions("mlb_mia", 146, "loanDepot park", "Miami Marlins", "Miami, FL", 344, 386, 400, 387, 335, 11, 13, 11, "Retractable Roof", 100, 90, "Deep 386/387-ft gaps suppressing cheap homers"),
        BallparkWallDimensions("mlb_mil", 158, "American Family Field", "Milwaukee Brewers", "Milwaukee, WI", 344, 371, 400, 374, 345, 8, 8, 8, "Retractable Roof", 99, 108, "371/374-ft power alleys"),
        BallparkWallDimensions("mlb_min", 142, "Target Field", "Minnesota Twins", "Minneapolis, MN", 339, 377, 403, 367, 328, 8, 8, 23, "Open Air", 100, 103, "23-ft limestone overhang wall in RF"),
        BallparkWallDimensions("mlb_nym", 121, "Citi Field", "New York Mets", "Queens, NY", 335, 358, 408, 375, 330, 8, 8, 8, "Open Air", 97, 96, "408-ft CF & reshaped RCF porch"),
        BallparkWallDimensions("mlb_nyy", 147, "Yankee Stadium", "New York Yankees", "Bronx, NY", 318, 399, 408, 385, 314, 8, 8, 8, "Open Air", 99, 115, "314-ft Short Porch in RF & 399-ft Death Valley in LCF"),
        BallparkWallDimensions("mlb_ath", 133, "Sutter Health Park", "Athletics", "West Sacramento, CA", 330, 380, 403, 380, 325, 8, 8, 8, "Open Air", 102, 104, "Sacramento River Valley warm evening carry"),
        BallparkWallDimensions("mlb_sd", 135, "Petco Park", "San Diego Padres", "San Diego, CA", 334, 357, 396, 391, 322, 4, 8, 8, "Open Air", 96, 97, "Western Metal Supply brick corner & marine-layer evenings"),
        BallparkWallDimensions("mlb_sf", 137, "Oracle Park", "San Francisco Giants", "San Francisco, CA", 339, 399, 391, 415, 309, 8, 8, 24, "Open Air", 97, 82, "24-ft Brick Archway Wall onto McCovey Cove & 415-ft Triples Alley"),
        BallparkWallDimensions("mlb_sea", 136, "T-Mobile Park", "Seattle Mariners", "Seattle, WA", 331, 378, 401, 381, 326, 8, 8, 8, "Retractable Roof", 92, 91, "Cool Puget Sound marine air — MLB's toughest hitting backdrop"),
        BallparkWallDimensions("mlb_stl", 138, "Busch Stadium", "St. Louis Cardinals", "St. Louis, MO", 336, 375, 400, 375, 335, 8, 8, 8, "Open Air", 99, 91, "Balanced 375-ft symmetrical gaps"),
        BallparkWallDimensions("mlb_tb", 139, "Tropicana Field", "Tampa Bay Rays", "St. Petersburg, FL", 315, 370, 404, 370, 322, 11, 9, 11, "Fixed Dome", 97, 95, "315-ft LF corner & climate-controlled dome"),
        BallparkWallDimensions("mlb_tex", 140, "Globe Life Field", "Texas Rangers", "Arlington, TX", 329, 372, 407, 374, 326, 8, 8, 8, "Retractable Roof", 99, 102, "407-ft CF gap & angled brick-arch outfield"),
        BallparkWallDimensions("mlb_tor", 141, "Rogers Centre", "Toronto Blue Jays", "Toronto, ON", 328, 368, 400, 359, 328, 12, 10, 14, "Retractable Roof", 99, 101, "Renovated variable-height bullpen & outfield walls"),
        BallparkWallDimensions("mlb_wsh", 120, "Nationals Park", "Washington Nationals", "Washington, DC", 336, 377, 402, 370, 335, 8, 12, 14, "Open Air", 99, 98, "14-ft out-of-town RF scoreboard wall"),

        // Keystone State PA MiLB & Williamsport Stadiums
        BallparkWallDimensions("milb_lhv", 1410, "Coca-Cola Park", "Lehigh Valley IronPigs (AAA)", "Allentown, PA", 336, 375, 400, 370, 325, 8, 10, 15, "Open Air", null, null, "15-ft Bacon Strip / RF Bullpen Wall — Phillies Triple-A home"),
        BallparkWallDimensions("milb_alt", 452, "PeoplesNatural Gas Field", "Altoona Curve (AA)", "Altoona, PA", 325, 375, 400, 365, 320, 8, 8, 12, "Open Air", null, null, "Skyliner wooden roller-coaster beyond the 12-ft RF wall — Pirates Double-A"),
        BallparkWallDimensions("milb_rea", 527, "FirstEnergy Stadium", "Reading Fightin Phils (AA)", "Reading, PA", 330, 375, 400, 375, 330, 12, 16, 12, "Open Air", null, null, "Historic 1951 Baseballtown brick & wooden billboard walls — Phillies Double-A"),
        BallparkWallDimensions("milb_hbg", 547, "FNB Field", "Harrisburg Senators (AA)", "Harrisburg, PA", 325, 380, 400, 380, 325, 8, 12, 8, "Open Air", null, null, "City Island ballpark in the middle of the Susquehanna River — Nationals Double-A"),
        BallparkWallDimensions("milb_swb", 531, "PNC Field", "Scranton/WB RailRiders (AAA)", "Moosic, PA", 330, 371, 408, 371, 330, 8, 10, 8, "Open Air", null, null, "Deep 408-ft CF & Montage Mountain backdrop — Yankees Triple-A"),
        BallparkWallDimensions("milb_eri", 522, "UPMC Park", "Erie SeaWolves (AA)", "Erie, PA", 312, 368, 400, 365, 328, 25, 10, 10, "Open Air", null, null, "25-ft Left-Field Arena Wall at 312 ft — Tigers Double-A"),
        BallparkWallDimensions("milb_lan", 0, "Penn Medicine Park", "Lancaster Stormers", "Lancaster, PA", 325, 375, 400, 370, 305, 8, 8, 18, "Open Air", null, null, "305-ft RF with 18-ft Lancaster Barn Wall"),
        BallparkWallDimensions("ll_wms", 0, "Howard J. Lamade Stadium", "Little League World Series", "South Williamsport, PA", 225, 225, 225, 225, 225, 8, 8, 8, "Open Air", null, null, "Official 225-ft symmetrical LLWS fence beneath the South Williamsport hill"),
    )

    fun lookupByVenueOrClub(
        venueIdOrName: String,
        homeMlbId: Int = 0,
    ): BallparkWallDimensions? {
        val clean = venueIdOrName.trim()
        if (clean.isNotEmpty()) {
            ALL_BALLPARK_DIMENSIONS.firstOrNull { it.venueId.equals(clean, ignoreCase = true) }?.let { return it }
            ALL_BALLPARK_DIMENSIONS.firstOrNull { it.ballparkName.equals(clean, ignoreCase = true) }?.let { return it }
        }
        if (homeMlbId > 0) {
            ALL_BALLPARK_DIMENSIONS.firstOrNull { it.homeMlbId == homeMlbId }?.let { return it }
        }
        if (clean.isNotEmpty()) {
            val low = clean.lowercase()
            ALL_BALLPARK_DIMENSIONS.firstOrNull { d ->
                val pLow = d.ballparkName.lowercase()
                low.contains(pLow) || pLow.contains(low) ||
                    (low.contains("peoples") && d.venueId == "milb_alt") ||
                    (low.contains("coca-cola") && d.venueId == "milb_lhv") ||
                    (low.contains("firstenergy") && d.venueId == "milb_rea") ||
                    (low.contains("fnb") && d.venueId == "milb_hbg") ||
                    (low.contains("upmc") && d.venueId == "milb_eri") ||
                    (low.contains("lamade") && d.venueId == "ll_wms") ||
                    (low.contains("minute maid") && d.venueId == "mlb_hou") ||
                    (low.contains("guaranteed rate") && d.venueId == "mlb_cws")
            }?.let { return it }
        }
        return null
    }
}

data class StarredProspectWatchEntry(
    val mlbPersonId: Int,
    val fullName: String,
    val pos: String,
    val levelCode: String,
    val affiliateAbbr: String,
    val affiliateName: String,
    val parentOrgId: Int,
    val colorHex: String,
    val addedDate: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("mlbPersonId", mlbPersonId)
        put("fullName", fullName)
        put("pos", pos)
        put("levelCode", levelCode)
        put("affiliateAbbr", affiliateAbbr)
        put("affiliateName", affiliateName)
        put("parentOrgId", parentOrgId)
        put("colorHex", colorHex)
        put("addedDate", addedDate)
    }

    companion object {
        fun fromJson(o: JSONObject): StarredProspectWatchEntry = StarredProspectWatchEntry(
            mlbPersonId = o.optInt("mlbPersonId", 0),
            fullName = o.optString("fullName", "Prospect"),
            pos = o.optString("pos", ""),
            levelCode = o.optString("levelCode", "AA"),
            affiliateAbbr = o.optString("affiliateAbbr", ""),
            affiliateName = o.optString("affiliateName", ""),
            parentOrgId = o.optInt("parentOrgId", 0),
            colorHex = o.optString("colorHex", "#183829"),
            addedDate = o.optString("addedDate", ""),
        )
    }
}

// =============================================================================
// v27.4.0 PHASE II WAVE 4: FOREARM WRISTBAND INSERTS, CCMA PRIVATE FIRST-AID
//                         VAULT, 4 BROADCAST SCOREBUG SKINS & ERROR-PITCH AUDIT
// =============================================================================

object BroadcastScorebugSkin {
    const val EMERALD_CLASSIC = "emerald_classic"
    const val RETRO_1980S_CABLE = "retro_1980s"
    const val VARSITY_NETWORK = "varsity_network"
    const val COMPACT_CORNER_PILL = "compact_pill"

    val ALL_SKINS: List<Triple<String, String, String>> = listOf(
        Triple(EMERALD_CLASSIC, "Emerald Classic", "Stadium dark-turf & gold ESPN/MLB Network overlay"),
        Triple(RETRO_1980S_CABLE, "1980s Retro Cable", "Royal blue & bright amber CRT cable-TV sports box"),
        Triple(VARSITY_NETWORK, "Varsity Network", "Clean crisp white/slate regional high-school bar"),
        Triple(COMPACT_CORNER_PILL, "Compact Corner Pill", "Minimalist single-row pill maximizing field visibility"),
    )

    fun normalize(raw: String?): String = when (raw?.trim()?.lowercase()) {
        RETRO_1980S_CABLE -> RETRO_1980S_CABLE
        VARSITY_NETWORK -> VARSITY_NETWORK
        COMPACT_CORNER_PILL -> COMPACT_CORNER_PILL
        else -> EMERALD_CLASSIC
    }
}

data class PrivateFirstAidIncidentEntry(
    val id: String,
    val dateIso: String,
    val teamId: String,
    val teamShort: String,
    val playerId: String,
    val playerNumber: String,
    val playerName: String,
    val category: String, // "HBP Contusion" | "Heat / Hydration Break" | "Concussion-Symptom Removal" | "Sprain / Strain / Ice" | "Blister / Abrasion"
    val inningOrContext: String = "",
    val clinicalActionTaken: String = "",
    val removedFromPlay: Boolean = false,
    val concussionHoldActive: Boolean = false,
    val parentNotified: Boolean = false,
    val clearedReturnDate: String = "", // "" until cleared for full return to play
    val privateNotes: String = "",
) {
    val isActiveHold: Boolean
        get() = (removedFromPlay || concussionHoldActive) && clearedReturnDate.isBlank()

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("dateIso", dateIso)
        put("teamId", teamId)
        put("teamShort", teamShort)
        put("playerId", playerId)
        put("playerNumber", playerNumber)
        put("playerName", playerName)
        put("category", category)
        put("inningOrContext", inningOrContext)
        put("clinicalActionTaken", clinicalActionTaken)
        put("removedFromPlay", removedFromPlay)
        put("concussionHoldActive", concussionHoldActive)
        put("parentNotified", parentNotified)
        put("clearedReturnDate", clearedReturnDate)
        put("privateNotes", privateNotes)
    }

    companion object {
        fun fromJson(o: JSONObject): PrivateFirstAidIncidentEntry = PrivateFirstAidIncidentEntry(
            id = o.optString("id", "fa_${System.nanoTime()}"),
            dateIso = o.optString("dateIso", ""),
            teamId = o.optString("teamId", ""),
            teamShort = o.optString("teamShort", ""),
            playerId = o.optString("playerId", ""),
            playerNumber = o.optString("playerNumber", ""),
            playerName = o.optString("playerName", "Athlete"),
            category = o.optString("category", "HBP Contusion"),
            inningOrContext = o.optString("inningOrContext", ""),
            clinicalActionTaken = o.optString("clinicalActionTaken", ""),
            removedFromPlay = o.optBoolean("removedFromPlay", false),
            concussionHoldActive = o.optBoolean("concussionHoldActive", false),
            parentNotified = o.optBoolean("parentNotified", false),
            clearedReturnDate = o.optString("clearedReturnDate", ""),
            privateNotes = o.optString("privateNotes", ""),
        )
    }
}

data class WristbandCallEntry(
    val codeNumber: String,
    val columnBand: String, // "GREEN" | "GOLD" | "CRIMSON"
    val callLabel: String,
)

data class WristbandWindowCard(
    val windowNumber: Int, // 1..3
    val windowTitle: String,
    val colHeaders: List<String>, // 3 column titles
    val rows: List<List<WristbandCallEntry>>, // Each row has 3 entries (1 per column)
)

data class ForearmWristbandSheetSpec(
    val teamName: String,
    val teamShort: String,
    val sizePreset: String, // "YOUTH" (3.25" x 2.0") | "VARSITY" (4.75" x 2.75")
    val widthPoints: Float,
    val heightPoints: Float,
    val seriesSeed: Int,
    val windows: List<WristbandWindowCard>,
)

data class PitcherErrorExtraPitchRow(
    val sideKey: String,
    val teamShort: String,
    val pitcherId: String,
    val pitcherNumber: String,
    val pitcherName: String,
    val officialPitches: Int,
    val extraPitchesAfterErrors: Int,
    val cleanBaselinePitches: Int,
    val errorExtendedInnings: Int,
    val totalRuns: Int,
    val earnedRuns: Int,
    val unearnedRuns: Int,
    val unearnedRunsAfterThirdCleanOut: Int,
    val armProtectionNote: String,
)

data class GameErrorArmAuditReport(
    val awayRows: List<PitcherErrorExtraPitchRow>,
    val homeRows: List<PitcherErrorExtraPitchRow>,
    val totalExtraPitchesInGame: Int,
    val totalUnearnedRunsInGame: Int,
    val headlineSummary: String,
)

// =============================================================================
// v28.0.0 MAJOR WAVE 5: PROGRESSIVE ROLE PROFILES, SUB-10MS QUICK-JUMP SEARCH,
//                      ANIMATED .MP4 STORYBOARD & ANDROID AUTO AUDIO BRIEFINGS
// =============================================================================

object WorkspaceRoleProfile {
    const val ALL_TOOLS = "all"
    const val PARENT_SCORER = "parent_scorer"
    const val YOUTH_TRAVEL_COACH = "youth_coach"
    const val TOURNEY_DIRECTOR = "tourney_director"
    const val UMPIRE_CREW = "umpire_crew"
    const val BROADCAST_BOOTH = "broadcast_booth"
    const val PRO_FAN = "pro_fan"

    val ALL_PROFILES: List<Triple<String, String, String>> = listOf(
        Triple(ALL_TOOLS, "All Tools", "Complete Diamond Scorekeeper suite across youth, travel, tournament & Pro Hub"),
        Triple(PARENT_SCORER, "Quick Parent Scorer", "Streamlined live pitch/play scoring, Grandparent roster card & BAND recaps"),
        Triple(YOUTH_TRAVEL_COACH, "Youth / Travel Coach", "Lineup optimizer, Pitch Smart rest, Hitter Lab, Wristbands & CCMA First-Aid"),
        Triple(TOURNEY_DIRECTOR, "Tournament Director", "Pool tiebreakers, Championship brackets, Time/Mercy clocks & multi-game ops"),
        Triple(UMPIRE_CREW, "Umpire Crew", "Sunlight backstop clicker, Pixel Watch 4 standalone indicator & rulebook solver"),
        Triple(BROADCAST_BOOTH, "Broadcast Booth", "Scorebug Cam, 2-Cam Hotspot Switcher, Stadium TV :8088, PA/Organ DJ & 30s MP4"),
        Triple(PRO_FAN, "Pro Baseball Fan", "Keystone PA Phillies/Pirates filter, 2x2 Quad-Box, Farm Watch & Ballpark Passport"),
    )

    fun normalize(raw: String?): String = when (raw?.trim()?.lowercase()) {
        PARENT_SCORER -> PARENT_SCORER
        YOUTH_TRAVEL_COACH -> YOUTH_TRAVEL_COACH
        TOURNEY_DIRECTOR -> TOURNEY_DIRECTOR
        UMPIRE_CREW -> UMPIRE_CREW
        BROADCAST_BOOTH -> BROADCAST_BOOTH
        PRO_FAN -> PRO_FAN
        else -> ALL_TOOLS
    }

    fun labelFor(profile: String): String =
        ALL_PROFILES.firstOrNull { it.first == normalize(profile) }?.second ?: "All Tools"
}

data class QuickJumpResultItem(
    val id: String,
    val category: String, // "TOOL" | "CLUB" | "ATHLETE" | "GAME" | "RULE" | "PASSPORT" | "MERIT"
    val title: String,
    val subtitle: String,
    val actionKey: String, // e.g., "OPEN_TAB:LIVE", "OPEN_GAME:id", "OPEN_CLUB:id", "OPEN_RULEBOOK", "TOGGLE_PRESSBOX", "OPEN_VAULT", "OPEN_AUTO_AUDIO"
    val targetId: String = "",
    val roleTags: Set<String> = emptySet(),
)

data class AnimatedStorySprayArc(
    val inningLabel: String,
    val batterLabel: String,
    val playCode: String, // "1B" | "2B" | "3B" | "HR"
    val summary: String,
    val endNormX: Float, // 0f..1f across diamond field canvas
    val endNormY: Float, // 0f..1f from outfield fence (top) to home plate (bottom)
    val isHomeRun: Boolean,
)

data class AnimatedGameStorySpec(
    val gameId: String,
    val headlineScore: String,
    val subHeadline: String,
    val awayShort: String,
    val awayName: String,
    val awayColorHex: String,
    val awayRuns: Int,
    val awayHits: Int,
    val awayErrors: Int,
    val homeShort: String,
    val homeName: String,
    val homeColorHex: String,
    val homeRuns: Int,
    val homeHits: Int,
    val homeErrors: Int,
    val inningNumbers: List<Int>,
    val awayInningRuns: List<String>,
    val homeInningRuns: List<String>,
    val winProbCurveHomePct: List<Int>,
    val biggestMomentumCallout: String,
    val sprayArcs: List<AnimatedStorySprayArc>,
    val mvpHeadline: String,
    val mvpStatLine: String,
    val armCareHeadline: String,
)

data class AutoAudioBriefingTrack(
    val mediaId: String,
    val folderId: String, // "folder_youth_recaps" | "folder_pro_briefings" | "folder_arm_care"
    val title: String,
    val subtitle: String,
    val spokenScript: String,
    val durationEstimateSec: Int,
)
