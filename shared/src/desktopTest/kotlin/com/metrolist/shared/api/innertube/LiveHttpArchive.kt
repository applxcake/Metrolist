package com.metrolist.shared.api.innertube

import com.metrolist.shared.api.innertube.sabr.SabrResponseDiagnostics
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.ForwardingSink
import okio.ForwardingSource
import okio.buffer
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Clock

internal class LiveHttpArchive(
    private val outputFile: File,
) : Interceptor,
    AutoCloseable {
    data class CaseContext(
        val clientId: String,
        val clientName: String,
        val clientVersion: String,
        val transport: String,
        val streamName: String,
        val videoId: String,
    )

    private val lock = Any()
    private val sequence = AtomicLong()
    private val currentCase = AtomicReference<CaseContext?>()
    private val entries = mutableListOf<Pair<Long, JsonObject>>()
    private val cases = mutableListOf<JsonElement>()
    private val sabrDiagnostics = mutableListOf<JsonElement>()
    private val generatedAt = Clock.System.now().toString()
    private var lastCheckpointNanos = 0L

    init {
        outputFile.parentFile?.mkdirs()
        writeArchive()
    }

    fun beginCase(context: CaseContext) {
        currentCase.set(context)
    }

    fun updateCaseTransport(
        context: CaseContext,
        transport: String,
    ): CaseContext {
        val updated = context.copy(transport = transport)
        check(currentCase.compareAndSet(context, updated)) { "The playback archive case changed unexpectedly" }
        return updated
    }

    fun endCase(result: JsonElement) {
        synchronized(lock) {
            cases += result
            writeArchiveLocked(force = true)
        }
        currentCase.set(null)
    }

    fun recordSabrDiagnostics(
        context: CaseContext,
        diagnostics: SabrResponseDiagnostics,
    ) {
        val entry =
            buildJsonObject {
                put("timestamp", Clock.System.now().toString())
                putCaseContext(context)
                put("requestNumber", diagnostics.requestNumber)
                put("requestPlayerTimeMs", diagnostics.requestPlayerTimeMs)
                put("observedPlaybackPositionMs", diagnostics.observedPlaybackPositionMs)
                putJsonArray("bufferedRanges") {
                    diagnostics.bufferedRanges.forEach { range ->
                        add(
                            buildJsonObject {
                                put("itag", range.formatId.itag)
                                put("lastModified", range.formatId.lastModified)
                                put("startTimeMs", range.startTimeMs)
                                put("durationMs", range.durationMs)
                                put("startSegmentIndex", range.startSegmentIndex)
                                put("endSegmentIndex", range.endSegmentIndex)
                            },
                        )
                    }
                }
                putJsonArray("receivedSegments") {
                    diagnostics.receivedSequences.indices.forEach { index ->
                        add(
                            buildJsonObject {
                                put("sequence", diagnostics.receivedSequences[index])
                                put("startRange", diagnostics.receivedStartRanges[index])
                                put("contentLength", diagnostics.receivedContentLengths[index])
                            },
                        )
                    }
                }
                put("initializationReceived", diagnostics.initializationReceived)
                put("playbackCookieSize", diagnostics.playbackCookieSize)
                putJsonArray("contextTypes") { diagnostics.contextTypes.sorted().forEach(::add) }
                putJsonArray("activeContextTypes") { diagnostics.activeContextTypes.sorted().forEach(::add) }
                put("targetAudioReadaheadMs", diagnostics.targetAudioReadaheadMs)
                put("minAudioReadaheadMs", diagnostics.minAudioReadaheadMs)
                put("maxTimeSinceLastRequestMs", diagnostics.maxTimeSinceLastRequestMs)
                put("backoffTimeMs", diagnostics.backoffTimeMs)
            }
        synchronized(lock) {
            sabrDiagnostics += entry
            writeArchiveLocked()
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val requestCapture = originalRequest.body?.let { BodyCapture() }
        val request =
            if (requestCapture == null) {
                originalRequest
            } else {
                originalRequest
                    .newBuilder()
                    .method(originalRequest.method, CapturingRequestBody(checkNotNull(originalRequest.body), requestCapture))
                    .build()
            }
        val context = currentCase.get()
        val id = sequence.incrementAndGet()
        val startedAt = Clock.System.now().toString()
        val startedNanos = System.nanoTime()
        return try {
            val response = chain.proceed(request)
            requestCapture?.complete(true)
            val requestBody = requestCapture?.result(request.body?.contentType()?.toString()) ?: CapturedBody.empty()
            val headersReceivedNanos = System.nanoTime()
            val body = response.body
            response
                .newBuilder()
                .body(
                    CapturingResponseBody(body) { capture ->
                        completeEntry(
                            id = id,
                            startedAt = startedAt,
                            startedNanos = startedNanos,
                            headersReceivedNanos = headersReceivedNanos,
                            completedNanos = System.nanoTime(),
                            request = request,
                            requestBody = requestBody,
                            response = response,
                            responseCapture = capture,
                            context = context,
                        )
                    },
                ).build()
        } catch (error: Exception) {
            requestCapture?.complete(false)
            val requestBody = requestCapture?.result(request.body?.contentType()?.toString()) ?: CapturedBody.empty()
            val completedNanos = System.nanoTime()
            val entry =
                buildJsonObject {
                    put("startedDateTime", startedAt)
                    put("time", nanosToMillis(completedNanos - startedNanos))
                    put("request", request.toHarRequest(requestBody, httpVersion = ""))
                    put("response", emptyResponse())
                    put("cache", buildJsonObject {})
                    put("timings", timings(completedNanos - startedNanos, 0L))
                    put("_error", error::class.simpleName ?: "request failed")
                    put("_metrolist", context?.toJson() ?: JsonNull)
                }
            addEntry(id, entry)
            throw error
        }
    }

    override fun close() {
        currentCase.set(null)
        writeArchive()
    }

    internal fun sanitizedUrlForTest(url: String): String = sanitizeUrl(url)

    internal fun sanitizedJsonForTest(value: String): String = sanitizeBody("application/json", value.encodeToByteArray()).text.orEmpty()

    private fun completeEntry(
        id: Long,
        startedAt: String,
        startedNanos: Long,
        headersReceivedNanos: Long,
        completedNanos: Long,
        request: Request,
        requestBody: CapturedBody,
        response: Response,
        responseCapture: BodyCapture,
        context: CaseContext?,
    ) {
        val waitNanos = headersReceivedNanos - startedNanos
        val receiveNanos = completedNanos - headersReceivedNanos
        val responseBody = responseCapture.result(response.body.contentType()?.toString())
        val entry =
            buildJsonObject {
                put("startedDateTime", startedAt)
                put("time", nanosToMillis(completedNanos - startedNanos))
                put("request", request.toHarRequest(requestBody, response.protocol.toString()))
                put("response", response.toHarResponse(responseBody))
                put("cache", buildJsonObject {})
                put("timings", timings(waitNanos, receiveNanos))
                put("_metrolist", context?.toJson() ?: JsonNull)
            }
        addEntry(id, entry)
    }

    private fun addEntry(
        id: Long,
        entry: JsonObject,
    ) {
        synchronized(lock) {
            entries += id to entry
            writeArchiveLocked()
        }
    }

    private fun writeArchive() {
        synchronized(lock) { writeArchiveLocked(force = true) }
    }

    private fun writeArchiveLocked(force: Boolean = false) {
        val now = System.nanoTime()
        if (!force && now - lastCheckpointNanos < CHECKPOINT_INTERVAL_NANOS) return
        val root =
            buildJsonObject {
                put(
                    "log",
                    buildJsonObject {
                        put("version", "1.2")
                        put(
                            "creator",
                            buildJsonObject {
                                put("name", "Metrolist live InnerTube playback matrix")
                                put("version", "1")
                            },
                        )
                        putJsonArray("pages") {
                            add(
                                buildJsonObject {
                                    put("startedDateTime", generatedAt)
                                    put("id", "client-playback-matrix")
                                    put("title", "InnerTube client playback matrix")
                                    put("pageTimings", buildJsonObject {})
                                },
                            )
                        }
                        putJsonArray("entries") {
                            entries.sortedBy { it.first }.forEach { add(it.second) }
                        }
                        put(
                            "_metrolist",
                            buildJsonObject {
                                put("generatedAt", generatedAt)
                                put("sanitized", true)
                                put(
                                    "sanitization",
                                    "Authentication data, visitor/session identifiers, PO tokens, signed URLs, " +
                                        "titles, artwork, and raw media bodies are redacted.",
                                )
                                putJsonArray("cases") { cases.forEach(::add) }
                                putJsonArray("sabrDiagnostics") { sabrDiagnostics.forEach(::add) }
                            },
                        )
                    },
                )
            }
        val text = PRETTY_JSON.encodeToString(JsonElement.serializer(), root)
        val temporaryFile =
            Files.createTempFile(outputFile.parentFile.toPath(), "${outputFile.name}.", ".tmp")
        try {
            Files.writeString(temporaryFile, text)
            runCatching {
                Files.move(
                    temporaryFile,
                    outputFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }.getOrElse {
                Files.move(temporaryFile, outputFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporaryFile)
        }
        lastCheckpointNanos = now
    }

    private fun Request.toHarRequest(
        body: CapturedBody,
        httpVersion: String,
    ): JsonObject =
        buildJsonObject {
            put("method", method)
            put("url", sanitizeUrl(url.toString()))
            put("httpVersion", httpVersion)
            put("headers", headers.toHarHeaders())
            putJsonArray("queryString") {
                url.queryParameterNames.sorted().forEach { name ->
                    add(
                        buildJsonObject {
                            put("name", name)
                            put("value", REDACTED)
                        },
                    )
                }
            }
            put("cookies", JsonArray(emptyList()))
            put("headersSize", -1)
            put("bodySize", body.size)
            if (this@toHarRequest.body != null) {
                put(
                    "postData",
                    buildJsonObject {
                        put(
                            "mimeType",
                            this@toHarRequest
                                .body
                                ?.contentType()
                                ?.toString()
                                .orEmpty(),
                        )
                        body.text?.let { put("text", it) }
                        put("_sha256", body.sha256)
                        put("_captureComplete", body.captureComplete)
                    },
                )
            }
        }

    private fun Response.toHarResponse(body: CapturedBody): JsonObject =
        buildJsonObject {
            put("status", code)
            put("statusText", message)
            put("httpVersion", protocol.toString())
            put("headers", headers.toHarHeaders())
            put("cookies", JsonArray(emptyList()))
            put(
                "content",
                buildJsonObject {
                    put("size", body.size)
                    put(
                        "mimeType",
                        this@toHarResponse
                            .body
                            .contentType()
                            ?.toString()
                            .orEmpty(),
                    )
                    body.text?.let { put("text", it) }
                    put("_sha256", body.sha256)
                    put("_captureComplete", body.captureComplete)
                },
            )
            put("redirectURL", headers["Location"]?.let(::sanitizeUrl).orEmpty())
            put("headersSize", -1)
            put("bodySize", body.size)
        }

    private fun Headers.toHarHeaders(): JsonArray =
        buildJsonArray {
            for (index in 0 until size) {
                val name = name(index)
                add(
                    buildJsonObject {
                        put("name", name)
                        put(
                            "value",
                            when {
                                isSensitiveHeader(name) -> REDACTED
                                name.equals("Location", ignoreCase = true) -> sanitizeUrl(value(index))
                                else -> value(index)
                            },
                        )
                    },
                )
            }
        }

    private fun CaseContext.toJson(): JsonObject = buildJsonObject { putCaseContext(this@toJson) }

    private fun JsonObjectBuilder.putCaseContext(context: CaseContext) {
        put("clientId", context.clientId)
        put("clientName", context.clientName)
        put("clientVersion", context.clientVersion)
        put("transport", context.transport)
        put("streamName", context.streamName)
        put("videoId", context.videoId)
    }

    private class CapturingResponseBody(
        private val delegate: ResponseBody,
        onComplete: (BodyCapture) -> Unit,
    ) : ResponseBody() {
        private val capture = BodyCapture(onComplete)
        private val capturingSource: BufferedSource =
            object : ForwardingSource(delegate.source()) {
                override fun read(
                    sink: Buffer,
                    byteCount: Long,
                ): Long {
                    val offset = sink.size
                    return try {
                        super.read(sink, byteCount).also { read ->
                            if (read > 0L) {
                                val copy = Buffer()
                                sink.copyTo(copy, offset, read)
                                capture.append(copy.readByteArray())
                            } else if (read == -1L) {
                                capture.complete(true)
                            }
                        }
                    } catch (error: Throwable) {
                        capture.complete(false)
                        throw error
                    }
                }

                override fun close() {
                    try {
                        super.close()
                    } finally {
                        capture.complete(false)
                    }
                }
            }.buffer()

        override fun contentType(): MediaType? = delegate.contentType()

        override fun contentLength(): Long = delegate.contentLength()

        override fun source(): BufferedSource = capturingSource
    }

    private class CapturingRequestBody(
        private val delegate: RequestBody,
        private val capture: BodyCapture,
    ) : RequestBody() {
        override fun contentType(): MediaType? = delegate.contentType()

        override fun contentLength(): Long = delegate.contentLength()

        override fun isDuplex(): Boolean = delegate.isDuplex()

        override fun isOneShot(): Boolean = delegate.isOneShot()

        override fun writeTo(sink: BufferedSink) {
            capture.reset()
            val forwardingSink =
                object : ForwardingSink(sink) {
                    override fun write(
                        source: Buffer,
                        byteCount: Long,
                    ) {
                        val copy = Buffer()
                        source.copyTo(copy, 0L, byteCount)
                        capture.append(copy.readByteArray())
                        super.write(source, byteCount)
                    }
                }.buffer()
            delegate.writeTo(forwardingSink)
            forwardingSink.flush()
        }
    }

    private class BodyCapture(
        private val onComplete: ((BodyCapture) -> Unit)? = null,
    ) {
        private val completed = AtomicBoolean()
        private val digest = MessageDigest.getInstance("SHA-256")
        private val prefix = Buffer()
        private var complete = false
        private var size = 0L

        fun append(bytes: ByteArray) {
            size += bytes.size
            digest.update(bytes)
            if (prefix.size < MAX_CAPTURE_BYTES) {
                prefix.write(bytes, 0, minOf(bytes.size, (MAX_CAPTURE_BYTES - prefix.size).toInt()))
            }
        }

        fun reset() {
            check(!completed.get()) { "Cannot reset a completed HTTP body capture" }
            digest.reset()
            prefix.clear()
            complete = false
            size = 0L
        }

        fun complete(reachedEnd: Boolean) {
            complete = complete || reachedEnd
            if (completed.compareAndSet(false, true)) onComplete?.invoke(this)
        }

        fun result(contentType: String?): CapturedBody {
            val bytes = prefix.clone().readByteArray()
            return CapturedBody(
                size = size,
                sha256 = digest.digestHex(),
                text = sanitizeBody(contentType, bytes).text,
                captureComplete = complete && size <= MAX_CAPTURE_BYTES,
            )
        }
    }

    private data class CapturedBody(
        val size: Long,
        val sha256: String?,
        val text: String?,
        val captureComplete: Boolean,
    ) {
        companion object {
            fun empty() = CapturedBody(0L, sha256(byteArrayOf()), null, true)
        }
    }

    private data class SanitizedBody(
        val text: String?,
    )

    private companion object {
        const val MAX_CAPTURE_BYTES = 2L * 1024L * 1024L
        const val CHECKPOINT_INTERVAL_NANOS = 5_000_000_000L
        const val REDACTED = "<redacted>"
        val PRETTY_JSON = Json { prettyPrint = true }
        val PARSER_JSON = Json { ignoreUnknownKeys = true }
        val SENSITIVE_HEADERS =
            setOf(
                "authorization",
                "content-disposition",
                "cookie",
                "set-cookie",
                "proxy-authorization",
                "x-goog-authuser",
                "x-goog-api-key",
                "x-goog-visitor-id",
                "x-youtube-identity-token",
            )
        val SENSITIVE_JSON_KEYS =
            setOf(
                "authorization",
                "author",
                "baseurl",
                "cipher",
                "clicktrackingparams",
                "content_binding",
                "contentbinding",
                "cookie",
                "datasyncid",
                "encryptedhostflags",
                "hlsmanifesturl",
                "dashmanifesturl",
                "name",
                "potoken",
                "serverabrstreamingurl",
                "sessionindex",
                "signaturecipher",
                "thumbnail",
                "thumbnails",
                "title",
                "trackingparams",
                "url",
                "videoplaybackustreamerconfig",
                "visitordata",
            )
        val SAFE_STRING_KEYS =
            setOf(
                "approxdurationms",
                "audioquality",
                "clientformfactor",
                "clientname",
                "clientversion",
                "gl",
                "hl",
                "html5preference",
                "lastmodified",
                "lengthseconds",
                "mimetype",
                "platform",
                "quality",
                "status",
                "videoid",
            )

        fun sanitizeUrl(value: String): String =
            runCatching {
                val url = value.toHttpUrl()
                url
                    .newBuilder()
                    .query(null)
                    .fragment(null)
                    .build()
                    .toString()
            }.getOrElse { "<invalid-url>" }

        fun sanitizeBody(
            contentType: String?,
            bytes: ByteArray,
        ): SanitizedBody {
            if (bytes.isEmpty() || contentType?.contains("json", ignoreCase = true) != true) return SanitizedBody(null)
            val element = runCatching { PARSER_JSON.parseToJsonElement(bytes.decodeToString()) }.getOrNull() ?: return SanitizedBody(null)
            return SanitizedBody(PRETTY_JSON.encodeToString(JsonElement.serializer(), sanitizeJson(element)))
        }

        fun sanitizeJson(
            element: JsonElement,
            parentKey: String? = null,
        ): JsonElement =
            when (element) {
                is JsonObject -> {
                    JsonObject(
                        element.mapValues { (key, value) ->
                            if (isSensitiveJsonKey(key)) JsonPrimitive(REDACTED) else sanitizeJson(value, key)
                        },
                    )
                }

                is JsonArray -> {
                    JsonArray(element.map { sanitizeJson(it, parentKey) })
                }

                is JsonPrimitive -> {
                    if (element.isString && parentKey?.lowercase() !in SAFE_STRING_KEYS) {
                        JsonPrimitive(REDACTED)
                    } else {
                        element
                    }
                }
            }

        fun isSensitiveHeader(name: String): Boolean {
            val normalized = name.lowercase()
            return normalized in SENSITIVE_HEADERS ||
                normalized.contains("authorization") ||
                normalized.contains("cookie") ||
                normalized.contains("token") ||
                normalized.contains("visitor") ||
                normalized.contains("api-key") ||
                normalized.contains("identity") ||
                normalized.contains("session") ||
                (normalized.contains("user") && normalized != "user-agent") ||
                normalized.contains("title") ||
                normalized.contains("artist") ||
                normalized.contains("artwork") ||
                normalized.contains("thumbnail")
        }

        fun isSensitiveJsonKey(name: String): Boolean {
            val normalized = name.lowercase()
            return normalized in SENSITIVE_JSON_KEYS ||
                normalized.contains("authorization") ||
                normalized.contains("cookie") ||
                normalized.contains("token") ||
                normalized.contains("visitor") ||
                normalized.contains("session") ||
                normalized.contains("identity") ||
                normalized.contains("account") ||
                normalized.contains("user") ||
                normalized.contains("auth") ||
                normalized.contains("thumbnail") ||
                normalized.contains("avatar") ||
                normalized.contains("title") ||
                normalized.contains("author") ||
                normalized.contains("artist") ||
                normalized.contains("description") ||
                normalized.endsWith("url")
        }

        fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

        fun MessageDigest.digestHex(): String = digest().toHex()

        fun ByteArray.toHex(): String = joinToString("") { byte -> "%02x".format(byte) }

        fun nanosToMillis(value: Long): Double = value / 1_000_000.0

        fun timings(
            waitNanos: Long,
            receiveNanos: Long,
        ): JsonObject =
            buildJsonObject {
                put("blocked", 0)
                put("dns", -1)
                put("connect", -1)
                put("send", 0)
                put("wait", nanosToMillis(waitNanos))
                put("receive", nanosToMillis(receiveNanos))
                put("ssl", -1)
            }

        fun emptyResponse(): JsonObject =
            buildJsonObject {
                put("status", 0)
                put("statusText", "")
                put("httpVersion", "")
                put("headers", JsonArray(emptyList()))
                put("cookies", JsonArray(emptyList()))
                put("content", buildJsonObject { put("size", 0) })
                put("redirectURL", "")
                put("headersSize", -1)
                put("bodySize", 0)
            }
    }
}

internal fun createLiveRecordingHttpClient(archive: LiveHttpArchive): HttpClient =
    HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                },
            )
        }
        install(ContentEncoding) {
            gzip(0.9F)
            deflate(0.8F)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = TimeUnit.MINUTES.toMillis(5)
            connectTimeoutMillis = TimeUnit.SECONDS.toMillis(20)
            socketTimeoutMillis = TimeUnit.MINUTES.toMillis(5)
        }
        engine {
            addInterceptor(archive)
            config {
                connectTimeout(20, TimeUnit.SECONDS)
                readTimeout(5, TimeUnit.MINUTES)
                writeTimeout(5, TimeUnit.MINUTES)
                retryOnConnectionFailure(true)
            }
        }
        expectSuccess = false
    }
