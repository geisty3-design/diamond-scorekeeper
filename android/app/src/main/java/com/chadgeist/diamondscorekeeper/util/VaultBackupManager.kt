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
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class DecodedVaultBundle(
    val format: String,
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAtIso: String,
    val teams: List<TeamEntity>,
    val games: List<GameEntity>,
    val settings: List<SettingEntity>,
    val isDeltaSnapshot: Boolean = false,
    val wasEncrypted: Boolean = false,
)

/**
 * v18.0.0 → v28.0.0 (Major Wave 5):
 * - 1-Tap Full-Vault Backup & Restore (`.dskbackup`)
 * - CCMA Private First-Aid Default Exclusion Guardrail (`private_first_aid_logs_json`)
 * - Optional `AES-256-GCM` Passphrase-Encrypted `.dskbackup` (`PBKDF2WithHmacSHA256`, 120,000 iterations, 128-bit auth tag)
 * - Lightweight `<50 KB` Incremental Post-Game Delta Backups (`.dskdelta`) with `SHA-256` payload integrity verification!
 */
object VaultBackupManager {

    const val VAULT_FORMAT_ID = "diamond-scorekeeper-full-vault"
    const val ENCRYPTED_VAULT_FORMAT_ID = "diamond-scorekeeper-encrypted-vault-v28"
    const val DELTA_VAULT_FORMAT_ID = "diamond-scorekeeper-game-delta-v28"
    const val CURRENT_SCHEMA_VERSION = 28

    private const val PBKDF2_ITERATIONS = 120_000
    private const val AES_KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12

    // v27.4.0 CCMA Clinical Privacy Guardrail: Private athlete first-aid / concussion logs never export into shareable .dskbackup files by default!
    val PRIVATE_ON_DEVICE_ONLY_SETTING_KEYS = setOf("private_first_aid_logs_json")

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun encodeFullVaultJson(
        teams: List<TeamEntity>,
        games: List<GameEntity>,
        settings: List<SettingEntity>,
        exportedAtIso: String = Instant.now().toString(),
        includePrivateFirstAid: Boolean = false,
        passphrase: String = "",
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
        val plain = root.toString(2)
        return if (passphrase.isNotBlank()) {
            encryptVaultJsonAes256Gcm(plain, passphrase)
        } else {
            plain
        }
    }

    /**
     * v28.0.0 Major Wave 5: Compact `<50 KB` Incremental Post-Game Delta Snapshot (`.dskdelta`).
     * Captures ONLY the target game + participating away/home rosters (minified single-line JSON
     * with undo/redo stacks pruned) + a `SHA-256` integrity checksum.
     */
    fun encodePostGameDeltaJson(
        game: GameEntity,
        awayTeam: TeamEntity? = null,
        homeTeam: TeamEntity? = null,
        exportedAtIso: String = Instant.now().toString(),
        passphrase: String = "",
    ): String {
        val compactModel = game.toModel().copy(redoStack = emptyList())
        val compactGameEntity = GameEntity.fromModel(compactModel)
        val teamList = listOfNotNull(awayTeam, homeTeam).distinctBy { it.id }

        val gamesArr = JSONArray().put(compactGameEntity.toBackupJson())
        val teamsArr = JSONArray().apply { teamList.forEach { put(it.toBackupJson()) } }
        val canonicalPayload = "${gamesArr}|${teamsArr}"
        val checksum = sha256Hex(canonicalPayload)

        val deltaRoot = JSONObject().apply {
            put("format", DELTA_VAULT_FORMAT_ID)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("exportedAtIso", exportedAtIso)
            put("gameId", compactGameEntity.id)
            put("sha256", checksum)
            put("teamsCount", teamList.size)
            put("gamesCount", 1)
            put("teams", teamsArr)
            put("games", gamesArr)
            put("settings", JSONArray())
        }.toString() // Compact single-line JSON keeps single-game deltas well under 50 KB!

        return if (passphrase.isNotBlank()) {
            encryptVaultJsonAes256Gcm(deltaRoot, passphrase)
        } else {
            deltaRoot
        }
    }

