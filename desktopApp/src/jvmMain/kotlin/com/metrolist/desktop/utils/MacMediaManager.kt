/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.utils.OsUtil
import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.swing.SwingUtilities

object MacMediaManager {
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private var initialized = false

    interface LibObjC : Library {
        fun objc_getClass(className: String): Pointer?

        fun sel_registerName(selectorName: String): Pointer?

        // Explicit non-vararg signatures for macOS ARM64 / x86_64 ABI stability without crashes
        fun objc_msgSend(
            receiver: Pointer?,
            selector: Pointer?,
        ): Pointer?

        fun objc_msgSend(
            receiver: Pointer?,
            selector: Pointer?,
            arg1: Pointer?,
        ): Pointer?

        fun objc_msgSend(
            receiver: Pointer?,
            selector: Pointer?,
            arg1: String,
        ): Pointer?

        fun objc_msgSend(
            receiver: Pointer?,
            selector: Pointer?,
            arg1: Boolean,
        ): Pointer?

        fun objc_msgSend(
            receiver: Pointer?,
            selector: Pointer?,
            arg1: Double,
        ): Pointer?

        fun objc_msgSend(
            receiver: Pointer?,
            selector: Pointer?,
            arg1: Pointer?,
            arg2: Pointer?,
        ): Pointer?

        fun objc_msgSend(
            receiver: Pointer?,
            selector: Pointer?,
            arg1: ByteArray,
            arg2: Int,
        ): Pointer?

        fun objc_allocateClassPair(
            superclass: Pointer?,
            name: String,
            extraBytes: Int,
        ): Pointer?

        fun class_addMethod(
            cls: Pointer?,
            name: Pointer?,
            imp: Callback,
            types: String,
        ): Boolean

        fun objc_registerClassPair(cls: Pointer?)
    }

    private var libObjC: LibObjC? = null

    // Strong references to keep the ObjC handler alive — ARC will dealloc local vars
    // once setupRemoteCommandCenter returns, silently breaking all remote command callbacks.
    private var remoteCommandHandlerInstance: Pointer? = null

    private val mpLib by lazy {
        runCatching {
            NativeLibrary.getInstance("/System/Library/Frameworks/MediaPlayer.framework/MediaPlayer")
        }.getOrNull()
    }

    private fun getMpSymbol(name: String): Pointer? =
        try {
            mpLib?.getGlobalVariableAddress(name)?.getPointer(0)
        } catch (_: Throwable) {
            null
        }

    private fun invokeDoubleMsgSend(
        receiver: Pointer?,
        selector: Pointer?,
    ): Double {
        if (receiver == null || selector == null) return 0.0
        return try {
            val func = NativeLibrary.getInstance("objc").getFunction("objc_msgSend")
            func.invokeDouble(arrayOf(receiver, selector))
        } catch (_: Throwable) {
            0.0
        }
    }

    private fun sel(name: String): Pointer? = libObjC?.sel_registerName(name)

    private fun getClass(name: String): Pointer? = libObjC?.objc_getClass(name)

    // Keep strong reference to callbacks so garbage collector does not sweep JNA function pointers
    private val commandCallbacks = mutableListOf<Callback>()

    interface RemoteCommandCallback : Callback {
        fun callback(
            self: Pointer?,
            _cmd: Pointer?,
            event: Pointer?,
        ): Int
    }

    fun initialize() {
        if (!OsUtil.isMac || initialized) return
        initialized = true

        scope.launch {
            try {
                AppLogger.info("MacMedia", "Initializing native macOS Media Remote & Progress Bar...")

                // Preload macOS MediaPlayer, AppKit & Foundation frameworks into process memory
                runCatching { Native.load("/System/Library/Frameworks/MediaPlayer.framework/MediaPlayer", Library::class.java) }
                runCatching { Native.load("/System/Library/Frameworks/AppKit.framework/AppKit", Library::class.java) }
                runCatching { Native.load("/System/Library/Frameworks/Foundation.framework/Foundation", Library::class.java) }

                libObjC = Native.load("objc", LibObjC::class.java)
                val objc = libObjC ?: return@launch

                setupRemoteCommandCenter(objc)
                observePlayerState(objc)
                AppLogger.info("MacMedia", "macOS Media Remote & Progress Bar initialization complete")
            } catch (e: Throwable) {
                AppLogger.warning("MacMedia", "Failed to initialize macOS Media Remote: ${e.message}", e)
            }
        }
    }

