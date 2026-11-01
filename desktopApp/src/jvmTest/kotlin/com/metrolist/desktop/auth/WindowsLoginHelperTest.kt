package com.metrolist.desktop.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class WindowsLoginHelperTest {
    @Test
    fun diagnosticOutputDoesNotContaminateTheResult() =
        runBlocking {
            assumeTrue(Files.isExecutable(Path.of("/bin/sh")))
            val output =
                readWindowsLoginHelperOutput(
                    ProcessBuilder("/bin/sh", "-c", "printf diagnostic >&2; printf '{\"cookie\":\"test\"}'"),
                )
            assertEquals("{\"cookie\":\"test\"}", output)
        }

    @Test
    fun cancellationTerminatesAHelperBlockedOnOutput() =
        runBlocking {
            assumeTrue(Files.isExecutable(Path.of("/bin/sh")))
            val directory = Files.createTempDirectory("login-helper-cancellation")
            val pidFile = directory.resolve("pid")
            try {
                val job =
                    async(Dispatchers.IO) {
                        readWindowsLoginHelperOutput(
                            ProcessBuilder("/bin/sh", "-c", "echo $$ > \"$1\"; exec sleep 60", "helper", pidFile.toString()),
                        )
                    }
                val pid =
                    withTimeout(5000) {
                        while (!Files.exists(pidFile) || Files.size(pidFile) == 0L) delay(10)
                        Files.readString(pidFile).trim().toLong()
                    }
                withTimeout(5000) { job.cancelAndJoin() }
                withTimeout(5000) {
                    while (ProcessHandle.of(pid).map { it.isAlive }.orElse(false)) delay(10)
                }
                assertFalse(ProcessHandle.of(pid).map { it.isAlive }.orElse(false))
            } finally {
                directory.toFile().deleteRecursively()
            }
        }
}
