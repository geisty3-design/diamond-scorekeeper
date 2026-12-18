package com.chadgeist.diamondscorekeeper.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.chadgeist.diamondscorekeeper.MainActivity
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DiamondScoreWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = DiamondDatabase.get(context).dao()
                val activeId = dao.getSetting("active_game_id")
                val allGames = dao.getAllGames().map { it.toModel() }
                val game = allGames.find { it.id == activeId } ?: allGames.firstOrNull()
                val st = game?.let { ScoreEngine.deriveGameState(it) }
                appWidgetIds.forEach { id ->
                    appWidgetManager.updateAppWidget(id, buildRemoteViews(context, st))
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun pushLiveState(context: Context, st: DerivedGameState?) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, DiamondScoreWidgetProvider::class.java))
                if (ids.isEmpty()) return
                val views = buildRemoteViews(context, st)
                ids.forEach { id -> mgr.updateAppWidget(id, views) }
            }
        }

        private fun buildRemoteViews(context: Context, st: DerivedGameState?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_diamond_score)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                910,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)

            if (st == null) {
                views.setTextViewText(R.id.widget_status, "DIAMOND SCOREKEEPER  •  READY")
                views.setTextViewText(R.id.widget_away_name, "Tap to start a new game")
                views.setTextViewText(R.id.widget_away_score, "—")
                views.setTextViewText(R.id.widget_home_name, "MLB • MiLB • Youth • Fastpitch")
                views.setTextViewText(R.id.widget_home_score, "—")
                views.setTextViewText(R.id.widget_footer, "100% Offline Room SQLite • Autopilot Ready")
                return views
            }

            val status = if (st.isOver) {
                "FINAL  •  ${st.endReason.uppercase()}"
            } else {
                val clutch = if (st.isHighLeverage) " 🔥" else ""
                "LIVE  •  ${if (st.half == "top") "▲ TOP" else "▼ BOT"} ${st.inning}  •  ${st.outs} OUT  •  ${st.balls}-${st.strikes}$clutch"
            }
            views.setTextViewText(R.id.widget_status, status)
            views.setTextViewText(R.id.widget_away_name, "${st.away.shortName}  ${st.away.name} (${st.away.hits}H)")
            views.setTextViewText(R.id.widget_away_score, st.away.runs.toString())
            views.setTextViewText(R.id.widget_home_name, "${st.home.shortName}  ${st.home.name} (${st.home.hits}H)")
            views.setTextViewText(R.id.widget_home_score, st.home.runs.toString())

            val footer = if (st.isOver) {
                "R/H/E: ${st.away.shortName} ${st.away.runs}-${st.away.hits}-${st.away.errors}  |  ${st.home.shortName} ${st.home.runs}-${st.home.hits}-${st.home.errors}"
            } else {
                val ab = st.currentBatter?.let { "AB: #${it.number} ${it.name.substringAfterLast(' ')}" } ?: ""
                val p = st.currentPitcher?.let { "P: #${it.number} (${st.currentPitcherStats?.pitches ?: 0}P)" } ?: ""
                val wp = "WP: ${st.away.shortName} ${st.awayWinProbPct}%"
                listOf(ab, p, wp).filter { it.isNotBlank() }.joinToString("  •  ")
            }
            views.setTextViewText(R.id.widget_footer, footer)
            return views
        }
    }
}
