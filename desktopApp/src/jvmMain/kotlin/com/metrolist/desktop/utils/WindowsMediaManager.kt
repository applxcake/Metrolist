/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("FunctionName")

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.utils.OsUtil
import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.awt.Window
import java.io.File
import java.security.MessageDigest
import kotlin.time.Duration.Companion.milliseconds

private const val WINDOWS_MEDIA_LIBRARY = "metrolist-media-controls.dll"
private const val WINDOWS_MEDIA_LIBRARY_DIGEST = "$WINDOWS_MEDIA_LIBRARY.sha256"
private const val STATUS_STOPPED = 0
private const val STATUS_PLAYING = 1
private const val STATUS_PAUSED = 2

private interface WindowsMediaNative : Library {
    interface ButtonCallback : Callback {
        fun invoke(button: Int)
    }

    interface SeekCallback : Callback {
        fun invoke(positionMs: Long)
    }

    fun metrolist_smtc_start(
        hwnd: Pointer,
        buttonCallback: ButtonCallback,
        seekCallback: SeekCallback,
    ): Int

    fun metrolist_smtc_stop()

    fun metrolist_smtc_update(
        title: WString,
        artist: WString,
        album: WString,
        positionMs: Long,
        durationMs: Long,
        status: Int,
        controlsEnabled: Int,
    )
}

object WindowsMediaManager {
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var observerJob: Job? = null
    private var native: WindowsMediaNative? = null
    private var buttonCallback: WindowsMediaNative.ButtonCallback? = null
    private var seekCallback: WindowsMediaNative.SeekCallback? = null
    private var initialized = false

    fun initialize(window: Window) {
        if (!OsUtil.isWindows || initialized) return
        val bridge = loadBridge() ?: return
        val eventCallback =
            object : WindowsMediaNative.ButtonCallback {
                override fun invoke(button: Int) {
                    scope.launch {
                        when (button) {
                            0 -> PlayerState.play()
                            1 -> PlayerState.pause()
                            2 -> PlayerState.stop()
                            4 -> PlayerState.seekRelative(10_000)
                            5 -> PlayerState.seekRelative(-10_000)
                            6 -> PlayerState.skipNext()
                            7 -> PlayerState.skipPrevious()
                            10 -> PlayerState.togglePlay()
                        }
                    }
                }
            }
        val eventSeekCallback =
            object : WindowsMediaNative.SeekCallback {
                override fun invoke(positionMs: Long) {
                    scope.launch { PlayerState.seekToPosition(positionMs) }
                }
            }
        if (
            runCatching {
                bridge.metrolist_smtc_start(Native.getWindowPointer(window), eventCallback, eventSeekCallback)
            }.getOrDefault(0) == 0
        ) {
            return
        }

        native = bridge
        buttonCallback = eventCallback
        seekCallback = eventSeekCallback
        initialized = true
        observerJob =
            scope.launch {
                var last: Snapshot? = null
                while (isActive && initialized) {
                    val snapshot = snapshot(PlayerState.currentTrack)
                    if (snapshot != last) {
                        last = snapshot
                        bridge.metrolist_smtc_update(
                            WString(snapshot.title),
                            WString(snapshot.artist),
                            WString(snapshot.album),
                            snapshot.positionMs,
                            snapshot.durationMs,
                            snapshot.status,
                            if (snapshot.controlsEnabled) 1 else 0,
                        )
                    }
                    delay(250.milliseconds)
                }
            }
    }

    fun shutdown() {
        if (!initialized) return
        initialized = false
        observerJob?.cancel()
        observerJob = null
        runCatching { native?.metrolist_smtc_stop() }
        buttonCallback = null
        seekCallback = null
        native = null
    }

    private data class Snapshot(
        val title: String,
        val artist: String,
        val album: String,
        val positionMs: Long,
        val durationMs: Long,
        val status: Int,
        val controlsEnabled: Boolean,
    )

    private fun snapshot(track: SongItem?): Snapshot {
        if (track == null) return Snapshot("", "", "", 0, 0, STATUS_STOPPED, false)
        return Snapshot(
            title = track.title,
            artist = track.artists.joinToString(", ") { it.displayName },
            album = track.album?.name.orEmpty(),
            positionMs = PlayerState.playbackPosition.value,
            durationMs = PlayerState.playbackDuration.value,
            status = if (PlayerState.isPlaying) STATUS_PLAYING else STATUS_PAUSED,
            controlsEnabled = !PlayerState.isListenTogetherGuest(),
        )
    }

    private fun loadBridge(): WindowsMediaNative? {
        val resourcesDir = System.getProperty("compose.application.resources.dir") ?: return null
        val path = resolvePackagedWindowsMediaLibrary(File(resourcesDir)) ?: return null
        return runCatching { Native.load(path.absolutePath, WindowsMediaNative::class.java) }.getOrNull()
    }
}

internal fun resolvePackagedWindowsMediaLibrary(resourcesDir: File): File? =
    sequenceOf(File(resourcesDir, "windows"), resourcesDir)
        .mapNotNull(::resolveVerifiedWindowsMediaLibrary)
        .firstOrNull()

internal fun resolveVerifiedWindowsMediaLibrary(libraryDir: File): File? {
    val trustedDirectory = runCatching { libraryDir.canonicalFile }.getOrNull() ?: return null
    val library = File(trustedDirectory, WINDOWS_MEDIA_LIBRARY)
    val digestFile = File(trustedDirectory, WINDOWS_MEDIA_LIBRARY_DIGEST)
    if (
        !library.isFile ||
        !digestFile.isFile ||
        library.canonicalFile.parentFile != trustedDirectory ||
        digestFile.canonicalFile.parentFile != trustedDirectory ||
        digestFile.length() !in 64..66
    ) {
        return null
    }

    val expected = digestFile.readText().trim().lowercase()
    if (!expected.matches(Regex("[0-9a-f]{64}"))) return null
    val actual =
        library.inputStream().use { input ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
            digest.digest().joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        }
    return library.takeIf { actual == expected }
}
