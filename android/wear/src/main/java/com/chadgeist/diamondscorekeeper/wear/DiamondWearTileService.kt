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
 * Quick-Glance Live Ballpark Scoreboard Tile for Pixel Watch 4.
 * Swipe once from your watch face to check score, count, and pitch count, or tap to open the wrist scorepad!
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
                    .setColor(argb(0xFF0A2118.toInt()))
                    .setCorner(Corner.Builder().setRadius(dp(999f)).build())
                    .build()
            )
            .setPadding(Padding.Builder().setAll(dp(16f)).build())
            .build()

        val statusLine = when {
            !st.hasActiveGame -> "DIAMOND WATCH"
            st.isOver -> "FINAL"
            else -> "${if (st.half == "top") "▲" else "▼"}${st.inning} • ${st.outs} OUT • ${st.balls}-${st.strikes}"
        }

        val scoreLine = if (st.hasActiveGame) {
            "${st.awayShort} ${st.awayRuns} — ${st.homeRuns} ${st.homeShort}"
        } else {
            "Tap to Score"
        }

        val subLine = if (st.hasActiveGame) {
            "${st.pitches}P (${st.pitchAlert.ifBlank { "Live" }})"
        } else {
            "Synced w/ Pixel 10"
        }

        val col = Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                Text.Builder()
                    .setText(statusLine)
                    .setFontStyle(
                        FontStyle.Builder()
                            .setSize(sp(11f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(0xFFF3BE58.toInt()))
                            .build()
                    )
                    .build()
            )
            .addContent(Spacer.Builder().setHeight(dp(6f)).build())
            .addContent(
                Text.Builder()
                    .setText(scoreLine)
                    .setFontStyle(
                        FontStyle.Builder()
                            .setSize(sp(20f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(0xFFFFFFFF.toInt()))
                            .build()
                    )
                    .build()
            )
            .addContent(Spacer.Builder().setHeight(dp(6f)).build())
            .addContent(
                Text.Builder()
                    .setText(subLine)
                    .setFontStyle(
                        FontStyle.Builder()
                            .setSize(sp(12f))
                            .setColor(argb(0xFF6EE7B7.toInt()))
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
        private const val RES_VER = "1"
    }
}
