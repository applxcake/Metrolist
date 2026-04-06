package com.metrolist.music.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import com.metrolist.android.MainActivity
import com.metrolist.music.R
import com.metrolist.music.constants.EnableDiscordRPCKey
import com.metrolist.music.discord.DiscordGatewayClient
import com.metrolist.music.discord.DiscordPresenceMapper
import com.metrolist.music.discord.DiscordTokenManager
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.get
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
class MusicService : Service() {
    private val binder = MusicBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val discordScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var player: ExoMusicPlayer
        private set
    private var mediaSession: MediaSession? = null
    private val notificationId = 1
    private val channelId = "music_playback"

    private var discordClient: DiscordGatewayClient? = null
    private var discordTokenManager: DiscordTokenManager? = null
    private var pauseToleranceJob: Job? = null
    private var discordUpdateJob: Job? = null
    private var discordPreferenceJob: Job? = null
    private var discordPresenceObserverJob: Job? = null
    private val PAUSE_TOLERANCE_MS = 30_000L

    inner class MusicBinder : Binder() {
        fun getService(): MusicService = this@MusicService
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoMusicPlayer()
        player.initialize(this)
        createNotificationChannel()
        setupMediaSession()
        startPlaybackObserver()
        initializeDiscord()
    }

    override fun onBind(intent: Intent): IBinder {
        return binder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> player.resume()
            ACTION_PAUSE -> player.pause()
            ACTION_NEXT -> player.skipToNext()
            ACTION_PREVIOUS -> player.skipToPrevious()
        }
        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Music Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows currently playing music"
                setShowBadge(false)
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun setupMediaSession() {
        val exoPlayer = player.exoPlayerInstance ?: return

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setCallback(object : MediaSession.Callback {
            })
            .build()
    }

    private var isForeground = false

