/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.utils.LogBridge
import com.metrolist.shared.utils.XdgUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileWriter
import java.io.OutputStream
import java.io.PrintStream
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds

object AppLogger {
    private const val MAX_LOG_SIZE = 10 * 1024 * 1024 // 10MB
    private const val MAX_LOG_FILES = 5
    private const val LOG_BUFFER_SIZE = 1000
    private val sensitiveQueryRegex =
        Regex("""(?i)([?&](?:pot|sig|signature|n|ns|spc|lsig|token|key|auth|cookie)=)[^&\s]+""")
    private val sensitiveHeaderRegex = Regex("""(?i)\b(cookie|authorization)\s*[:=]\s*[^\r\n]+""")
    private val urlCredentialsRegex = Regex("""(?i)(https?://)[^/@\s]+@""")
    private val ipAddressRegex = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")

    private val baseDir = File(XdgUtils.getXdgStateHome(), "metrolist")
    private val logDir = File(baseDir, "logs")
    private val logFile = File(logDir, "app.log")
    private val logBuffer = ConcurrentLinkedQueue<LogEntry>()
    private val isInitialized = AtomicBoolean(false)
    private var originalOut: PrintStream? = null
    private var originalErr: PrintStream? = null
    private var flushJob: Job? = null
    private var scope: CoroutineScope? = null
    private var isEnabled = AtomicBoolean(false)

    private data class LogEntry(
        val timestamp: Long,
        val level: Level,
        val tag: String,
        val message: String,
        val throwable: Throwable? = null,
    )

    enum class Level {
        VERBOSE,
        DEBUG,
        INFO,
        WARNING,
        ERROR,
    }

    fun initialize(
        coroutineScope: CoroutineScope,
        onUncaughtException: (() -> Unit)? = null,
    ) {
        if (isInitialized.getAndSet(true)) return

        scope = coroutineScope
        logDir.mkdirs()
        originalOut = System.out
        originalErr = System.err

        System.setOut(createTeePrintStream(originalOut, Level.INFO, "STDOUT"))
        System.setErr(createTeePrintStream(originalErr, Level.WARNING, "STDERR"))

        LogBridge.sink = { level, tag, message, throwable ->
            when (level) {
                "VERBOSE" -> {
                    verbose(tag, message)
                }

                "DEBUG" -> {
                    debug(tag, message)
                }

                "INFO" -> {
                    info(tag, message)
                }

                "WARN" -> {
                    if (throwable != null) {
                        warning(tag, message, throwable)
                    } else {
                        warning(tag, message)
                    }
                }

                "ERROR" -> {
                    if (throwable != null) {
                        error(tag, message, throwable)
                    } else {
                        error(tag, message)
                    }
                }
            }
        }

        // Start periodic flush
        flushJob =
            scope?.launch(Dispatchers.IO) {
                while (true) {
                    delay(5000.milliseconds) // Flush every 5 seconds
                    flush()
                }
            }

        val defaultUncaughtExceptionHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                error("UncaughtException", "Uncaught exception type=${throwable::class.simpleName ?: "Throwable"}")
                flush()
            } finally {
                if (onUncaughtException != null) {
                    runCatching(onUncaughtException)
                } else {
                    defaultUncaughtExceptionHandler?.uncaughtException(thread, throwable)
                }
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        isEnabled.set(enabled)
        if (enabled) {
            logDir.mkdirs()
        }
    }

    fun shutdown() {
        flushJob?.cancel()
        flush()
        isInitialized.set(false)
    }

    fun verbose(
        tag: String,
        message: String,
    ) {
        log(Level.VERBOSE, tag, message)
    }

    fun debug(
        tag: String,
        message: String,
    ) {
        log(Level.DEBUG, tag, message)
    }

    fun info(
        tag: String,
        message: String,
    ) {
        log(Level.INFO, tag, message)
    }

    fun warning(
        tag: String,
        message: String,
    ) {
        log(Level.WARNING, tag, message)
    }

    fun warning(
        tag: String,
        message: String,
        throwable: Throwable,
    ) {
        log(Level.WARNING, tag, message, throwable)
    }

    fun error(
        tag: String,
        message: String,
    ) {
        log(Level.ERROR, tag, message)
    }

    fun error(
        tag: String,
        message: String,
        throwable: Throwable,
    ) {
        log(Level.ERROR, tag, message, throwable)
    }

    private fun log(
        level: Level,
        tag: String,
        message: String,
        throwable: Throwable? = null,
    ) {
        if (!isInitialized.get()) return

        val entry =
            LogEntry(
                timestamp = System.currentTimeMillis(),
                level = level,
                tag = tag,
                message = sanitize(message),
                throwable = throwable,
            )

        // Add to buffer
        logBuffer.offer(entry)

        // Trim buffer if too large
        while (logBuffer.size > LOG_BUFFER_SIZE) {
            logBuffer.poll()
        }

        if (BuildConfig.DEBUG) {
            val formatted = formatEntry(entry)
            when (level) {
                Level.VERBOSE, Level.DEBUG, Level.INFO -> originalOut?.println(formatted) ?: println(formatted)
                Level.WARNING -> originalErr?.println("WARNING: $formatted") ?: System.err.println("WARNING: $formatted")
                Level.ERROR -> originalErr?.println("ERROR: $formatted") ?: System.err.println("ERROR: $formatted")
            }
        }
    }

