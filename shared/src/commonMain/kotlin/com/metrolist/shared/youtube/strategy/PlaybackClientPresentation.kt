package com.metrolist.shared.youtube.strategy

import com.metrolist.innertubex.extraction.strategy.AuthenticationPolicy
import com.metrolist.innertubex.extraction.strategy.CapabilitySupport
import com.metrolist.innertubex.extraction.strategy.PlaybackClientManifest

val PlaybackClientManifest.compactCapabilitySummary: String
    get() =
        listOf(benchmarkContent.normal, benchmarkContent.explicit, benchmarkContent.kids)
            .joinToString(" ") { it.statusEmoji } + " · ${authentication.accessEmoji}"

private val CapabilitySupport.statusEmoji: String
    get() =
        when (this) {
            CapabilitySupport.SUPPORTED -> "✅"
            CapabilitySupport.LIMITED -> "⚠️"
            CapabilitySupport.UNKNOWN -> "❔"
            CapabilitySupport.UNSUPPORTED -> "❌"
        }

private val AuthenticationPolicy.accessEmoji: String
    get() =
        when (this) {
            AuthenticationPolicy.OPTIONAL -> "🔑"
            AuthenticationPolicy.UNSUPPORTED -> "🕶️"
            AuthenticationPolicy.REQUIRED -> "🪪"
        }
