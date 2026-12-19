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
 * Native Pixel Watch 4 Watch Face Complication Data Source:
 * Displays Live Score, Inning/Count, or Pitch Smart Pitch-Count Gauge right on Chad's everyday watch face.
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
            2027,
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
        val inningShort = if (!st.hasActiveGame) "DSK" else if (st.isOver) "FIN" else "$halfArrow${st.inning}"
        val desc = PlainComplicationText.Builder("Diamond Scorekeeper Live Score").build()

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
                    "${st.awayShort} ${st.awayRuns} - ${st.homeRuns} ${st.homeShort} ($inningShort • ${st.balls}-${st.strikes})"
                } else {
                    "Diamond Scorekeeper Ready"
                }
                val titleTxt = if (st.hasActiveGame) "${st.pitches}P • ${st.outs} Out" else "Tap to Score"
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
