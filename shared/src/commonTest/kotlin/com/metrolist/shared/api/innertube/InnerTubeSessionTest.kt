package com.metrolist.shared.api.innertube

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

class InnerTubeSessionTest {
    @Test
    fun bulkSessionReplacementNeverPublishesMixedIdentity() {
        runBlocking {
            val innerTube = InnerTube(HttpClient(MockEngine { respondOk() }))
            val identities =
                listOf(
                    listOf("cookie-a", "visitor-a", "sync-a", "0"),
                    listOf("cookie-b", "visitor-b", "sync-b", "1"),
                )
            innerTube.replaceSession("cookie-a", "visitor-a", "sync-a", "0", useLoginForBrowse = true)

            val jobs =
                List(8) { worker ->
                    async(Dispatchers.Default) {
                        repeat(2_000) { iteration ->
                            val identity = identities[(worker + iteration) % identities.size]
                            innerTube.replaceSession(identity[0], identity[1], identity[2], identity[3], useLoginForBrowse = true)
                            val snapshot = innerTube.sessionSnapshot()
                            assertTrue(
                                listOf(
                                    snapshot.cookie,
                                    snapshot.visitorData,
                                    snapshot.dataSyncId,
                                    snapshot.authUser,
                                ) in identities,
                            )
                        }
                    }
                }
            jobs.awaitAll()
        }
    }
}
