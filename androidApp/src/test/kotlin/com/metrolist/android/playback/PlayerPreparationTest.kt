package com.metrolist.android.playback

import androidx.media3.common.Player
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.Executors

class PlayerPreparationTest {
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
