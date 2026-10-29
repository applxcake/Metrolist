package com.metrolist.desktop.utils

import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopSingleInstanceTest {
    @Test
    fun secondInstanceSignalsOwnerAndCannotAcquireLock() {
        val directory = Files.createTempDirectory("metrolist-single-instance-")
        val restoreRequested = CountDownLatch(1)
        val owner = SingleInstanceLock(directory, "test")
        val contender = SingleInstanceLock(directory, "test")

        try {
            assertTrue(owner.acquire { restoreRequested.countDown() })
            assertFalse(contender.acquire {})
            assertTrue(restoreRequested.await(5, TimeUnit.SECONDS))
        } finally {
            contender.release()
            owner.release()
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun secondInstanceSignalsOwnerWithPayload() {
        val directory = Files.createTempDirectory("metrolist-single-instance-")
        val payloadLatch = CountDownLatch(1)
        var receivedPayload: String? = null
        val owner = SingleInstanceLock(directory, "test")
        val contender = SingleInstanceLock(directory, "test")

        try {
            assertTrue(
                owner.acquire { payload ->
                    receivedPayload = payload
                    payloadLatch.countDown()
                },
            )
            val testUrl = "https://music.youtube.com/watch?v=dQw4w9WgXcQ"
            assertFalse(contender.acquire(testUrl) {})
            assertTrue(payloadLatch.await(5, TimeUnit.SECONDS))
            kotlin.test.assertEquals(testUrl, receivedPayload)
        } finally {
            contender.release()
            owner.release()
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun releasedLockCanBeAcquiredByAnotherInstance() {
        val directory = Files.createTempDirectory("metrolist-single-instance-")
        val first = SingleInstanceLock(directory, "test")
        val second = SingleInstanceLock(directory, "test")

        try {
            assertTrue(first.acquire {})
            first.release()
            assertTrue(second.acquire {})
        } finally {
            second.release()
            first.release()
            directory.toFile().deleteRecursively()
        }
    }
}
