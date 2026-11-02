package com.metrolist.desktop.utils

import com.metrolist.shared.utils.LogBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLoggerTest {
    @Test
    fun fatalErrorsFlushSanitizedStackAndCauseBeforeTerminationWithDetailedLoggingDisabled() {
        val originalOut = System.out
        val originalErr = System.err
        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        val originalSink = LogBridge.sink
        val captured = ByteArrayOutputStream()
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher())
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
}
