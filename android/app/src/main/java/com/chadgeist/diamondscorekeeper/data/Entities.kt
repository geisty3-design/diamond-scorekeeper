package com.chadgeist.diamondscorekeeper.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.chadgeist.diamondscorekeeper.domain.AgePitchMax
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GameRules
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.PitchRestTier
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import org.json.JSONArray
import org.json.JSONObject

@Entity(
    tableName = "teams",
    indices = [
        Index(value = ["name"]),
        Index(value = ["mlbId"]),
        Index(value = ["sport"]),
    ],
)
data class TeamEntity(
    @PrimaryKey val id: String,
    val mlbId: Int = 0,
    val sportId: Int = 0,
    val proLevel: String = "",
    val parentOrgName: String = "",
    val name: String,
    val shortName: String,
    val sport: String = "baseball",
    val division: String = "",
    val colorHex: String = "#183829",
    val playersJson: String = "[]",
) {
    fun toModel(): TeamModel {
        val arr = runCatching { JSONArray(playersJson) }.getOrDefault(JSONArray())
        val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(PlayerModel::fromJson) }
        return TeamModel(
            id = id,
            mlbId = mlbId,
            sportId = sportId,
            proLevel = proLevel,
            parentOrgName = parentOrgName,
            name = name,
            shortName = shortName,
            sport = sport,
            division = division,
            colorHex = colorHex,
            players = list,
        )
    }

    fun toBackupJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("mlbId", mlbId)
        put("sportId", sportId)
        put("proLevel", proLevel)
        put("parentOrgName", parentOrgName)
        put("name", name)
        put("shortName", shortName)
        put("sport", sport)
        put("division", division)
        put("colorHex", colorHex)
        put("players", runCatching { JSONArray(playersJson) }.getOrDefault(JSONArray()))
    }

    companion object {
        fun fromModel(m: TeamModel): TeamEntity {
            val arr = JSONArray().apply { m.players.forEach { put(it.toJson()) } }
            return TeamEntity(
                id = m.id,
                mlbId = m.mlbId,
                sportId = m.sportId,
                proLevel = m.proLevel,
                parentOrgName = m.parentOrgName,
                name = m.name,
                shortName = m.shortName,
                sport = m.sport,
                division = m.division,
                colorHex = m.colorHex,
                playersJson = arr.toString(),
            )
        }

        fun fromBackupJson(o: JSONObject): TeamEntity {
            val playersArr = o.optJSONArray("players") ?: JSONArray()
            return TeamEntity(
                id = o.optString("id", "tm_${System.nanoTime()}"),
                mlbId = o.optInt("mlbId", 0),
                sportId = o.optInt("sportId", 0),
                proLevel = o.optString("proLevel", ""),
                parentOrgName = o.optString("parentOrgName", ""),
                name = o.optString("name", "Team"),
                shortName = o.optString("shortName", "TEAM"),
                sport = o.optString("sport", "baseball"),
                division = o.optString("division", ""),
                colorHex = o.optString("colorHex", "#183829"),
                playersJson = playersArr.toString(),
            )
        }
    }
}

