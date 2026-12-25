package com.chadgeist.diamondscorekeeper.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.chadgeist.diamondscorekeeper.MainActivity
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.data.PitchRulesJson
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.PitcherRestRow
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PitchSmartArmWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = DiamondDatabase.get(context).dao()
                val allGames = dao.getAllGames().map { it.toModel() }
                val pitchRules = PitchRulesJson.decode(dao.getSetting("pitch_rules_json"))
                val rows = ScoreEngine.buildPitcherRestBoard(allGames, pitchRules)
                val views = buildRemoteViews(context, rows)
                appWidgetIds.forEach { id ->
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun pushArmBoard(
            context: Context,
            games: List<GameModel>,
            pitchRules: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
        ) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, PitchSmartArmWidgetProvider::class.java))
                if (ids.isEmpty()) return
                val rows = ScoreEngine.buildPitcherRestBoard(games, pitchRules)
                val views = buildRemoteViews(context, rows)
                ids.forEach { id -> mgr.updateAppWidget(id, views) }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            rows: List<PitcherRestRow>,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_pitch_smart)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("extra_shortcut", "scorebook")
            }
            val pi = PendingIntent.getActivity(
                context,
                922,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.ps_widget_root, pi)

            if (rows.isEmpty()) {
                views.setTextViewText(R.id.ps_widget_title, "PITCH SMART ARM BOARD")
                views.setTextViewText(R.id.ps_widget_badge, "0 OUTINGS")
                views.setTextViewText(R.id.ps_row_1, "No pitching outings logged yet")
                views.setTextViewText(R.id.ps_row_2, "Score real pitches to track required rest days")
                views.setViewVisibility(R.id.ps_row_3, View.GONE)
                views.setTextViewText(R.id.ps_widget_footer, "100% Real Data • Tap to open Scorebook")
                return views
            }

            val readyCount = rows.count { it.isEligibleToday }
            val restingCount = rows.size - readyCount
            views.setTextViewText(R.id.ps_widget_title, "PITCH SMART ARM BOARD")
            views.setTextViewText(R.id.ps_widget_badge, "$readyCount READY • $restingCount REST")

            // Show resting arms first so coaches never accidentally throw an ineligible kid, then ready arms
            val prioritized = rows.sortedWith(
                compareBy<PitcherRestRow> { it.isEligibleToday }
                    .thenByDescending { it.eligibleDate }
            ).take(3)

            fun formatRow(r: PitcherRestRow): String {
                val status = if (r.isEligibleToday) {
                    "✓ READY (${r.actualPitches}P on ${r.gameDate.takeLast(5)})"
                } else {
                    "⏳ REST TIL ${r.eligibleDate.takeLast(5)} (${r.actualPitches}P • ${r.restDays}d)"
                }
                return "#${r.number} ${r.name} — $status"
            }

            views.setTextViewText(R.id.ps_row_1, formatRow(prioritized[0]))
            if (prioritized.size >= 2) {
                views.setViewVisibility(R.id.ps_row_2, View.VISIBLE)
                views.setTextViewText(R.id.ps_row_2, formatRow(prioritized[1]))
            } else {
                views.setViewVisibility(R.id.ps_row_2, View.GONE)
            }
            if (prioritized.size >= 3) {
                views.setViewVisibility(R.id.ps_row_3, View.VISIBLE)
                views.setTextViewText(R.id.ps_row_3, formatRow(prioritized[2]))
            } else {
                views.setViewVisibility(R.id.ps_row_3, View.GONE)
            }

            views.setTextViewText(
                R.id.ps_widget_footer,
                "Tracking ${rows.size} real ${if (rows.size == 1) "pitcher" else "pitchers"} • Tap for Pitch Budget",
            )
            return views
        }
    }
}
