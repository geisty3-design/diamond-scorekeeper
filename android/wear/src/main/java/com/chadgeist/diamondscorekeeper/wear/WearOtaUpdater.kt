package com.chadgeist.diamondscorekeeper.wear

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.google.android.gms.wearable.ChannelClient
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
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class WearOtaUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val installing: Boolean = false,
    val progressPct: Int = 0,
    val latestTag: String = "",
    val watchApkUrl: String = "",
    val isUpdateAvailable: Boolean = false,
    val statusMessage: String = "",
)

/**
 * v15.0.0: Built-In Pixel Watch 4 OTA Auto-Updater:
 * 1) Checks GitHub Releases directly over Watch Wi-Fi/LTE (and compares paired Pixel 10 Pro XL version over Bluetooth)
 * 2) Downloads `DiamondScorekeeper-pixelwatch4.apk` directly on-wrist over Wi-Fi OR receives streamed APK bytes over
 *    Wear OS Bluetooth `ChannelClient` (`/diamond/watch_apk_ota`) from the paired Pixel 10 Pro XL
 * 3) Installs via native `PackageInstaller.Session` with Android 12+ `USER_ACTION_NOT_REQUIRED` self-update support
 *    and automatically relaunches via `WearPackageReplacedReceiver` (`MY_PACKAGE_REPLACED`).
 */
object WearOtaUpdater {

    const val DEFAULT_REPO = "geisty3-design/diamond-scorekeeper"
    const val PATH_WATCH_APK_OTA = "/diamond/watch_apk_ota"
    const val ACTION_WATCH_OTA_RESULT = "com.chadgeist.diamondscorekeeper.wear.ACTION_WATCH_OTA_RESULT"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(WearOtaUiState())
    val state: StateFlow<WearOtaUiState> = _state.asStateFlow()

    private var lastSilentCheckMs: Long = 0L

    fun isRemoteNewer(remote: String, current: String): Boolean {
        val rParts = remote.removePrefix("v").removePrefix("V").trim().split(".", "-").mapNotNull { it.toIntOrNull() }
        val cParts = current.removePrefix("v").removePrefix("V").trim().split(".", "-").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    fun onPairedPhoneVersionReported(phoneVer: String) {
        val clean = phoneVer.trim()
        if (clean.isBlank()) return
        if (isRemoteNewer(clean, BuildConfig.VERSION_NAME)) {
            _state.update { prev ->
                prev.copy(
                    latestTag = "v${clean.removePrefix("v")}",
                    isUpdateAvailable = true,
                    statusMessage = prev.statusMessage.ifBlank { "Update v${clean.removePrefix("v")} available!" },
                )
            }
        }
    }

    fun autoCheckOnResume(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastSilentCheckMs < 15 * 60 * 1000L) return
        lastSilentCheckMs = now
        checkForUpdates(context, silent = true)
    }

    fun checkForUpdates(context: Context, silent: Boolean = false) {
        if (_state.value.checking || _state.value.downloading || _state.value.installing) return
        _state.update {
            it.copy(
                checking = true,
                statusMessage = if (silent) it.statusMessage else "Checking GitHub Releases...",
            )
        }
        scope.launch {
            val res = fetchLatestWatchRelease()
            res.onSuccess { (tag, cleanVer, apkUrl) ->
                val newer = isRemoteNewer(cleanVer, BuildConfig.VERSION_NAME)
                _state.update {
                    it.copy(
                        checking = false,
                        latestTag = tag,
                        watchApkUrl = apkUrl,
                        isUpdateAvailable = newer,
                        statusMessage = when {
                            newer -> "Update $tag ready!"
                            silent -> ""
                            else -> "Up to date (v${BuildConfig.VERSION_NAME})"
                        },
                    )
                }
            }.onFailure {
                // Watch Wi-Fi may be asleep — ping paired Pixel 10 Pro XL over Bluetooth for latest status
                WearStateStore.requestSyncFromPhone(context)
                _state.update { prev ->
                    prev.copy(
                        checking = false,
                        statusMessage = if (silent) prev.statusMessage else "Watch Wi-Fi asleep — tap Update via Phone!",
                    )
                }
            }
        }
    }

