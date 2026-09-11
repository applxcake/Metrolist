/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("FunctionName")

package com.metrolist.desktop.utils

import androidx.compose.runtime.snapshotFlow
import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.utils.OsUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.exceptions.DBusException
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.Variant

object MprisManager {
    private val scopeJob = Job()
    private val scope = CoroutineScope(Dispatchers.IO + scopeJob)
    private val lifecycleLock = Any()
    private var lifecycleGeneration = 0L
    private var shutdown = false
    private var connection: DBusConnection? = null
    private var mediaPlayer: MprisMediaPlayer? = null
    var onQuit: (() -> Unit)? = null
    var onRaise: (() -> Unit)? = null

    fun initialize() {
        if (!OsUtil.isLinux) return
        val generation =
            synchronized(lifecycleLock) {
                if (shutdown || connection != null) return
                ++lifecycleGeneration
            }

        scope.launch {
            var localConnection: DBusConnection? = null
            try {
                println("[MPRIS] Initializing (V14)...")
                localConnection = DBusConnectionBuilder.forSessionBus().build()

                val primaryName = "org.mpris.MediaPlayer2.metrolist"
                try {
                    // Try to claim the primary name. Don't queue if taken.
                    localConnection.requestBusName(primaryName)
                } catch (e: DBusException) {
                    // If primary name is taken, try a unique name with PID
                    val pid =
                        java.lang.management.ManagementFactory
                            .getRuntimeMXBean()
                            .name
                            .split("@")[0]
                    val fallbackName = "$primaryName.instance$pid"
                    try {
                        localConnection.requestBusName(fallbackName)
                    } catch (e2: Exception) {
                        // If even fallback fails, just give up on MPRIS for this instance
                        println("[MPRIS] Could not claim any bus name. MPRIS disabled for this instance.")
                        closeConnection(localConnection)
                        return@launch
                    }
                }

                val localPlayer = MprisMediaPlayer()
                localConnection.exportObject("/org/mpris/MediaPlayer2", localPlayer)
                val published =
                    synchronized(lifecycleLock) {
                        if (shutdown || generation != lifecycleGeneration) {
                            false
                        } else {
                            connection = localConnection
                            mediaPlayer = localPlayer
                            true
                        }
                    }
                if (!published) {
                    closeConnection(localConnection)
                    localConnection = null
                    return@launch
                }
                observePlayerState()
                println("[MPRIS] Initialization complete")
            } catch (e: DBusException) {
                // This is caught if the session bus is not available at all
                println("[MPRIS] DBus session bus not available, MPRIS disabled.")
                localConnection?.let(::closeConnection)
            } catch (e: Throwable) {
                localConnection?.let { failedConnection ->
                    synchronized(lifecycleLock) {
                        if (connection === failedConnection) {
                            connection = null
                            mediaPlayer = null
                        }
                    }
                    closeConnection(failedConnection)
                }
                println("[MPRIS] Failed to initialize: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    fun shutdown() {
        val connectionToClose =
            synchronized(lifecycleLock) {
                if (shutdown) return
                shutdown = true
                lifecycleGeneration++
                connection.also {
                    connection = null
                    mediaPlayer = null
                    onQuit = null
                    onRaise = null
                }
            }
        scope.cancel()
        connectionToClose?.let(::closeConnection)
    }

    private fun closeConnection(connection: DBusConnection) {
        runCatching { connection.unExportObject("/org/mpris/MediaPlayer2") }
        runCatching { connection.releaseBusName("org.mpris.MediaPlayer2.metrolist") }
        runCatching { connection.disconnect() }
    }

    private fun observePlayerState() {
        scope.launch {
            combine(PlayerState.player.isPlaying, PlayerState.player.currentSong) { playing, song ->
                when {
                    song == null -> "Stopped"
                    playing -> "Playing"
                    else -> "Paused"
                }
            }.collectLatest { status ->
                mediaPlayer?.updatePlaybackStatus(status)
                emitPropertyChange("org.mpris.MediaPlayer2.Player", "PlaybackStatus", Variant(status, "s"))
            }
        }

        scope.launch {
            combine(
                snapshotFlow { PlayerState.currentTrack },
                PlayerState.player.duration,
                ::songWithPlaybackDuration,
            ).collectLatest { song ->
                mediaPlayer?.updateMetadata(song)
                val meta = mediaPlayer?.getMetadata()
                if (!meta.isNullOrEmpty()) {
                    emitPropertyChange("org.mpris.MediaPlayer2.Player", "Metadata", Variant(java.util.HashMap(meta), "a{sv}"))
                }
            }
        }

        scope.launch {
            PlayerState.player.currentPosition.collectLatest { pos ->
                mediaPlayer?.updatePosition(pos * 1000)
            }
        }
    }

    internal fun songWithPlaybackDuration(
        song: SongItem?,
        durationMs: Long,
    ): SongItem? =
        song?.let {
            if (it.duration == null && durationMs > 0L) it.copy(duration = durationMs / 1000L) else it
        }

    internal fun mprisTrackPath(songId: String): DBusPath =
        DBusPath(
            "/com/metrolist/track/" +
                songId.encodeToByteArray().joinToString("") { byte ->
                    (byte.toInt() and 0xff).toString(16).padStart(2, '0')
                },
        )

    private fun emitSeeked(positionMicroseconds: Long) {
        val conn = synchronized(lifecycleLock) { connection } ?: return
        try {
            conn.sendMessage(IMprisPlayer.Seeked("/org/mpris/MediaPlayer2", positionMicroseconds))
        } catch (e: Exception) {
            println("[MPRIS] Failed to emit Seeked: ${e.message}")
        }
    }

    private fun emitPropertyChange(
        interfaceName: String,
        propertyName: String,
        variantValue: Variant<*>,
    ) {
        val conn = synchronized(lifecycleLock) { connection } ?: return
        try {
            val changedProps = java.util.HashMap<String, Variant<*>>()
            changedProps[propertyName] = variantValue
            val signal = Properties.PropertiesChanged("/org/mpris/MediaPlayer2", interfaceName, changedProps, java.util.ArrayList())
            conn.sendMessage(signal)
        } catch (e: Exception) {
            println("[MPRIS] Failed to emit property change: ${e.message}")
        }
    }

    @DBusInterfaceName("org.mpris.MediaPlayer2")
    interface IMprisMediaPlayer2 : DBusInterface {
        fun Quit()

        fun Raise()
    }

    @DBusInterfaceName("org.mpris.MediaPlayer2.Player")
    interface IMprisPlayer : DBusInterface {
        fun Next()

        fun Previous()

        fun Pause()

        fun PlayPause()

        fun Stop()

        fun Play()

        fun Seek(Offset: Long)

        fun SetPosition(
            TrackId: DBusPath,
            Position: Long,
        )

        fun OpenUri(Uri: String)

        class Seeked(
            path: String,
            @JvmField val Position: Long,
        ) : DBusSignal(path, Position)
    }

    class MprisMediaPlayer(
        private val canUseTransportControls: () -> Boolean = { !PlayerState.isListenTogetherGuest() },
    ) : IMprisMediaPlayer2,
        IMprisPlayer,
        Properties {
        @Volatile
        private var playbackStatus = "Stopped"
        private var metadata = java.util.HashMap<String, Variant<*>>()

        @Volatile
        private var position: Long = 0

        init {
            metadata["mpris:trackid"] = Variant(DBusPath("/org/mpris/MediaPlayer2/track/none"), "o")
        }

        override fun isRemote(): Boolean = false

        override fun getObjectPath(): String = "/org/mpris/MediaPlayer2"

        fun updatePlaybackStatus(status: String) {
            playbackStatus = status
        }

        @Synchronized
        fun updateMetadata(song: SongItem?) {
            val map = java.util.HashMap<String, Variant<*>>()
            if (song != null) {
                map["mpris:trackid"] = Variant(mprisTrackPath(song.id), "o")
                map["mpris:length"] = Variant((song.duration ?: 0) * 1000000L, "x")
                map["xesam:title"] = Variant(song.title, "s")
                map["xesam:artist"] = Variant(song.artists.map { it.name }.toTypedArray(), "as")
                song.album?.name?.let { map["xesam:album"] = Variant(it, "s") }
                song.thumbnail?.let { map["mpris:artUrl"] = Variant(it, "s") }
            } else {
                map["mpris:trackid"] = Variant(DBusPath("/org/mpris/MediaPlayer2/track/none"), "o")
            }
            metadata = map
        }

        @Synchronized
        fun getMetadata(): java.util.HashMap<String, Variant<*>> = java.util.HashMap(metadata)

        fun updatePosition(pos: Long) {
            position = pos
        }

        @Suppress("UNCHECKED_CAST")
        override fun <A : Any> Get(
            interface_name: String?,
            property_name: String?,
        ): A {
            val value: Any? =
                when (interface_name) {
                    "org.mpris.MediaPlayer2" -> {
                        when (property_name) {
                            "CanQuit" -> true
                            "CanRaise" -> true
                            "HasTrackList" -> false
                            "Identity" -> "Metrolist"
                            "DesktopEntry" -> "metrolist"
                            "SupportedUriSchemes" -> arrayOf("https")
                            "SupportedMimeTypes" -> arrayOf("audio/mpeg", "audio/ogg", "audio/flac")
                            else -> null
                        }
                    }

                    "org.mpris.MediaPlayer2.Player" -> {
                        when (property_name) {
                            "PlaybackStatus" -> {
                                playbackStatus
                            }

                            "LoopStatus" -> {
                                when (PlayerState.repeatMode) {
                                    RepeatMode.OFF -> "None"
                                    RepeatMode.ALL -> "Playlist"
                                    RepeatMode.ONE -> "Track"
                                }
                            }

                            "Rate" -> {
                                1.0
                            }

                            "Shuffle" -> {
                                PlayerState.shuffleEnabled
                            }

                            "Metadata" -> {
                                @Suppress("UNCHECKED_CAST")
                                (Variant(java.util.LinkedHashMap(metadata), "a{sv}") as A)
                            }

                            "Volume" -> {
                                PlayerState.volume.toDouble()
                            }

                            "Position" -> {
                                position
                            }

                            "MinimumRate" -> {
                                1.0
                            }

                            "MaximumRate" -> {
                                1.0
                            }

                            "CanGoNext" -> {
                                canUseTransportControls()
                            }

                            "CanGoPrevious" -> {
                                canUseTransportControls()
                            }

                            "CanPlay" -> {
                                canUseTransportControls()
                            }

                            "CanPause" -> {
                                canUseTransportControls()
                            }

                            "CanSeek" -> {
                                canUseTransportControls()
                            }

                            "CanControl" -> {
                                true
                            }

                            else -> {
                                null
                            }
                        }
                    }

                    else -> {
                        null
                    }
                }
            return value as A
        }

        override fun <A> Set(
            interface_name: String?,
            property_name: String?,
            value: A,
        ) {
            if (interface_name == "org.mpris.MediaPlayer2.Player") {
                when (property_name) {
                    "LoopStatus" -> {
                        when (value as String) {
                            "None" -> PlayerState.repeatMode = RepeatMode.OFF
                            "Playlist" -> PlayerState.repeatMode = RepeatMode.ALL
                            "Track" -> PlayerState.repeatMode = RepeatMode.ONE
                        }
                    }

                    "Shuffle" -> {
                        val shuffle = value as Boolean
                        if (PlayerState.shuffleEnabled != shuffle) PlayerState.toggleShuffle()
                    }

                    "Volume" -> {
                        PlayerState.setVolumeLevel((value as Double).toFloat())
                    }
                }
            }
        }

        override fun GetAll(interface_name: String?): Map<String, Variant<*>> {
            val props = java.util.HashMap<String, Variant<*>>()
            when (interface_name) {
                "org.mpris.MediaPlayer2" -> {
                    props["CanQuit"] = Variant(true, "b")
                    props["CanRaise"] = Variant(true, "b")
                    props["HasTrackList"] = Variant(false, "b")
                    props["Identity"] = Variant("Metrolist", "s")
                    props["DesktopEntry"] = Variant("metrolist", "s")
                    props["SupportedUriSchemes"] = Variant(arrayOf("https"), "as")
                    props["SupportedMimeTypes"] =
                        Variant(arrayOf("audio/mpeg", "audio/ogg", "audio/flac"), "as")
                }

                "org.mpris.MediaPlayer2.Player" -> {
                    props["PlaybackStatus"] = Variant(playbackStatus, "s")
                    props["LoopStatus"] =
                        Variant(
                            when (PlayerState.repeatMode) {
                                RepeatMode.OFF -> "None"
                                RepeatMode.ALL -> "Playlist"
                                RepeatMode.ONE -> "Track"
                            },
                            "s",
                        )
                    props["Rate"] = Variant(1.0, "d")
                    props["Shuffle"] = Variant(PlayerState.shuffleEnabled, "b")
                    props["Metadata"] = Variant(java.util.HashMap(metadata), "a{sv}")
                    props["Volume"] = Variant(PlayerState.volume.toDouble(), "d")
                    props["Position"] = Variant(position, "x")
                    props["MinimumRate"] = Variant(1.0, "d")
                    props["MaximumRate"] = Variant(1.0, "d")
                    props["CanGoNext"] = Variant(canUseTransportControls(), "b")
                    props["CanGoPrevious"] = Variant(canUseTransportControls(), "b")
                    props["CanPlay"] = Variant(canUseTransportControls(), "b")
                    props["CanPause"] = Variant(canUseTransportControls(), "b")
                    props["CanSeek"] = Variant(canUseTransportControls(), "b")
                    props["CanControl"] = Variant(true, "b")
                }
            }
            return props
        }

        override fun Quit() = onQuit?.invoke() ?: Unit

        override fun Raise() = onRaise?.invoke() ?: Unit

        override fun Next() = PlayerState.skipNext()

        override fun Previous() = PlayerState.skipPrevious()

        override fun Pause() {
            if (PlayerState.isPlaying) PlayerState.togglePlay()
        }

        override fun PlayPause() = PlayerState.togglePlay()

        override fun Stop() {
            if (PlayerState.isPlaying) PlayerState.togglePlay()
        }

        override fun Play() {
            if (!PlayerState.isPlaying) PlayerState.togglePlay()
        }

        override fun Seek(Offset: Long) {
            if (PlayerState.isListenTogetherGuest()) return
            val dur = PlayerState.player.duration.value
            if (dur > 0) {
                val currentPos = PlayerState.player.currentPosition.value
                val newPos = (currentPos + Offset / 1000).coerceIn(0, dur)
                PlayerState.seekTo(newPos.toFloat() / dur.toFloat())
                emitSeeked(newPos * 1000)
            }
        }

        override fun SetPosition(
            TrackId: DBusPath,
            Position: Long,
        ) {
            if (PlayerState.isListenTogetherGuest()) return
            val currentTrackId = getMetadata()["mpris:trackid"]?.value as? DBusPath
            if (TrackId != currentTrackId) return
            val dur = PlayerState.player.duration.value
            if (dur > 0) {
                PlayerState.seekTo((Position / 1000).toFloat() / dur.toFloat())
                emitSeeked(Position)
            }
        }

        override fun OpenUri(Uri: String) { }
    }
}
