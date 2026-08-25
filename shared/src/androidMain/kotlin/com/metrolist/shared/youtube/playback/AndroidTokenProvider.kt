package com.metrolist.shared.youtube.playback

import android.content.Context
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AndroidTokenProvider(
    private val context: Context,
) : TokenProvider {
    override val capabilities =
        TokenProviderCapabilities(
            providers = setOf(PoTokenProviderKind.WEB_BOTGUARD, PoTokenProviderKind.WEBPAGE_ATTESTATION),
            usesWebView = true,
        )

    private val mutex = Mutex()
    private val resultCache = mutableMapOf<String, CachedResult>()
    private var minter: BotGuardPoTokenMinter? = null
    private var minterVisitorData: String? = null
    private var minterCookie: String? = null
    private var playerRequestToken: String? = null

    override suspend fun getPoToken(
        videoId: String,
        visitorData: String,
        cookie: String?,
    ): PoTokenResult? =
        mutex.withLock {
            if (minter?.let { it.isDead || it.isExpired } == true) {
                resetMinter()
            }
            val nowMs = System.currentTimeMillis()
            resultCache[videoId]
                ?.takeIf { it.visitorData == visitorData && it.cookie == cookie && nowMs < it.expiresAtMs }
                ?.let {
                    YtLogger.d(TAG, "getPoToken cache hit target=video")
                    return@withLock it.result
                }

            val startMs = android.os.SystemClock.elapsedRealtime()
            try {
                val activeMinter = getOrCreateMinter(visitorData, cookie, videoId)
                val sessionToken =
                    playerRequestToken
                        ?: activeMinter.generate(visitorData).also { playerRequestToken = it }
                val videoToken = activeMinter.generate(videoId)
                val result =
                    PoTokenResult(
                        playerRequestToken = sessionToken,
                        streamingDataToken = videoToken,
                        visitorData = visitorData,
                    )
                resultCache[videoId] =
                    CachedResult(
                        visitorData = visitorData,
                        cookie = cookie,
                        result = result,
                        expiresAtMs = nowMs + TOKEN_CACHE_TTL_MS,
                    )
                YtLogger.d(
                    TAG,
                    "getPoToken success target=video elapsed=${android.os.SystemClock.elapsedRealtime() - startMs}ms",
                )
                result
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                YtLogger.w(
                    TAG,
                    "getPoToken failed target=video elapsed=${android.os.SystemClock.elapsedRealtime() - startMs}ms type=${error::class.simpleName}",
                )
                resetMinter()
                null
            }
        }

    override suspend fun close() {
        mutex.withLock { resetMinter() }
    }

    override suspend fun invalidateAttestation() {
        mutex.withLock { resetMinter() }
    }

    private suspend fun getOrCreateMinter(
        visitorData: String,
        cookie: String?,
        videoId: String,
    ): BotGuardPoTokenMinter {
        val existing = minter
        if (
            existing != null &&
            !existing.isDead &&
            !existing.isExpired &&
            minterVisitorData == visitorData &&
            minterCookie == cookie
        ) {
            return existing
        }
        resetMinter()
        return BotGuardPoTokenMinter.create(context, visitorData, cookie, videoId).also {
            minter = it
            minterVisitorData = visitorData
            minterCookie = cookie
        }
    }

    private fun resetMinter() {
        minter?.close()
        minter = null
        minterVisitorData = null
        minterCookie = null
        playerRequestToken = null
        resultCache.clear()
    }

    private data class CachedResult(
        val visitorData: String,
        val cookie: String?,
        val result: PoTokenResult,
        val expiresAtMs: Long,
    )

    companion object {
        private const val TAG = "AndroidTokenProvider"
        private const val TOKEN_CACHE_TTL_MS = 10L * 60L * 1000L
    }
}
