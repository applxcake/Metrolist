package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.strategy.ContentAwareFallbackStrategy
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.DefaultStreamResolver
import com.metrolist.shared.youtube.playback.DesktopTokenProvider
import com.metrolist.shared.youtube.playback.MetrolistPlayerConfigRepository
import io.ktor.util.cio.readChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Uploads to, plays from and deletes from the signed-in account; the file must not already be uploaded. */
class LiveUploadedSongTest {
    @Test
    fun uploadedSongAppearsPlaysAndDeletes() =
        runBlocking {
            val file = System.getProperty("liveUploadFile")?.takeIf { it.isNotBlank() }?.let(::File) ?: return@runBlocking

            withLiveInnerTubeClient { httpClient, innerTube ->
                val repository = YouTubeRepository(innerTube)

                suspend fun uploads() = repository.getLibraryUploadSongsResult(limit = null).getOrThrow()

                val before = uploads().mapTo(mutableSetOf()) { it.id }
                val result = repository.uploadSong(file.name, file.length()) { file.readChannel() }
                assertTrue(result.success, "Upload failed: ${result.failure} HTTP ${result.httpStatus}")
                LiveInnerTubeSuite.log("UPLOAD accepted, waiting for processing")

                val song =
                    assertNotNull(repository.awaitProcessedUpload(before), "Upload was not listed after processing")
                        .first { it.id !in before }
                val entityId = assertNotNull(song.uploadEntityId, "Listed upload has no delete entity ID")
                try {
                    assertTrue(song.isUploaded)
                    val tokenProvider = DesktopTokenProvider()
                    val cipherService = YouTubeCipherService(httpClient)
                    val extractor =
                        InnerTubeExtractor(
                            configParser =
                                YtConfigParserImpl(
                                    httpClient,
                                    innerTube,
                                    RemotePlayerConfigStore(httpClient, MetrolistPlayerConfigRepository),
                                ),
                            cipherService = cipherService,
                            innerTube = innerTube,
                            fallbackStrategy = ContentAwareFallbackStrategy(),
                            tokenProvider = tokenProvider,
                            logger = InnerTubeLogger { event -> LiveInnerTubeSuite.log("${event.tag}: ${event.message} ${event.details}") },
                        )
                    val resolver = DefaultStreamResolver(extractor, innerTube, tokenProvider = tokenProvider)
                    try {
                        val resource = resolver.resolve(song.id, song.toContentHints(wantVideo = false), sourceSong = song)
                        LiveInnerTubeSuite.log("UPLOAD resolved client=${resource.clientName} sabr=${resource.isSabr}")
                        verifyDecodableAudio(httpClient, resource)
                    } finally {
                        resolver.close()
                        cipherService.dispose()
                        tokenProvider.close()
                    }
                } finally {
                    assertTrue(repository.deleteUploadedSong(entityId), "Delete was not authenticated")
                    withTimeout(5.minutes) {
                        while (uploads().any { it.id == song.id }) delay(10.seconds)
                    }
                    LiveInnerTubeSuite.log("UPLOAD deleted")
                }
            }
        }
}
