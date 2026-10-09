package com.metrolist.shared.state

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.getDesktopDatabaseBuilder
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtistSubscribeStatePersistenceTest {
    @Test
    fun rapidTogglesWaitForRemoteUpdatesAndConfirmCommittedState(): Unit =
        runBlocking {
            val path = Files.createTempFile("metrolist-artist-subscription-order", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val subscribeStarted = CompletableDeferred<Unit>()
            val finishSubscribe = CompletableDeferred<Unit>()
            val requests = mutableListOf<String>()
            val confirmations = mutableListOf<Boolean>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        val action = request.url.encodedPath.substringAfterLast('/')
                        requests += action
                        if (action == "subscribe") {
                            subscribeStarted.complete(Unit)
                            finishSubscribe.await()
                        }
                        respond("{}", HttpStatusCode.OK)
                    },
                ) {
                    install(ContentNegotiation) { json() }
                }
            val innerTube = InnerTube(client).apply { cookie = "SAPISID=session" }
            val repository = YouTubeRepository(innerTube)
            try {
                withTimeout(5_000) {
                    val subscribe =
                        toggleArtistSubscription(
                            this,
                            database,
                            repository,
                            "artist",
                            "Artist",
                            onSubscriptionChanged = { confirmations += it },
                            onError = { error("Subscription should succeed") },
                        )
                    subscribeStarted.await()
                    assertTrue(database.isArtistSubscribedFlow("artist").first())
                    val unsubscribe =
                        toggleArtistSubscription(
                            this,
                            database,
                            repository,
                            "artist",
                            "Artist",
                            onSubscriptionChanged = { confirmations += it },
                            onError = { error("Unsubscription should succeed") },
                        )
                    yield()
                    assertEquals(listOf("subscribe"), requests)
                    assertEquals(listOf(true), confirmations)
                    finishSubscribe.complete(Unit)
                    subscribe.join()
                    unsubscribe.join()
                    assertEquals(listOf("subscribe", "unsubscribe"), requests)
                    assertEquals(listOf(true, false), confirmations)
                    assertFalse(database.isArtistSubscribedFlow("artist").first())
                }
            } finally {
                innerTube.close()
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun subscriptionsPersistMetadataAndConcurrentTogglesStayAtomic(): Unit =
        runBlocking {
            val path = Files.createTempFile("metrolist-artist-subscription", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val artistId = "artist"
                assertFalse(database.isArtistSubscribedFlow(artistId).first())
                assertTrue(database.toggleArtistSubscribed(artistId, "Artist"))
                assertTrue(database.isArtistSubscribedFlow(artistId).first())
                val saved = assertNotNull(database.dao().getArtistById(artistId))
                assertEquals("Artist", saved.name)
                assertNotNull(saved.bookmarkedAt)

                val complete = saved.copy(name = "Saved artist", thumbnailUrl = "cover.jpg")
                database.dao().upsert(complete)
                assertFalse(database.toggleArtistSubscribed(artistId, "Different song artist"))
                assertFalse(database.isArtistSubscribedFlow(artistId).first())
                assertEquals(complete.copy(bookmarkedAt = null), database.dao().getArtistById(artistId))

                coroutineScope {
                    repeat(2) {
                        launch(Dispatchers.Default) { database.toggleArtistSubscribed(artistId, "Artist") }
                    }
                }
                assertNull(database.dao().getArtistById(artistId)?.bookmarkedAt)
                assertTrue(database.toggleArtistSubscribed(artistId, "Artist"))
                assertNotNull(database.dao().getArtistById(artistId)?.bookmarkedAt)
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }
}