    private fun setupRemoteCommandCenter(objc: LibObjC) {
        val nsObjectClass =
            getClass("NSObject") ?: run {
                AppLogger.warning("MacMedia", "NSObject class not found")
                return
            }
        val handlerClassName = "MetrolistRemoteCommandHandler_${System.currentTimeMillis()}"
        val handlerClass =
            objc.objc_allocateClassPair(nsObjectClass, handlerClassName, 0) ?: run {
                AppLogger.warning("MacMedia", "Failed to allocate handler class pair")
                return
            }

        val playPauseCallback =
            object : RemoteCommandCallback {
                override fun callback(
                    self: Pointer?,
                    _cmd: Pointer?,
                    event: Pointer?,
                ): Int {
                    SwingUtilities.invokeLater {
                        if (PlayerState.isPlaying) {
                            PlayerState.player.pause()
                        } else {
                            PlayerState.player.resume()
                        }
                    }
                    return 0 // MPRemoteCommandHandlerStatusSuccess
                }
            }
        commandCallbacks.add(playPauseCallback)

        val nextCallback =
            object : RemoteCommandCallback {
                override fun callback(
                    self: Pointer?,
                    _cmd: Pointer?,
                    event: Pointer?,
                ): Int {
                    SwingUtilities.invokeLater { PlayerState.skipNext() }
                    return 0
                }
            }
        commandCallbacks.add(nextCallback)

        val prevCallback =
            object : RemoteCommandCallback {
                override fun callback(
                    self: Pointer?,
                    _cmd: Pointer?,
                    event: Pointer?,
                ): Int {
                    SwingUtilities.invokeLater { PlayerState.skipPrevious() }
                    return 0
                }
            }
        commandCallbacks.add(prevCallback)

        // skipForward / skipBackward — these are the << >> buttons shown in the
        // macOS Now Playing widget. Wire them to skip-track so they behave identically
        // to the nextTrack / previousTrack commands.
        val skipFwdCallback =
            object : RemoteCommandCallback {
                override fun callback(
                    self: Pointer?,
                    _cmd: Pointer?,
                    event: Pointer?,
                ): Int {
                    SwingUtilities.invokeLater { PlayerState.skipNext() }
                    return 0
                }
            }
        commandCallbacks.add(skipFwdCallback)

        val skipBwdCallback =
            object : RemoteCommandCallback {
                override fun callback(
                    self: Pointer?,
                    _cmd: Pointer?,
                    event: Pointer?,
                ): Int {
                    SwingUtilities.invokeLater { PlayerState.skipPrevious() }
                    return 0
                }
            }
        commandCallbacks.add(skipBwdCallback)

        val playCallback =
            object : RemoteCommandCallback {
                override fun callback(
                    self: Pointer?,
                    _cmd: Pointer?,
                    event: Pointer?,
                ): Int {
                    SwingUtilities.invokeLater { PlayerState.player.resume() }
                    return 0
                }
            }
        commandCallbacks.add(playCallback)

        val pauseCallback =
            object : RemoteCommandCallback {
                override fun callback(
                    self: Pointer?,
                    _cmd: Pointer?,
                    event: Pointer?,
                ): Int {
                    SwingUtilities.invokeLater { PlayerState.player.pause() }
                    return 0
                }
            }
        commandCallbacks.add(pauseCallback)

        val seekCallback =
            object : RemoteCommandCallback {
                override fun callback(
                    self: Pointer?,
                    _cmd: Pointer?,
                    event: Pointer?,
                ): Int {
                    if (event != null) {
                        val selPosTime = sel("positionTime")
                        val doubleVal = invokeDoubleMsgSend(event, selPosTime)
                        val targetMs = (doubleVal * 1000.0).toLong()
                        SwingUtilities.invokeLater { PlayerState.seekToPosition(targetMs) }
                    }
                    return 0
                }
            }
        commandCallbacks.add(seekCallback)

        val selPlayPause = sel("onTogglePlayPause:")
        val selNext = sel("onNextTrack:")
        val selPrev = sel("onPreviousTrack:")
        val selSkipFwd = sel("onSkipForward:")
        val selSkipBwd = sel("onSkipBackward:")
        val selPlay = sel("onPlay:")
        val selPause = sel("onPause:")
        val selSeek = sel("onChangePlaybackPosition:")

        if (selPlayPause != null) objc.class_addMethod(handlerClass, selPlayPause, playPauseCallback, "i@:@")
        if (selNext != null) objc.class_addMethod(handlerClass, selNext, nextCallback, "i@:@")
        if (selPrev != null) objc.class_addMethod(handlerClass, selPrev, prevCallback, "i@:@")
        if (selSkipFwd != null) objc.class_addMethod(handlerClass, selSkipFwd, skipFwdCallback, "i@:@")
        if (selSkipBwd != null) objc.class_addMethod(handlerClass, selSkipBwd, skipBwdCallback, "i@:@")
        if (selPlay != null) objc.class_addMethod(handlerClass, selPlay, playCallback, "i@:@")
        if (selPause != null) objc.class_addMethod(handlerClass, selPause, pauseCallback, "i@:@")
        if (selSeek != null) objc.class_addMethod(handlerClass, selSeek, seekCallback, "i@:@")

        objc.objc_registerClassPair(handlerClass)

        val allocSel = sel("alloc") ?: return
        val initSel = sel("init") ?: return
        val retainSel = sel("retain") ?: return
        val allocObj = objc.objc_msgSend(handlerClass, allocSel) ?: return
        val handlerInstance = objc.objc_msgSend(allocObj, initSel) ?: return
        // Retain the handler so ARC doesn't release it when this function returns.
        // Without this, all addTarget:action: bindings become dangling and callbacks never fire.
        objc.objc_msgSend(handlerInstance, retainSel)
        remoteCommandHandlerInstance = handlerInstance

        val commandCenterClass =
            getClass("MPRemoteCommandCenter") ?: run {
                AppLogger.warning("MacMedia", "MPRemoteCommandCenter class not found")
                return
            }
        val sharedCenterSel = sel("sharedCommandCenter") ?: return
        val sharedCenter =
            objc.objc_msgSend(commandCenterClass, sharedCenterSel) ?: run {
                AppLogger.warning("MacMedia", "sharedCommandCenter returned null")
                return
            }

        val selAddTarget = sel("addTarget:action:") ?: return
        val selSetEnabled = sel("setEnabled:") ?: return

        fun registerCmd(
            cmdSelector: String,
            actionSelector: Pointer?,
        ) {
            val cmdSel = sel(cmdSelector) ?: return
            val cmd = objc.objc_msgSend(sharedCenter, cmdSel) ?: return
            if (actionSelector != null) {
                objc.objc_msgSend(cmd, selAddTarget, handlerInstance, actionSelector)
            }
            objc.objc_msgSend(cmd, selSetEnabled, true)
        }

        registerCmd("togglePlayPauseCommand", selPlayPause)
        registerCmd("nextTrackCommand", selNext)
        registerCmd("previousTrackCommand", selPrev)
        registerCmd("skipForwardCommand", selSkipFwd)
        registerCmd("skipBackwardCommand", selSkipBwd)
        registerCmd("playCommand", selPlay)
        registerCmd("pauseCommand", selPause)
        registerCmd("changePlaybackPositionCommand", selSeek)
        AppLogger.info("MacMedia", "MPRemoteCommandCenter handlers and seek controls registered successfully")
    }

