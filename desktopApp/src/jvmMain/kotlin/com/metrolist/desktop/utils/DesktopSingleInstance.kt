package com.metrolist.desktop.utils

import com.metrolist.shared.utils.XdgUtils
import java.awt.EventQueue
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.ClosedWatchServiceException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.StandardWatchEventKinds.ENTRY_CREATE
import java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY
import java.nio.file.WatchService
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

internal class SingleInstanceLock(
    private val directory: Path,
    identifier: String,
) {
    private val lockFile = directory.resolve("$identifier.lock")
    private val restoreRequestFile = directory.resolve("$identifier.restore")
    private var channel: FileChannel? = null
    private var fileLock: FileLock? = null
    private var watchService: WatchService? = null
    private var watcherThread: Thread? = null
    private val released = AtomicBoolean(true)

    @Synchronized
    fun acquire(
        payload: String? = null,
        onRestoreRequest: (String?) -> Unit,
    ): Boolean {
        Files.createDirectories(directory)
        val candidateChannel =
            FileChannel.open(
                lockFile,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
            )
        val candidateLock =
            try {
                candidateChannel.tryLock()
            } catch (_: OverlappingFileLockException) {
                null
            }
        if (candidateLock == null) {
            candidateChannel.close()
            signalRestoreRequest(payload)
            return false
        }

        channel = candidateChannel
        fileLock = candidateLock
        released.set(false)
        Files.deleteIfExists(restoreRequestFile)
        startRestoreWatcher(onRestoreRequest)
        return true
    }

    private fun signalRestoreRequest(payload: String?) {
        val content = payload?.trim()?.takeIf { it.isNotEmpty() } ?: System.nanoTime().toString()
        Files.writeString(
            restoreRequestFile,
            content,
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING,
            StandardOpenOption.WRITE,
        )
    }

    private fun startRestoreWatcher(onRestoreRequest: (String?) -> Unit) {
        val watcher = FileSystems.getDefault().newWatchService()
        val highSensitivity =
            runCatching {
                val clazz = Class.forName("com.sun.nio.file.SensitivityWatchEventModifier")
                val field = clazz.getField("HIGH")
                field.get(null) as? java.nio.file.WatchEvent.Modifier
            }.getOrNull()
        if (highSensitivity != null) {
            directory.register(watcher, arrayOf(ENTRY_CREATE, ENTRY_MODIFY), highSensitivity)
        } else {
            directory.register(watcher, ENTRY_CREATE, ENTRY_MODIFY)
        }
        watchService = watcher
        watcherThread =
            thread(name = "MetrolistSingleInstance", isDaemon = true) {
                try {
                    while (!released.get()) {
                        val key = watcher.take()
                        val restoreRequested = key.pollEvents().any { event -> event.context() == restoreRequestFile.fileName }
                        if (!key.reset()) break
                        if (restoreRequested && Files.exists(restoreRequestFile)) {
                            val payload = runCatching { Files.readString(restoreRequestFile).trim() }.getOrNull()
                            Files.deleteIfExists(restoreRequestFile)
                            runCatching { onRestoreRequest(payload) }
                        }
                    }
                } catch (_: ClosedWatchServiceException) {
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
    }

    @Synchronized
    fun release() {
        if (!released.compareAndSet(false, true)) return
        runCatching { watchService?.close() }
        watcherThread?.interrupt()
        watcherThread = null
        watchService = null
        runCatching { fileLock?.release() }
        fileLock = null
        runCatching { channel?.close() }
        channel = null
        runCatching { Files.deleteIfExists(restoreRequestFile) }
    }
}

object DesktopSingleInstance {
    private val lock =
        SingleInstanceLock(
            directory = XdgUtils.getXdgStateHome().toPath().resolve("metrolist"),
            identifier = "metrolist",
        )
    private val pendingRestore = AtomicBoolean(false)
    private val pendingPayload = AtomicReference<String?>(null)

    @Volatile
    private var restoreHandler: ((String?) -> Unit)? = null

    fun acquire(args: Array<String> = emptyArray()): Boolean {
        val payload = args.firstOrNull { it.isNotBlank() }
        val acquired =
            lock.acquire(payload) { receivedPayload ->
                EventQueue.invokeLater {
                    val handler = restoreHandler
                    if (handler != null) {
                        handler.invoke(receivedPayload)
                    } else {
                        pendingPayload.set(receivedPayload)
                        pendingRestore.set(true)
                    }
                }
            }
        if (acquired) {
            Runtime.getRuntime().addShutdownHook(
                thread(start = false, name = "MetrolistInstanceRelease") { release() },
            )
        }
        return acquired
    }

    fun setRestoreHandler(handler: (String?) -> Unit) {
        restoreHandler = handler
        if (pendingRestore.getAndSet(false)) {
            val payload = pendingPayload.getAndSet(null)
            EventQueue.invokeLater { handler(payload) }
        }
    }

    fun setRestoreHandler(handler: () -> Unit) {
        setRestoreHandler { _ -> handler() }
    }

    fun release() {
        restoreHandler = null
        pendingPayload.set(null)
        pendingRestore.set(false)
        lock.release()
    }
}
