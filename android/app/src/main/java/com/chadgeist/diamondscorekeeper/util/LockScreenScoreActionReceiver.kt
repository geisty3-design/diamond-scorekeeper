package com.chadgeist.diamondscorekeeper.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.data.GameEntity
import com.chadgeist.diamondscorekeeper.data.PitchRulesJson
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.wearsync.WearSyncBridge
import com.chadgeist.diamondscorekeeper.widget.PitchSmartArmWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * v22.0.0 Wave 5: Rich Lock-Screen Ongoing Score Notification Action Pills (+ Ball, + Strike, Undo).
 * Processes pitches and undos straight from the Pixel 10 Pro XL lock screen or notification shade
 * without unlocking or opening the app, keeping Room, Home Widgets, Live Cast, and Pixel Watch 4 in sync.
 */
class LockScreenScoreActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_LOCK_BALL = "com.chadgeist.diamondscorekeeper.ACTION_LOCK_BALL"
        const val ACTION_LOCK_STRIKE = "com.chadgeist.diamondscorekeeper.ACTION_LOCK_STRIKE"
        const val ACTION_LOCK_UNDO = "com.chadgeist.diamondscorekeeper.ACTION_LOCK_UNDO"

        /**
         * Pure state reducer used both by [LockScreenScoreActionReceiver] and unit tests in ScoreEngineTest.
         */
        fun applyLockScreenAction(
            game: GameModel,
            action: String,
            pitchRules: PitchRulesConfig,
            autoLockPitchThresholds: Boolean = true,
        ): Triple<GameModel, BlindThumbCue, Boolean> {
            if (action == ACTION_LOCK_UNDO) {
                if (game.events.isEmpty()) {
                    return Triple(game, BlindThumbCue.NONE, false)
                }
                val popped = game.events.last()
                val updated = game.copy(
                    status = "live",
                    events = game.events.dropLast(1),
                    redoStack = game.redoStack + popped,
                    updatedAt = System.currentTimeMillis(),
                )
                return Triple(updated, BlindThumbCue.UNDO_REVERSE, true)
            }

            val prevDerived = ScoreEngine.deriveGameState(game)
            if (prevDerived.isOver) {
                return Triple(game, BlindThumbCue.NONE, false)
            }

            val pitchEvent = when (action) {
                ACTION_LOCK_BALL -> GameEvent(type = "PITCH", call = "BALL")
                ACTION_LOCK_STRIKE -> GameEvent(type = "PITCH", call = "CALLED_STRIKE")
                else -> return Triple(game, BlindThumbCue.NONE, false)
            }

            val mutEvents = (game.events + pitchEvent).toMutableList()
            var candidate = game.copy(
                events = mutEvents,
                redoStack = emptyList(),
                updatedAt = System.currentTimeMillis(),
            )
            var nextDerived = ScoreEngine.deriveGameState(candidate)

            if (autoLockPitchThresholds) {
                val lockHit = ScoreEngine.detectAutoPitchThresholdLock(prevDerived, nextDerived, pitchRules)
                if (lockHit != null) {
                    val (pid, tierMax) = lockHit
                    mutEvents.add(GameEvent(type = "FINISH_BATTER_LOCK", pitcherId = pid, lockedCount = tierMax))
                    candidate = candidate.copy(events = mutEvents.toList())
                    nextDerived = ScoreEngine.deriveGameState(candidate)
                }
            }

            val finalGame = if (nextDerived.isOver && candidate.status != "final") {
                candidate.copy(status = "final")
            } else {
                candidate
            }
            val cue = BlindThumbFeedbackController.classifyEventCue(prevDerived, nextDerived, pitchEvent)
            return Triple(finalGame, cue, true)
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in setOf(ACTION_LOCK_BALL, ACTION_LOCK_STRIKE, ACTION_LOCK_UNDO)) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val dao = DiamondDatabase.get(appCtx).dao()
                val activeId = dao.getSetting("active_game_id")
                val allGames = dao.getAllGames().map { it.toModel() }
                val game = allGames.find { it.id == activeId } ?: allGames.firstOrNull() ?: return@launch
                val pitchRules = PitchRulesJson.decode(dao.getSetting("pitch_rules_json"))
                val autoLock = (dao.getSetting("autopilot_pitch_lock") ?: "true") != "false"
                val hapticProfile = BlindThumbFeedbackController.normalizeProfile(dao.getSetting("haptic_profile"))
                val liveCastOn = dao.getSetting("live_cast_enabled") == "true"

                val (updatedGame, cue, changed) = applyLockScreenAction(
                    game = game,
                    action = action,
                    pitchRules = pitchRules,
                    autoLockPitchThresholds = autoLock,
                )
                if (!changed) return@launch

                dao.upsertGame(GameEntity.fromModel(updatedGame))
                val derived = ScoreEngine.deriveGameState(updatedGame)
                BlindThumbFeedbackController.triggerCue(appCtx, hapticProfile, cue)
                LiveScoreNotifier.update(appCtx, derived)

                val refreshedGames = allGames.map { if (it.id == updatedGame.id) updatedGame else it }
                PitchSmartArmWidgetProvider.pushArmBoard(appCtx, refreshedGames, pitchRules)
                WearSyncBridge.pushGameStateToWatch(appCtx, derived, pitchRules, refreshedGames)
                if (liveCastOn) {
                    GamedayCastPublisher.publishSnapshotAsync(updatedGame, derived)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
