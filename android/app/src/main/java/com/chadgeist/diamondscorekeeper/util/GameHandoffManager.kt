package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.data.GameEntity
import com.chadgeist.diamondscorekeeper.data.TeamEntity
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * v12.0.0: Mid-Game Scorekeeper Handoff & Single-Game Merge Utility:
 * Packages a single live or completed game (plus its Away & Home rosters) into a compact `.json` packet
 * for Quick Share / Nearby Share / Messages to an assistant coach or parent's phone, and merges the
 * finished game right back into the season scorebook without duplicating or overwriting unrelated games.
 */
object GameHandoffManager {

    fun buildHandoffJson(
        game: GameModel,
        awayTeam: TeamModel?,
        homeTeam: TeamModel?,
        prettyPrint: Boolean = true,
    ): String {
        val teamsArr = JSONArray().apply {
            awayTeam?.let { put(TeamEntity.fromModel(it).toBackupJson()) }
            homeTeam?.let { put(TeamEntity.fromModel(it).toBackupJson()) }
        }
        val obj = JSONObject().apply {
            put("kind", "diamond_game_handoff")
            put("version", "16.0.0")
            put("exportedAt", System.currentTimeMillis())
            put("eventCount", game.events.size)
            put("game", GameEntity.fromModel(game).toBackupJson())
            put("teams", teamsArr)
        }
        return if (prettyPrint) obj.toString(2) else obj.toString()
    }

    fun exportAndShareHandoffPacket(
        context: Context,
        game: GameModel,
        awayTeam: TeamModel?,
        homeTeam: TeamModel?,
    ): Result<File> = runCatching {
        val json = buildHandoffJson(game, awayTeam, homeTeam)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeAway = game.away.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Away" }
        val safeHome = game.home.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Home" }
        val outFile = File(dir, "DiamondHandoff_${game.date}_${safeAway}_at_${safeHome}.json")
        outFile.writeText(json, Charsets.UTF_8)
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_SUBJECT,
                "Diamond Scorekeeper Handoff — ${game.away.shortName} @ ${game.home.shortName} (${game.events.size} events)",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Beam Mid-Game Handoff to Assistant / Parent Phone"))
    }

    fun parseHandoffJson(rawJson: String): Pair<GameEntity, List<TeamEntity>> {
        val root = JSONObject(rawJson)
        val gameObj = root.optJSONObject("game") ?: root
        val gameEntity = GameEntity.fromBackupJson(gameObj)
        val teamsArr = root.optJSONArray("teams") ?: JSONArray()
        val teamEntities = (0 until teamsArr.length()).mapNotNull { idx ->
            teamsArr.optJSONObject(idx)?.let(TeamEntity::fromBackupJson)
        }
        return gameEntity to teamEntities
    }
}