    private fun observePlayerState(objc: LibObjC) {
        scope.launch {
            var lastTrackId: String? = null
            var lastIsPlaying: Boolean? = null
            var lastPosSec: Long = -1

            while (true) {
                try {
                    val track = PlayerState.currentTrack
                    val playing = PlayerState.isPlaying
                    val currentPosSec = PlayerState.player.currentPosition.value / 1000L

                    if (track?.id != lastTrackId || playing != lastIsPlaying || (playing && Math.abs(currentPosSec - lastPosSec) >= 1)) {
                        lastTrackId = track?.id
                        lastIsPlaying = playing
                        lastPosSec = currentPosSec
                        updateNowPlayingInfo(objc, track, playing)
                    }
                } catch (_: Exception) {
                }
                delay(1000)
            }
        }
    }

    private suspend fun fetchArtworkImage(
        objc: LibObjC,
        urlString: String,
    ): Pointer? =
        withContext(Dispatchers.IO) {
            try {
                val bytes =
                    java.net
                        .URI(urlString)
                        .toURL()
                        .openStream()
                        .use { it.readBytes() }
                if (bytes.isEmpty()) return@withContext null

                val nsDataClass = getClass("NSData") ?: return@withContext null
                val dataWithBytesSel = sel("dataWithBytes:length:") ?: return@withContext null
                val nsData = objc.objc_msgSend(nsDataClass, dataWithBytesSel, bytes, bytes.size) ?: return@withContext null

                val nsImageClass = getClass("NSImage") ?: return@withContext null
                val allocSel = sel("alloc") ?: return@withContext null
                val initWithDataSel = sel("initWithData:") ?: return@withContext null
                val nsImage =
                    objc.objc_msgSend(objc.objc_msgSend(nsImageClass, allocSel), initWithDataSel, nsData) ?: return@withContext null

                val artworkClass = getClass("MPMediaItemArtwork") ?: return@withContext nsImage
                val initWithImageSel = sel("initWithImage:") ?: return@withContext nsImage
                val artworkObj = objc.objc_msgSend(objc.objc_msgSend(artworkClass, allocSel), initWithImageSel, nsImage)
                artworkObj ?: nsImage
            } catch (e: Throwable) {
                null
            }
        }

