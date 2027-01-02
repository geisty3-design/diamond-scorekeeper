package com.chadgeist.diamondscorekeeper.wear

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.Column
import androidx.wear.protolayout.LayoutElementBuilders.FontStyle
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.LayoutElementBuilders.Spacer
import androidx.wear.protolayout.LayoutElementBuilders.Text
import androidx.wear.protolayout.ModifiersBuilders.Background
import androidx.wear.protolayout.ModifiersBuilders.Clickable
import androidx.wear.protolayout.ModifiersBuilders.Corner
import androidx.wear.protolayout.ModifiersBuilders.Modifiers
import androidx.wear.protolayout.ModifiersBuilders.Padding
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * v28.0.0 Major Wave 5 — Pixel Watch 4 Live Tile 2.0:
 * Displays Active Score + B-S-O + Pitch Smart Arm Gauge + Untethered Queue Status +
 * Starred Phillies/Pirates Live Score & Protected-Day-Safe Next Open Practice Date!
 */
class DiamondWearTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest,
    ): ListenableFuture<TileBuilders.Tile> {
        val st = WearStateStore.readSnapshotForTile(applicationContext)
        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RES_VER)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(buildTileLayout(st)))
            .build()
        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest,
    ): ListenableFuture<ResourceBuilders.Resources> {
        val res = ResourceBuilders.Resources.Builder()
            .setVersion(RES_VER)
            .build()
        return Futures.immediateFuture(res)
    }

    private fun buildTileLayout(st: WearLiveState): LayoutElement {
        val launchClickable = Clickable.Builder()
            .setId("open_watch_app")
            .setOnClick(
                ActionBuilders.LaunchAction.Builder()
                    .setAndroidActivity(
                        ActionBuilders.AndroidActivity.Builder()
                            .setPackageName(packageName)
                            .setClassName(WearMainActivity::class.java.name)
                            .build()
                    )
                    .build()
            )
            .build()

        val rootModifiers = Modifiers.Builder()
            .setClickable(launchClickable)
            .setBackground(
                Background.Builder()
                    .setColor(argb(0xFF090D16.toInt()))
                    .setCorner(Corner.Builder().setRadius(dp(999f)).build())
                    .build()
            )
            .setPadding(Padding.Builder().setAll(dp(14f)).build())
            .build()

        val statusLine = when {
            !st.hasActiveGame -> if (st.standaloneMode) "⌚ UNTETHERED READY" else "DIAMOND WATCH 2.0"
            st.isOver -> "FINAL"
            else -> {
                val qTag = if (st.pendingOfflineEventsCount > 0) " • ⌚+${st.pendingOfflineEventsCount}" else ""
                "${if (st.half == "top") "▲" else "▼"}${st.inning} • ${st.outs} OUT • ${st.balls}-${st.strikes}$qTag"
            }
        }

        val scoreLine = if (st.hasActiveGame) {
            "${st.awayShort} ${st.awayRuns} — ${st.homeRuns} ${st.homeShort}"
        } else {
            st.featuredProSummary.ifBlank { "Tap to Score" }
        }

        val pitchColor = when (st.pitchLevel) {
            "danger" -> 0xFFEF4444.toInt()
            "warn" -> 0xFFF59E0B.toInt()
            else -> 0xFF6EE7B7.toInt()
        }
        val armLine = if (st.hasActiveGame) {
            "${st.pitches}/${st.maxPitches}P (${st.pitchAlert.ifBlank { "OK" }})"
        } else {
            "Untethered Wrist Scorer Ready"
        }

        val footerLine = when {
            st.hasActiveGame && st.featuredProSummary.isNotBlank() -> st.featuredProSummary
            st.nextOpenPracticeIso.isNotBlank() -> "Open Day: ${st.nextOpenPracticeIso}"
            else -> "Synced w/ Pixel 10 Pro XL"
        }

        val col = Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                Text.Builder()
                    .setText(statusLine)
                    .setFontStyle(
                        FontStyle.Builder()
                            .setSize(sp(10.5f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(0xFF38BDF8.toInt()))
                            .build()
                    )
                    .build()
            )
            .addContent(Spacer.Builder().setHeight(dp(4f)).build())
            .addContent(
                Text.Builder()
                    .setText(scoreLine)
                    .setFontStyle(
                        FontStyle.Builder()
                            .setSize(sp(18.5f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(0xFFFFFFFF.toInt()))
                            .build()
                    )
                    .build()
            )
            .addContent(Spacer.Builder().setHeight(dp(4f)).build())
            .addContent(
                Text.Builder()
                    .setText(armLine)
                    .setFontStyle(
                        FontStyle.Builder()
                            .setSize(sp(11.5f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(pitchColor))
                            .build()
                    )
                    .build()
            )
            .addContent(Spacer.Builder().setHeight(dp(3f)).build())
            .addContent(
                Text.Builder()
                    .setText(footerLine)
                    .setFontStyle(
                        FontStyle.Builder()
                            .setSize(sp(10f))
                            .setColor(argb(0xFF94A3B8.toInt()))
                            .build()
                    )
                    .build()
            )
            .build()

        return LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setModifiers(rootModifiers)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(col)
            .build()
    }

    companion object {
        private const val RES_VER = "3"
    }
}
