/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(InternalCoroutinesApi::class)
@file:Suppress("FunctionName")

package com.metrolist.shared.playback

import com.metrolist.shared.youtube.playback.PlaybackResource
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

private val logger = LoggerFactory.getLogger("mpv explosion")

interface LibC : Library {
    fun setlocale(
        category: Int,
        locale: String,
    ): String
}

interface MpvLib : Library {
    fun mpv_create(): Pointer?

    fun mpv_initialize(handle: Pointer): Int

    fun mpv_command(
        handle: Pointer,
        args: Array<String?>,
    ): Int

    fun mpv_terminate_destroy(handle: Pointer)

    fun mpv_set_property_string(
        handle: Pointer,
        name: String,
        value: String,
    ): Int

    fun mpv_get_property_string(
        handle: Pointer,
        name: String,
    ): Pointer?

    fun mpv_free(data: Pointer)

    fun mpv_wait_event(
        handle: Pointer,
        timeout: Double,
    ): Pointer

    companion object {
        private var loadedLib: MpvLib? = null

        fun load(): MpvLib? {
            val currentLib = loadedLib
            if (currentLib != null) {
                return currentLib
            }

            println("[MpvLib] Attempting to load mpv library...")

            val userDir = System.getProperty("user.dir")
            val appDir = System.getProperty("compose.application.resources.dir")?.let { File(it) }

            val searchPaths = mutableListOf<String>()

            appDir?.let {
                searchPaths.add(it.absolutePath)
                searchPaths.add(File(it, "linux").absolutePath)
                searchPaths.add(File(it, "windows").absolutePath)
                searchPaths.add(File(it, "macos").absolutePath)
            }
            searchPaths.add(File(userDir, "external").absolutePath)
            searchPaths.add(File(userDir, "external/linux").absolutePath)
            searchPaths.add(userDir)

            val osName = System.getProperty("os.name").lowercase()
            if (osName.contains("win")) {
                searchPaths.add("C:\\mpv")
            } else if (osName.contains("linux")) {
                searchPaths.add("/usr/lib64/")
                searchPaths.add("/usr/lib/")
                searchPaths.add("/usr/local/lib/")

                // NixOS/Flatpak/Other distros search paths
                searchPaths.add("/run/current-system/sw/lib/")
                searchPaths.add(File(System.getProperty("user.home"), ".nix-profile/lib/").absolutePath)
                
                // Common Nix paths from environment
                System.getenv("LD_LIBRARY_PATH")?.split(":")?.forEach {
                    if (it.isNotEmpty()) searchPaths.add(it)
                }

                try {
                    val libc = Native.load("c", LibC::class.java) as LibC
                    libc.setlocale(6, "C")
                    libc.setlocale(1, "C")
                    println("[MpvLib] Successfully set C locale for mpv")
                } catch (e: Throwable) {
                    println("[MpvLib] WARNING: failed to set locale: ${e.message}")
                }
            }

            val names =
                when {
                    osName.contains("win") -> listOf("libmpv-2", "mpv-2", "mpv")
                    osName.contains("mac") -> listOf("mpv", "libmpv")
                    osName.contains("linux") -> listOf("mpv", "mpv.so.2", "mpv.so.1", "libmpv.so", "libmpv.so.2", "libmpv.so.1")
                    else -> listOf("mpv")
                }

            if (osName.contains("mac")) {
                searchPaths.add("/opt/homebrew/lib/")
                searchPaths.add("/usr/local/lib/")
            }

            val existingPath = System.getProperty("jna.library.path")
            val combinedPath = if (existingPath.isNullOrEmpty()) {
                searchPaths.distinct().joinToString(File.pathSeparator)
            } else {
                (searchPaths + existingPath.split(File.pathSeparator)).distinct().joinToString(File.pathSeparator)
            }
            System.setProperty("jna.library.path", combinedPath)
            
            println("[MpvLib] jna.library.path set to: $combinedPath")

            for (name in names) {
                try {
                    println("[MpvLib] Trying to load: $name")
                    val lib = Native.load(name, MpvLib::class.java) as MpvLib
                    loadedLib = lib
                    println("[MpvLib] Successfully loaded: $name")
                    return lib
                } catch (e: UnsatisfiedLinkError) {
                    // Skip to next
                } catch (e: Exception) {
                    println("[MpvLib] Unexpected error loading $name: ${e.message}")
                }
            }

            println("[MpvLib] ERROR: Could not find libmpv in any of the search paths.")
            return null
        }
    }
}

