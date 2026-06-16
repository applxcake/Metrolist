/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.types.Variant

object MprisManager {
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private var connection: DBusConnection? = null
    private var mediaPlayer: MprisMediaPlayer? = null
    var onQuit: (() -> Unit)? = null
    var onRaise: (() -> Unit)? = null

    fun initialize() {
        if (!OsUtil.isLinux) return

        scope.launch {
            try {
                println("[MPRIS] Initializing (V14)...")
                connection = DBusConnectionBuilder.forSessionBus().build()
                connection?.requestBusName("org.mpris.MediaPlayer2.metrolist")

                mediaPlayer = MprisMediaPlayer()

                connection?.exportObject("/org/mpris/MediaPlayer2", mediaPlayer)
                observePlayerState()
                println("[MPRIS] Initialization complete")
            } catch (e: Throwable) {
                println("[MPRIS] Failed to initialize: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    private fun observePlayerState() {
        scope.launch {
            PlayerState.player.isPlaying.collectLatest { playing ->
                val status = if (playing) "Playing" else "Paused"
                mediaPlayer?.updatePlaybackStatus(status)
                emitPropertyChange("org.mpris.MediaPlayer2.Player", "PlaybackStatus", Variant(status, "s"))
            }
        }

        scope.launch {
            PlayerState.player.currentSong.collectLatest { song ->
                mediaPlayer?.updateMetadata(song)
                val meta = mediaPlayer?.getMetadata()
                if (meta != null && !meta.isEmpty()) {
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

    private fun emitPropertyChange(interfaceName: String, propertyName: String, variantValue: Variant<*>) {
        val conn = connection ?: return
        try {
            val changedProps = java.util.HashMap<String, Variant<*>>()
            changedProps[propertyName] = variantValue
            val signal = Properties.PropertiesChanged("/org/mpris/MediaPlayer2", interfaceName, changedProps, java.util.ArrayList<String>())
            conn.sendMessage(signal)
        } catch (_: Exception) { }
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
        fun SetPosition(TrackId: DBusPath, Position: Long)
        fun OpenUri(Uri: String)
    }

    class MprisMediaPlayer : IMprisMediaPlayer2, IMprisPlayer, Properties {
        private var playbackStatus = "Stopped"
        private var metadata = java.util.HashMap<String, Variant<*>>()
        private var position: Long = 0

        init {
            metadata.put("mpris:trackid", Variant(DBusPath("/org/mpris/MediaPlayer2/track/none"), "o"))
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
                // trackid MUST be a DBus Object Path. Path components MUST NOT start with a digit.
                val trackIdStr = "/com/metrolist/track/v${song.id.replace("-", "_").replace(" ", "_")}"
                map.put("mpris:trackid", Variant(DBusPath(trackIdStr), "o"))
                map.put("mpris:length", Variant((song.duration ?: 0) * 1000000L, "x"))
                map.put("xesam:title", Variant(song.title, "s"))
                val artists = song.artists.map { it.name }.toTypedArray()
                map.put("xesam:artist", Variant(artists, "as"))
                map.put("xesam:album", Variant(song.album?.name ?: "", "s"))
                map.put("mpris:artUrl", Variant(song.thumbnail ?: "", "s"))
            } else {
                map.put("mpris:trackid", Variant(DBusPath("/org/mpris/MediaPlayer2/track/none"), "o"))
            }
            metadata = map
        }

        @Synchronized
        fun getMetadata(): java.util.HashMap<String, Variant<*>> = java.util.HashMap(metadata)

        fun updatePosition(pos: Long) {
            position = pos
        }

        @Suppress("UNCHECKED_CAST")
        override fun <A : Any> Get(interface_name: String?, property_name: String?): A {
            val value: Any? = when (interface_name) {
                "org.mpris.MediaPlayer2" -> when (property_name) {
                    "CanQuit" -> true
                    "CanRaise" -> true
                    "HasTrackList" -> false
                    "Identity" -> "Metrolist"
                    "DesktopEntry" -> "metrolist"
                    "SupportedUriSchemes" -> arrayOf("https")
                    "SupportedMimeTypes" -> arrayOf("audio/mpeg", "audio/ogg", "audio/flac")
                    else -> null
                }
                "org.mpris.MediaPlayer2.Player" -> when (property_name) {
                    "PlaybackStatus" -> playbackStatus
                    "LoopStatus" -> when (PlayerState.repeatMode) {
                        RepeatMode.OFF -> "None"
                        RepeatMode.ALL -> "Playlist"
                        RepeatMode.ONE -> "Track"
                    }
                    "Rate" -> 1.0
                    "Shuffle" -> PlayerState.shuffleEnabled
                    "Metadata" -> java.util.HashMap(metadata)
                    "Volume" -> PlayerState.volume.toDouble()
                    "Position" -> position
                    "MinimumRate" -> 1.0
                    "MaximumRate" -> 1.0
                    "CanGoNext" -> true
                    "CanGoPrevious" -> true
                    "CanPlay" -> true
                    "CanPause" -> true
                    "CanSeek" -> true
                    "CanControl" -> true
                    else -> null
                }
                else -> null
            }
            return value as A
        }

        override fun <A> Set(interface_name: String?, property_name: String?, value: A) {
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
                    props.put("CanQuit", Variant(true, "b"))
                    props.put("CanRaise", Variant(true, "b"))
                    props.put("HasTrackList", Variant(false, "b"))
                    props.put("Identity", Variant("Metrolist", "s"))
                    props.put("DesktopEntry", Variant("metrolist", "s"))
                    props.put("SupportedUriSchemes", Variant(arrayOf("https"), "as"))
                    props.put("SupportedMimeTypes", Variant(arrayOf("audio/mpeg", "audio/ogg", "audio/flac"), "as"))
                }
                "org.mpris.MediaPlayer2.Player" -> {
                    props.put("PlaybackStatus", Variant(playbackStatus, "s"))
                    props.put("LoopStatus", Variant(when (PlayerState.repeatMode) {
                        RepeatMode.OFF -> "None"
                        RepeatMode.ALL -> "Playlist"
                        RepeatMode.ONE -> "Track"
                    }, "s"))
                    props.put("Rate", Variant(1.0, "d"))
                    props.put("Shuffle", Variant(PlayerState.shuffleEnabled, "b"))
                    props.put("Metadata", Variant(java.util.HashMap(metadata), "a{sv}"))
                    props.put("Volume", Variant(PlayerState.volume.toDouble(), "d"))
                    props.put("Position", Variant(position, "x"))
                    props.put("MinimumRate", Variant(1.0, "d"))
                    props.put("MaximumRate", Variant(1.0, "d"))
                    props.put("CanGoNext", Variant(true, "b"))
                    props.put("CanGoPrevious", Variant(true, "b"))
                    props.put("CanPlay", Variant(true, "b"))
                    props.put("CanPause", Variant(true, "b"))
                    props.put("CanSeek", Variant(true, "b"))
                    props.put("CanControl", Variant(true, "b"))
                }
            }
            return props
        }

        override fun Quit() = onQuit?.invoke() ?: Unit
        override fun Raise() = onRaise?.invoke() ?: Unit
        override fun Next() = PlayerState.skipNext()
        override fun Previous() = PlayerState.skipPrevious()
        override fun Pause() { if (PlayerState.isPlaying) PlayerState.togglePlay() }
        override fun PlayPause() = PlayerState.togglePlay()
        override fun Stop() { if (PlayerState.isPlaying) PlayerState.togglePlay() }
        override fun Play() { if (!PlayerState.isPlaying) PlayerState.togglePlay() }
        override fun Seek(Offset: Long) {
            val dur = PlayerState.player.duration.value
            if (dur > 0) {
                val currentPos = PlayerState.player.currentPosition.value
                val newPos = (currentPos + Offset / 1000).coerceIn(0, dur)
                PlayerState.seekTo(newPos.toFloat() / dur.toFloat())
            }
        }
        override fun SetPosition(TrackId: DBusPath, Position: Long) {
            val dur = PlayerState.player.duration.value
            if (dur > 0) {
                PlayerState.seekTo((Position / 1000).toFloat() / dur.toFloat())
            }
        }
        override fun OpenUri(Uri: String) { }
    }
}
