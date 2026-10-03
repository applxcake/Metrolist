/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("FunctionName")

package com.metrolist.desktop.utils

import androidx.compose.runtime.snapshotFlow
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.displayName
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
import org.freedesktop.dbus.interfaces.DBus
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import java.net.URI
import java.util.ArrayList
import java.util.HashMap

private const val MPRIS_PLAYER_INTERFACE = "org.mpris.MediaPlayer2.Player"
private val CONTROL_CAPABILITY_PROPERTIES =
    listOf("CanControl", "CanPlay", "CanPause", "CanSeek", "CanGoNext", "CanGoPrevious")

object MprisManager {
    private val scopeJob = Job()
    private val scope = CoroutineScope(Dispatchers.IO + scopeJob)
    private val lifecycleLock = Any()
    private var lifecycleGeneration = 0L
    private var shutdown = false
    private var connection: DBusConnection? = null
    private var busName: String? = null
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
            var localBusName: String? = null
            try {
                println("[MPRIS] Initializing (V14)...")
                localConnection = DBusConnectionBuilder.forSessionBus().build()

                val primaryName = "org.mpris.MediaPlayer2.metrolist"
                localBusName = requestMprisBusName(localConnection, primaryName)

                val localPlayer = MprisMediaPlayer()
                localConnection.exportObject("/org/mpris/MediaPlayer2", localPlayer)
                val published =
                    synchronized(lifecycleLock) {
                        if (shutdown || generation != lifecycleGeneration) {
                            false
                        } else {
                            connection = localConnection
                            busName = localBusName
                            mediaPlayer = localPlayer
                            true
                        }
                    }
                if (!published) {
                    closeConnection(localConnection, localBusName)
                    localConnection = null
                    return@launch
                }
                observePlayerState()
                println("[MPRIS] Initialization complete")
            } catch (e: DBusException) {
                // This is caught if the session bus is not available at all
                println("[MPRIS] DBus session bus not available, MPRIS disabled.")
                localConnection?.let { closeConnection(it, localBusName) }
            } catch (e: Throwable) {
                localConnection?.let { failedConnection ->
                    synchronized(lifecycleLock) {
                        if (connection === failedConnection) {
                            connection = null
                            busName = null
                            mediaPlayer = null
                        }
                    }
                    closeConnection(failedConnection, localBusName)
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
                connection?.let { it to busName }.also {
                    connection = null
                    busName = null
                    mediaPlayer = null
                    onQuit = null
                    onRaise = null
                }
            }
        scope.cancel()
        connectionToClose?.let { (connection, name) -> closeConnection(connection, name) }
    }

    private fun closeConnection(
        connection: DBusConnection,
        name: String?,
    ) {
        runCatching { connection.unExportObject("/org/mpris/MediaPlayer2") }
        name?.let { runCatching { connection.releaseBusName(it) } }
        runCatching { connection.disconnect() }
    }

