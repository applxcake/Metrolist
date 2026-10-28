package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.measureTime

/** Opt-in local CPU harness: LYPRIO_BENCHMARK=true ./gradlew :shared:desktopTest --tests '*LyprioPerformanceTest'. */
class LyprioPerformanceTest {
    @Test
    fun repeatedReadyPayloads() {
        if (System.getenv("LYPRIO_BENCHMARK") != "true") return
        val line =
            """{"startMs":1000,"endMs":2000,"text":"Never gonna give you up","words":[{"text":"Never ","startMs":1000,"endMs":1500},{"text":"gonna","startMs":1500,"endMs":2000}]}"""
        val mlx = """{"version":2,"song":{},"lines":[${List(120) { line }.joinToString()}]}"""
        val result = """{"subprovider":"BENCH","format":"mlx","syncType":"word","lyrics":${Json.encodeToString(mlx)}}"""
        var requests = 0
        var parses = 0
        HttpClient(
            MockEngine {
                requests++
                respond(
                    """{"results":[$result],"status":"ready","complete":${requests % 10 == 0}}""",
                    HttpStatusCode.OK,
                    headersOf("X-Lyprio-Protocol", "2"),
                )
            },
        ).use { client ->
            val provider =
                LyprioLyricsProvider(
                    client,
                    "https://lyrics.example",
                    "01234567890123456789012345678901".encodeToByteArray(),
                    { 1_800_000_000L },
                    {},
                    { 1L },
                    {
                        parses++
                        MlxParser.isMlxFormat(it)
                    },
                )

            fun batch(): Double =
                measureTime {
                    runBlocking {
                        repeat(100) { assertEquals(mlx, provider.getLyrics("Song", "Artist", null)?.lyrics) }
                    }
                }.inWholeMicroseconds / 100_000.0
            repeat(3) { batch() }
            parses = 0
            requests = 0
            val samples = List(5) { batch() }
            println(
                "Lyprio mock 120-line MLX, 10 ready polls: median=${samples.sorted()[2]} ms/search; requests=$requests; MLX validations=$parses; searches=500",
            )
        }
    }

    @Test
    fun concurrentIdenticalRequests() =
        runBlocking {
            if (System.getenv("LYPRIO_BENCHMARK") != "true") return@runBlocking
            var requests = 0
            val release = CompletableDeferred<Unit>()
            HttpClient(
                MockEngine {
                    requests++
                    release.await()
                    respond(
                        """{"results":[],"status":"not_found","complete":true}""",
                        HttpStatusCode.NotFound,
                        headersOf("X-Lyprio-Protocol", "2"),
                    )
                },
            ).use { client ->
                val provider =
                    LyprioLyricsProvider.createOrNull(
                        client,
                        "https://lyrics.example",
                        "MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=",
                    )!!
                val callers = List(2) { async(start = CoroutineStart.UNDISPATCHED) { provider.getLyrics("Song", "Artist", null) } }
                release.complete(Unit)
                callers.forEach { it.await() }
                println("Lyprio concurrent identical callers=2; HTTP requests=$requests")
            }
        }
}
