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
    fun acquire(onRestoreRequest: () -> Unit): Boolean {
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
            signalRestoreRequest()
            return false
        }

        channel = candidateChannel
        fileLock = candidateLock
        released.set(false)
        Files.deleteIfExists(restoreRequestFile)
        startRestoreWatcher(onRestoreRequest)
        return true
    }

    private fun signalRestoreRequest() {
        Files.writeString(
            restoreRequestFile,
            System.nanoTime().toString(),
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING,
            StandardOpenOption.WRITE,
        )
    }

    private fun startRestoreWatcher(onRestoreRequest: () -> Unit) {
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
                        if (restoreRequested && Files.deleteIfExists(restoreRequestFile)) {
                            runCatching(onRestoreRequest)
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

    @Volatile
    private var restoreHandler: (() -> Unit)? = null

    fun acquire(): Boolean {
        val acquired =
            lock.acquire {
                EventQueue.invokeLater {
                    restoreHandler?.invoke() ?: pendingRestore.set(true)
                }
            }
        if (acquired) {
            Runtime.getRuntime().addShutdownHook(
                thread(start = false, name = "MetrolistInstanceRelease") { release() },
            )
        }
        return acquired
    }

    fun setRestoreHandler(handler: () -> Unit) {
        restoreHandler = handler
        if (pendingRestore.getAndSet(false)) EventQueue.invokeLater(handler)
    }

    fun release() {
        restoreHandler = null
        lock.release()
    }
}