class MpvPlayer {
    @Volatile private var handle: Pointer? = null
    private val released = AtomicBoolean(false)
    private val mpvLock = Any()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _onEOF = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val onEOF = _onEOF.asSharedFlow()

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private var lastLoadTime = 0L

    init {
        try {
            val lib = MpvLib.load()
            if (lib != null) {
                synchronized(mpvLock) {
                    handle = lib.mpv_create()
                    handle?.let {
                        lib.mpv_set_property_string(it, "vo", "null")
                        lib.mpv_set_property_string(it, "input-terminal", "no")
                        val aoList =
                            when {
                                System.getProperty("os.name").lowercase().contains("win") -> "wasapi,directsound,sdl2"
                                System.getProperty("os.name").lowercase().contains("mac") -> "coreaudio,sdl2"
                                else -> "pulse,pipewire,alsa,sdl2,jack"
                            }
                        val aoResult = lib.mpv_set_property_string(it, "ao", aoList)
                        println("[MpvPlayer] Setting AO to $aoList result=$aoResult")

                        lib.mpv_set_property_string(it, "hwdec", "auto")
                        lib.mpv_set_property_string(it, "ytdl", "no")
                        lib.mpv_set_property_string(it, "keep-open", "no")
                        lib.mpv_set_property_string(it, "volume", "100")

                        lib.mpv_set_property_string(it, "terminal", "no")
                        lib.mpv_set_property_string(it, "msg-level", "all=no")

                        val initResult = lib.mpv_initialize(it)
                        println("[MpvPlayer] mpv_initialize result=$initResult")
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        scope.launch {
            while (isActive) {
                val idle = getPropertyString("idle-active") == "yes"
                val paused = getPropertyString("pause") == "yes"

                val wasPlaying = _isPlaying.value
                val currentlyPlaying = !idle && !paused

                val timeSinceLoad = System.currentTimeMillis() - lastLoadTime
                if (wasPlaying && idle && timeSinceLoad > 2000) {
                    _onEOF.tryEmit(Unit)
                }

                _isPlaying.value = currentlyPlaying
                delay(500)
            }
        }
    }

    private fun getPropertyString(name: String): String? {
        if (released.get()) return null
        synchronized(mpvLock) {
            if (released.get()) return null
            val h = handle ?: return null
            val lib = MpvLib.load() ?: return null
            val ptr = lib.mpv_get_property_string(h, name) ?: return null
            return try {
                ptr.getString(0)
            } finally {
                lib.mpv_free(ptr)
            }
        }
    }

    fun play(url: String) {
        if (released.get()) return
        println("[MpvPlayer] play() called with url: $url")
        synchronized(mpvLock) {
            if (released.get()) return
            val lib = MpvLib.load()
            if (lib == null) {
                println("[MpvPlayer] ERROR: MpvLib not loaded")
                return
            }
            val h = handle
            if (h == null) {
                println("[MpvPlayer] ERROR: handle is null")
                return
            }
            lastLoadTime = System.currentTimeMillis()
            val result = lib.mpv_command(h, arrayOf("loadfile", url, "replace"))
            if (result != 0) {
                println("[MpvPlayer] ERROR: mpv_command failed with code $result")
            }
            _isPlaying.value = true
        }
    }

    fun play(resource: PlaybackResource) {
        if (released.get()) return
        println("[MpvPlayer] play() called with resource url: ${resource.url}")
        synchronized(mpvLock) {
            if (released.get()) return
            val lib = MpvLib.load()
            if (lib == null) {
                println("[MpvPlayer] ERROR: MpvLib not loaded")
                return
            }
            val h = handle
            if (h == null) {
                println("[MpvPlayer] ERROR: handle is null")
                return
            }

            val appliedHeaders =
                if (resource.headers.isNotEmpty()) {
                    // mpv expects a comma-separated list of headers, so we MUST escape commas inside the header values
                    val headerString =
                        resource.headers.entries.joinToString(",") { "${it.key}: ${it.value.replace(",", "\\,")}" }
                    val setResult = lib.mpv_set_property_string(h, "http-header-fields", headerString)
                    println("[MpvPlayer] applied headers count=${resource.headers.size} setResult=$setResult")
                    setResult >= 0
                } else {
                    lib.mpv_set_property_string(h, "http-header-fields", "")
                    false
                }

            resource.loudnessDb?.let { db ->
                val gainDb = -db
                lib.mpv_set_property_string(h, "replaygain", "track")
                lib.mpv_set_property_string(h, "replaygain-preamp", gainDb.toString())
            } ?: run {
                lib.mpv_set_property_string(h, "replaygain", "no")
            }

            lastLoadTime = System.currentTimeMillis()
            val result = lib.mpv_command(h, arrayOf("loadfile", resource.url, "replace"))
            if (result != 0) {
                println("[MpvPlayer] ERROR: mpv_command failed with code $result")
                _isPlaying.value = false
                return
            } else if (appliedHeaders) {
                scheduleHeaderlessRetry(resource.url, lib, h)
            }
            _isPlaying.value = true
        }
    }

    private fun scheduleHeaderlessRetry(
        url: String,
        lib: MpvLib,
        h: Pointer,
    ) {
        scope.launch {
            delay(1000)
            if (released.get()) return@launch
            synchronized(mpvLock) {
                if (released.get()) return@launch
                val idle = getPropertyString("idle-active") == "yes"
                val position = getPosition()
                val duration = getDuration()

                if (idle && position <= 0.0) {
                    println("[MpvPlayer] load appears idle after headered request, retrying without headers")
                    lib.mpv_set_property_string(h, "http-header-fields", "")
                    val retryResult = lib.mpv_command(h, arrayOf("loadfile", url, "replace"))
                    if (retryResult != 0) {
                        println("[MpvPlayer] ERROR: mpv_command retry without headers failed with code $retryResult")
                    }
                }
            }
        }
    }

    fun pause() {
        if (released.get()) return
        println("[MpvPlayer] pause() called")
        synchronized(mpvLock) {
            if (released.get()) return
            val h = handle
            if (h == null) {
                println("[MpvPlayer] ERROR: handle is null")
                return
            }
            val lib = MpvLib.load()
            if (lib == null) {
                println("[MpvPlayer] ERROR: MpvLib not loaded")
                return
            }
            lib.mpv_command(h, arrayOf("set", "pause", "yes"))
            _isPlaying.value = false
        }
    }

    fun resume() {
        if (released.get()) return
        println("[MpvPlayer] resume() called")
        synchronized(mpvLock) {
            if (released.get()) return
            val h = handle
            if (h == null) {
                println("[MpvPlayer] ERROR: handle is null")
                return
            }
            val lib = MpvLib.load()
            if (lib == null) {
                println("[MpvPlayer] ERROR: MpvLib not loaded")
                return
            }
            lib.mpv_command(h, arrayOf("set", "pause", "no"))
            _isPlaying.value = true
        }
    }

    fun stop() {
        if (released.get()) return
        println("[MpvPlayer] stop() called")
        synchronized(mpvLock) {
            if (released.get()) return
            val h = handle
            if (h == null) {
                println("[MpvPlayer] ERROR: handle is null")
                return
            }
            val lib = MpvLib.load()
            if (lib == null) {
                println("[MpvPlayer] ERROR: MpvLib not loaded")
                return
            }
            lib.mpv_command(h, arrayOf("stop"))
            _isPlaying.value = false
        }
    }

    fun seekTo(seconds: Long) {
        if (released.get()) return
        synchronized(mpvLock) {
            if (released.get()) return
            val h = handle ?: return
            val lib = MpvLib.load() ?: return
            lib.mpv_command(h, arrayOf("seek", seconds.toString(), "absolute"))
        }
    }

    fun setVolume(level: Int) {
        if (released.get()) return
        synchronized(mpvLock) {
            if (released.get()) return
            val h = handle ?: return
            val lib = MpvLib.load() ?: return
            lib.mpv_command(h, arrayOf("set", "volume", level.toString()))
        }
    }

    fun getPosition(): Double {
        if (released.get()) return 0.0
        synchronized(mpvLock) {
            if (released.get()) return 0.0
            return getPropertyString("time-pos")?.toDoubleOrNull() ?: 0.0
        }
    }

    fun getDuration(): Double {
        if (released.get()) return 0.0
        synchronized(mpvLock) {
            if (released.get()) return 0.0
            return getPropertyString("duration")?.toDoubleOrNull() ?: 0.0
        }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return

        scope.cancel()

        synchronized(mpvLock) {
            val h = handle
            if (h != null) {
                val lib = MpvLib.load()
                if (lib != null) {
                    lib.mpv_command(h, arrayOf("stop"))

                    val deadline = System.currentTimeMillis() + 2000
                    while (System.currentTimeMillis() < deadline) {
                        val event = lib.mpv_wait_event(h, 0.1)
                        if (event.getInt(0) == 0) break
                    }

                    lib.mpv_terminate_destroy(h)
                }
                handle = null
            }
        }
    }
}
