package com.metrolist.android.recognition

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.RecognitionHistory
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.recognition_failed
import com.metrolist.shared.generated.resources.recognition_failed_with_code
import com.metrolist.shared.generated.resources.recognition_microphone_permission_not_granted
import com.metrolist.shared.generated.resources.recognition_no_match_try_clearer_section
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.recognition.RecognitionResult
import com.metrolist.shared.recognition.RecognitionStatus
import com.metrolist.shared.recognition.ShazamSignatureGenerator
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getString
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.time.Clock

object MusicRecognitionService : KoinComponent {
    private const val INPUT_SAMPLE_RATE = 44_100
    private const val FINGERPRINT_SAMPLE_RATE = 16_000
    private const val RECORDING_DURATION_MS = 12_000L
    private val _status = MutableStateFlow<RecognitionStatus>(RecognitionStatus.Ready)
    val status: StateFlow<RecognitionStatus> = _status.asStateFlow()
    private val database: MusicDatabase by inject()
    private val mutex = Mutex()

    fun hasRecordPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun reset() {
        _status.value = RecognitionStatus.Ready
    }

    @SuppressLint("MissingPermission")
    suspend fun recognize(context: Context): RecognitionStatus =
        withContext(Dispatchers.IO) {
            if (!hasRecordPermission(context)) {
                return@withContext RecognitionStatus
                    .Error(getString(Res.string.recognition_microphone_permission_not_granted))
                    .also { _status.value = it }
            }
            if (!mutex.tryLock()) {
                return@withContext _status.value
            }
            try {
                _status.value = RecognitionStatus.Listening
                val audio = recordAudio()
                _status.value = RecognitionStatus.Processing
                val resampled = resample16BitMono(audio, INPUT_SAMPLE_RATE, FINGERPRINT_SAMPLE_RATE)
                val signature = ShazamSignatureGenerator.fromI16(resampled)
                val sampleDurationMs = (resampled.size / 2) * 1000L / FINGERPRINT_SAMPLE_RATE
                val result = ShazamRecognitionClient.recognize(signature, sampleDurationMs).getOrThrow()
                val playable = result.youtubeVideoId ?: resolveYoutubeVideoId(result)
                val finalResult = result.copy(youtubeVideoId = playable)
                val isLiked = playable?.let { SongLikeState.isLiked(it) } == true
                runCatching {
                    database.dao().insert(
                        RecognitionHistory(
                            trackId = finalResult.trackId.ifBlank { "${finalResult.title}:${finalResult.artist}" },
                            title = finalResult.title,
                            artist = finalResult.artist,
                            album = finalResult.album,
                            coverArtUrl = finalResult.coverArtUrl,
                            coverArtHqUrl = finalResult.coverArtHqUrl,
                            genre = finalResult.genre,
                            releaseDate = finalResult.releaseDate,
                            label = finalResult.label,
                            shazamUrl = finalResult.shazamUrl,
                            appleMusicUrl = finalResult.appleMusicUrl,
                            spotifyUrl = finalResult.spotifyUrl,
                            isrc = finalResult.isrc,
                            youtubeVideoId = finalResult.youtubeVideoId,
                            recognizedAt = Clock.System.now().toLocalDateTime(TimeZone.UTC),
                            liked = isLiked,
                        ),
                    )
                }
                RecognitionStatus.Success(finalResult).also { _status.value = it }
            } catch (e: CancellationException) {
                _status.value = RecognitionStatus.Ready
                throw e
            } catch (e: Exception) {
                if (e is NoRecognitionMatchException) {
                    RecognitionStatus.NoMatch(getString(Res.string.recognition_no_match_try_clearer_section))
                } else {
                    RecognitionStatus.Error(
                        e.message?.takeIf { it.isNotBlank() } ?: getString(Res.string.recognition_failed),
                    )
                }.also { _status.value = it }
            } finally {
                mutex.unlock()
            }
        }

    @SuppressLint("MissingPermission")
    private suspend fun recordAudio(): ByteArray =
        withContext(Dispatchers.IO) {
            val minBuffer = AudioRecord.getMinBufferSize(INPUT_SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val bufferSize = minBuffer.coerceAtLeast(INPUT_SAMPLE_RATE / 2)
            val recorder =
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            val output = ByteArrayOutputStream(INPUT_SAMPLE_RATE * 2 * 12)
            val buffer = ByteArray(bufferSize)
            val started = SystemClock.elapsedRealtime()
            try {
                recorder.startRecording()
                while (SystemClock.elapsedRealtime() - started < RECORDING_DURATION_MS && coroutineContext.isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    check(read > 0) { getString(Res.string.recognition_failed_with_code, read) }
                    output.write(buffer, 0, read)
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
            }
            output.toByteArray()
        }

    internal suspend fun resolveYoutubeVideoId(result: RecognitionResult): String? =
        runCatching {
            val query = listOf(result.title, result.artist).filter { it.isNotBlank() }.joinToString(" ")
            if (query.isBlank()) return null

            val songMatch =
                GlobalYouTubeRepository.instance
                    .searchFiltered(query, SearchFilter.SONG)
                    .items
                    .filterIsInstance<SongItem>()
                    .firstOrNull()
                    ?.id
            if (songMatch != null) return songMatch

            val videoMatch =
                GlobalYouTubeRepository.instance
                    .searchFiltered(query, SearchFilter.VIDEO)
                    .items
                    .filterIsInstance<SongItem>()
                    .firstOrNull()
                    ?.id
            if (videoMatch != null) return videoMatch

            val generalMatch =
                GlobalYouTubeRepository.instance
                    .search(query, recordSearchHistory = false)
                    .filterIsInstance<SongItem>()
                    .firstOrNull()
                    ?.id
            if (generalMatch != null) return generalMatch

            val cleanTitle = result.title.replace(Regex("\\s*[({\\[].*?[)}\\]]"), "").trim()
            if (cleanTitle != result.title && cleanTitle.isNotBlank()) {
                val cleanQuery = listOf(cleanTitle, result.artist).filter { it.isNotBlank() }.joinToString(" ")
                GlobalYouTubeRepository.instance
                    .searchFiltered(cleanQuery, SearchFilter.SONG)
                    .items
                    .filterIsInstance<SongItem>()
                    .firstOrNull()
                    ?.id
                    ?: GlobalYouTubeRepository.instance
                        .search(cleanQuery, recordSearchHistory = false)
                        .filterIsInstance<SongItem>()
                        .firstOrNull()
                        ?.id
            } else {
                null
            }
        }.getOrNull()

    private fun resample16BitMono(
        input: ByteArray,
        inputRate: Int,
        outputRate: Int,
    ): ByteArray {
        if (inputRate == outputRate) return input
        val inputSamples = ShortArray(input.size / 2)
        ByteBuffer
            .wrap(input)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
            .get(inputSamples)
        val ratio = outputRate.toDouble() / inputRate.toDouble()
        val outputSamples = ShortArray((inputSamples.size * ratio).toInt())
        for (index in outputSamples.indices) {
            val source = index / ratio
            val base = source.toInt().coerceIn(0, inputSamples.lastIndex)
            val next = (base + 1).coerceAtMost(inputSamples.lastIndex)
            val fraction = source - base
            outputSamples[index] = (inputSamples[base] * (1.0 - fraction) + inputSamples[next] * fraction).toInt().toShort()
        }
        return ByteArray(outputSamples.size * 2).also {
            ByteBuffer
                .wrap(it)
                .order(ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer()
                .put(outputSamples)
        }
    }
}
