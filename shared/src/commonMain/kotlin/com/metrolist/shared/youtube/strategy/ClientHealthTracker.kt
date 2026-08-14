package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.youtube.extraction.models.ContentHints
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.min
import kotlin.time.Clock

enum class ClientFailureKind {
    PLAYER_REQUEST,
    PLAYABILITY,
    TOKEN,
    MEDIA_FORBIDDEN,
    MEDIA_FAILURE,
}

enum class ClientHealthContent {
    NORMAL,
    EXPLICIT,
    KIDS,
    AGE_RESTRICTED,
    LIVE,
    UPLOAD,
}

data class ClientHealthScope(
    val content: ClientHealthContent,
    val authenticated: Boolean,
    val wantVideo: Boolean,
) {
    companion object {
        fun from(
            hints: ContentHints,
            authenticated: Boolean,
        ): ClientHealthScope =
            ClientHealthScope(
                content =
                    when {
                        hints.isUploaded == true -> ClientHealthContent.UPLOAD
                        hints.isLive == true -> ClientHealthContent.LIVE
                        hints.isAgeRestricted == true -> ClientHealthContent.AGE_RESTRICTED
                        hints.isKidsContent == true -> ClientHealthContent.KIDS
                        hints.isExplicit == true -> ClientHealthContent.EXPLICIT
                        else -> ClientHealthContent.NORMAL
                    },
                authenticated = authenticated,
                wantVideo = hints.wantVideo,
            )
    }
}

data class ClientHealth(
    val successes: Int = 0,
    val failures: Int = 0,
    val consecutiveFailures: Int = 0,
    val lastFailure: ClientFailureKind? = null,
    val lastFailureAtMs: Long? = null,
    val cooldownUntilMs: Long? = null,
)

class ClientHealthTracker(
    private val nowMs: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private data class HealthKey(
        val clientId: String,
        val scope: ClientHealthScope?,
    )

    private val state = MutableStateFlow<Map<HealthKey, ClientHealth>>(emptyMap())

    fun health(
        clientId: String,
        scope: ClientHealthScope? = null,
    ): ClientHealth = state.value[HealthKey(clientId, scope)] ?: ClientHealth()

    fun scoreAdjustment(
        clientId: String,
        scope: ClientHealthScope? = null,
    ): Int = healthAdjustment(health(clientId)) + (scope?.let { healthAdjustment(health(clientId, it)) } ?: 0)

    private fun healthAdjustment(health: ClientHealth): Int {
        val successBonus = min(health.successes, MAX_SUCCESS_BONUS_COUNT) * SUCCESS_BONUS
        val failurePenalty = min(health.consecutiveFailures, MAX_CONSECUTIVE_FAILURES) * FAILURE_PENALTY
        val cooldownPenalty = if ((health.cooldownUntilMs ?: 0L) > nowMs()) COOLDOWN_PENALTY else 0
        return successBonus - failurePenalty - cooldownPenalty
    }

    fun recordSuccess(
        clientId: String,
        scope: ClientHealthScope? = null,
    ) {
        state.update { healthByClient ->
            val key = HealthKey(clientId, scope)
            val current = healthByClient[key] ?: ClientHealth()
            healthByClient +
                (
                    key to
                        current.copy(
                            successes = current.successes + 1,
                            consecutiveFailures = 0,
                            cooldownUntilMs = null,
                        )
                )
        }
    }

    fun recordFailure(
        clientId: String,
        kind: ClientFailureKind,
        scope: ClientHealthScope? = null,
    ) {
        val timestamp = nowMs()
        state.update { healthByClient ->
            val key = HealthKey(clientId, scope)
            val current = healthByClient[key] ?: ClientHealth()
            val consecutive = current.consecutiveFailures + 1
            val cooldownMs =
                when {
                    kind == ClientFailureKind.MEDIA_FORBIDDEN -> FORBIDDEN_COOLDOWN_MS
                    consecutive >= FAILURES_BEFORE_COOLDOWN -> DEFAULT_COOLDOWN_MS
                    else -> 0L
                }
            healthByClient +
                (
                    key to
                        current.copy(
                            failures = current.failures + 1,
                            consecutiveFailures = consecutive,
                            lastFailure = kind,
                            lastFailureAtMs = timestamp,
                            cooldownUntilMs = (timestamp + cooldownMs).takeIf { cooldownMs > 0L },
                        )
                )
        }
    }

    fun diagnosticSummary(): String {
        val now = nowMs()
        return state.value.entries
            .filter { (_, health) -> health.successes > 0 || health.failures > 0 }
            .sortedBy { it.key.clientId }
            .joinToString("; ") { (key, health) ->
                val scope =
                    key.scope?.let { current ->
                        buildString {
                            append(current.content.name)
                            append(if (current.authenticated) "/auth" else "/anon")
                            if (current.wantVideo) append("/video")
                        }
                    } ?: "global"
                buildString {
                    append("${key.clientId}[$scope] ok=${health.successes} fail=${health.failures} streak=${health.consecutiveFailures}")
                    health.lastFailure?.let { append(" last=${it.name}") }
                    health.cooldownUntilMs?.takeIf { it > now }?.let { remaining ->
                        append(" cooldownMs=${remaining - now}")
                    }
                }
            }
    }

    fun reset(
        clientId: String? = null,
        scope: ClientHealthScope? = null,
    ) {
        if (clientId == null) {
            state.value = emptyMap()
        } else if (scope == null) {
            state.update { healthByClient -> healthByClient.filterKeys { it.clientId != clientId } }
        } else {
            state.update { it - HealthKey(clientId, scope) }
        }
    }

    private companion object {
        const val MAX_SUCCESS_BONUS_COUNT = 5
        const val SUCCESS_BONUS = 2
        const val MAX_CONSECUTIVE_FAILURES = 5
        const val FAILURE_PENALTY = 18
        const val COOLDOWN_PENALTY = 1_000
        const val FAILURES_BEFORE_COOLDOWN = 2
        const val DEFAULT_COOLDOWN_MS = 2 * 60 * 1000L
        const val FORBIDDEN_COOLDOWN_MS = 10 * 60 * 1000L
    }
}
