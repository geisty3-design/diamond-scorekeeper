package com.chadgeist.diamondscorekeeper.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.chadgeist.diamondscorekeeper.MainActivity
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.ProAlertPrefs
import com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import com.chadgeist.diamondscorekeeper.wearsync.WearSyncBridge
import com.chadgeist.diamondscorekeeper.widget.DiamondScoreWidgetProvider
import kotlin.math.abs

data class ProAlertCandidate(
    val dedupKey: String,
    val notifId: Int,
    val title: String,
    val body: String,
)

object LiveScoreNotifier {

    private const val CHANNEL_ID = "diamond_live_score"
    private const val ALERT_CHANNEL_ID = "diamond_pro_alerts"
    private const val ALERT_PREFS = "diamond_pro_alert_dedup"
    private const val NOTIF_ID = 4105
    private const val PRO_NOTIF_ID = 4106

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Live Ballpark Scoreboard",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Silent Pixel lock-screen live game score and count"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun update(context: Context, st: DerivedGameState) {
        // Always refresh the Pixel Home-Screen Widget AND push live state to Pixel Watch 4 over Bluetooth!
        DiamondScoreWidgetProvider.pushLiveState(context, st)
        WearSyncBridge.pushGameStateToWatch(context, st)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }
        ensureChannel(context)