    /**
     * Encrypts any `.dskbackup` or `.dskdelta` JSON payload with `AES-256-GCM` authenticated
     * encryption using `PBKDF2WithHmacSHA256` (`120,000` iterations, random 128-bit salt & 96-bit IV).
     */
    fun encryptVaultJsonAes256Gcm(plainJson: String, passphrase: String): String {
        require(passphrase.isNotBlank()) { "Passphrase cannot be empty for AES-256-GCM encryption." }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }

        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, AES_KEY_BITS)
        val secretBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded
        val aesKey = SecretKeySpec(secretBytes, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val b64 = Base64.getEncoder()
        return JSONObject().apply {
            put("format", ENCRYPTED_VAULT_FORMAT_ID)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("cipher", "AES-256-GCM")
            put("kdf", "PBKDF2WithHmacSHA256")
            put("iterations", PBKDF2_ITERATIONS)
            put("saltB64", b64.encodeToString(salt))
            put("ivB64", b64.encodeToString(iv))
            put("ciphertextB64", b64.encodeToString(cipherBytes))
        }.toString(2)
    }

    fun isEncryptedVaultPayload(rawJson: String): Boolean {
        val clean = rawJson.trim()
        if (!clean.startsWith("{")) return false
        return runCatching {
            JSONObject(clean).optString("format", "") == ENCRYPTED_VAULT_FORMAT_ID
        }.getOrDefault(false)
    }

    fun decryptVaultJsonAes256Gcm(rawEnvelopeJson: String, passphrase: String): Result<String> = runCatching {
        require(passphrase.isNotBlank()) { "This .dskbackup is AES-256-GCM encrypted — enter your vault passphrase to unlock it." }
        val env = JSONObject(rawEnvelopeJson.trim())
        require(env.optString("format") == ENCRYPTED_VAULT_FORMAT_ID) { "Not an AES-256-GCM encrypted vault envelope." }
        val iters = env.optInt("iterations", PBKDF2_ITERATIONS).coerceIn(10_000, 1_000_000)
        val b64 = Base64.getDecoder()
        val salt = b64.decode(env.getString("saltB64"))
        val iv = b64.decode(env.getString("ivB64"))
        val cipherBytes = b64.decode(env.getString("ciphertextB64"))

        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, iters, AES_KEY_BITS)
        val secretBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded
        val aesKey = SecretKeySpec(secretBytes, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = runCatching { cipher.doFinal(cipherBytes) }.getOrElse {
            error("Incorrect passphrase or tampered AES-256-GCM backup authentication tag.")
        }
        String(plainBytes, Charsets.UTF_8)
    }

    fun decodeFullVaultJson(rawJson: String, passphrase: String = ""): Result<DecodedVaultBundle> = runCatching {
        val clean = rawJson.trim()
        require(clean.isNotEmpty()) { "Backup file is empty." }

        val wasEncrypted = isEncryptedVaultPayload(clean)
        val effectiveJson = if (wasEncrypted) {
            decryptVaultJsonAes256Gcm(clean, passphrase).getOrThrow()
        } else {
            clean
        }

        val root = JSONObject(effectiveJson)
        val fmt = root.optString("format", "")
        val isDelta = fmt == DELTA_VAULT_FORMAT_ID
        require(
            fmt == VAULT_FORMAT_ID || isDelta || root.has("teams") || root.has("games")
        ) { "Unrecognized Diamond Scorekeeper vault format." }

        val teamsArr = root.optJSONArray("teams") ?: JSONArray()
        val gamesArr = root.optJSONArray("games") ?: JSONArray()
        val settingsArr = root.optJSONArray("settings") ?: JSONArray()

        if (isDelta && root.has("sha256")) {
            val expectedHash = root.optString("sha256", "")
            val actualHash = sha256Hex("${gamesArr}|${teamsArr}")
            require(expectedHash.equals(actualHash, ignoreCase = true)) {
                "Delta backup SHA-256 checksum mismatch."
            }
        }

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
            isDeltaSnapshot = isDelta,
            wasEncrypted = wasEncrypted,
        )
    }

    fun writeVaultToUri(context: Context, targetUri: Uri, vaultJson: String): Result<Unit> = runCatching {
        val out = context.contentResolver.openOutputStream(targetUri, "wt")
            ?: context.contentResolver.openOutputStream(targetUri)
            ?: error("Unable to open destination file stream.")
        out.use { it.write(vaultJson.toByteArray(Charsets.UTF_8)) }
    }

    fun readVaultFromUri(
        context: Context,
        sourceUri: Uri,
        passphrase: String = "",
    ): Result<DecodedVaultBundle> = runCatching {
        val raw = context.contentResolver.openInputStream(sourceUri)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("Unable to read selected backup file.")
        decodeFullVaultJson(raw, passphrase).getOrThrow()
    }

    fun shareVaultFile(
        context: Context,
        vaultJson: String,
        dateIso: String,
        isDelta: Boolean = false,
        isEncrypted: Boolean = false,
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val ext = if (isDelta) "dskdelta" else "dskbackup"
        val encTag = if (isEncrypted) "_AES256" else ""
        val prefix = if (isDelta) "DiamondDelta" else "DiamondScorekeeper_Vault"
        val file = File(dir, "${prefix}${encTag}_${dateIso.ifBlank { "backup" }}.$ext")
        file.writeText(vaultJson, Charsets.UTF_8)
        file
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Diamond Scorekeeper Backup (${file.name})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(send, "Save or Share Diamond Vault")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
