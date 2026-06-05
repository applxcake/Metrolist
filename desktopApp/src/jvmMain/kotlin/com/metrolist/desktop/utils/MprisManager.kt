/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.exceptions.DBusException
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
        if (!System.getProperty("os.name").contains("Linux", ignoreCase = true)) return

        scope.launch {
            try {
                connection = DBusConnectionBuilder.forSessionBus().build()
                connection?.requestBusName("org.mpris.MediaPlayer2.Metrolist")

                mediaPlayer = MprisMediaPlayer()

                connection?.exportObject("/org/mpris/MediaPlayer2", mediaPlayer)

                observePlayerState()
            } catch (e: Exception) {
                println("Failed to initialize MPRIS: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    private fun observePlayerState() {
        scope.launch {
            PlayerState.player.isPlaying.collectLatest { playing ->
                val status = if (playing) "Playing" else "Paused"
                mediaPlayer?.updatePlaybackStatus(status)
                emitPropertyChange("org.mpris.MediaPlayer2.Player", "PlaybackStatus", status)
            }
        }

        scope.launch {
            PlayerState.player.currentSong.collectLatest { song ->
                mediaPlayer?.updateMetadata(song)
                mediaPlayer?.getMetadata()?.let {
                    emitPropertyChange("org.mpris.MediaPlayer2.Player", "Metadata", it)
                }
            }
        }

        scope.launch {
            PlayerState.player.currentPosition.collectLatest { pos ->
                mediaPlayer?.updatePosition(pos * 1000)
            }
        }
    }

    private fun emitPropertyChange(interfaceName: String, propertyName: String, value: Any) {
        try {
            val changedProps = mapOf(propertyName to Variant(value))
            val invalidatedProps = emptyList<String>()
            val signal = Properties.PropertiesChanged(
                "/org/mpris/MediaPlayer2",
                interfaceName,
                changedProps,
                invalidatedProps
            )
            connection?.sendMessage(signal)
        } catch (_: DBusException) {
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
        fun SetPosition(TrackId: String, Position: Long)
        fun OpenUri(Uri: String)
    }

    class MprisMediaPlayer : IMprisMediaPlayer2, IMprisPlayer, Properties {
        private var playbackStatus = "Stopped"
        private var metadata: Map<String, Variant<*>> = emptyMap()
        private var position: Long = 0

        override fun isRemote(): Boolean = false
        override fun getObjectPath(): String = "/org/mpris/MediaPlayer2"

        fun updatePlaybackStatus(status: String) {
            playbackStatus = status
        }

        fun updateMetadata(song: SongItem?) {
            if (song == null) {
                metadata = emptyMap()
                return
            }

            val map = mutableMapOf<String, Variant<*>>()
            map["mpris:trackid"] = Variant("/com/metrolist/track/${song.id}")
            map["mpris:length"] = Variant((song.duration ?: 0) * 1000L)
            map["xesam:title"] = Variant(song.title)
            map["xesam:artist"] = Variant(arrayOf(song.artists.joinToString(", ") { it.name }))
            map["xesam:album"] = Variant(song.album?.name ?: "")
            map["mpris:artUrl"] = Variant(song.thumbnail ?: "")
            
            metadata = map
        }

        fun getMetadata(): Map<String, Variant<*>> = metadata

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
                    "DesktopEntry" -> "Metrolist"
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
                    "Metadata" -> metadata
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

        override fun <A : Any?> Set(interface_name: String?, property_name: String?, value: A) {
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
            val props = mutableMapOf<String, Variant<*>>()
            when (interface_name) {
                "org.mpris.MediaPlayer2" -> {
                    props["CanQuit"] = Variant(true)
                    props["CanRaise"] = Variant(true)
                    props["HasTrackList"] = Variant(false)
                    props["Identity"] = Variant("Metrolist")
                    props["DesktopEntry"] = Variant("Metrolist")
                    props["SupportedUriSchemes"] = Variant(arrayOf("https"))
                    props["SupportedMimeTypes"] = Variant(arrayOf("audio/mpeg", "audio/ogg", "audio/flac"))
                }
                "org.mpris.MediaPlayer2.Player" -> {
                    props["PlaybackStatus"] = Variant(playbackStatus)
                    props["LoopStatus"] = Variant(when (PlayerState.repeatMode) {
                        RepeatMode.OFF -> "None"
                        RepeatMode.ALL -> "Playlist"
                        RepeatMode.ONE -> "Track"
                    })
                    props["Rate"] = Variant(1.0)
                    props["Shuffle"] = Variant(PlayerState.shuffleEnabled)
                    props["Metadata"] = Variant(metadata)
                    props["Volume"] = Variant(PlayerState.volume.toDouble())
                    props["Position"] = Variant(position)
                    props["MinimumRate"] = Variant(1.0)
                    props["MaximumRate"] = Variant(1.0)
                    props["CanGoNext"] = Variant(true)
                    props["CanGoPrevious"] = Variant(true)
                    props["CanPlay"] = Variant(true)
                    props["CanPause"] = Variant(true)
                    props["CanSeek"] = Variant(true)
                    props["CanControl"] = Variant(true)
                }
            }
            return props
        }

        override fun Quit() {
            onQuit?.invoke()
        }

        override fun Raise() {
            onRaise?.invoke()
        }

        override fun Next() {
            PlayerState.skipNext()
        }

        override fun Previous() {
            PlayerState.skipPrevious()
        }

        override fun Pause() {
            if (PlayerState.isPlaying) PlayerState.togglePlay()
        }

        override fun PlayPause() {
            PlayerState.togglePlay()
        }

        override fun Stop() {
            if (PlayerState.isPlaying) PlayerState.togglePlay()
        }

        override fun Play() {
            if (!PlayerState.isPlaying) PlayerState.togglePlay()
        }

        override fun Seek(Offset: Long) {
            val dur = PlayerState.player.duration.value
            if (dur > 0) {
                val currentPos = PlayerState.player.currentPosition.value
                val newPos = (currentPos + Offset / 1000).coerceIn(0, dur)
                PlayerState.seekTo(newPos.toFloat() / dur.toFloat())
            }
        }

        override fun SetPosition(TrackId: String, Position: Long) {
            val dur = PlayerState.player.duration.value
            if (dur > 0) {
                PlayerState.seekTo((Position / 1000).toFloat() / dur.toFloat())
            }
        }

        override fun OpenUri(Uri: String) {
        }
    }
}