        val statusLabel = if (st.isOver) {
            "FINAL"
        } else {
            "${if (st.half == "top") "▲ Top" else "▼ Bot"} ${st.inning} • ${st.outs} Out • ${st.balls}-${st.strikes}"
        }
        val title = "${st.away.shortName} ${st.away.runs} — ${st.home.shortName} ${st.home.runs}  ($statusLabel)"
        val batterLine = st.currentBatter?.let { "AB: #${it.number} ${it.name}" } ?: ""
        val pitcherLine = st.currentPitcher?.let { p ->
            val pCnt = st.currentPitcherStats?.pitches ?: 0
            "P: #${p.number} ${p.name} ($pCnt P)"
        } ?: ""
        val subText = listOf(batterLine, pitcherLine).filter { it.isNotBlank() }.joinToString("  •  ")

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(subText.ifBlank { "${st.away.name} at ${st.home.name}" })
            .setOngoing(!st.isOver)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(pi)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)

        // v22.0.0 Wave 5: Rich Lock-Screen Action Pills (+ Ball, + Strike, Undo) while game is live
        if (!st.isOver) {
            val ballPi = PendingIntent.getBroadcast(
                context,
                411,
                Intent(context, LockScreenScoreActionReceiver::class.java).apply {
                    action = LockScreenScoreActionReceiver.ACTION_LOCK_BALL
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val strikePi = PendingIntent.getBroadcast(
                context,
                412,
                Intent(context, LockScreenScoreActionReceiver::class.java).apply {
                    action = LockScreenScoreActionReceiver.ACTION_LOCK_STRIKE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val undoPi = PendingIntent.getBroadcast(
                context,
                413,
                Intent(context, LockScreenScoreActionReceiver::class.java).apply {
                    action = LockScreenScoreActionReceiver.ACTION_LOCK_UNDO
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "+ Ball (${st.balls})", ballPi)
            builder.addAction(0, "+ Strike (${st.strikes})", strikePi)
            builder.addAction(0, "↶ Undo", undoPi)
        }

        val notif = builder.build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, notif)
    }

    fun cancel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID)
    }

    /**
     * Ad-Free ESPN Replacement: Pins any live/final MLB or MiLB game score directly to the
     * Pixel 10 Pro XL Lock Screen & Status Bar!
     */
    fun updatePinnedProGame(context: Context, g: ScheduledProGame) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }
        ensureChannel(context)

        val status = when {
            g.isLive && g.currentInning > 0 -> "${g.inningHalf} ${g.currentInning} • ${g.outs} Out • ${g.balls}-${g.strikes}"
            g.isFinal -> "FINAL"
            g.startTimeLocal.isNotBlank() -> g.startTimeLocal
            else -> g.statusText
        }
        val title = "${g.awayAbbr} ${g.awayScore} — ${g.homeAbbr} ${g.homeScore}  ($status)"
        val sub = buildList {
            if (g.decisionSummary.isNotBlank()) add(g.decisionSummary)
            if (g.tvBroadcast.isNotBlank()) add("TV: ${g.tvBroadcast}")
            if (g.venueName.isNotBlank()) add(g.venueName)
        }.joinToString(" • ").ifBlank { "${g.awayName} at ${g.homeName}" }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            1,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(sub)
            .setOngoing(g.isLive)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(pi)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(PRO_NOTIF_ID, notif)
    }

    fun cancelPinnedProGame(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(PRO_NOTIF_ID)
    }

    /**
     * Pure, deterministic zero-spam evaluator for opt-in Starred Organization alerts.
     * Never emits unstarred team spam; honors [ProAlertPrefs.includeAffiliateOrgs] and
     * [ProAlertPrefs.highLeverageRispAlert] (`LI >= 1.85`).
     */
    fun collectMatchingAlertCandidates(
        games: List<ScheduledProGame>,
        favoriteIds: Set<Int>,
        prefs: ProAlertPrefs,
        directory: List<MlbDirectoryClub> = emptyList(),
    ): List<ProAlertCandidate> {
        if (!prefs.enabled) return emptyList()
        val clubMap = directory.associateBy { it.mlbId }
        val starredRootOrgIds = if (prefs.includeAffiliateOrgs) {
            favoriteIds.map { favId ->
                val c = clubMap[favId]
                if (c != null && c.levelCode != "MLB" && c.parentOrgId > 0) c.parentOrgId else favId
            }.toSet()
        } else emptySet()

        fun isGameStarred(g: ScheduledProGame): Boolean {
            if (g.awayMlbId in favoriteIds || g.homeMlbId in favoriteIds) return true
            if (!prefs.includeAffiliateOrgs || starredRootOrgIds.isEmpty()) return false
            val awayParent = clubMap[g.awayMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.awayMlbId
            val homeParent = clubMap[g.homeMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.homeMlbId
            return awayParent in starredRootOrgIds || homeParent in starredRootOrgIds
        }

        val out = mutableListOf<ProAlertCandidate>()
        games.forEach { g ->
            val isStarred = isGameStarred(g)
            if (prefs.firstPitchAndFinal && isStarred) {
                if (g.isLive && g.currentInning == 1) {
                    out.add(
                        ProAlertCandidate(
                            dedupKey = "fp_${g.dateIso}_${g.gamePk}",
                            notifId = 5000 + (g.gamePk % 400).toInt(),
                            title = "⚾ First Pitch (${g.levelCode}): ${g.awayAbbr} @ ${g.homeAbbr}",
                            body = "${g.awayName} at ${g.homeName} is underway (${g.venueName}).",
                        )
                    )
                } else if (g.isFinal) {
                    out.add(
                        ProAlertCandidate(
                            dedupKey = "fin_${g.dateIso}_${g.gamePk}",
                            notifId = 5400 + (g.gamePk % 400).toInt(),
                            title = "FINAL (${g.levelCode}): ${g.awayAbbr} ${g.awayScore}, ${g.homeAbbr} ${g.homeScore}",
                            body = g.decisionSummary.ifBlank { "${g.awayName} at ${g.homeName} (${g.levelCode})" },
                        )
                    )
                }
            }

            val lateCutoff = (g.scheduledInnings - 1).coerceAtLeast(6)
            if (prefs.closeLateGame && isStarred && g.isLive && g.currentInning >= lateCutoff && abs(g.awayScore - g.homeScore) <= 2) {
                out.add(
                    ProAlertCandidate(
                        dedupKey = "close_${g.dateIso}_${g.gamePk}",
                        notifId = 5800 + (g.gamePk % 400).toInt(),
                        title = "🔥 Close Late: ${g.awayAbbr} ${g.awayScore} — ${g.homeAbbr} ${g.homeScore} (${g.inningHalf} ${g.currentInning})",
                        body = "Tight late-inning battle at ${g.venueName}.",
                    )
                )
            }

            if (prefs.highLeverageRispAlert && isStarred && g.isLive) {
                val wp = MlbStatsClient.computeProGameWinProbAndLeverage(g)
                if (wp.isHighLeverage && (g.onSecond || g.onThird)) {
                    out.add(
                        ProAlertCandidate(
                            dedupKey = "hl_${g.dateIso}_${g.gamePk}_${g.currentInning}_${g.inningHalf}",
                            notifId = 6600 + (g.gamePk % 400).toInt(),
                            title = "${wp.leverageBadge}: ${g.awayAbbr} ${g.awayScore} — ${g.homeAbbr} ${g.homeScore}",
                            body = "${g.inningHalf} ${g.currentInning} (${g.outs} Out) • ${wp.situationNote}",
                        )
                    )
                }
            }

            if (prefs.noHitterWatch && g.isLive && g.currentInning >= 6 && (g.awayHits == 0 || g.homeHits == 0)) {
                val noHitSide = if (g.awayHits == 0) "${g.homeAbbr} pitching" else "${g.awayAbbr} pitching"
                out.add(
                    ProAlertCandidate(
                        dedupKey = "nohit_${g.dateIso}_${g.gamePk}",
                        notifId = 6200 + (g.gamePk % 400).toInt(),
                        title = "🚨 No-Hit Watch (${g.inningHalf} ${g.currentInning}): ${g.awayAbbr} ${g.awayScore} — ${g.homeAbbr} ${g.homeScore}",
                        body = "$noHitSide has allowed 0 hits through ${g.currentInning - 1}+ innings!",
                    )
                )
            }
        }
        return out
    }

    /**
     * v20.0.0: Zero-Spam Opt-In MLB & MiLB Milestone Alerts for Starred Clubs & Affiliates.
     * Fires ONLY when [prefs.enabled] is explicitly turned on by the user, and deduplicates each milestone!
     */
    fun evaluateOptInProAlerts(
        context: Context,
        games: List<ScheduledProGame>,
        favoriteIds: Set<Int>,
        prefs: ProAlertPrefs,
        directory: List<MlbDirectoryClub> = emptyList(),
    ) {
        if (!prefs.enabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }
        val candidates = collectMatchingAlertCandidates(games, favoriteIds, prefs, directory)
        if (candidates.isEmpty()) return

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(ALERT_CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    ALERT_CHANNEL_ID,
                    "Starred MLB & MiLB Milestones",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Zero-spam alerts strictly for your starred MLB & MiLB clubs"
                }
            )
        }

        val dedup = context.getSharedPreferences(ALERT_PREFS, Context.MODE_PRIVATE)
        candidates.forEach { cand ->
            fireOnce(
                context = context,
                nm = nm,
                dedup = dedup,
                key = cand.dedupKey,
                notifId = cand.notifId,
                title = cand.title,
                body = cand.body,
            )
        }
    }

    private fun fireOnce(
        context: Context,
        nm: NotificationManager,
        dedup: android.content.SharedPreferences,
        key: String,
        notifId: Int,
        title: String,
        body: String,
    ) {
        if (dedup.getBoolean(key, false)) return
        dedup.edit().putBoolean(key, true).apply()
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(notifId, n)
    }
}
