package com.chadgeist.diamondscorekeeper.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
    val tagName: String,
    val versionClean: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val watchApkDownloadUrl: String = "",
    val htmlUrl: String,
    val isNewer: Boolean,
)

object AppUpdater {

    const val DEFAULT_REPO = "geisty3-design/diamond-scorekeeper"

    fun checkLatestRelease(
        repoSlug: String = DEFAULT_REPO,
        currentVersion: String,
    ): Result<ReleaseUpdateInfo> = runCatching {
        val cleanedRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
        require(cleanedRepo.contains("/") && cleanedRepo.split("/").size == 2) {
            "Set your GitHub repo in 'owner/repo' format."
        }

        val apiUrl = "https://api.github.com/repos/$cleanedRepo/releases/latest"
        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "DiamondScorekeeper-Android/$currentVersion")
        }
        val body = try {
            if (conn.responseCode == 404) {
                throw IllegalStateException("No published GitHub Release found yet for $cleanedRepo.")
            }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("GitHub API returned HTTP ${conn.responseCode}.")
            }
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }

        val json = JSONObject(body)
        val tagName = json.optString("tag_name", "v5.0.0")
        val remoteVer = tagName.removePrefix("v").removePrefix("V").trim()
        val notes = json.optString("body", "").take(400)
        val htmlUrl = json.optString("html_url", "https://github.com/$cleanedRepo/releases")

        var apkUrl = ""
        var watchApkUrl = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val dl = asset.optString("browser_download_url", "")
                val isWatchApk = name.endsWith(".apk", ignoreCase = true) &&
                    (name.contains("watch", ignoreCase = true) || name.contains("wear", ignoreCase = true))
                val isPhoneApk = name.endsWith(".apk", ignoreCase = true) && !isWatchApk
                if (isWatchApk && (watchApkUrl.isBlank() || name.contains("pixelwatch4", ignoreCase = true))) {
                    watchApkUrl = dl
                } else if (isPhoneApk && (apkUrl.isBlank() || name.contains("pixel10", ignoreCase = true))) {
                    apkUrl = dl
                }
            }
        }

        ReleaseUpdateInfo(
            tagName = tagName,
            versionClean = remoteVer,
            releaseNotes = notes,
            apkDownloadUrl = apkUrl,
            watchApkDownloadUrl = watchApkUrl,
            htmlUrl = htmlUrl,
            isNewer = isRemoteVersionNewer(remoteVer, currentVersion),
        )
    }

    fun isRemoteVersionNewer(remote: String, current: String): Boolean {
        val rParts = remote.split(".", "-").mapNotNull { it.toIntOrNull() }
        val cParts = current.removePrefix("v").split(".", "-").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    fun downloadApkToCache(
        context: Context,
        downloadUrl: String,
        targetFileName: String = "DiamondScorekeeper-pixel10.apk",
        onProgress: (Int) -> Unit,
    ): Result<File> = runCatching {
        require(downloadUrl.isNotBlank()) { "Release does not contain an .apk asset." }
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, targetFileName)

        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("User-Agent", "DiamondScorekeeper-Updater")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Download failed with HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buf = ByteArray(8 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0) {
                            onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
            }
            onProgress(100)
            targetFile
        } finally {
            conn.disconnect()
        }
    }

    fun promptInstallApk(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    fun shareWatchApkForBeam(context: Context, watchApkFile: File) {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            watchApkFile,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, apkUri)
            putExtra(Intent.EXTRA_SUBJECT, "DiamondScorekeeper-pixelwatch4.apk")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(
            shareIntent,
            "Beam Watch APK to Pixel Watch 4 (Wear Installer 2 / Quick Share)",
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