    private suspend fun updateNowPlayingInfo(
        objc: LibObjC,
        track: com.metrolist.shared.model.SongItem?,
        isPlaying: Boolean,
    ) {
        val nowPlayingClass = getClass("MPNowPlayingInfoCenter") ?: return
        val defaultCenterSel = sel("defaultCenter") ?: return
        val defaultCenter = objc.objc_msgSend(nowPlayingClass, defaultCenterSel) ?: return
        val nsDictClass = getClass("NSMutableDictionary") ?: return
        val dictSel = sel("dictionary") ?: return
        val dict = objc.objc_msgSend(nsDictClass, dictSel) ?: return

        val selSetObject = sel("setObject:forKey:") ?: return

        fun nsString(str: String): Pointer? {
            val nsStrClass = getClass("NSString") ?: return null
            val utfSel = sel("stringWithUTF8String:") ?: return null
            return objc.objc_msgSend(nsStrClass, utfSel, str)
        }

        fun nsNumber(value: Double): Pointer? {
            val nsNumClass = getClass("NSNumber") ?: return null
            val doubleSel = sel("numberWithDouble:") ?: return null
            return objc.objc_msgSend(nsNumClass, doubleSel, value)
        }

        fun getKeyPointer(symbolName: String): Pointer? = getMpSymbol(symbolName) ?: nsString(symbolName)

        if (track != null) {
            val title = track.title
            val artist = track.artists.joinToString(", ") { it.name }
            val album = track.album?.name ?: ""
            val thumbUrl = track.thumbnail

            val titleKey = getKeyPointer("MPMediaItemPropertyTitle")
            val artistKey = getKeyPointer("MPMediaItemPropertyArtist")
            val albumKey = getKeyPointer("MPMediaItemPropertyAlbumTitle")
            val durationKey = getKeyPointer("MPMediaItemPropertyPlaybackDuration")
            val elapsedKey = getKeyPointer("MPNowPlayingInfoPropertyElapsedPlaybackTime")
            val rateKey = getKeyPointer("MPNowPlayingInfoPropertyPlaybackRate")
            val artworkKey = getKeyPointer("MPMediaItemPropertyArtwork")

            if (titleKey != null) {
                nsString(title)?.let { objc.objc_msgSend(dict, selSetObject, it, titleKey) }
            }
            if (artistKey != null && artist.isNotBlank()) {
                nsString(artist)?.let { objc.objc_msgSend(dict, selSetObject, it, artistKey) }
            }
            if (albumKey != null && album.isNotBlank()) {
                nsString(album)?.let { objc.objc_msgSend(dict, selSetObject, it, albumKey) }
            }
            if (rateKey != null) {
                nsNumber(if (isPlaying) 1.0 else 0.0)?.let { objc.objc_msgSend(dict, selSetObject, it, rateKey) }
            }

            val durationSec =
                PlayerState.player.duration.value
                    .toDouble() / 1000.0
            val positionSec =
                PlayerState.player.currentPosition.value
                    .toDouble() / 1000.0
            if (durationKey != null && durationSec > 0) {
                nsNumber(durationSec)?.let { objc.objc_msgSend(dict, selSetObject, it, durationKey) }
            }
            if (elapsedKey != null && positionSec >= 0) {
                nsNumber(positionSec)?.let { objc.objc_msgSend(dict, selSetObject, it, elapsedKey) }
            }

            if (artworkKey != null && !thumbUrl.isNullOrBlank()) {
                fetchArtworkImage(objc, thumbUrl)?.let { artworkObj ->
                    objc.objc_msgSend(dict, selSetObject, artworkObj, artworkKey)
                }
            }
        }

        val setInfoSel = sel("setNowPlayingInfo:") ?: return
        objc.objc_msgSend(defaultCenter, setInfoSel, dict)
    }
}
