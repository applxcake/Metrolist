package com.metrolist.shared.playback

import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.WString
import com.sun.jna.platform.unix.LibC
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.freedesktop.gstreamer.Bus
import org.freedesktop.gstreamer.Element
import org.freedesktop.gstreamer.ElementFactory
import org.freedesktop.gstreamer.Format
import org.freedesktop.gstreamer.Gst
import org.freedesktop.gstreamer.State
import org.freedesktop.gstreamer.StateChangeReturn
import org.freedesktop.gstreamer.Structure
import org.freedesktop.gstreamer.elements.PlayBin
import org.freedesktop.gstreamer.event.SeekFlags
import org.freedesktop.gstreamer.event.SeekType
import java.io.File
import java.util.EnumSet
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioSystem
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "GStreamerPlayer"

class GStreamerPlayer {
    private var playBin: PlayBin? = null
    private val released = AtomicBoolean(false)
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _onEOF = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val onEOF = _onEOF.asSharedFlow()

    private val _loadError = MutableStateFlow<String?>(null)
    val loadError = _loadError.asStateFlow()

    private val _loadFailure = MutableStateFlow<DesktopPlaybackFailure?>(null)
    val loadFailure = _loadFailure.asStateFlow()

    private val _streamError = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val streamError = _streamError.asSharedFlow()

    private val _streamFailure = MutableSharedFlow<DesktopPlaybackFailure>(extraBufferCapacity = 1)
    val streamFailure = _streamFailure.asSharedFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration = _duration.asStateFlow()

    private var hasStreamError = false
    private var playbackSpeed = 1f
    private var requestedPlaybackSpeed = 1f
    private var volumeLevel = 100
    private var lastDefaultOutputDevice: String? = null

    @Volatile private var isHotSwapping = false

    init {
        try {
            YtLogger.d(TAG, "Initializing GStreamer...")

            val osName = System.getProperty("os.name").lowercase()
            if (osName.contains("mac") || osName.contains("linux") || osName.contains("win")) {
                configureDesktopRuntime(osName)
            }

            Gst.init("Metrolist")
            if (!elementAvailable("souphttpsrc") && !elementAvailable("curlhttpsrc")) {
                val missingHttpsMessage =
                    "GStreamer HTTPS plugins are missing (souphttpsrc). " +
                        "On Arch/CachyOS install: sudo pacman -S gst-plugins-good"
                YtLogger.e(TAG, missingHttpsMessage)
                setLoadFailure(
                    DesktopPlaybackFailure(
                        stage = "gstreamer_missing_https",
                        message = missingHttpsMessage,
                        isReportable = false,
                    ),
                )
            }
            if (!elementAvailable("playbin")) {
                setLoadFailure(missingPlayBinFailure())
            }
            // Start a background thread for GStreamer's main loop to ensure signals/bus work
            val loopThread =
                Thread({
                    try {
                        Gst.main()
                    } catch (e: Exception) {
                        YtLogger.e(TAG, "GStreamer main loop error: ${e.message}")
                        setLoadFailure(
                            DesktopPlaybackFailure(
                                stage = "gstreamer_main_loop",
                                message = e.message ?: "GStreamer main loop failed.",
                                cause = e,
                            ),
                        )
                        if (System.getProperty("os.name").lowercase().let { it.contains("mac") || it.contains("linux") }) {
                            YtLogger.e(TAG, "Verify the bundled or locally installed GStreamer runtime")
                        }
                    }
                }, "GStreamer-MainLoop")
            loopThread.isDaemon = true
            loopThread.start()
            YtLogger.d(TAG, "GStreamer initialized successfully")

            startPositionUpdates()
            startAudioDeviceMonitor()
        } catch (e: Throwable) {
            YtLogger.e(TAG, "Failed to initialize GStreamer: ${e.message}")
            setLoadFailure(
                DesktopPlaybackFailure(
                    stage = "gstreamer_initialize",
                    message = "GStreamer initialization failed: ${e.message}",
                    cause = e,
                    isReportable = !e.hasUnsatisfiedNativeDependency(),
                ),
            )
        }
    }

