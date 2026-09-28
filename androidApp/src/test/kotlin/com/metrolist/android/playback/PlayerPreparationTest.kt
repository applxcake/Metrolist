package com.metrolist.android.playback

import android.os.Bundle
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.Executors

class PlayerPreparationTest {
    @Test
    fun speculativeQueueReplacementErrorsDoNotEnterActivePlaybackRecovery() {
        assertTrue(shouldReportActivePlaybackError(isSpeculativeQueueReplacement = false))
        assertFalse(shouldReportActivePlaybackError(isSpeculativeQueueReplacement = true))
    }

    @Test
    fun initialQueueReplacementRequiresCurrentRequestPlayerAndInstanceAfterReadiness() {
        assertTrue(isCurrentPreparedQueueReplacement(true, true, 4L, 4L))
        assertFalse(isCurrentPreparedQueueReplacement(false, true, 4L, 4L))
        assertFalse(isCurrentPreparedQueueReplacement(true, false, 4L, 4L))
        assertFalse(isCurrentPreparedQueueReplacement(true, true, 4L, 5L))
    }

    @Test(timeout = 5_000)
    fun cancellationFromAnotherThreadCleansUpOnPlayerThread() {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            runBlocking {
                val player = withContext(dispatcher) { ThreadBoundPlayer() }
                val preparing = CompletableDeferred<Unit>()
                val load = async(dispatcher) { awaitPlayerReady(player.api) { preparing.complete(Unit) } }
                preparing.await()

                load.cancelAndJoin()

                assertEquals(1, player.stops)
                assertEquals(1, player.removals)
                assertNull(player.listener)
            }
        }
    }

    @Test(timeout = 5_000)
    fun asynchronousPlayerErrorCompletesReadinessAsFailed() {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            runBlocking {
                val player = withContext(dispatcher) { ThreadBoundPlayer() }
                val preparing = CompletableDeferred<Unit>()
                val load = async(dispatcher) { awaitPlayerReady(player.api) { preparing.complete(Unit) } }
                preparing.await()
                val error = TestPlaybackException()

                withContext(dispatcher) { player.listener!!.onPlayerError(error) }

                val result = load.await()
                assertTrue(result is MediaPreparationResult.Failed)
                assertSame(error, (result as MediaPreparationResult.Failed).error)
                assertEquals(0, player.stops)
                assertEquals(1, player.removals)
                assertNull(player.listener)
            }
        }
    }

    @Test(timeout = 5_000)
    fun readinessRemovesListenerWithoutStoppingPlayback() {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            runBlocking {
                val player = withContext(dispatcher) { ThreadBoundPlayer() }
                val preparing = CompletableDeferred<Unit>()
                val load = async(dispatcher) { awaitPlayerReady(player.api) { preparing.complete(Unit) } }
                preparing.await()

                withContext(dispatcher) { player.listener!!.onPlaybackStateChanged(Player.STATE_READY) }

                assertSame(MediaPreparationResult.Ready, load.await())
                assertEquals(0, player.stops)
                assertEquals(1, player.removals)
                assertNull(player.listener)
            }
        }
    }

    private class TestPlaybackException :
        PlaybackException("failure", null, PlaybackException.ERROR_CODE_UNSPECIFIED, Bundle.EMPTY, 0L)

    private class ThreadBoundPlayer {
        private val owner = Thread.currentThread()
        var listener: Player.Listener? = null
        var stops = 0
        var removals = 0
        val api =
            Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, args ->
                check(Thread.currentThread() === owner) { "Player accessed from the wrong thread" }
                when (method.name) {
                    "addListener" -> {
                        listener = args!![0] as Player.Listener
                    }

                    "removeListener" -> {
                        assertSame(listener, args!![0])
                        listener = null
                        removals++
                    }

                    "stop" -> {
                        stops++
                    }

                    else -> {
                        error("Unexpected player call: ${method.name}")
                    }
                }
                null
            } as Player
    }
}