    private fun observePlayerState() {
        scope.launch {
            snapshotFlow { PlayerState.currentTrack to PlayerState.isPlaying }
                .collectLatest { (song, playing) ->
                    val status =
                        when {
                            song == null -> "Stopped"
                            playing -> "Playing"
                            else -> "Paused"
                        }
                    mediaPlayer?.updatePlaybackStatus(status)
                    emitPropertyChange("org.mpris.MediaPlayer2.Player", "PlaybackStatus", Variant(status, "s"))
                }
        }

        scope.launch {
            combine(
                snapshotFlow {
                    PlayerState.currentTrack?.let { song ->
                        song.copy(artists = song.artists.map { it.copy(name = it.displayName) })
                    }
                },
                PlayerState.playbackDuration,
                ::songWithPlaybackDuration,
            ).collectLatest { song ->
                mediaPlayer?.updateMetadata(song)
                val meta = mediaPlayer?.getMetadata()
                if (!meta.isNullOrEmpty()) {
                    emitPropertyChange("org.mpris.MediaPlayer2.Player", "Metadata", Variant(HashMap(meta), "a{sv}"))
                }
            }
        }

        scope.launch {
            combine(
                snapshotFlow { PlayerState.currentTrack != null },
                ListenTogetherState.listenTogetherManager.role,
                ListenTogetherState.listenTogetherManager.isInRoom,
            ) { hasTrack, role, isInRoom ->
                hasTrack && !(isInRoom && role == ListenTogetherRoomRole.GUEST)
            }.collectLatest { controlsAvailable ->
                val properties = mediaPlayer?.controlCapabilityProperties(controlsAvailable) ?: return@collectLatest
                emitPropertyChanges(MPRIS_PLAYER_INTERFACE, properties)
            }
        }

        scope.launch {
            PlayerState.playbackPosition.collectLatest { pos ->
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
    ) = emitPropertyChanges(interfaceName, mapOf(propertyName to variantValue))

    private fun emitPropertyChanges(
        interfaceName: String,
        changedProperties: Map<String, Variant<*>>,
    ) {
        val conn = synchronized(lifecycleLock) { connection } ?: return
        try {
            sendMprisPropertyChanges(conn, interfaceName, changedProperties)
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
        private val isGuestPlaybackLocked: () -> Boolean = { PlayerState.isListenTogetherGuest() },
        private val hasTrack: () -> Boolean = { PlayerState.currentTrack != null },
    ) : IMprisMediaPlayer2,
        IMprisPlayer,
        Properties {
        @Volatile
        private var playbackStatus = "Stopped"
        private var metadata = HashMap<String, Variant<*>>()
        private val desktopEntry = System.getenv("FLATPAK_ID")?.takeIf(String::isNotBlank) ?: "Metrolist"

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
            val map = HashMap<String, Variant<*>>()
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
        fun getMetadata(): HashMap<String, Variant<*>> = HashMap(metadata)

        fun updatePosition(pos: Long) {
            position = pos
        }

        private fun controlsAvailable(): Boolean = hasTrack() && !isGuestPlaybackLocked()

        internal fun controlCapabilityProperties(available: Boolean = controlsAvailable()): Map<String, Variant<*>> =
            CONTROL_CAPABILITY_PROPERTIES.associateWith { Variant(available, "b") }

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
                            "DesktopEntry" -> desktopEntry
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

                            "CanGoNext", "CanGoPrevious", "CanPlay", "CanPause", "CanSeek", "CanControl" -> {
                                controlsAvailable()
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
        ) = dispatch {
            if (interface_name != "org.mpris.MediaPlayer2.Player" || isGuestPlaybackLocked()) return@dispatch
            when (property_name) {
                "LoopStatus" -> {
                    when (value as? String) {
                        "None" -> PlayerState.repeatMode = RepeatMode.OFF
                        "Playlist" -> PlayerState.repeatMode = RepeatMode.ALL
                        "Track" -> PlayerState.repeatMode = RepeatMode.ONE
                    }
                }

                "Shuffle" -> {
                    val shuffle = value as? Boolean ?: return@dispatch
                    if (PlayerState.shuffleEnabled != shuffle) PlayerState.toggleShuffle()
                }

                "Volume" -> {
                    val volume = value as? Double ?: return@dispatch
                    PlayerState.setVolumeLevel(volume.toFloat())
                }
            }
        }

        override fun GetAll(interface_name: String?): Map<String, Variant<*>> {
            val props = HashMap<String, Variant<*>>()
            when (interface_name) {
                "org.mpris.MediaPlayer2" -> {
                    props["CanQuit"] = Variant(true, "b")
                    props["CanRaise"] = Variant(true, "b")
                    props["HasTrackList"] = Variant(false, "b")
                    props["Identity"] = Variant("Metrolist", "s")
                    props["DesktopEntry"] = Variant(desktopEntry, "s")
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
                    props["Metadata"] = Variant(HashMap(metadata), "a{sv}")
                    props["Volume"] = Variant(PlayerState.volume.toDouble(), "d")
                    props["Position"] = Variant(position, "x")
                    props["MinimumRate"] = Variant(1.0, "d")
                    props["MaximumRate"] = Variant(1.0, "d")
                    props.putAll(controlCapabilityProperties())
                }
            }
            return props
        }

        override fun Quit() = dispatch { onQuit?.invoke() }

        override fun Raise() = dispatch { onRaise?.invoke() }

        override fun Next() = dispatch { if (!isGuestPlaybackLocked()) PlayerState.skipNext() }

        override fun Previous() = dispatch { if (!isGuestPlaybackLocked()) PlayerState.skipPrevious() }

        override fun Pause() = dispatch { PlayerState.pause() }

        override fun PlayPause() = dispatch { PlayerState.togglePlay() }

        override fun Stop() = dispatch { PlayerState.stop() }

        override fun Play() = dispatch { PlayerState.play() }

        override fun Seek(Offset: Long) =
            dispatch {
                if (isGuestPlaybackLocked()) return@dispatch
                val dur = PlayerState.playbackDuration.value
                if (dur > 0) {
                    val currentPos = PlayerState.playbackPosition.value
                    val newPos = (currentPos + Offset / 1000).coerceIn(0, dur)
                    PlayerState.seekToPosition(newPos)
                    emitSeeked(newPos * 1000)
                }
            }

        override fun SetPosition(
            TrackId: DBusPath,
            Position: Long,
        ) = dispatch {
            if (isGuestPlaybackLocked()) return@dispatch
            val currentTrackId = getMetadata()["mpris:trackid"]?.value as? DBusPath
            if (TrackId != currentTrackId) return@dispatch
            val dur = PlayerState.playbackDuration.value
            if (dur > 0) {
                val target = (Position / 1000).coerceIn(0, dur)
                PlayerState.seekToPosition(target)
                emitSeeked(target * 1000)
            }
        }

        override fun OpenUri(Uri: String) {
            youtubeVideoId(Uri)?.let { id ->
                dispatch {
                    if (!isGuestPlaybackLocked()) PlayerState.playFromId(id)
                }
            }
        }

        private fun dispatch(action: () -> Unit) {
            scope.launch(Dispatchers.Main) { action() }
        }
    }
}

internal fun sendMprisPropertyChanges(
    connection: DBusConnection,
    interfaceName: String,
    changedProperties: Map<String, Variant<*>>,
) {
    connection.sendMessage(
        Properties.PropertiesChanged(
            "/org/mpris/MediaPlayer2",
            interfaceName,
            HashMap(changedProperties),
            ArrayList(),
        ),
    )
}

internal fun requestMprisBusName(
    connection: DBusConnection,
    primaryName: String,
): String {
    val dbus = connection.getRemoteObject("org.freedesktop.DBus", "/org/freedesktop/DBus", DBus::class.java)

    fun request(name: String): Boolean {
        val reply = dbus.RequestName(name, UInt32(DBus.DBUS_NAME_FLAG_DO_NOT_QUEUE.toLong())).toInt()
        return reply == DBus.DBUS_REQUEST_NAME_REPLY_PRIMARY_OWNER || reply == DBus.DBUS_REQUEST_NAME_REPLY_ALREADY_OWNER
    }

    if (request(primaryName)) return primaryName
    val instanceName = "$primaryName.instance${ProcessHandle.current().pid()}"
    if (request(instanceName)) return instanceName
    throw DBusException("No MPRIS bus name is available")
}

internal fun youtubeVideoId(value: String): String? {
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    if (uri.scheme?.lowercase() != "https") return null
    val host = uri.host?.lowercase() ?: return null
    val id =
        when {
            host == "youtu.be" -> {
                uri.path.removePrefix("/").substringBefore('/')
            }

            host == "youtube.com" || host == "www.youtube.com" || host == "music.youtube.com" -> {
                if (uri.path != "/watch") return null
                uri.rawQuery
                    ?.split('&')
                    ?.firstOrNull { it.substringBefore('=') == "v" }
                    ?.substringAfter('=', "")
            }

            else -> {
                null
            }
        }
    return id?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) }
}