    private fun configureDesktopRuntime(osName: String) {
        val resourcesDir = System.getProperty("compose.application.resources.dir")
        val bundledRoot = resourcesDir?.let { File(it, "gstreamer") }?.takeIf(File::isDirectory)
        if (bundledRoot != null) {
            val isWindows = osName.contains("win")
            val libraryDir = if (isWindows) File(bundledRoot, "bin") else File(bundledRoot, "lib")
            val pluginDir =
                when {
                    isWindows || osName.contains("mac") -> File(bundledRoot, "lib/gstreamer-1.0")
                    else -> File(bundledRoot, "plugins")
                }
            require(libraryDir.isDirectory && pluginDir.isDirectory) {
                "Bundled GStreamer runtime is incomplete: ${bundledRoot.absolutePath}"
            }

            prependJnaLibraryPath(libraryDir.absolutePath)
            if (isWindows) {
                check(WindowsKernel32.INSTANCE.SetDllDirectoryW(WString(libraryDir.absolutePath))) {
                    "Unable to configure the bundled GStreamer DLL directory"
                }
            }
            setEnvironment("GST_PLUGIN_PATH", pluginDir.absolutePath)
            setEnvironment("GST_PLUGIN_PATH_1_0", pluginDir.absolutePath)
            setEnvironment("GST_PLUGIN_SYSTEM_PATH", pluginDir.absolutePath)
            setEnvironment("GST_PLUGIN_SYSTEM_PATH_1_0", pluginDir.absolutePath)
            setEnvironment("GST_REGISTRY_FORK", "no")
            val scanner =
                when {
                    isWindows -> File(bundledRoot, "libexec/gstreamer-1.0/gst-plugin-scanner.exe")
                    osName.contains("mac") -> File(bundledRoot, "libexec/gstreamer-1.0/gst-plugin-scanner")
                    else -> File(bundledRoot, "scanner/gst-plugin-scanner")
                }
            scanner.takeIf(File::isFile)?.let { setEnvironment("GST_PLUGIN_SCANNER", it.absolutePath) }
            File(bundledRoot, "lib/gio/modules").takeIf(File::isDirectory)?.let {
                setEnvironment("GIO_EXTRA_MODULES", it.absolutePath)
            }
            File(bundledRoot, "gio-modules").takeIf(File::isDirectory)?.let {
                setEnvironment("GIO_EXTRA_MODULES", it.absolutePath)
            }
            File(bundledRoot, "etc/ssl/certs/ca-certificates.crt").takeIf(File::isFile)?.let {
                setEnvironment("SSL_CERT_FILE", it.absolutePath)
            }
            YtLogger.d(TAG, "Using bundled GStreamer runtime at ${bundledRoot.absolutePath}")
            return
        }

        if (!osName.contains("mac")) return
        val developmentPaths =
            listOf(
                "/Library/Frameworks/GStreamer.framework/Versions/1.0/lib",
                "/opt/homebrew/lib",
                "/usr/local/lib",
            ).filter { File(it).isDirectory }
        if (developmentPaths.isNotEmpty()) {
            val primaryLibPath = developmentPaths.first()
            val pluginPath = File(primaryLibPath, "gstreamer-1.0").takeIf(File::isDirectory)?.absolutePath
            if (pluginPath != null) {
                setEnvironment("GST_PLUGIN_PATH", pluginPath)
                setEnvironment("GST_PLUGIN_PATH_1_0", pluginPath)
            }
            prependJnaLibraryPath(developmentPaths.joinToString(File.pathSeparator))
            YtLogger.d(TAG, "Using development GStreamer libraries at ${developmentPaths.joinToString(File.pathSeparator)}")
        }
    }

    private fun prependJnaLibraryPath(path: String) {
        val existing = System.getProperty("jna.library.path").orEmpty()
        System.setProperty("jna.library.path", if (existing.isEmpty()) path else "$path${File.pathSeparatorChar}$existing")
    }

    private fun setEnvironment(
        name: String,
        value: String,
    ) {
        if (System.getProperty("os.name").lowercase().contains("win")) {
            check(WindowsKernel32.INSTANCE.SetEnvironmentVariableW(WString(name), WString(value))) {
                "Unable to set $name for GStreamer"
            }
        } else {
            check(LibC.INSTANCE.setenv(name, value, 1) == 0) { "Unable to set $name for GStreamer" }
        }
    }

