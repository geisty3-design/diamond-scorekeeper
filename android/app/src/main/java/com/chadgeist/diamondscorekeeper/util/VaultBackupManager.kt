package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.BuildConfig
import com.chadgeist.diamondscorekeeper.data.GameEntity
import com.chadgeist.diamondscorekeeper.data.SettingEntity
import com.chadgeist.diamondscorekeeper.data.TeamEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant

data class DecodedVaultBundle(
    val format: String,
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAtIso: String,
    val teams: List<TeamEntity>,
    val games: List<GameEntity>,
    val settings: List<SettingEntity>,
)

/**
 * v18.0.0 (Wave 1): 1-Tap Full-Vault Backup & Restore (`.dskbackup`).
 * Serializes every single Room SQLite table (`teams`, `games`, and `settings` — including Ballpark Passport,
 * Cage BP logs, Tryout Clipboard, Umpire/Tournament Expenses, Youth Diamond Clinic progress, Pitch Smart tiers,
 * and Starred MLB orgs) into one portable `.dskbackup` file for local storage, Google Drive, or Quick Share.
 */
object VaultBackupManager {

    const val VAULT_FORMAT_ID = "diamond-scorekeeper-full-vault"
    const val CURRENT_SCHEMA_VERSION = 18

    // v27.4.0 CCMA Clinical Privacy Guardrail: Private athlete first-aid / concussion logs never export into shareable .dskbackup files by default!
    val PRIVATE_ON_DEVICE_ONLY_SETTING_KEYS = setOf("private_first_aid_logs_json")

    fun encodeFullVaultJson(
        teams: List<TeamEntity>,
        games: List<GameEntity>,
        settings: List<SettingEntity>,
        exportedAtIso: String = Instant.now().toString(),
        includePrivateFirstAid: Boolean = false,
    ): String {
        val exportableSettings = if (includePrivateFirstAid) {
            settings
        } else {
            settings.filterNot { it.key in PRIVATE_ON_DEVICE_ONLY_SETTING_KEYS }
        }
        val root = JSONObject().apply {
            put("format", VAULT_FORMAT_ID)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("exportedAtIso", exportedAtIso)
            put("teamsCount", teams.size)
            put("gamesCount", games.size)
            put("settingsCount", exportableSettings.size)
            put("teams", JSONArray().apply { teams.forEach { put(it.toBackupJson()) } })
            put("games", JSONArray().apply { games.forEach { put(it.toBackupJson()) } })
            put(
                "settings",
                JSONArray().apply {
                    exportableSettings.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("key", s.key)
                                put("value", s.value)
                            }
                        )
                    }
                }
            )
        }
        return root.toString(2)
    }

    fun decodeFullVaultJson(rawJson: String): Result<DecodedVaultBundle> = runCatching {
        val clean = rawJson.trim()
        require(clean.isNotEmpty()) { "Backup file is empty." }
        val root = JSONObject(clean)
        val fmt = root.optString("format", "")
        // Support both `.dskbackup` Full-Vault files and legacy single-game handoff JSON packets gracefully
        require(
            fmt == VAULT_FORMAT_ID || root.has("teams") || root.has("games")
        ) { "Unrecognized Diamond Scorekeeper vault format." }

        val teamsArr = root.optJSONArray("teams") ?: JSONArray()
        val gamesArr = root.optJSONArray("games") ?: JSONArray()
        val settingsArr = root.optJSONArray("settings") ?: JSONArray()

        val teams = (0 until teamsArr.length()).mapNotNull { idx ->
            teamsArr.optJSONObject(idx)?.let(TeamEntity::fromBackupJson)
        }
        val games = (0 until gamesArr.length()).mapNotNull { idx ->
            gamesArr.optJSONObject(idx)?.let(GameEntity::fromBackupJson)
        }
        val settings = (0 until settingsArr.length()).mapNotNull { idx ->
            settingsArr.optJSONObject(idx)?.let { o ->
                val k = o.optString("key", "").trim()
                if (k.isNotEmpty()) SettingEntity(k, o.optString("value", "")) else null
            }
        }

        DecodedVaultBundle(
            format = fmt.ifBlank { VAULT_FORMAT_ID },
            schemaVersion = root.optInt("schemaVersion", 1),
            appVersion = root.optString("appVersion", "unknown"),
            exportedAtIso = root.optString("exportedAtIso", ""),
            teams = teams,
            games = games,
            settings = settings,
        )
    }

    fun writeVaultToUri(context: Context, targetUri: Uri, vaultJson: String): Result<Unit> = runCatching {
        val out = context.contentResolver.openOutputStream(targetUri, "wt")
            ?: context.contentResolver.openOutputStream(targetUri)
            ?: error("Unable to open destination file stream.")
        out.use { it.write(vaultJson.toByteArray(Charsets.UTF_8)) }
    }

    fun readVaultFromUri(context: Context, sourceUri: Uri): Result<DecodedVaultBundle> = runCatching {
        val raw = context.contentResolver.openInputStream(sourceUri)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("Unable to read selected backup file.")
        decodeFullVaultJson(raw).getOrThrow()
    }

    fun shareVaultFile(context: Context, vaultJson: String, dateIso: String): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "DiamondScorekeeper_Vault_${dateIso.ifBlank { "backup" }}.dskbackup")
        file.writeText(vaultJson, Charsets.UTF_8)
        file
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Diamond Scorekeeper Full Vault Backup (${file.name})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Save or Share .dskbackup Vault"))
    }
}
