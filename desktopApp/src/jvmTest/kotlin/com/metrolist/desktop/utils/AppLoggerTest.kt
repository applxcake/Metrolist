package com.metrolist.desktop.utils

import com.metrolist.shared.utils.LogBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.io.RandomAccessFile
import java.util.zip.ZipFile
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLoggerTest {
    @Test
    fun logTailBoundsLargeUtf8FilesAndReadsShortFiles() {
        val directory = createTempDirectory("metrolist-log-tail").toFile()
        try {
            val file = File(directory, "app.log")
            file.writeText("old log".repeat(100_000) + "終わり".repeat(4000))
            assertEquals(file.readText().takeLast(10_000), readLogTail(file))
            file.writeText("short log")
            assertEquals("short log", readLogTail(file))
            file.writeText("")
            assertEquals("", readLogTail(file))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun fatalErrorsFlushSanitizedStackAndCauseBeforeTerminationWithDetailedLoggingDisabled() {
        val originalOut = System.out
        val originalErr = System.err
        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        val originalSink = LogBridge.sink
        val captured = ByteArrayOutputStream()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val directory = createTempDirectory("metrolist-logger-test").toFile()
        var terminated = false
        try {
            System.setErr(PrintStream(captured))
            AppLogger.initialize(scope, logDirectory = directory) {
                val log = File(directory, "app.log").readText()
                assertTrue("IllegalStateException" in log)
                assertTrue("Caused by: java.lang.IllegalArgumentException" in log)
                assertTrue("AppLoggerTest" in log)
                assertFalse("token=secret" in log)
                terminated = true
            }
            AppLogger.setEnabled(false)
            AppLogger.info("Test", "Startup complete")
            AppLogger.debug("Test", "Hidden debug message")
            System.out.println("GET https://user:password@example.test/?token=stdout-secret")
            val error = IllegalStateException("Playback failed", IllegalArgumentException("https://example.test/?token=secret"))
            Thread.getDefaultUncaughtExceptionHandler().uncaughtException(Thread.currentThread(), error)
            val output = captured.toString()
            assertTrue(terminated)
            val log = File(directory, "app.log").readText()
            assertFalse("Startup complete" in log)
            assertFalse("Hidden debug message" in log)
            assertFalse("stdout-secret" in log)
            assertFalse("user:password" in log)
            assertTrue("IllegalStateException" in output)
            assertTrue("Caused by: java.lang.IllegalArgumentException" in output)
            assertTrue("AppLoggerTest" in output)
            assertFalse("token=secret" in output)
        } finally {
            AppLogger.shutdown()
            scope.cancel()
            LogBridge.sink = originalSink
            Thread.setDefaultUncaughtExceptionHandler(originalHandler)
            System.setOut(originalOut)
            System.setErr(originalErr)
            directory.deleteRecursively()
        }
    }

    @Test
    fun rotationKeepsFiveBoundedArchivesAndConcurrentFlushesDoNotLoseEntries() {
        val originalOut = System.out
        val originalErr = System.err
        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        val originalSink = LogBridge.sink
        val directory = createTempDirectory("metrolist-logger-rotation").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            AppLogger.initialize(scope, logDirectory = directory)
            for (index in 1..5) File(directory, "app.log.$index").writeText("archive-$index")
            RandomAccessFile(File(directory, "app.log"), "rw").use { it.setLength(10L * 1024 * 1024) }
            AppLogger.setEnabled(true)
            AppLogger.debug("Test", "Detailed logging enabled")
            AppLogger.flush()
            assertEquals("archive-4", File(directory, "app.log.5").readText())
            assertTrue("Detailed logging enabled" in File(directory, "app.log").readText())
            val workers =
                List(4) { worker ->
                    Thread {
                        repeat(20) { entry ->
                            AppLogger.info("Test", "worker=$worker entry=$entry;")
                            AppLogger.flush()
                        }
                    }.apply { start() }
                }
            workers.forEach(Thread::join)
            val content = File(directory, "app.log").readText()
            repeat(4) { worker ->
                repeat(20) { entry ->
                    assertEquals(1, content.lineSequence().count { "worker=$worker entry=$entry;" in it })
                }
            }
            val archive = File(directory, "logs.zip")
            assertTrue(AppLogger.exportLogs(archive))
            ZipFile(archive).use { assertEquals(6, it.size()) }
            val brokenLog = File(directory, "app.log.5")
            assertTrue(brokenLog.delete())
            assertTrue(brokenLog.mkdir())
            assertFalse(AppLogger.exportLogs(archive))
            assertFalse(archive.exists())
            assertTrue(brokenLog.delete())
            brokenLog.writeText("replaced archive")
            assertEquals(6, AppLogger.getLogFiles().size)
            assertTrue(AppLogger.getLogFiles().all { it.length() <= 10L * 1024 * 1024 })
        } finally {
            AppLogger.shutdown()
            AppLogger.setEnabled(false)
            scope.cancel()
            LogBridge.sink = originalSink
            Thread.setDefaultUncaughtExceptionHandler(originalHandler)
            System.setOut(originalOut)
            System.setErr(originalErr)
            directory.deleteRecursively()
        }
    }

    @Test
    fun redactsSignedUrlCredentialsAndAddresses() {
        val raw =
            "GET https://user:pass@media.example/file?pot=secret&sig=signed&n=nonce&ns=namespace&spc=proof from 192.0.2.1"
        val sanitized = AppLogger.sanitize(raw)

        listOf("secret", "signed", "nonce", "namespace", "proof", "192.0.2.1", "user:pass").forEach {
            assertFalse(it in sanitized)
        }
        assertTrue("<redacted>" in sanitized)
        assertTrue("<redacted-ip>" in sanitized)
    }
}
