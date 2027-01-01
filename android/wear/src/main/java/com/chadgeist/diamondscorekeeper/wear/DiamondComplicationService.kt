package com.chadgeist.diamondscorekeeper.wear

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService

/**
 * Complication #1: Live Score, Inning/Count, Untethered Queue Badge & Pitch Smart Gauge (`DiamondComplicationService`)
 */
class DiamondComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val sample = WearLiveState(
            hasActiveGame = true,
            awayShort = "PHI",
            awayRuns = 4,
            homeShort = "PIT",
            homeRuns = 3,
            inning = 6,
            half = "top",
            balls = 2,
            strikes = 1,
            outs = 1,
            pitches = 58,
            maxPitches = 85,
        )
        return buildComplication(type, sample, tapAction = null)
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val st = WearStateStore.readSnapshotForTile(applicationContext)
        val launchIntent = Intent(applicationContext, WearMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            2028,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return buildComplication(request.complicationType, st, pending)
    }

    private fun buildComplication(
        type: ComplicationType,
        st: WearLiveState,
        tapAction: PendingIntent?,
    ): ComplicationData? {
        val halfArrow = if (st.half == "top") "▲" else "▼"
        val scoreShort = if (st.hasActiveGame) "${st.awayRuns}-${st.homeRuns}" else "0-0"
        val inningShort = when {
            !st.hasActiveGame -> "DSK"
            st.isOver -> "FIN"
            st.pendingOfflineEventsCount > 0 -> "⌚$halfArrow${st.inning}"
            else -> "$halfArrow${st.inning}"
        }
        val desc = PlainComplicationText.Builder("Diamond Scorekeeper Live Score & Pitch Count").build()

        return when (type) {
            ComplicationType.SHORT_TEXT -> {
                ShortTextComplicationData.Builder(
                    text = PlainComplicationText.Builder(scoreShort).build(),
                    contentDescription = desc,
                )
                    .setTitle(PlainComplicationText.Builder(inningShort).build())
                    .setTapAction(tapAction)
                    .build()
            }

            ComplicationType.LONG_TEXT -> {
                val mainTxt = if (st.hasActiveGame) {
                    val qBadge = if (st.pendingOfflineEventsCount > 0) " • +${st.pendingOfflineEventsCount}Q" else ""
                    "${st.awayShort} ${st.awayRuns} - ${st.homeRuns} ${st.homeShort} ($inningShort • ${st.balls}-${st.strikes}$qBadge)"
                } else {
                    st.featuredProSummary.ifBlank { "Diamond Scorekeeper Ready" }
                }
                val titleTxt = if (st.hasActiveGame) {
                    "${st.pitches}P • ${st.outs} Out"
                } else {
                    st.nextOpenPracticeIso.takeIf { it.isNotBlank() }?.let { "Open Practice: $it" } ?: "Tap to Score"
                }
                LongTextComplicationData.Builder(
                    text = PlainComplicationText.Builder(mainTxt).build(),
                    contentDescription = desc,
                )
                    .setTitle(PlainComplicationText.Builder(titleTxt).build())
                    .setTapAction(tapAction)
                    .build()
            }

            ComplicationType.RANGED_VALUE -> {
                val ceiling = st.maxPitches.coerceAtLeast(50).toFloat()
                val curVal = st.pitches.toFloat().coerceIn(0f, ceiling)
                RangedValueComplicationData.Builder(
                    value = curVal,
                    min = 0f,
                    max = ceiling,
                    contentDescription = desc,
                )
                    .setText(PlainComplicationText.Builder("${st.pitches}P").build())
                    .setTitle(PlainComplicationText.Builder(scoreShort).build())
                    .setTapAction(tapAction)
                    .build()
            }

            else -> null
        }
    }
}

/**
 * v28.0.0 Major Wave 5 — Complication #2:
 * Watch-Face Complication for Next Protected-Day-Safe Open Practice Date & Starred Phillies/Pirates Score!
 */
class DiamondScheduleProComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val sample = WearLiveState(
            nextOpenPracticeIso = "2026-07-11",
            featuredProSummary = "★ PHI 5-3 PIT (▲8)",
        )
        return buildProPracticeComplication(type, sample, tapAction = null)
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val st = WearStateStore.readSnapshotForTile(applicationContext)
        val launchIntent = Intent(applicationContext, WearMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            2029,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return buildProPracticeComplication(request.complicationType, st, pending)
    }

    private fun buildProPracticeComplication(
        type: ComplicationType,
        st: WearLiveState,
        tapAction: PendingIntent?,
    ): ComplicationData? {
        val openDayShort = st.nextOpenPracticeIso.takeLast(5).ifBlank { "OPEN" } // e.g., "07-11"
        val proLine = st.featuredProSummary.ifBlank {
            st.proGames.firstOrNull()?.let { "${it.awayAbbr} ${it.awayScore}-${it.homeScore} ${it.homeAbbr}" }
                ?: "★ PA Baseball"
        }
        val desc = PlainComplicationText.Builder("Next Open Practice & Starred Phillies/Pirates Score").build()

        return when (type) {
            ComplicationType.SHORT_TEXT -> {
                val topPro = st.proGames.firstOrNull()
                val shortScore = topPro?.let { "${it.awayScore}-${it.homeScore}" } ?: openDayShort
                val shortTitle = topPro?.let { "${it.awayAbbr}/${it.homeAbbr}" } ?: "PRAC"
                ShortTextComplicationData.Builder(
                    text = PlainComplicationText.Builder(shortScore).build(),
                    contentDescription = desc,
                )
                    .setTitle(PlainComplicationText.Builder(shortTitle).build())
                    .setTapAction(tapAction)
                    .build()
            }

            ComplicationType.LONG_TEXT -> {
                val pracTitle = if (st.nextOpenPracticeIso.isNotBlank()) {
                    "Next Open Day: ${st.nextOpenPracticeIso}"
                } else {
                    "Keystone PA Watch"
                }
                LongTextComplicationData.Builder(
                    text = PlainComplicationText.Builder(proLine).build(),
                    contentDescription = desc,
                )
                    .setTitle(PlainComplicationText.Builder(pracTitle).build())
                    .setTapAction(tapAction)
                    .build()
            }

            else -> null
        }
    }
}