    private fun createTeePrintStream(
        target: PrintStream?,
        level: Level,
        tag: String,
    ): PrintStream =
        PrintStream(
            object : OutputStream() {
                private val buffer = StringBuilder()

                override fun write(b: Int) {
                    if (b == '\n'.code) {
                        flushBuffer()
                    } else if (b != '\r'.code) {
                        buffer.append(b.toChar())
                    }
                }

                override fun write(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ) {
                    val text = String(b, off, len)
                    text.forEach { ch ->
                        when (ch) {
                            '\n' -> {
                                flushBuffer()
                            }

                            '\r' -> {}

                            else -> {
                                buffer.append(ch)
                            }
                        }
                    }
                }

                override fun flush() {
                    flushBuffer()
                }

                override fun close() {
                    flushBuffer()
                    target?.flush()
                }

                private fun flushBuffer() {
                    if (buffer.isEmpty()) return
                    val line = buffer.toString()
                    buffer.setLength(0)
                    if (line.isNotBlank()) {
                        target?.println(sanitize(line))
                        when (level) {
                            Level.VERBOSE -> verbose(tag, line)
                            Level.DEBUG -> debug(tag, line)
                            Level.INFO -> info(tag, line)
                            Level.WARNING -> warning(tag, line)
                            Level.ERROR -> error(tag, line)
                        }
                    }
                }
            },
            true,
        )

    private fun formatEntry(entry: LogEntry): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(entry.timestamp))
        val levelStr = entry.level.name.take(4)
        val throwableStr =
            if (entry.throwable != null) {
                "\n${sanitize(getStackTrace(entry.throwable))}"
            } else {
                ""
            }
        return "[$timestamp] [$levelStr] [${entry.tag}] ${entry.message}$throwableStr"
    }

    internal fun sanitize(value: String): String =
        value
            .replace(sensitiveQueryRegex, "$1<redacted>")
            .replace(sensitiveHeaderRegex, "$1: <redacted>")
            .replace(urlCredentialsRegex, "$1<redacted>@")
            .replace(ipAddressRegex, "<redacted-ip>")

    private fun getStackTrace(throwable: Throwable): String {
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        throwable.printStackTrace(pw)
        return sw.toString()
    }

    fun flush() {
        if (logBuffer.isEmpty()) return
        if (!isEnabled.get()) {
            // Just clear the buffer if logging is disabled
            logBuffer.clear()
            return
        }

        try {
            FileWriter(logFile, true).use { writer ->
                var entry: LogEntry?
                while (logBuffer.poll().also { entry = it } != null) {
                    writer.write(formatEntry(entry ?: continue))
                    writer.write("\n")
                }
            }

            // Check file size and rotate if needed
            if (logFile.length() > MAX_LOG_SIZE) {
                rotateLogs()
            }
        } catch (e: Exception) {
            originalErr?.println("Failed to flush logs: ${e.message}") ?: System.err.println("Failed to flush logs: ${e.message}")
        }
    }

    private fun rotateLogs() {
        try {
            // Delete oldest log if we have too many
            val oldestLog = File(logDir, "app.log.$MAX_LOG_FILES")
            if (oldestLog.exists()) {
                oldestLog.delete()
            }

            // Rotate existing logs
            for (i in MAX_LOG_FILES downTo 2) {
                val oldFile = File(logDir, "app.log.${i - 1}")
                val newFile = File(logDir, "app.log.$i")
                if (oldFile.exists()) {
                    oldFile.renameTo(newFile)
                }
            }

            // Move current log to .1
            if (logFile.exists()) {
                val rotated = File(logDir, "app.log.1")
                logFile.renameTo(rotated)
            }
        } catch (e: Exception) {
            originalErr?.println("Failed to rotate logs: ${e.message}") ?: System.err.println("Failed to rotate logs: ${e.message}")
        }
    }

    fun getLogFiles(): List<File> {
        val logs = mutableListOf<File>()
        if (logFile.exists()) {
            logs.add(logFile)
        }
        for (i in 1..MAX_LOG_FILES) {
            val rotated = File(logDir, "app.log.$i")
            if (rotated.exists()) {
                logs.add(rotated)
            }
        }
        return logs.sortedByDescending { it.lastModified() }
    }

    fun exportLogs(destination: File): Boolean =
        try {
            val zipFile = java.util.zip.ZipOutputStream(destination.outputStream())
            getLogFiles().forEach { logFile ->
                val entry = java.util.zip.ZipEntry(logFile.name)
                zipFile.putNextEntry(entry)
                logFile.inputStream().use { it.copyTo(zipFile) }
                zipFile.closeEntry()
            }
            zipFile.close()
            true
        } catch (e: Exception) {
            error("AppLogger", "Failed to export logs", e)
            false
        }

    fun getLogDirectory(): File = logDir
}