    private fun startPositionUpdates() {
        scope.launch {
            var syncCounter = 0
            var lastTime = System.currentTimeMillis()
            while (isActive) {
                val now = System.currentTimeMillis()
                val delta = now - lastTime
                lastTime = now

                if (_isPlaying.value && !isHotSwapping) {
                    _currentPosition.value += (delta * playbackSpeed).toLong()

                    syncCounter++
                    if (syncCounter >= 31) { // Sync with native every ~500ms
                        syncCounter = 0
                        playBin?.let { bin ->
                            try {
                                val pos = bin.queryPosition(Format.TIME)
                                val dur = bin.queryDuration(Format.TIME)
                                if (pos >= 0 && !isHotSwapping) _currentPosition.value = pos / 1_000_000L
                                if (dur >= 0) _duration.value = dur / 1_000_000L
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
                delay(16.milliseconds) // ~60fps for smooth slider polling
            }
        }
    }

    fun play(resource: PlaybackResource) {
        val headers =
            if (resource.requireBoundedRange) {
                resource.headers + ("Range" to "bytes=0-")
            } else {
                resource.headers
            }
        play(resource.url, resource.videoId, headers)
    }

    fun play(
        url: String,
        videoId: String = "unknown",
        headers: Map<String, String> = emptyMap(),
    ) {
        if (released.get()) return

        val isRemote = url.startsWith("http")
        YtLogger.d(TAG, "Preparing playback (remote=$isRemote)")

        stop()
        hasStreamError = false
        _loadError.value = null
        _loadFailure.value = null
        _currentPosition.value = 0L

        try {
            if (!elementAvailable("playbin")) {
                setLoadFailure(missingPlayBinFailure())
                return
            }
            val bin = PlayBin("playbin")
            bin.set("volume", volumeLevel / 100.0)

            // Set audio sink explicitly
            val audioSink = findBestAudioSink()
            if (audioSink != null) {
                YtLogger.d(TAG, "Using audio sink: ${audioSink.name}")
                bin.setAudioSink(audioSink)
            }

            // Set headers directly via source-setup signal
            if (isRemote) {
                bin.connect(
                    PlayBin.SOURCE_SETUP { playBin, source ->
                        if (source != null && (source.name.contains("http") || source.factory.name.contains("http"))) {
                            try {
                                source.set(
                                    "user-agent",
                                    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                                )
                                if (headers.isNotEmpty()) {
                                    val headerItems =
                                        headers.entries.joinToString(", ") { (k, v) ->
                                            val escapedValue = v.replace("\"", "\\\"")
                                            "$k=(string)\"$escapedValue\""
                                        }
                                    val extraHeaders = Structure.fromString("extra-headers, $headerItems")
                                    source.set("extra-headers", extraHeaders)
                                }
                                YtLogger.d(TAG, "Applied User-Agent and ${headers.size} headers to GStreamer source")
                            } catch (e: Exception) {
                                YtLogger.e(TAG, "Failed to set headers on source: ${e.message}", e)
                            }
                        }
                    },
                )
            }

            val playUri =
                when {
                    isRemote || url.startsWith("file:") -> java.net.URI.create(url)
                    else -> File(url).toURI()
                }
            bin.setURI(playUri)

            bin.bus.connect(
                Bus.EOS { source ->
                    YtLogger.d(TAG, "GStreamer EOS from ${source.name}")
                    _isPlaying.value = false
                    _onEOF.tryEmit(Unit)
                },
            )

            bin.bus.connect(
                Bus.ERROR { source, code, message ->
                    YtLogger.e(TAG, "GStreamer Error from ${source.name} ($code): $message")
                    _isPlaying.value = false
                    val missingHttpsHandler = message.contains("No URI handler", ignoreCase = true)
                    val failureMessage =
                        if (missingHttpsHandler) {
                            "GStreamer HTTPS plugins are missing (souphttpsrc). " +
                                "On Arch/CachyOS install: sudo pacman -S gst-plugins-good"
                        } else {
                            message
                        }
                    val failure =
                        DesktopPlaybackFailure(
                            stage = if (missingHttpsHandler) "gstreamer_missing_https" else "gstreamer_bus",
                            message = failureMessage,
                            sourceName = source.name,
                            code = code.toString(),
                            isReportable = !missingHttpsHandler,
                        )
                    // Missing system URI handlers are not stream/profile failures; avoid client retries.
                    if (!missingHttpsHandler && isStreamUrlError(source.name, message)) {
                        if (!hasStreamError) {
                            hasStreamError = true
                            _streamError.tryEmit(failureMessage)
                            _streamFailure.tryEmit(failure)
                        }
                    } else if (!hasStreamError) {
                        hasStreamError = true
                        setLoadFailure(failure)
                    }
                },
            )

            bin.bus.connect { source, old, new, pending ->
                if (source == bin) {
                    _isPlaying.value = (new == State.PLAYING)
                    if (new == State.PLAYING && requestedPlaybackSpeed != playbackSpeed) {
                        scope.launch { applyPlaybackSpeed(bin, requestedPlaybackSpeed) }
                    }
                    YtLogger.d(TAG, "State changed: $old -> $new (pending: $pending)")
                }
            }

            playBin = bin
            playbackSpeed = 1f
            val result = bin.setState(State.PLAYING)
            YtLogger.d(TAG, "Set state to PLAYING result: $result")
            if (requestedPlaybackSpeed != 1f) applyPlaybackSpeed(bin, requestedPlaybackSpeed)

            if (result == StateChangeReturn.FAILURE) {
                setLoadFailure(
                    DesktopPlaybackFailure(
                        stage = "gstreamer_start",
                        message = "Failed to start playback",
                        cause = IllegalStateException("GStreamer failed to enter the PLAYING state."),
                        isReportable = false,
                    ),
                )
                _isPlaying.value = false
            }
        } catch (e: Exception) {
            YtLogger.e(TAG, "Error starting GStreamer: ${e.message}")
            setLoadFailure(
                DesktopPlaybackFailure(
                    stage = "gstreamer_start",
                    message = e.message ?: "Failed to start playback.",
                    cause = e,
                ),
            )
        }
    }

    private fun setLoadFailure(failure: DesktopPlaybackFailure) {
        _loadFailure.value = failure
        _loadError.value = failure.message
    }

    private fun missingPlayBinFailure() =
        DesktopPlaybackFailure(
            stage = "gstreamer_missing_playback",
            message = "GStreamer playback plugins are missing. Install the base playback plugins and restart Metrolist.",
            isReportable = false,
        )

    private fun Throwable.hasUnsatisfiedNativeDependency(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            if (current is UnsatisfiedLinkError) return true
            current = current.cause?.takeUnless { it === current }
        }
        return false
    }

    private fun findBestAudioSink(): Element? {
        val osName = System.getProperty("os.name").lowercase()
        val sinks =
            when {
                osName.contains("mac") -> listOf("osxaudiosink", "autoaudiosink")
                osName.contains("win") -> listOf("wasapisink", "directsoundsink", "autoaudiosink")
                osName.contains("linux") -> listOf("pipewiresink", "pulsesink", "autoaudiosink", "alsasink")
                else -> listOf("autoaudiosink", "pulsesink", "alsasink")
            }
        for (sinkName in sinks) {
            try {
                val element = ElementFactory.make(sinkName, sinkName)
                if (element != null) return element
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun getDefaultOutputDeviceName(): String? =
        try {
            val defaultMixerName = runCatching { AudioSystem.getMixer(null).mixerInfo.name }.getOrNull().orEmpty()
            val allMixers =
                AudioSystem
                    .getMixerInfo()
                    .filter { info ->
                        try {
                            val mixer = AudioSystem.getMixer(info)
                            mixer.sourceLineInfo.isNotEmpty()
                        } catch (_: Exception) {
                            false
                        }
                    }.joinToString("|") { it.name }
            "$defaultMixerName::$allMixers"
        } catch (_: Exception) {
            null
        }

    private fun startAudioDeviceMonitor() {
        lastDefaultOutputDevice = getDefaultOutputDeviceName()
        scope.launch {
            while (isActive) {
                delay(1000.milliseconds)
                val currentDevices = getDefaultOutputDeviceName()
                if (currentDevices != null && currentDevices != lastDefaultOutputDevice) {
                    YtLogger.d(TAG, "Audio output topology changed: $lastDefaultOutputDevice -> $currentDevices")
                    lastDefaultOutputDevice = currentDevices
                    hotSwapAudioSink()
                }
            }
        }
    }

    private fun hotSwapAudioSink() {
        val bin = playBin ?: return
        val wasPlaying = _isPlaying.value || bin.state == State.PLAYING
        isHotSwapping = true
        try {
            val posMs = _currentPosition.value
            val queryPosNs = runCatching { bin.queryPosition(Format.TIME) }.getOrDefault(-1L)
            val posNs = if (queryPosNs > 0) queryPosNs else (posMs * 1_000_000L)

            // On macOS CoreAudio, GStreamer osxaudiosink requires a pipeline state reset to READY
            // to re-query and bind to the newly selected default output device in System Settings.
            bin.state = State.READY
            playbackSpeed = 1f
            val newSink = findBestAudioSink()
            if (newSink != null) {
                bin.setAudioSink(newSink)
                YtLogger.d(TAG, "Hot-swapped audio sink element to: ${newSink.name}")
            }

            if (wasPlaying) {
                bin.state = State.PLAYING
            } else {
                bin.state = State.PAUSED
            }

            if (posNs > 0) {
                scope.launch {
                    delay(100.milliseconds)
                    for (attempt in 1..8) {
                        val seekOk =
                            runCatching {
                                bin.seekSimple(Format.TIME, EnumSet.of(SeekFlags.FLUSH, SeekFlags.ACCURATE), posNs)
                            }.getOrDefault(false)
                        if (seekOk) {
                            _currentPosition.value = posNs / 1_000_000L
                            if (requestedPlaybackSpeed != 1f) {
                                applyPlaybackSpeed(bin, requestedPlaybackSpeed)
                            }
                            YtLogger.d(TAG, "Restored position after audio device hot-swap to ${posNs / 1_000_000L} ms")
                            break
                        }
                        delay(100.milliseconds)
                    }
                    isHotSwapping = false
                }
            } else {
                if (requestedPlaybackSpeed != 1f) {
                    applyPlaybackSpeed(bin, requestedPlaybackSpeed)
                }
                isHotSwapping = false
            }
        } catch (e: Exception) {
            isHotSwapping = false
            YtLogger.e(TAG, "Failed to hot-swap audio sink: ${e.message}")
        }
    }

    private fun elementAvailable(name: String): Boolean =
        try {
            ElementFactory.find(name) != null
        } catch (_: LinkageError) {
            false
        } catch (_: Exception) {
            false
        }

    private fun isStreamUrlError(
        sourceName: String,
        message: String,
    ): Boolean {
        if (sourceName.contains("souphttpsrc", ignoreCase = true) ||
            sourceName.contains("http", ignoreCase = true)
        ) {
            return true
        }
        if (message.contains("not enough data", ignoreCase = true) ||
            message.contains("internal data stream error", ignoreCase = true) ||
            message.contains("Forbidden", ignoreCase = true) ||
            message.contains("HTTP", ignoreCase = true) ||
            message.contains("403", ignoreCase = true) ||
            message.contains("503", ignoreCase = true)
        ) {
            return true
        }
        return false
    }

    fun pause() {
        playBin?.state = State.PAUSED
    }

    fun resume() {
        playBin?.state = State.PLAYING
    }

    fun stop() {
        playBin?.let { bin ->
            try {
                bin.state = State.NULL
            } catch (_: Exception) {
            }
            bin.dispose()
        }
        playBin = null
        _isPlaying.value = false
    }

    fun seekTo(ms: Long) {
        _currentPosition.value = ms
        // seekSimple takes value in the given format (nanoseconds for TIME)
        playBin?.seekSimple(Format.TIME, EnumSet.of(SeekFlags.FLUSH, SeekFlags.ACCURATE), ms * 1_000_000L)
    }

    fun setVolume(level: Int) {
        volumeLevel = level.coerceIn(0, 100)
        playBin?.set("volume", volumeLevel / 100.0)
    }

    fun playbackSpeed(): Float = playbackSpeed

    fun setPlaybackSpeed(speed: Float) {
        val rate = speed.coerceIn(0.5f, 2f)
        requestedPlaybackSpeed = rate
        val bin = playBin ?: return
        applyPlaybackSpeed(bin, rate)
    }

    private fun applyPlaybackSpeed(
        bin: PlayBin,
        rate: Float,
    ) {
        val position = runCatching { bin.queryPosition(Format.TIME) }.getOrElse { return }
        if (position < 0L) return
        if (
            runCatching {
                bin.seek(
                    rate.toDouble(),
                    Format.TIME,
                    EnumSet.of(SeekFlags.FLUSH, SeekFlags.ACCURATE),
                    SeekType.SET,
                    position,
                    SeekType.NONE,
                    -1L,
                )
            }.getOrDefault(false)
        ) {
            playbackSpeed = rate
            YtLogger.d(TAG, "Playback speed set to $rate")
        }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        stop()
        scope.cancel()
        try {
            Gst.quit()
        } catch (_: Exception) {
        }
    }
}

private interface WindowsKernel32 : Library {
    fun SetDllDirectoryW(pathName: WString): Boolean

    fun SetEnvironmentVariableW(
        name: WString,
        value: WString,
    ): Boolean

    companion object {
        val INSTANCE: WindowsKernel32 = Native.load("kernel32", WindowsKernel32::class.java)
    }
}
