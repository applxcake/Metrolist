/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(InternalCoroutinesApi::class)
@file:Suppress("FunctionName")

package com.metrolist.shared.playback

import com.metrolist.shared.youtube.logging.YtLogger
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
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "MpvLib"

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
        private var attemptFinished = false
        var loadError: String? = null

        @Synchronized
        fun load(): MpvLib? {
            if (attemptFinished) {
                return loadedLib
            }

            YtLogger.d(TAG, "Attempting to load mpv library...")

            val userDir = System.getProperty("user.dir")
            val appDir = System.getProperty("compose.application.resources.dir")?.let { File(it) }
            val osName = System.getProperty("os.name").lowercase()

            val searchPaths = mutableListOf<String>()

            // 1. User override via MPV_LIBRARY_PATH env var (highest priority)
            System.getenv("MPV_LIBRARY_PATH")?.let {
                searchPaths.add(it)
                YtLogger.d(TAG, "Added MPV_LIBRARY_PATH: $it")
            }

            // 2. App resource directory (bundled distributions)
            appDir?.let {
                searchPaths.add(it.absolutePath)
                searchPaths.add(File(it, "linux").absolutePath)
                searchPaths.add(File(it, "windows").absolutePath)
                searchPaths.add(File(it, "macos").absolutePath)
            }

            // 3. Working directory + external/
            searchPaths.add(File(userDir, "external").absolutePath)
            searchPaths.add(File(userDir, "external/linux").absolutePath)
            searchPaths.add(userDir)

            // 4. OS-specific standard paths
            if (osName.contains("mac")) {
                searchPaths.add("/usr/local/lib/")         // Homebrew (Intel)
                searchPaths.add("/opt/homebrew/lib/")      // Homebrew (Apple Silicon)
                searchPaths.add("/opt/local/lib/")          // MacPorts
            }

            if (osName.contains("linux")) {
                searchPaths.add("/usr/lib64/")
                searchPaths.add("/usr/lib/")
                searchPaths.add("/usr/local/lib/")
                searchPaths.add("/run/current-system/sw/lib/")
                searchPaths.add(File(System.getProperty("user.home"), ".nix-profile/lib/").absolutePath)
                searchPaths.add("/etc/profiles/per-user/${System.getProperty("user.name")}/lib/")

                System.getenv("LD_LIBRARY_PATH")?.split(":")?.forEach {
                    if (it.isNotEmpty()) searchPaths.add(it)
                }
            }

            // 5. Dynamic resolution from mpv binary location (all platforms)
            try {
                val command = if (osName.contains("win")) arrayOf("where", "mpv.exe") else arrayOf("which", "mpv")
                val whichProcess = Runtime.getRuntime().exec(command)
                val mpvPath = whichProcess.inputStream.bufferedReader().readLine()
                if (!mpvPath.isNullOrEmpty()) {
                    YtLogger.d(TAG, "Found mpv binary at: $mpvPath")
                    val resolvedPath = if (!osName.contains("win")) {
                        try {
                            val realPathProcess = Runtime.getRuntime().exec(arrayOf("readlink", "-f", mpvPath.trim()))
                            realPathProcess.inputStream.bufferedReader().readLine() ?: mpvPath.trim()
                        } catch (_: Exception) {
                            mpvPath.trim()
                        }
                    } else {
                        mpvPath.trim()
                    }
                    val binaryFile = File(resolvedPath)
                    val mpvLibDir = binaryFile.parentFile?.parentFile?.let { File(it, "lib") }
                    if (mpvLibDir?.exists() == true) {
                        searchPaths.add(mpvLibDir.absolutePath)
                        YtLogger.d(TAG, "Found mpv lib path: ${mpvLibDir.absolutePath}")
                    }
                    // On Windows, also check the same directory as the exe
                    if (osName.contains("win")) {
                        binaryFile.parentFile?.let {
                            searchPaths.add(it.absolutePath)
                            YtLogger.d(TAG, "Added mpv binary directory: ${it.absolutePath}")
                        }
                    }
                }
            } catch (e: Exception) {
                YtLogger.d(TAG, "Failed to dynamically find mpv path: ${e.message}")
            }

            // 6. macOS: try brew --prefix mpv for more reliable detection
            if (osName.contains("mac")) {
                try {
                    val brewProcess = Runtime.getRuntime().exec(arrayOf("brew", "--prefix", "mpv"))
                    val brewPrefix = brewProcess.inputStream.bufferedReader().readLine()
                    if (!brewPrefix.isNullOrEmpty()) {
                        val brewLibDir = File(brewPrefix.trim(), "lib")
                        if (brewLibDir.exists()) {
                            searchPaths.add(brewLibDir.absolutePath)
                            YtLogger.d(TAG, "Found mpv via Homebrew: ${brewLibDir.absolutePath}")
                        }
                    }
                } catch (_: Exception) { }
            }

            // 7. Windows-specific fallback
            if (osName.contains("win")) {
                searchPaths.add("C:\\mpv")
            }

            // Add PATH entries on Windows (DLLs may be alongside the exe in a PATH directory)
            if (osName.contains("win")) {
                System.getenv("PATH")?.split(File.pathSeparator)?.forEach {
                    if (it.isNotEmpty()) searchPaths.add(it)
                }
            }

            // Set locale on Linux to avoid mpv parsing issues
            if (osName.contains("linux")) {
                try {
                    val libc = Native.load("c", LibC::class.java) as LibC
                    libc.setlocale(6, "C")
                    libc.setlocale(1, "C")
                } catch (_: Throwable) { }
            }

            val names = when {
                osName.contains("win") -> listOf("libmpv-2", "mpv-2", "mpv")
                osName.contains("mac") -> listOf("mpv", "libmpv")
                osName.contains("linux") -> listOf("mpv", "mpv.so.2", "mpv.so.1", "libmpv.so", "libmpv.so.2", "libmpv.so.1")
                else -> listOf("mpv")
            }

            val existingPath = System.getProperty("jna.library.path")
            val combinedPath = if (existingPath.isNullOrEmpty()) {
                searchPaths.distinct().joinToString(File.pathSeparator)
            } else {
                (searchPaths + existingPath.split(File.pathSeparator)).distinct().joinToString(File.pathSeparator)
            }
            System.setProperty("jna.library.path", combinedPath)

            for (name in names) {
                try {
                    val lib = Native.load(name, MpvLib::class.java) as MpvLib
                    loadedLib = lib
                    YtLogger.d(TAG, "Successfully loaded: $name")
                    attemptFinished = true
                    return lib
                } catch (_: UnsatisfiedLinkError) { }
                catch (e: Exception) {
                    YtLogger.d(TAG, "Unexpected error loading $name: ${e.message}")
                }
            }

            val errorMsg = "Could not find libmpv in any of the search paths."
            val installHint = when {
                osName.contains("linux") -> "Install via package manager (e.g., apt install mpv, pacman -S mpv)"
                osName.contains("mac") -> "Install via Homebrew: brew install mpv"
                osName.contains("win") -> "Download from https://mpv.io/installation/"
                else -> "See https://mpv.io/installation/"
            }
            loadError = "$errorMsg $installHint"
            YtLogger.w(TAG, loadError!!)
            attemptFinished = true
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

    private val _mpvLoadError = MutableStateFlow<String?>(null)
    val mpvLoadError = _mpvLoadError.asStateFlow()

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
                        val aoList = when {
                            System.getProperty("os.name").lowercase().contains("win") -> "wasapi,directsound,sdl2"
                            System.getProperty("os.name").lowercase().contains("mac") -> "coreaudio,sdl2"
                            else -> "pulse,pipewire,alsa,sdl2,jack"
                        }
                        lib.mpv_set_property_string(it, "ao", aoList)
                        lib.mpv_set_property_string(it, "hwdec", "auto")
                        lib.mpv_set_property_string(it, "ytdl", "no")
                        lib.mpv_set_property_string(it, "keep-open", "no")
                        lib.mpv_set_property_string(it, "volume", "100")
                        lib.mpv_set_property_string(it, "terminal", "no")
                        lib.mpv_set_property_string(it, "msg-level", "all=no")

                        lib.mpv_initialize(it)
                    }
                }
            } else {
                _mpvLoadError.value = MpvLib.loadError
            }
        } catch (e: Exception) {
            _mpvLoadError.value = "Failed to initialize mpv: ${e.message}"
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
        synchronized(mpvLock) {
            if (released.get()) return
            val lib = MpvLib.load() ?: return
            val h = handle ?: return
            lastLoadTime = System.currentTimeMillis()
            lib.mpv_command(h, arrayOf("loadfile", url, "replace"))
            _isPlaying.value = true
        }
    }

    fun play(resource: PlaybackResource) {
        if (released.get()) return
        synchronized(mpvLock) {
            if (released.get()) return
            val lib = MpvLib.load() ?: return
            val h = handle ?: return

            if (resource.headers.isNotEmpty()) {
                val headerString = resource.headers.entries.joinToString(",") { "${it.key}: ${it.value.replace(",", "\\,")}" }
                lib.mpv_set_property_string(h, "http-header-fields", headerString)
            } else {
                lib.mpv_set_property_string(h, "http-header-fields", "")
            }

            resource.loudnessDb?.let { db ->
                lib.mpv_set_property_string(h, "replaygain", "track")
                lib.mpv_set_property_string(h, "replaygain-preamp", (-db).toString())
            } ?: run {
                lib.mpv_set_property_string(h, "replaygain", "no")
            }

            lastLoadTime = System.currentTimeMillis()
            val result = lib.mpv_command(h, arrayOf("loadfile", resource.url, "replace"))
            if (result == 0 && resource.headers.isNotEmpty()) {
                scheduleHeaderlessRetry(resource.url, lib, h)
            }
            _isPlaying.value = result == 0
        }
    }

    private fun scheduleHeaderlessRetry(url: String, lib: MpvLib, h: Pointer) {
        scope.launch {
            delay(1000)
            if (released.get()) return@launch
            synchronized(mpvLock) {
                if (released.get()) return@launch
                val idle = getPropertyString("idle-active") == "yes"
                if (idle && getPosition() <= 0.0) {
                    lib.mpv_set_property_string(h, "http-header-fields", "")
                    lib.mpv_command(h, arrayOf("loadfile", url, "replace"))
                }
            }
        }
    }

    fun pause() {
        if (released.get()) return
        synchronized(mpvLock) {
            if (released.get()) return
            val h = handle ?: return
            val lib = MpvLib.load() ?: return
            lib.mpv_command(h, arrayOf("set", "pause", "yes"))
            _isPlaying.value = false
        }
    }

    fun resume() {
        if (released.get()) return
        synchronized(mpvLock) {
            if (released.get()) return
            val h = handle ?: return
            val lib = MpvLib.load() ?: return
            lib.mpv_command(h, arrayOf("set", "pause", "no"))
            _isPlaying.value = true
        }
    }

    fun stop() {
        if (released.get()) return
        synchronized(mpvLock) {
            if (released.get()) return
            val h = handle ?: return
            val lib = MpvLib.load() ?: return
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
                        if (event.getPointer(0) == null) break 
                    }
                    lib.mpv_terminate_destroy(h)
                }
                handle = null
            }
        }
    }
}
