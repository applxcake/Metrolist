package com.metrolist.shared.settings

import com.metrolist.shared.utils.OsUtil
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.Properties
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.io.path.createTempDirectory
import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CredentialPersistenceTest {
    @Test
    fun credentialProcessesDrainBothStreamsWhileWritingInput() {
        assumeTrue(File("/bin/sh").canExecute())
        val input = "credential payload\n".repeat(20_000)
        val result = runCredentialCommand(listOf("/bin/sh", "-c", "head -c 262144 /dev/zero >&2; cat"), input, 5_000)
        assertEquals(0, result.exit)
        assertEquals(input, result.output)
        assertEquals(262144, result.error.length)
    }

    @Test
    fun credentialDeadlineIncludesBlockedStdinAndKillsTheProcess() {
        assumeTrue(File("/bin/sh").canExecute())
        val directory = createTempDirectory("metrolist-credential-timeout").toFile()
        try {
            val pidFile = File(directory, "pid")
            val elapsed =
                measureTimeMillis {
                    assertFailsWith<IllegalStateException> {
                        runCredentialCommand(
                            listOf("/bin/sh", "-c", "echo $$ > \"$1\"; while :; do :; done", "test", pidFile.path),
                            input = "x".repeat(1_000_000),
                            timeoutMs = 500,
                        )
                    }
                }
            assertTrue(elapsed < 5_000, "Credential timeout did not bound stdin writing")
            val process = ProcessHandle.of(pidFile.readText().trim().toLong())
            if (process.isPresent) {
                process.get().onExit().get(5, TimeUnit.SECONDS)
                assertFalse(process.get().isAlive)
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun settingsReadersRemainAvailableAndFailedSecretWritesRollBack() {
        val directory = createTempDirectory("metrolist-secret-lock").toFile()
        val writing = CountDownLatch(1)
        val release = CountDownLatch(1)
        val failure = AtomicReference<Throwable?>()
        val backing = UnavailableSecretStore(File(directory, "secrets.properties"), RuntimeException("test"))
        backing.put("innerTubeCookie", "previous")
        val store =
            object : SecretStore by backing {
                override fun flush() {
                    writing.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                    error("test write failure")
                }
            }
        val settings = DesktopFileSettings(File(directory, "settings.properties"), Properties(), store)
        val writer =
            thread(isDaemon = true) {
                try {
                    settings.putString("innerTubeCookie", "replacement")
                } catch (error: Throwable) {
                    failure.set(error)
                }
            }
        try {
            assertTrue(writing.await(5, TimeUnit.SECONDS))
            val read = CountDownLatch(1)
            val reader =
                thread(isDaemon = true) {
                    assertEquals("previous", settings.getStringOrNull("innerTubeCookie"))
                    settings.putString("theme", "dark")
                    read.countDown()
                }
            assertTrue(read.await(1, TimeUnit.SECONDS), "Settings monitor blocked behind credential IO")
            reader.join(1_000)
            release.countDown()
            writer.join(5_000)
            assertNotNull(failure.get())
            assertEquals("previous", settings.getStringOrNull("innerTubeCookie"))
            assertEquals("previous", backing.get("innerTubeCookie"))
            settings.flush()
        } finally {
            release.countDown()
            writer.join(5_000)
            directory.deleteRecursively()
        }
    }

    @Test
    fun unreadableWindowsStoreIsPreservedBeforeReplacementAndBackupsAreUnique() {
        val directory = createTempDirectory("metrolist-windows-secrets").toFile()
        try {
            val file = File(directory, "secrets.properties")
            val original = byteArrayOf(1, 2, 3, 4)
            repeat(2) {
                file.writeBytes(original)
                val store = WindowsEncryptedSecretStore(file, encrypt = { it }, decrypt = { error("DPAPI unavailable") })
                assertTrue(store.keys().isEmpty())
                store.put("innerTubeCookie", "new session")
                store.flush()
                assertTrue(file.readText().contains("new session"))
            }
            val backups = directory.listFiles()!!.filter { it.extension == "bak" }
            assertEquals(2, backups.size)
            backups.forEach { assertContentEquals(original, it.readBytes()) }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun windowsDpapiRoundTripsAllCredentialsAcrossRepeatedWrites() {
        assumeTrue(OsUtil.isWindows)
        val directory = createTempDirectory("metrolist-dpapi").toFile()
        try {
            val file = File(directory, "secrets.properties")
            val store = WindowsEncryptedSecretStore(file)
            store.put("innerTubeCookie", "retained")
            repeat(20) {
                store.put("visitorData", it.toString())
                store.flush()
                val restored = WindowsEncryptedSecretStore(file)
                assertEquals("retained", restored.get("innerTubeCookie"))
                assertEquals(it.toString(), restored.get("visitorData"))
            }
        } finally {
            directory.deleteRecursively()
        }
    }
}