@Entity(
    tableName = "games",
    indices = [
        Index(value = ["updatedAt"]),
        Index(value = ["date"]),
        Index(value = ["status"]),
        Index(value = ["mlbGamePk"]),
    ],
)
data class GameEntity(
    @PrimaryKey val id: String,
    val sport: String,
    val presetId: String,
    val rulesJson: String,
    val date: String,
    val location: String = "",
    val status: String = "live",
    val awayJson: String,
    val homeJson: String,
    val eventsJson: String = "[]",
    val redoJson: String = "[]",
    val updatedAt: Long = System.currentTimeMillis(),
    val mlbGamePk: Long = 0L,
) {
    fun toModel(): GameModel {
        val rulesObj = runCatching { JSONObject(rulesJson) }.getOrDefault(JSONObject())
        val awayObj = runCatching { JSONObject(awayJson) }.getOrDefault(JSONObject())
        val homeObj = runCatching { JSONObject(homeJson) }.getOrDefault(JSONObject())
        val evArr = runCatching { JSONArray(eventsJson) }.getOrDefault(JSONArray())
        val redoArr = runCatching { JSONArray(redoJson) }.getOrDefault(JSONArray())

        return GameModel(
            id = id,
            sport = sport,
            presetId = presetId,
            rules = GameRules.fromJson(rulesObj),
            date = date,
            location = location,
            status = status,
            away = GameSideSetup.fromJson(awayObj),
            home = GameSideSetup.fromJson(homeObj),
            events = (0 until evArr.length()).mapNotNull { evArr.optJSONObject(it)?.let(GameEvent::fromJson) },
            redoStack = (0 until redoArr.length()).mapNotNull { redoArr.optJSONObject(it)?.let(GameEvent::fromJson) },
            updatedAt = updatedAt,
            mlbGamePk = mlbGamePk,
        )
    }

    fun toBackupJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("sport", sport)
        put("presetId", presetId)
        put("rules", runCatching { JSONObject(rulesJson) }.getOrDefault(JSONObject()))
        put("date", date)
        put("location", location)
        put("status", status)
        put("away", runCatching { JSONObject(awayJson) }.getOrDefault(JSONObject()))
        put("home", runCatching { JSONObject(homeJson) }.getOrDefault(JSONObject()))
        put("events", runCatching { JSONArray(eventsJson) }.getOrDefault(JSONArray()))
        put("redoStack", runCatching { JSONArray(redoJson) }.getOrDefault(JSONArray()))
        put("updatedAt", updatedAt)
        put("mlbGamePk", mlbGamePk)
    }

    companion object {
        fun fromModel(m: GameModel): GameEntity {
            val evArr = JSONArray().apply { m.events.forEach { put(it.toJson()) } }
            val redoArr = JSONArray().apply { m.redoStack.forEach { put(it.toJson()) } }
            return GameEntity(
                id = m.id,
                sport = m.sport,
                presetId = m.presetId,
                rulesJson = m.rules.toJson().toString(),
                date = m.date,
                location = m.location,
                status = m.status,
                awayJson = m.away.toJson().toString(),
                homeJson = m.home.toJson().toString(),
                eventsJson = evArr.toString(),
                redoJson = redoArr.toString(),
                updatedAt = m.updatedAt,
                mlbGamePk = m.mlbGamePk,
            )
        }

        fun fromBackupJson(o: JSONObject): GameEntity {
            val rulesObj = o.optJSONObject("rules") ?: JSONObject()
            val awayObj = o.optJSONObject("away") ?: JSONObject()
            val homeObj = o.optJSONObject("home") ?: JSONObject()
            val evArr = o.optJSONArray("events") ?: JSONArray()
            val redoArr = o.optJSONArray("redoStack") ?: JSONArray()
            return GameEntity(
                id = o.optString("id", "gm_${System.nanoTime()}"),
                sport = o.optString("sport", "baseball"),
                presetId = o.optString("presetId", "bb-ll-majors"),
                rulesJson = rulesObj.toString(),
                date = o.optString("date", ""),
                location = o.optString("location", ""),
                status = o.optString("status", "live"),
                awayJson = awayObj.toString(),
                homeJson = homeObj.toString(),
                eventsJson = evArr.toString(),
                redoJson = redoArr.toString(),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                mlbGamePk = o.optLong("mlbGamePk", 0L),
            )
        }
    }
}

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)

object PitchRulesJson {
    fun encode(cfg: PitchRulesConfig): String = JSONObject().apply {
        put("warnBuffer", cfg.warnBuffer)
        put(
            "ageMaxes",
            JSONArray().apply {
                cfg.ageMaxes.forEach { a ->
                    put(
                        JSONObject().apply {
                            put("minAge", a.minAge)
                            put("maxAge", a.maxAge)
                            put("maxPitches", a.maxPitches)
                            put("label", a.label)
                        }
                    )
                }
            }
        )
        put(
            "restTiers",
            JSONArray().apply {
                cfg.restTiers.forEach { t ->
                    put(
                        JSONObject().apply {
                            put("min", t.min)
                            put("max", t.max)
                            put("restDays", t.restDays)
                        }
                    )
                }
            }
        )
    }.toString()

    fun decode(raw: String?): PitchRulesConfig {
        if (raw.isNullOrBlank()) return Presets.DEFAULT_PITCH_RULES
        return runCatching {
            val o = JSONObject(raw)
            val aArr = o.optJSONArray("ageMaxes") ?: JSONArray()
            val tArr = o.optJSONArray("restTiers") ?: JSONArray()
            val ages = (0 until aArr.length()).mapNotNull { idx ->
                aArr.optJSONObject(idx)?.let {
                    AgePitchMax(
                        minAge = it.optInt("minAge", 7),
                        maxAge = it.optInt("maxAge", 12),
                        maxPitches = it.optInt("maxPitches", 85),
                        label = it.optString("label", "Age Tier"),
                    )
                }
            }.ifEmpty { Presets.DEFAULT_PITCH_RULES.ageMaxes }
            val tiers = (0 until tArr.length()).mapNotNull { idx ->
                tArr.optJSONObject(idx)?.let {
                    PitchRestTier(
                        min = it.optInt("min", 1),
                        max = it.optInt("max", 20),
                        restDays = it.optInt("restDays", 0),
                    )
                }
            }.ifEmpty { Presets.DEFAULT_PITCH_RULES.restTiers }
            PitchRulesConfig(
                ageMaxes = ages,
                restTiers = tiers,
                warnBuffer = o.optInt("warnBuffer", 5),
            )
        }.getOrDefault(Presets.DEFAULT_PITCH_RULES)
    }
}
