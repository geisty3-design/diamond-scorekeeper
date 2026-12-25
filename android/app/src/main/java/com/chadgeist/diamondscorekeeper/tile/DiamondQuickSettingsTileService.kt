package com.chadgeist.diamondscorekeeper.tile

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.chadgeist.diamondscorekeeper.MainActivity
import com.chadgeist.diamondscorekeeper.R
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v16.0.0: Pixel 10 Pro XL Pull-Down Quick Settings Tile ("Diamond Clicker").
 * Shows live inning & score right inside the Android Quick Settings shade when a game is active,
 * and 1-tap launches directly into High-Contrast Sunlight Backstop Clicker Mode (or New Game if none).
 */
class DiamondQuickSettingsTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("extra_shortcut", "clicker")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                940,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTileState() {
        val tile = qsTile ?: return
        scope.launch {
            val summary = withContext(Dispatchers.IO) {
                runCatching {
                    val dao = DiamondDatabase.get(applicationContext).dao()
                    val activeId = dao.getSetting("active_game_id")
                    val all = dao.getAllGames().map { it.toModel() }
                    val g = all.find { it.id == activeId } ?: all.firstOrNull()
                    val st = g?.let { ScoreEngine.deriveGameState(it) }
                    if (st != null && !st.isOver) {
                        val halfArrow = if (st.half == "top") "▲" else "▼"
                        true to "${st.away.shortName} ${st.away.runs}-${st.home.runs} ${st.home.shortName} ($halfArrow${st.inning})"
                    } else {
                        false to "Sunlight Clicker"
                    }
                }.getOrDefault(false to "Sunlight Clicker")
            }

            tile.icon = Icon.createWithResource(applicationContext, R.drawable.ic_qs_diamond)
            tile.label = getString(R.string.qs_tile_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = summary.second
            }
            tile.state = if (summary.first) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }
}
