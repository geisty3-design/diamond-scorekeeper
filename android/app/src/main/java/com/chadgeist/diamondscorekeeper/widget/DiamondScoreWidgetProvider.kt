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
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import com.chadgeist.diamondscorekeeper.wearsync.WearSyncBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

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
                val featuredPro = WearSyncBridge.peekFeaturedProGame()
                appWidgetIds.forEach { id ->
                    appWidgetManager.updateAppWidget(id, buildRemoteViews(context, st, featuredPro))
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun pushLiveState(
            context: Context,
            st: DerivedGameState?,
            featuredPro: ScheduledProGame? = WearSyncBridge.peekFeaturedProGame(),
        ) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, DiamondScoreWidgetProvider::class.java))
                if (ids.isEmpty()) return
                val views = buildRemoteViews(context, st, featuredPro)
                ids.forEach { id -> mgr.updateAppWidget(id, views) }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            st: DerivedGameState?,
            featuredPro: ScheduledProGame?,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_diamond_score)

            // Prefer live local game first; if no live local game and a starred Pro MLB/MiLB game is active/today, surface it!
            val showPro = (st == null || (st.isOver && featuredPro?.isLive == true)) && featuredPro != null
            val shortcutTarget = when {
                showPro -> "pro_hub"
                st != null && !st.isOver -> "live"
                else -> ""
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (shortcutTarget.isNotBlank()) putExtra("extra_shortcut", shortcutTarget)
            }
            val pi = PendingIntent.getActivity(
                context,
                910,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)

            if (showPro && featuredPro != null) {
                val hdr = when {
                    featuredPro.isLive && featuredPro.currentInning > 0 ->
                        "★ PRO LIVE  •  ${featuredPro.levelCode}  •  ${featuredPro.inningHalf.uppercase()} ${featuredPro.currentInning} (${featuredPro.outs} OUT)"
                    featuredPro.isFinal ->
                        "★ PRO FINAL  •  ${featuredPro.levelCode}  •  OFFICIAL MLB BOX"
                    else ->
                        "★ PRO SLATE  •  ${featuredPro.levelCode}  •  ${featuredPro.startTimeLocal.ifBlank { featuredPro.statusText }}"
                }
                views.setTextViewText(R.id.widget_status, hdr)
                views.setTextViewText(R.id.widget_away_name, "${featuredPro.awayAbbr}  ${featuredPro.awayName}")
                views.setTextViewText(
                    R.id.widget_away_score,
                    if (featuredPro.isLive || featuredPro.isFinal) featuredPro.awayScore.toString() else "—",
                )
                views.setTextViewText(R.id.widget_home_name, "${featuredPro.homeAbbr}  ${featuredPro.homeName}")
                views.setTextViewText(
                    R.id.widget_home_score,
                    if (featuredPro.isLive || featuredPro.isFinal) featuredPro.homeScore.toString() else "—",
                )
                val venueLine = featuredPro.venueName.ifBlank { "Tap for Live Box Score & Pitch Feed" }
                views.setTextViewText(R.id.widget_footer, "$venueLine  •  Tap for Pro Hub")
                return views
            }

            if (st == null) {
                val today = LocalDate.now()
                val nextCampYear = if (today.monthValue > 2 || (today.monthValue == 2 && today.dayOfMonth > 12)) {
                    today.year + 1
                } else {
                    today.year
                }
                val campDate = LocalDate.of(nextCampYear, 2, 12)
                val openingDay = LocalDate.of(
                    if (today.isAfter(LocalDate.of(today.year, 3, 27))) today.year + 1 else today.year,
                    3,
                    26,
                )
                val campDays = ChronoUnit.DAYS.between(today, campDate).coerceAtLeast(0)
                val openDays = ChronoUnit.DAYS.between(today, openingDay).coerceAtLeast(0)

                views.setTextViewText(R.id.widget_status, "DIAMOND SCOREKEEPER  •  READY")
                views.setTextViewText(R.id.widget_away_name, "Pitchers & Catchers Report")
                views.setTextViewText(R.id.widget_away_score, "${campDays}d")
                views.setTextViewText(R.id.widget_home_name, "MLB Opening Day Countdown")
                views.setTextViewText(R.id.widget_home_score, "${openDays}d")
                views.setTextViewText(R.id.widget_footer, "Tap to score a ballgame or browse MLB/MiLB")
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