    private fun startPlaybackObserver() {
        serviceScope.launch {
            player.isPlaying.collectLatest { isPlaying ->
                if (isPlaying && !isForeground) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        startForeground(notificationId, buildNotification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
                    } else {
                        startForeground(notificationId, buildNotification())
                    }
                    isForeground = true
                } else if (!isPlaying && isForeground) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                    isForeground = false
                    updateNotification()
                }
            }
        }

        serviceScope.launch {
            player.currentSong.collectLatest { song ->
                song?.let { updateNotification() }
            }
        }
    }

    private fun startDiscordPresenceObserver() {
        discordPresenceObserverJob?.cancel()
        discordPresenceObserverJob = discordScope.launch {
            combine(
                player.currentSong.filterNotNull(),
                player.isPlaying,
                player.duration
            ) { song, isPlaying, duration ->
                Triple(song, isPlaying, duration)
            }.distinctUntilChanged().collectLatest { (song, isPlaying, duration) ->
                if (!isPlaying) {
                    pauseToleranceJob?.cancel()
                    sendPresenceUpdate(song, duration, paused = true)
                    pauseToleranceJob = discordScope.launch {
                        delay(PAUSE_TOLERANCE_MS)
                        discordClient?.clearPresence()
                    }
                } else {
                    pauseToleranceJob?.cancel()
                    sendPresenceUpdate(song, duration, paused = false)
                }
            }
        }
    }

    private fun sendPresenceUpdate(song: SongItem, duration: Long, paused: Boolean) {
        val client = discordClient ?: return

        discordUpdateJob?.cancel()
        discordUpdateJob = discordScope.launch {
            try {
                val currentPosition = player.currentPosition.value
                Log.d("DiscordRPC", "Updating presence: ${song.title} by ${song.artists.joinToString(", ") { it.name }} (paused=$paused, pos=${currentPosition}ms, dur=${duration}ms)")

                val activity = DiscordPresenceMapper.mapToActivity(
                    song = song,
                    currentPositionMs = currentPosition,
                    durationMs = duration,
                    paused = paused
                )
                client.updatePresence(activity)
            } catch (e: Exception) {
                Log.e("DiscordRPC", "Failed to update presence", e)
            }
        }
    }

    private fun buildNotification(): Notification {
        val song = player.currentSong.value

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseAction = if (player.isPlaying.value) {
            NotificationCompat.Action(
                R.drawable.ic_widget_pause,
                "Pause",
                createServiceActionIntent(ACTION_PAUSE)
            )
        } else {
            NotificationCompat.Action(
                R.drawable.ic_widget_play,
                "Play",
                createServiceActionIntent(ACTION_PLAY)
            )
        }

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle(song?.title ?: "Unknown")
            .setContentText(song?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist")
            .setSmallIcon(R.drawable.ic_dynamic_icon)
            .setContentIntent(pendingIntent)
            .setOngoing(player.isPlaying.value)
            .addAction(
                NotificationCompat.Action(
                    R.drawable.ic_widget_skip_previous,
                    "Previous",
                    createServiceActionIntent(ACTION_PREVIOUS)
                )
            )
            .addAction(playPauseAction)
            .addAction(
                NotificationCompat.Action(
                    R.drawable.media3_icon_skip_forward,
                    "Next",
                    createServiceActionIntent(ACTION_NEXT)
                )
            )
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(song?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist")
            )
            .build()
    }

    private fun updateNotification() {
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(notificationId, buildNotification())
    }

    private fun createServiceActionIntent(action: String): PendingIntent {
        val intent = Intent(this, MusicService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this, action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun startDiscordPreferenceWatcher() {
        discordPreferenceJob?.cancel()
        discordPreferenceJob = discordScope.launch {
            dataStore.data
                .filterNotNull()
                .map { it[EnableDiscordRPCKey] ?: false }
                .distinctUntilChanged()
                .collectLatest { enabled ->
                    if (enabled && discordClient == null) {
                        waitForTokenAndConnect()
                    } else if (!enabled) {
                        disconnectDiscordClient()
                    }
                }
        }
    }

    private suspend fun waitForTokenAndConnect() {
        val tokenManager = DiscordTokenManager(this@MusicService)
        var waitedMs = 0L
        val maxWaitMs = 5 * 60 * 1000L
        while (discordClient == null && waitedMs < maxWaitMs) {
            if (tokenManager.hasToken()) {
                connectDiscordClient()
                return
            }
            delay(2000)
            waitedMs += 2000
        }
    }

    private suspend fun connectDiscordClient() {
        if (discordClient != null) return

        try {
            val tokenManager = DiscordTokenManager(this@MusicService)
            if (!tokenManager.hasToken()) return

            val client = DiscordGatewayClient(this@MusicService, tokenManager)
            client.registerNetworkCallback()
            client.connect()
            Log.d("DiscordRPC", "Discord client connected")

            discordTokenManager = tokenManager
            discordClient = client

            startDiscordPresenceObserver()

            player.currentSong.value?.let { song ->
                if (player.isPlaying.value) {
                    sendPresenceUpdate(song, player.duration.value, paused = false)
                }
            }
        } catch (e: Exception) {
            Log.e("DiscordRPC", "Failed to connect Discord client", e)
            discordClient = null
            discordTokenManager = null
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        discordScope.launch {
            delay(10_000)
            if (discordClient == null && (dataStore[EnableDiscordRPCKey] ?: false)) {
                connectDiscordClient()
            }
        }
    }

    private fun disconnectDiscordClient() {
        pauseToleranceJob?.cancel()
        discordUpdateJob?.cancel()
        discordPresenceObserverJob?.cancel()
        val client = discordClient
        if (client != null) {
            client.clearPresence()
            client.disconnect()
            discordClient = null
        }
        discordTokenManager = null
        Log.d("DiscordRPC", "Discord client disconnected")
    }

    private fun initializeDiscord() {
        discordScope.launch {
            try {
                val enabled = dataStore[EnableDiscordRPCKey] ?: false
                if (enabled) {
                    val tokenManager = DiscordTokenManager(this@MusicService)
                    if (tokenManager.hasToken()) {
                        discordTokenManager = tokenManager
                        val client = DiscordGatewayClient(this@MusicService, tokenManager)
                        client.registerNetworkCallback()
                        client.connect()
                        discordClient = client
                        Log.d("DiscordRPC", "Discord client initialized and connected")
                        startDiscordPresenceObserver()
                    }
                }
            } catch (e: Exception) {
                Log.e("DiscordRPC", "Failed to initialize Discord", e)
            }
            startDiscordPreferenceWatcher()
        }
    }

    private fun cleanupDiscord() {
        pauseToleranceJob?.cancel()
        discordUpdateJob?.cancel()
        discordPreferenceJob?.cancel()
        discordPresenceObserverJob?.cancel()
        try {
            discordClient?.disconnect()
        } catch (_: Exception) {
        }
        discordClient = null
        discordTokenManager?.cleanup()
        discordTokenManager = null
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanupDiscord()
        discordScope.cancel()
        serviceScope.cancel()
        mediaSession?.release()
        player.release()
    }

    fun playSong(song: SongItem, url: String) {
        if (url.isBlank()) {
            serviceScope.launch {
                val streamUrl = fetchStreamUrl(song.id)
                if (streamUrl.isNotBlank()) {
                    player.play(song, streamUrl)
                }
            }
        } else {
            player.play(song, url)
        }
    }

    fun playQueue(songs: List<SongItem>, startIndex: Int = 0) {
        serviceScope.launch {
            val mediaItems = mutableListOf<MediaItem>()
            val validSongs = mutableListOf<SongItem>()

            songs.forEach { song ->
                val streamUrl = fetchStreamUrl(song.id)
                if (streamUrl.isNotBlank()) {
                    validSongs.add(song)
                    mediaItems.add(
                        MediaItem.Builder()
                            .setMediaId(song.id)
                            .setUri(streamUrl)
                            .setMediaMetadata(
                                androidx.media3.common.MediaMetadata.Builder()
                                    .setTitle(song.title)
                                    .setArtist(song.artists.joinToString(", ") { it.name })
                                    .setAlbumTitle(song.album?.name)
                                    .setArtworkUri(song.thumbnail?.let { android.net.Uri.parse(it) })
                                    .build()
                            )
                            .build()
                    )
                }
            }

            if (mediaItems.isNotEmpty()) {
                val validStartIndex = startIndex.coerceIn(0, mediaItems.size - 1)
                player.playQueueItems(mediaItems, validSongs, validStartIndex)
            }
        }
    }

    private suspend fun fetchStreamUrl(videoId: String): String = withContext(Dispatchers.IO) {
        try {
            GlobalYouTubeRepository.instance.getStreamUrl(videoId) ?: ""
        } catch (e: Exception) {
            Log.e("MusicService", "Failed to fetch stream URL for $videoId", e)
            ""
        }
    }

    companion object {
        const val ACTION_PLAY = "action_play"
        const val ACTION_PAUSE = "action_pause"
        const val ACTION_NEXT = "action_next"
        const val ACTION_PREVIOUS = "action_previous"
    }
}
