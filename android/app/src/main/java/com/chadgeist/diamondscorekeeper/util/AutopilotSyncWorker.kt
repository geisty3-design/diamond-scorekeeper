package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.chadgeist.diamondscorekeeper.BuildConfig
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.data.SettingEntity
import com.chadgeist.diamondscorekeeper.data.TeamEntity
import com.chadgeist.diamondscorekeeper.domain.ProAlertPrefs
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.network.AppUpdater
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Periodic Wi-Fi background worker that silently refreshes Chad's starred MLB & MiLB rosters
 * into local Room SQLite (so call-ups and trades are always ready offline at the ballpark)
 * and checks GitHub Releases for OTA app updates.
 */
class AutopilotSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val dao = DiamondDatabase.get(applicationContext).dao()
        val bgEnabled = (dao.getSetting("autopilot_bg_sync") ?: "true") != "false"
        if (!bgEnabled) return@withContext Result.success()

        val favRaw = dao.getSetting("favorite_mlb_ids").orEmpty()
        val favIds = favRaw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
            .ifEmpty { MlbStatsClient.DEFAULT_FAVORITE_CLUB_IDS }

        // 1. Refresh Starred Favorite MLB & MiLB Rosters into Room SQLite
        val directory = MlbStatsClient.fetchClubDirectory().getOrElse { MlbStatsClient.offlineMlbDirectory() }
        val targetClubs = directory.filter { it.mlbId in favIds }
        var syncedCount = 0
        targetClubs.forEach { club ->
            MlbStatsClient.fetchTeamRoster(club, "active").onSuccess { teamModel ->
                dao.upsertTeam(TeamEntity.fromModel(teamModel))
                syncedCount++
            }
        }
        if (syncedCount > 0) {
            dao.setSetting(
                SettingEntity(
                    "autopilot_last_roster_sync",
                    "${System.currentTimeMillis()}|$syncedCount starred clubs synced offline",
                )
            )
        }

        // 2. Check GitHub Releases OTA Update
        val autoUpdate = (dao.getSetting("auto_check_updates") ?: "true") != "false"
        if (autoUpdate) {
            val repo = dao.getSetting("github_repo")?.ifBlank { AppUpdater.DEFAULT_REPO } ?: AppUpdater.DEFAULT_REPO
            AppUpdater.checkLatestRelease(repo, BuildConfig.VERSION_NAME).onSuccess { info ->
                if (info.isNewer) {
                    dao.setSetting(SettingEntity("autopilot_pending_tag", info.tagName))
                }
            }
        }

        // 3. Evaluate Zero-Spam Opt-In MLB & MiLB Custom Alerts (only if user enabled them!)
        val alertPrefs = ProAlertPrefs.fromJson(dao.getSetting("pro_alert_prefs_json"))
        if (alertPrefs.enabled) {
            MlbStatsClient.fetchScheduleForDate(ScoreEngine.todayIso(), favIds).onSuccess { slate ->
                LiveScoreNotifier.evaluateOptInProAlerts(applicationContext, slate, favIds, alertPrefs, directory)
            }
        }

        Result.success()
    }
}

object AutopilotSyncScheduler {

    private const val WORK_NAME = "diamond_autopilot_wifi_sync"

    fun syncSchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .setRequiresBatteryNotLow(true)
            .build()

        val req = PeriodicWorkRequestBuilder<AutopilotSyncWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            req,
        )
    }
}
