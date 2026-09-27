@file:Suppress("FunctionName")

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.playback.PlayerState
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLong
import com.sun.jna.Platform
import com.sun.jna.Pointer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

object NativeMemoryTrimmer {
    private const val SETTLE_DELAY_MS = 5_000L

    private val explicitRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val trimAction: (() -> Unit)? by lazy {
        runCatching {
            when {
                Platform.isLinux() -> {
                    val allocator = Native.load(Platform.C_LIBRARY_NAME, LinuxAllocator::class.java)
                    val action: () -> Unit = { allocator.malloc_trim(NativeLong(0L)) }
                    action
                }

                Platform.isWindows() -> {
                    val allocator = Native.load("msvcrt", WindowsAllocator::class.java)
                    val action: () -> Unit = { allocator._heapmin() }
                    action
                }

                Platform.isMac() -> {
                    val allocator = Native.load(Platform.C_LIBRARY_NAME, MacAllocator::class.java)
                    val zone = requireNotNull(allocator.malloc_default_zone())
                    val action: () -> Unit = { allocator.malloc_zone_pressure_relief(zone, NativeLong(0L)) }
                    action
                }

                else -> {
                    null
                }
            }
        }.getOrNull()
    }

    fun initialize() {
        AppState.scope.launch {
            trimAfterEvents(
                merge(
                    PlayerState.player.currentSong
                        .mapNotNull { it?.id }
                        .distinctUntilChanged()
                        .map { },
                    PlayerState.player.isPlaying
                        .drop(1)
                        .filter { !it }
                        .map { },
                    explicitRequests,
                ),
            ) {
                withContext(Dispatchers.IO) {
                    runCatching { trimAction?.invoke() }
                }
            }
        }
    }

    fun schedule() {
        explicitRequests.tryEmit(Unit)
    }

    internal suspend fun trimAfterEvents(
        events: Flow<Unit>,
        settleDelayMs: Long = SETTLE_DELAY_MS,
        trim: suspend () -> Unit,
    ) {
        events.collectLatest {
            delay(settleDelayMs.milliseconds)
            trim()
        }
    }

    private interface LinuxAllocator : Library {
        fun malloc_trim(pad: NativeLong): Int
    }

    private interface WindowsAllocator : Library {
        fun _heapmin(): Int
    }

    private interface MacAllocator : Library {
        fun malloc_default_zone(): Pointer?

        fun malloc_zone_pressure_relief(
            zone: Pointer,
            goal: NativeLong,
        ): NativeLong
    }
}
