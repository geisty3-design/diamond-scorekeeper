package com.chadgeist.diamondscorekeeper.wearsync

import com.chadgeist.diamondscorekeeper.BuildConfig
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.data.GameEntity
import com.chadgeist.diamondscorekeeper.data.PitchRulesJson
import com.chadgeist.diamondscorekeeper.data.SettingEntity
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.RunnerMove
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.network.AppUpdater
import com.chadgeist.diamondscorekeeper.util.BallparkAudioController
import com.chadgeist.diamondscorekeeper.util.BallparkDjController
import com.chadgeist.diamondscorekeeper.util.GamedayCastPublisher
import com.chadgeist.diamondscorekeeper.util.LiveScoreNotifier
import com.chadgeist.diamondscorekeeper.util.VoiceScoreAction
import com.chadgeist.diamondscorekeeper.widget.DiamondScoreWidgetProvider
import com.chadgeist.diamondscorekeeper.widget.PitchSmartArmWidgetProvider
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Background WearableListenerService on the Pixel 10 Pro XL that processes scoring commands
 * tapped on the Pixel Watch 4 even while the phone is locked inside Chad's pocket!
 */
class PhoneWearListenerService : WearableListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != WearSyncBridge.PATH_CMD) return
        val raw = runCatching { String(messageEvent.data, Charsets.UTF_8) }.getOrDefault("")
        if (raw.isBlank()) return

        scope.launch {
            handleWatchCommand(raw)
        }
    }

    private suspend fun handleWatchCommand(rawJson: String) {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        val cmd = obj.optString("cmd", "")
        val dao = DiamondDatabase.get(applicationContext).dao()
        val reportedWatchVersion = obj.optString("watchVersion", "").trim()
        if (reportedWatchVersion.isNotBlank()) {
            dao.setSetting(SettingEntity("paired_watch_version", reportedWatchVersion))
        }

        if (cmd == "REQUEST_SYNC" || cmd == "REFRESH_PRO_SLATE") {
            WearSyncBridge.pushLatestDatabaseGameToWatch(
                context = applicationContext,
                refreshProIfEmpty = cmd == "REFRESH_PRO_SLATE",
            )
            return
        }

        if (cmd == "DJ_TRIGGER") {
            val stinger = obj.optString("stinger", "charge")
            when (stinger) {
                "stop" -> BallparkDjController.fadeOutAndStop()
                "inning_break_mix" -> BallparkDjController.playInningBreakMix(applicationContext)
                "walkup_pa" -> {
                    val activeId = dao.getSetting("active_game_id")
                    val allGames = dao.getAllGames().map { it.toModel() }
                    val g = allGames.find { it.id == activeId } ?: allGames.firstOrNull()
                    val st = g?.let { ScoreEngine.deriveGameState(it) }
                    val batter = st?.currentBatter
                    if (st != null && batter != null) {
                        BallparkDjController.playFullWalkupWithPaIntro(applicationContext, st.offense.name, batter)
                    } else {
                        BallparkDjController.playStinger(applicationContext, "hype_beat")
                    }
                }
                else -> BallparkDjController.playStinger(applicationContext, stinger)
            }
            return
        }

        if (cmd == "REQUEST_WATCH_OTA") {
            val repo = dao.getSetting("github_repo")?.ifBlank { AppUpdater.DEFAULT_REPO } ?: AppUpdater.DEFAULT_REPO
            val info = AppUpdater.checkLatestRelease(repo, BuildConfig.VERSION_NAME).getOrNull() ?: return
            if (info.watchApkDownloadUrl.isNotBlank()) {
                AppUpdater.downloadApkToCache(
                    context = applicationContext,
                    downloadUrl = info.watchApkDownloadUrl,
                    targetFileName = "DiamondScorekeeper-pixelwatch4.apk",
                    onProgress = {},
                ).onSuccess { apkFile ->
                    WearSyncBridge.pushWatchApkOverBluetoothChannel(applicationContext, apkFile)
                }
            }
            return
        }

        val activeId = dao.getSetting("active_game_id")
        val pitchRules = PitchRulesJson.decode(dao.getSetting("pitch_rules_json"))
        val allGames = dao.getAllGames().map { it.toModel() }

        // v28.0.0 Major Wave 5: Untethered Standalone Pixel Watch 4 Offline Full-Game Queue Auto-Merge!
        if (cmd == "STANDALONE_BATCH_SYNC") {
            val batchId = obj.optString("batchId", "").trim()
            val autoLock = (dao.getSetting("autopilot_pitch_lock") ?: "true") != "false"
            val baseGame = allGames.find { it.id == activeId } ?: allGames.firstOrNull { it.status != "final" }
            val (mergedGame, _) = ScoreEngine.mergeStandaloneWatchEventsIntoGame(
                baseGame = baseGame,
                watchBatchJson = obj,
                pitchRules = pitchRules,
                autoLockPitchThresholds = autoLock,
            )
            dao.upsertGame(GameEntity.fromModel(mergedGame))
            dao.setSetting(SettingEntity("active_game_id", mergedGame.id))
            val mergedDerived = ScoreEngine.deriveGameState(mergedGame)
            LiveScoreNotifier.update(applicationContext, mergedDerived)
            DiamondScoreWidgetProvider.pushLiveState(applicationContext, mergedDerived)
            val refreshedGames = dao.getAllGames().map { it.toModel() }
            PitchSmartArmWidgetProvider.pushArmBoard(applicationContext, refreshedGames, pitchRules)
            WearSyncBridge.pushGameStateToWatch(
                context = applicationContext,
                st = mergedDerived,
                pitchRules = pitchRules,
                allGames = refreshedGames,
                ackedWatchBatchId = batchId,
            )
            if (dao.getSetting("live_cast_enabled") == "true") {
                GamedayCastPublisher.publishSnapshotAsync(mergedGame, mergedDerived)
            }
            return
        }

        val game = allGames.find { it.id == activeId } ?: allGames.firstOrNull() ?: run {
            WearSyncBridge.pushGameStateToWatch(applicationContext, null, pitchRules)
            return
        }

        if (cmd == "UNDO") {
            if (game.events.isNotEmpty()) {
                val popped = game.events.last()
                val updated = game.copy(
                    status = "live",
                    events = game.events.dropLast(1),
                    redoStack = game.redoStack + popped,
                    updatedAt = System.currentTimeMillis(),
                )
                dao.upsertGame(GameEntity.fromModel(updated))
                val st = ScoreEngine.deriveGameState(updated)
                LiveScoreNotifier.update(applicationContext, st)
                WearSyncBridge.pushGameStateToWatch(applicationContext, st, pitchRules)
            }
            return
        }

        if (cmd == "REDO") {
            if (game.redoStack.isNotEmpty()) {
                val restored = game.redoStack.last()
                val cand = game.copy(
                    events = game.events + restored,
                    redoStack = game.redoStack.dropLast(1),
                    updatedAt = System.currentTimeMillis(),
                )
                val st = ScoreEngine.deriveGameState(cand)
                val updated = if (st.isOver) cand.copy(status = "final") else cand
                dao.upsertGame(GameEntity.fromModel(updated))
                LiveScoreNotifier.update(applicationContext, st)
                WearSyncBridge.pushGameStateToWatch(applicationContext, st, pitchRules)
            }
            return
        }

        val prevDerived = ScoreEngine.deriveGameState(game)
        val liveCastOn = dao.getSetting("live_cast_enabled") == "true"

        if (cmd == "VOICE") {
            val phrase = obj.optString("phrase", "")
            when (val act = BallparkAudioController.parseVoiceCommand(phrase)) {
                is VoiceScoreAction.Undo -> {
                    if (game.events.isNotEmpty()) {
                        val popped = game.events.last()
                        val updated = game.copy(
                            status = "live",
                            events = game.events.dropLast(1),
                            redoStack = game.redoStack + popped,
                            updatedAt = System.currentTimeMillis(),
                        )
                        dao.upsertGame(GameEntity.fromModel(updated))
                        val st = ScoreEngine.deriveGameState(updated)
                        LiveScoreNotifier.update(applicationContext, st)
                        WearSyncBridge.pushGameStateToWatch(applicationContext, st, pitchRules)
                        if (liveCastOn) GamedayCastPublisher.publishSnapshotAsync(updated, st)
                    }
                    return
                }
                is VoiceScoreAction.EndHalf -> {
                    handleWatchCommand(JSONObject().put("cmd", "END_HALF").toString())
                    return
                }
                is VoiceScoreAction.Pitch -> {
                    handleWatchCommand(
                        JSONObject()
                            .put("cmd", "PITCH")
                            .put("call", act.call)
                            .put("pitchType", act.pitchType)
                            .put("velocityMph", act.velocityMph)
                            .toString()
                    )
                    return
                }
                is VoiceScoreAction.Play -> {
                    handleWatchCommand(
                        JSONObject()
                            .put("cmd", "QUICK_PLAY")
                            .put("code", act.code)
                            .put("zone", act.zone)
                            .put("notation", act.notation)
                            .toString()
                    )
                    return
                }
                is VoiceScoreAction.Runner -> {
                    val runnerEv = BallparkAudioController.resolveRunnerVoiceEvent(act, prevDerived) ?: return
                    val mutEvs = (game.events + runnerEv).toMutableList()
                    val cand = game.copy(events = mutEvs, redoStack = emptyList(), updatedAt = System.currentTimeMillis())
                    val der = ScoreEngine.deriveGameState(cand)
                    val fin = if (der.isOver && cand.status != "final") cand.copy(status = "final") else cand
                    dao.upsertGame(GameEntity.fromModel(fin))
                    LiveScoreNotifier.update(applicationContext, der)
                    val refreshed = dao.getAllGames().map { it.toModel() }
                    PitchSmartArmWidgetProvider.pushArmBoard(applicationContext, refreshed, pitchRules)
                    WearSyncBridge.pushGameStateToWatch(applicationContext, der, pitchRules, refreshed)
                    if (liveCastOn) GamedayCastPublisher.publishSnapshotAsync(fin, der)
                    return
                }
                is VoiceScoreAction.Unrecognized -> return
            }
        }

        val newEvent: GameEvent = when (cmd) {
            "PITCH" -> {
                BallparkDjController.autoFadeIfInningBreak()
                GameEvent(
                    type = "PITCH",
                    call = obj.optString("call", "BALL"),
                    pitchType = obj.optString("pitchType", ""),
                    velocityMph = obj.optInt("velocityMph", 0),
                )
            }
            "FIRST_PITCH" -> GameEvent(type = "FIRST_PITCH_STAMP", epochMs = System.currentTimeMillis())
            "QUICK_PLAY" -> {
                BallparkDjController.autoFadeIfInningBreak()
                val code = obj.optString("code", "1B")
                val zone = obj.optString("zone", "")
                val notation = obj.optString("notation", "")
                val baseEv = ScoreEngine.buildAutoPlayEvent(code, prevDerived, fromQuickMode = false)
                val coords = if (zone.isNotBlank()) {
                    ScoreEngine.defaultSprayCoordsForZone(zone, code in setOf("2B", "3B", "HR"))
                } else null
                baseEv.copy(
                    location = zone.ifBlank { baseEv.location },
                    notation = notation.ifBlank { baseEv.notation },
                    sprayX = coords?.first ?: baseEv.sprayX,
                    sprayY = coords?.second ?: baseEv.sprayY,
                )
            }
            "STEAL_LEAD" -> {
                val leadBase = listOf(3, 2, 1).firstOrNull { prevDerived.bases[it] != null } ?: return
                val nextBase = (leadBase + 1).coerceAtMost(4)
                GameEvent(
                    type = "RUNNER_EVENT",
                    action = "SB",
                    runnerMoves = listOf(RunnerMove(leadBase, nextBase, scored = nextBase == 4)),
                )
            }
            "BOOTH" -> GameEvent(
                type = "BOOTH_ADJUST",
                target = obj.optString("target", "AWAY_RUN"),
                delta = obj.optInt("delta", 1),
            )
            "END_HALF" -> GameEvent(type = "END_HALF")
            else -> return
        }

        val mutEvents = (game.events + newEvent).toMutableList()
        var candidate = game.copy(
            events = mutEvents,
            redoStack = emptyList(),
            updatedAt = System.currentTimeMillis(),
        )
        var derived = ScoreEngine.deriveGameState(candidate)

        // Apply Little League Reg VI(c) Auto Pitch-Threshold Lock even when scored from the watch!
        val autoLock = (dao.getSetting("autopilot_pitch_lock") ?: "true") != "false"
        if (autoLock && newEvent.type in setOf("PITCH", "PLAY")) {
            ScoreEngine.detectAutoPitchThresholdLock(prevDerived, derived, pitchRules)?.let { (pid, tierMax) ->
                mutEvents.add(GameEvent(type = "FINISH_BATTER_LOCK", pitcherId = pid, lockedCount = tierMax))
                candidate = candidate.copy(events = mutEvents.toList())
                derived = ScoreEngine.deriveGameState(candidate)
            }
        }

        val finalGame = if (derived.isOver && candidate.status != "final") {
            candidate.copy(status = "final")
        } else candidate

        dao.upsertGame(GameEntity.fromModel(finalGame))
        LiveScoreNotifier.update(applicationContext, derived)
        val refreshedGames = dao.getAllGames().map { it.toModel() }
        PitchSmartArmWidgetProvider.pushArmBoard(applicationContext, refreshedGames, pitchRules)
        WearSyncBridge.pushGameStateToWatch(applicationContext, derived, pitchRules, refreshedGames)
        if (liveCastOn) {
            GamedayCastPublisher.publishSnapshotAsync(finalGame, derived)
        }
    }
}
