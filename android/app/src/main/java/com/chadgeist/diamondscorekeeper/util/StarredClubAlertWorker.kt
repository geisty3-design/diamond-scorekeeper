package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.data.SettingEntity
import com.chadgeist.diamondscorekeeper.domain.ProAlertPrefs
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * v20.0.0 Wave 3: Dedicated 15-Minute Lightweight Starred-Organization Score & Close-Game Worker.
 * Runs ONLY when Chad explicitly turns ON [ProAlertPrefs.enabled] (off by default, zero spam!).
 * Checks live MLB & MiLB games strictly for starred organizations (Phillies, Pirates, IronPigs, Curve, etc.)
 * and dispatches deduplicated First-Pitch, Final-Score, Close Late-Inning, and High-Leverage RISP alerts.
 */
class StarredClubAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val dao = DiamondDatabase.get(applicationContext).dao()
        val alertPrefs = ProAlertPrefs.fromJson(dao.getSetting("pro_alert_prefs_json"))
        if (!alertPrefs.enabled) {
            return@withContext Result.success()
        }

        val favRaw = dao.getSetting("favorite_mlb_ids").orEmpty()
        val favIds = favRaw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
            .ifEmpty { MlbStatsClient.DEFAULT_FAVORITE_CLUB_IDS }

        val directory = if (alertPrefs.includeAffiliateOrgs) {
            MlbStatsClient.fetchClubDirectory().getOrElse { MlbStatsClient.offlineMlbDirectory() }
        } else {
            MlbStatsClient.offlineMlbDirectory()
        }

        val today = ScoreEngine.todayIso()
        MlbStatsClient.fetchScheduleForDate(today, favIds).onSuccess { slate ->
            LiveScoreNotifier.evaluateOptInProAlerts(
                context = applicationContext,
                games = slate,
                favoriteIds = favIds,
                prefs = alertPrefs,
                directory = directory,
            )
            dao.setSetting(
                SettingEntity(
                    "pro_alerts_last_worker_check",
                    "${System.currentTimeMillis()}|Checked ${slate.size} official games ($today)",
                )
            )
        }

        Result.success()
    }
}

object StarredClubAlertScheduler {

    private const val PERIODIC_WORK_NAME = "diamond_starred_club_live_alerts"
    private const val IMMEDIATE_WORK_NAME = "diamond_starred_club_live_alerts_now"

    fun syncSchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val req = PeriodicWorkRequestBuilder<StarredClubAlertWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            req,
        )
    }

    fun runImmediateCheckNow(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = OneTimeWorkRequestBuilder<StarredClubAlertWorker>()
            .setConstraints(constraints)
            .build()
        wm.enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            req,
        )
    }
}
