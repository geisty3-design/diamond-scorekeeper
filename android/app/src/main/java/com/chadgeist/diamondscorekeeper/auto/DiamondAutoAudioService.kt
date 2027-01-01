package com.chadgeist.diamondscorekeeper.auto

import android.media.MediaDescription
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.service.media.MediaBrowserService
import com.chadgeist.diamondscorekeeper.data.DiamondDatabase
import com.chadgeist.diamondscorekeeper.data.PitchRulesJson
import com.chadgeist.diamondscorekeeper.domain.AutoAudioBriefingTrack
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.util.BallparkAudioController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v28.0.0 Major Wave 5: Android Auto Hands-Free Gameday Audio Hub (`MediaBrowserService`).
 * Lets Chad browse and play 100%-real-data spoken post-game youth radio box-score recaps,
 * starred Phillies/Pirates & PA MiLB score briefings, and Pitch Smart / Protected-Day open
 * practice briefings safely from his car's Android Auto screen on the drive home!
 */
class DiamondAutoAudioService : MediaBrowserService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSession
    private var cachedTracks: List<AutoAudioBriefingTrack> = emptyList()
    private var currentTrackIdx: Int = 0

    override fun onCreate() {
        super.onCreate()
        mediaSession = MediaSession(this, "DiamondAutoAudioSession").apply {
            setCallback(sessionCallback)
            setPlaybackState(buildPlaybackState(PlaybackState.STATE_STOPPED))
            isActive = true
        }
        sessionToken = mediaSession.sessionToken
    }

    override fun onDestroy() {
        BallparkAudioController.stopSpeaking()
        mediaSession.isActive = false
        mediaSession.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?,
    ): BrowserRoot {
        return BrowserRoot(ROOT_ID, null)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowser.MediaItem>>,
    ) {
        if (parentId == ROOT_ID) {
            val rootFolders = mutableListOf(
                buildFolderItem(
                    mediaId = FOLDER_YOUTH,
                    title = "Youth & Local Box-Score Recaps",
                    subtitle = "Spoken radio box scores, MVPs & arm-care audits",
                ),
                buildFolderItem(
                    mediaId = FOLDER_PRO,
                    title = "Keystone PA Phillies & Pirates Briefing",
                    subtitle = "Phillies, Pirates, IronPigs, Curve & PA MiLB scores",
                ),
                buildFolderItem(
                    mediaId = FOLDER_ARM,
                    title = "Pitch Smart Rest & Open Practice Day",
                    subtitle = "Pitcher eligibility & Protected-Day-safe open window",
                ),
            )
            result.sendResult(rootFolders)
            return
        }

        result.detach()
        serviceScope.launch {
            val tracks = loadLatestCatalog()
            val items = tracks
                .filter { it.folderId == parentId }
                .map { trk ->
                    val desc = MediaDescription.Builder()
                        .setMediaId(trk.mediaId)
                        .setTitle(trk.title)
                        .setSubtitle(trk.subtitle)
                        .build()
                    MediaBrowser.MediaItem(desc, MediaBrowser.MediaItem.FLAG_PLAYABLE)
                }
                .toMutableList()
            result.sendResult(items)
        }
    }

    private suspend fun loadLatestCatalog(): List<AutoAudioBriefingTrack> = withContext(Dispatchers.IO) {
        val dao = DiamondDatabase.get(applicationContext).dao()
        val games = dao.getAllGames().map { it.toModel() }
        val pitchRules = PitchRulesJson.decode(dao.getSetting("pitch_rules_json"))
        val favIds = dao.getSetting("favorite_mlb_ids")
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: MlbStatsClient.DEFAULT_FAVORITE_CLUB_IDS
        val proSlate = runCatching {
            MlbStatsClient.fetchScheduleForDate(ScoreEngine.todayIso(), favIds).getOrDefault(emptyList())
        }.getOrDefault(emptyList())

        ScoreEngine.buildAutoAudioBriefingCatalog(
            games = games,
            pitchRules = pitchRules,
            proGames = proSlate,
            favoriteMlbIds = favIds,
        ).also { cachedTracks = it }
    }

    private fun playTrackAtIndex(index: Int) {
        val list = cachedTracks
        if (list.isEmpty()) return
        currentTrackIdx = index.coerceIn(0, list.lastIndex)
        val trk = list[currentTrackIdx]
        mediaSession.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, trk.mediaId)
                .putString(MediaMetadata.METADATA_KEY_TITLE, trk.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "Diamond Scorekeeper Audio Hub")
                .putString(MediaMetadata.METADATA_KEY_ALBUM, trk.subtitle)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, trk.durationEstimateSec * 1000L)
                .build()
        )
        mediaSession.setPlaybackState(buildPlaybackState(PlaybackState.STATE_PLAYING))
        BallparkAudioController.speak(applicationContext, trk.spokenScript)
    }

    private val sessionCallback = object : MediaSession.Callback() {
        override fun onPlay() {
            serviceScope.launch {
                if (cachedTracks.isEmpty()) loadLatestCatalog()
                playTrackAtIndex(currentTrackIdx)
            }
        }

        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
            serviceScope.launch {
                val tracks = if (cachedTracks.isEmpty()) loadLatestCatalog() else cachedTracks
                val idx = tracks.indexOfFirst { it.mediaId == mediaId }.takeIf { it >= 0 } ?: 0
                playTrackAtIndex(idx)
            }
        }

        override fun onPause() {
            BallparkAudioController.stopSpeaking()
            mediaSession.setPlaybackState(buildPlaybackState(PlaybackState.STATE_PAUSED))
        }

        override fun onStop() {
            BallparkAudioController.stopSpeaking()
            mediaSession.setPlaybackState(buildPlaybackState(PlaybackState.STATE_STOPPED))
        }

        override fun onSkipToNext() {
            serviceScope.launch {
                if (cachedTracks.isEmpty()) loadLatestCatalog()
                if (cachedTracks.isNotEmpty()) {
                    playTrackAtIndex((currentTrackIdx + 1) % cachedTracks.size)
                }
            }
        }

        override fun onSkipToPrevious() {
            serviceScope.launch {
                if (cachedTracks.isEmpty()) loadLatestCatalog()
                if (cachedTracks.isNotEmpty()) {
                    val prev = if (currentTrackIdx - 1 < 0) cachedTracks.lastIndex else currentTrackIdx - 1
                    playTrackAtIndex(prev)
                }
            }
        }
    }

    private fun buildFolderItem(mediaId: String, title: String, subtitle: String): MediaBrowser.MediaItem {
        val desc = MediaDescription.Builder()
            .setMediaId(mediaId)
            .setTitle(title)
            .setSubtitle(subtitle)
            .build()
        return MediaBrowser.MediaItem(desc, MediaBrowser.MediaItem.FLAG_BROWSABLE)
    }

    private fun buildPlaybackState(stateCode: Int): PlaybackState {
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PLAY_FROM_MEDIA_ID or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS
        return PlaybackState.Builder()
            .setActions(actions)
            .setState(stateCode, 0L, 1.0f)
            .build()
    }

    companion object {
        const val ROOT_ID = "diamond_auto_root"
        const val FOLDER_YOUTH = "folder_youth_recaps"
        const val FOLDER_PRO = "folder_pro_briefings"
        const val FOLDER_ARM = "folder_arm_care"
    }
}