    fun startWatchOtaUpdate(context: Context) {
        val appCtx = context.applicationContext
        if (_state.value.downloading || _state.value.installing) return
        _state.update {
            it.copy(
                downloading = true,
                progressPct = 0,
                statusMessage = "Downloading Watch OTA...",
            )
        }
        scope.launch {
            // 1. Try direct Watch Wi-Fi / LTE download from GitHub Releases first
            val resolvedUrl = _state.value.watchApkUrl.takeIf { it.isNotBlank() }
                ?: fetchLatestWatchRelease().getOrNull()?.third.orEmpty()

            if (resolvedUrl.isNotBlank()) {
                val dlRes = downloadWatchApkDirect(appCtx, resolvedUrl) { pct ->
                    _state.update { it.copy(progressPct = pct) }
                }
                val downloadedFile = dlRes.getOrNull()
                if (downloadedFile != null && downloadedFile.exists() && downloadedFile.length() > 100_000L) {
                    commitApkInstallerSession(appCtx, downloadedFile)
                    return@launch
                }
            }

            // 2. Automatic Fallback: Request paired Pixel 10 Pro XL to download & stream APK over Bluetooth ChannelClient!
            val requestedViaPhone = requestWatchOtaFromPairedPhone(appCtx)
            if (requestedViaPhone) {
                _state.update {
                    it.copy(
                        downloading = true,
                        progressPct = 5,
                        statusMessage = "Phone streaming OTA over Bluetooth...",
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        downloading = false,
                        statusMessage = "Connect Watch Wi-Fi or pair Pixel phone.",
                    )
                }
            }
        }
    }

    private suspend fun requestWatchOtaFromPairedPhone(context: Context): Boolean = runCatching {
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        if (nodes.isEmpty()) return false
        val payload = JSONObject()
            .put("cmd", "REQUEST_WATCH_OTA")
            .put("watchVersion", BuildConfig.VERSION_NAME)
            .toString()
            .toByteArray(Charsets.UTF_8)
        nodes.forEach { node ->
            Wearable.getMessageClient(context).sendMessage(node.id, WearStateStore.PATH_CMD, payload).await()
        }
        true
    }.getOrDefault(false)

