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
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import com.chadgeist.diamondscorekeeper.wearsync.WearSyncBridge
import com.chadgeist.diamondscorekeeper.widget.DiamondScoreWidgetProvider

object LiveScoreNotifier {

    private const val CHANNEL_ID = "diamond_live_score"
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

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(subText.ifBlank { "${st.away.name} at ${st.home.name}" })
            .setOngoing(!st.isOver)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(pi)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()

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
}
