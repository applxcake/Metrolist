package com.metrolist.android.recognition

import android.content.Context
import com.metrolist.android.R
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.network.AndroidNetworkInspector
import com.metrolist.shared.recognition.RecognitionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

object ShazamRecognitionClient {
    private const val CACHE_TTL_MS = 5 * 60 * 1000L
    private const val MIN_REQUEST_INTERVAL_MS = 1200L
    private val json = Json { ignoreUnknownKeys = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()
    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .apply { AndroidNetworkInspector.configure(this) }
            .build()
    private val mutex = Mutex()
    private val cache = ConcurrentHashMap<Int, Pair<Long, RecognitionResult>>()
    private var lastRequestAt = 0L

    private val userAgents =
        listOf(
            "Dalvik/2.1.0 (Linux; U; Android 13; Pixel 7 Build/TQ3A)",
            "Dalvik/2.1.0 (Linux; U; Android 12; SM-G991B Build/SP1A)",
            "Dalvik/2.1.0 (Linux; U; Android 14; Pixel 8 Build/UQ1A)",
        )
    private val timezones = listOf("Europe/London", "Europe/Paris", "America/New_York", "America/Los_Angeles", "Asia/Tokyo")

    suspend fun recognize(
        context: Context,
        signature: String,
        sampleDurationMs: Long,
    ): Result<RecognitionResult> =
        withContext(Dispatchers.IO) {
            val key = signature.hashCode()
            cache[key]?.let { (time, result) ->
                if (System.currentTimeMillis() - time < CACHE_TTL_MS) return@withContext Result.success(result)
                cache.remove(key)
            }

            mutex.withLock {
                val elapsed = System.currentTimeMillis() - lastRequestAt
                if (elapsed < MIN_REQUEST_INTERVAL_MS) delay((MIN_REQUEST_INTERVAL_MS - elapsed).milliseconds)
                lastRequestAt = System.currentTimeMillis()
            }

            repeat(3) { attempt ->
                try {
                    val result = performRecognition(context, signature, sampleDurationMs)
                    cache[key] = System.currentTimeMillis() to result
                    return@withContext Result.success(result)
                } catch (e: Exception) {
                    if (attempt == 2 || e is NoRecognitionMatchException) {
                        return@withContext Result.failure(e)
                    }
                    delay((1000L * (attempt + 1)).milliseconds)
                }
            }
            Result.failure(IllegalStateException(context.getString(R.string.recognition_failed)))
        }

    private fun performRecognition(
        context: Context,
        signature: String,
        sampleDurationMs: Long,
    ): RecognitionResult {
        val timestamp = System.currentTimeMillis() / 1000
        val body =
            buildJsonObject {
                put(
                    "geolocation",
                    buildJsonObject {
                        put("altitude", Random.nextDouble(100.0, 500.0))
                        put("latitude", Random.nextDouble(-90.0, 90.0))
                        put("longitude", Random.nextDouble(-180.0, 180.0))
                    },
                )
                put(
                    "signature",
                    buildJsonObject {
                        put("samplems", sampleDurationMs)
                        put("timestamp", timestamp)
                        put("uri", signature)
                    },
                )
                put("timestamp", timestamp)
                put("timezone", timezones.random())
            }.toString()
        val resolvedHl = GlobalYouTube.innerTube.locale.hl
        val resolvedGl = GlobalYouTube.innerTube.locale.gl
        val request =
            Request
                .Builder()
                .url(
                    "https://amp.shazam.com/discovery/v5/$resolvedHl/$resolvedGl/android/-/tag/${UUID.randomUUID().toString().uppercase()}/${UUID.randomUUID()}?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&video=v3",
                ).header("User-Agent", userAgents.random())
                .header("Content-Language", "${resolvedHl}_${resolvedGl}")
                .post(body.toRequestBody(mediaType))
                .build()
        client.newCall(request).execute().use { response ->
            val responseText = response.body.string()
            if (!response.isSuccessful) {
                if (response.code == 404) {
                    throw NoRecognitionMatchException(context.getString(R.string.recognition_notification_no_match))
                }
                throw IllegalStateException(
                    when (response.code) {
                        429 -> context.getString(R.string.recognition_too_many_requests)
                        in 500..599 -> context.getString(R.string.recognition_service_temporarily_unavailable)
                        else -> context.getString(R.string.recognition_failed_with_code, response.code)
                    },
                )
            }
            return parseResult(responseText)
                ?: throw NoRecognitionMatchException(context.getString(R.string.recognition_notification_no_match))
        }
    }

    private fun parseResult(responseText: String): RecognitionResult? {
        val root = json.parseToJsonElement(responseText).jsonObject
        val track = root["track"]?.jsonObject ?: return null
        val sections = track["sections"]?.jsonArray.orEmpty().map { it.jsonObject }
        val metadata =
            sections
                .firstOrNull { it["type"]?.jsonPrimitive?.contentOrNull == "SONG" }
                ?.get("metadata")
                ?.jsonArray
                .orEmpty()
                .mapNotNull { item ->
                    val obj = item.jsonObject
                    (obj["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null) to obj["text"]?.jsonPrimitive?.contentOrNull
                }.toMap()
        val youtubeVideoId =
            track["hub"]
                ?.jsonObject
                ?.get("options")
                ?.jsonArray
                .orEmpty()
                .firstOrNull {
                    it.jsonObject["type"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.contains("video", true) == true
                }?.jsonObject
                ?.get("actions")
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("uri")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.let { uri ->
                    uri.substringAfter("v=", "").takeIf { it.length == 11 } ?: uri.substringAfterLast('/').takeIf { it.length == 11 }
                }
        val spotifyUrl =
            track["hub"]
                ?.jsonObject
                ?.get("providers")
                ?.jsonArray
                .orEmpty()
                .firstOrNull {
                    it.jsonObject["caption"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.contains("spotify", true) == true
                }?.jsonObject
                ?.get("actions")
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("uri")
                ?.jsonPrimitive
                ?.contentOrNull
        val appleUrl =
            track["hub"]
                ?.jsonObject
                ?.get("options")
                ?.jsonArray
                .orEmpty()
                .firstOrNull {
                    it.jsonObject["providername"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.contains("apple", true) == true
                }?.jsonObject
                ?.get("actions")
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("uri")
                ?.jsonPrimitive
                ?.contentOrNull
        return RecognitionResult(
            trackId = track["key"]?.jsonPrimitive?.contentOrNull ?: root["tagid"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            title = track["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            artist = track["subtitle"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            album = metadata["Album"],
            coverArtUrl =
                track["images"]
                    ?.jsonObject
                    ?.get("coverart")
                    ?.jsonPrimitive
                    ?.contentOrNull,
            coverArtHqUrl =
                track["images"]
                    ?.jsonObject
                    ?.get("coverarthq")
                    ?.jsonPrimitive
                    ?.contentOrNull,
            genre =
                track["genres"]
                    ?.jsonObject
                    ?.get("primary")
                    ?.jsonPrimitive
                    ?.contentOrNull,
            releaseDate = metadata["Released"],
            label = metadata["Label"],
            shazamUrl = track["url"]?.jsonPrimitive?.contentOrNull,
            appleMusicUrl = appleUrl,
            spotifyUrl = spotifyUrl,
            isrc = track["isrc"]?.jsonPrimitive?.contentOrNull,
            youtubeVideoId = youtubeVideoId,
        ).takeIf { it.title.isNotBlank() }
    }
}

internal class NoRecognitionMatchException(
    message: String,
) : IllegalStateException(message)