    /**
     * Receives streamed `DiamondScorekeeper-pixelwatch4.apk` bytes from the paired Pixel 10 Pro XL
     * over `Wearable.getChannelClient` (`/diamond/watch_apk_ota`) and triggers native installation!
     */
    fun receiveBluetoothApkStream(context: Context, channel: ChannelClient.Channel) {
        val appCtx = context.applicationContext
        _state.update {
            it.copy(
                downloading = true,
                progressPct = 10,
                statusMessage = "Receiving OTA from Pixel phone...",
            )
        }
        scope.launch {
            runCatching {
                val otaDir = File(appCtx.cacheDir, "ota").apply { mkdirs() }
                val outFile = File(otaDir, "DiamondScorekeeper-pixelwatch4.apk")
                val channelClient = Wearable.getChannelClient(appCtx)
                val input = channelClient.getInputStream(channel).await()
                var totalBytes = 0L
                val expectedApprox = 3_400_000L
                input.use { ins ->
                    FileOutputStream(outFile).use { outs ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val r = ins.read(buf)
                            if (r <= 0) break
                            outs.write(buf, 0, r)
                            totalBytes += r
                            val pct = ((totalBytes * 95L) / expectedApprox).toInt().coerceIn(10, 98)
                            _state.update { it.copy(progressPct = pct) }
                        }
                        outs.flush()
                    }
                }
                runCatching { channelClient.close(channel).await() }
                require(outFile.exists() && outFile.length() > 100_000L) {
                    "Incomplete Bluetooth APK transfer (${outFile.length()} bytes)."
                }
                outFile
            }.onSuccess { apkFile ->
                commitApkInstallerSession(appCtx, apkFile)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        downloading = false,
                        installing = false,
                        statusMessage = "BT OTA error: ${err.message}",
                    )
                }
            }
        }
    }

    private fun fetchLatestWatchRelease(): Result<Triple<String, String, String>> = runCatching {
        val conn = (URL("https://api.github.com/repos/$DEFAULT_REPO/releases/latest").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "DiamondScorekeeper-WearOS/${BuildConfig.VERSION_NAME}")
        }
        val body = try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("GitHub HTTP ${conn.responseCode}")
            }
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }

        val json = JSONObject(body)
        val tagName = json.optString("tag_name", "v${BuildConfig.VERSION_NAME}")
        val cleanVer = tagName.removePrefix("v").removePrefix("V").trim()
        var watchUrl = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val nm = a.optString("name", "")
                if (nm.endsWith(".apk", ignoreCase = true) && (nm.contains("watch", true) || nm.contains("wear", true))) {
                    watchUrl = a.optString("browser_download_url", "")
                    if (nm.contains("pixelwatch4", ignoreCase = true)) break
                }
            }
        }
        Triple(tagName, cleanVer, watchUrl)
    }

    private fun downloadWatchApkDirect(
        context: Context,
        url: String,
        onProgress: (Int) -> Unit,
    ): Result<File> = runCatching {
        val otaDir = File(context.cacheDir, "ota").apply { mkdirs() }
        val target = File(otaDir, "DiamondScorekeeper-pixelwatch4.apk")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "DiamondScorekeeper-WearOS-Updater")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Download HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong
            var downloaded = 0L
            conn.inputStream.use { ins ->
                FileOutputStream(target).use { outs ->
                    val buf = ByteArray(8 * 1024)
                    while (true) {
                        val r = ins.read(buf)
                        if (r <= 0) break
                        outs.write(buf, 0, r)
                        downloaded += r
                        if (total > 0) {
                            onProgress(((downloaded * 100L) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
            }
            onProgress(100)
            target
        } finally {
            conn.disconnect()
        }
    }

    fun commitApkInstallerSession(context: Context, apkFile: File) {
        _state.update {
            it.copy(
                downloading = false,
                installing = true,
                progressPct = 100,
                statusMessage = "Installing update on Watch...",
            )
        }
        runCatching {
            val packageInstaller = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
            val sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)
            session.openWrite("diamond_watch_ota_apk", 0, apkFile.length()).use { out ->
                FileInputStream(apkFile).use { inp ->
                    inp.copyTo(out)
                    session.fsync(out)
                }
            }

            val callbackIntent = Intent(context, WearInstallResultReceiver::class.java).apply {
                action = ACTION_WATCH_OTA_RESULT
                setPackage(context.packageName)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pi = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
            session.commit(pi.intentSender)
            session.close()
        }.onFailure { err ->
            _state.update {
                it.copy(
                    downloading = false,
                    installing = false,
                    statusMessage = "Run Watch Wi-Fi ADB .bat once to unlock self-update (${err.message?.take(36)})",
                )
            }
        }
    }

    internal fun onInstallerStatus(
        context: Context,
        status: Int,
        message: String,
        confirmIntent: Intent?,
    ) {
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                if (confirmIntent != null) {
                    val launched = runCatching {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(confirmIntent)
                        true
                    }.getOrDefault(false)
                    _state.update {
                        it.copy(
                            installing = false,
                            statusMessage = if (launched) {
                                "Tap Confirm on watch prompt to finish update!"
                            } else {
                                "Run 'Install to Pixel Watch 4 (Wi-Fi ADB).bat' once to unlock silent OTA."
                            },
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            installing = false,
                            statusMessage = "Run 'Install to Pixel Watch 4 (Wi-Fi ADB).bat' once to unlock silent OTA.",
                        )
                    }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                WearStateStore.buzzWrist(context, strong = false)
                _state.update {
                    it.copy(
                        downloading = false,
                        installing = false,
                        isUpdateAvailable = false,
                        statusMessage = "✓ Updated! Relaunching...",
                    )
                }
            }

            else -> {
                _state.update {
                    it.copy(
                        downloading = false,
                        installing = false,
                        statusMessage = if (message.contains("Blocked", true) || message.contains("Permission", true) || status == PackageInstaller.STATUS_FAILURE_BLOCKED) {
                            "Run Watch Wi-Fi ADB .bat once on PC to enable permanent silent OTA."
                        } else {
                            "Install status $status: ${message.take(44)}"
                        },
                    )
                }
            }
        }
    }
}

class WearInstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        @Suppress("DEPRECATION")
        val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }
        WearOtaUpdater.onInstallerStatus(context.applicationContext, status, msg, confirm)
    }
}

class WearPackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            WearStateStore.requestSyncFromPhone(context.applicationContext)
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (launch != null) {
                runCatching { context.startActivity(launch) }
            }
        }
    }
}
