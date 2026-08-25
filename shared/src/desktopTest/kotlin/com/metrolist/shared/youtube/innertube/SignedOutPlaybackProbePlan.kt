package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.extraction.strategy.AuthenticationPolicy
import com.metrolist.innertubex.extraction.strategy.ClientSelectionMode
import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.innertubex.extraction.strategy.PlaybackClientManifest
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import com.metrolist.innertubex.extraction.strategy.PoTokenRequirement
import com.metrolist.innertubex.extraction.strategy.PoTokenRule
import com.metrolist.innertubex.models.PoTokenBinding

internal enum class SignedOutTokenStrategy {
    TOKENLESS,
    OPTIONAL_FALLBACK,
    REQUIRED,
    UNAVAILABLE_REQUIRED_PROVIDER,
}

internal data class SignedOutClientProbePlan(
    val manifest: PlaybackClientManifest,
    val tokenStrategy: SignedOutTokenStrategy,
    val playerBinding: PoTokenBinding?,
    val gvsBinding: PoTokenBinding?,
    val unavailableRequiredRules: List<String> = emptyList(),
)

internal object SignedOutPlaybackProbePlanner {
    fun create(
        providerKinds: Set<PoTokenProviderKind>,
        manifestIds: Set<String> = emptySet(),
        manifests: List<PlaybackClientManifest> = PlaybackClientCatalog.manifests,
    ): List<SignedOutClientProbePlan> {
        val playbackManifests =
            manifests.filter { manifest ->
                manifest.selectionMode !in setOf(ClientSelectionMode.API_ONLY, ClientSelectionMode.DISABLED) &&
                    manifest.authentication != AuthenticationPolicy.REQUIRED &&
                    (manifestIds.isEmpty() || manifest.id in manifestIds)
            }
        require(playbackManifests.isNotEmpty()) {
            "The client filter selected no auth-none/optional playback manifests"
        }
        return playbackManifests.map { manifest -> plan(manifest, providerKinds) }
    }

    private fun plan(
        manifest: PlaybackClientManifest,
        providerKinds: Set<PoTokenProviderKind>,
    ): SignedOutClientProbePlan {
        val rules = listOf("Player" to manifest.poTokens.player, "GVS" to manifest.poTokens.gvs)
        val unavailableRequiredRules =
            rules.mapNotNull { (name, rule) ->
                if (
                    rule.requirement == PoTokenRequirement.REQUIRED &&
                    rule.providers.none { it in providerKinds }
                ) {
                    "$name (${rule.providers.sortedBy { it.name }.joinToString()})"
                } else {
                    null
                }
            }
        val playerBinding = compatibleBinding(manifest.poTokens.player, providerKinds)
        val gvsBinding = compatibleBinding(manifest.poTokens.gvs, providerKinds)
        val hasRequiredToken =
            rules.any { (_, rule) -> rule.requirement == PoTokenRequirement.REQUIRED }
        val tokenStrategy =
            when {
                unavailableRequiredRules.isNotEmpty() -> SignedOutTokenStrategy.UNAVAILABLE_REQUIRED_PROVIDER
                hasRequiredToken -> SignedOutTokenStrategy.REQUIRED
                playerBinding != null || gvsBinding != null -> SignedOutTokenStrategy.OPTIONAL_FALLBACK
                else -> SignedOutTokenStrategy.TOKENLESS
            }
        return SignedOutClientProbePlan(
            manifest = manifest,
            tokenStrategy = tokenStrategy,
            playerBinding = playerBinding,
            gvsBinding = gvsBinding,
            unavailableRequiredRules = unavailableRequiredRules,
        )
    }

    private fun compatibleBinding(
        rule: PoTokenRule,
        providerKinds: Set<PoTokenProviderKind>,
    ): PoTokenBinding? =
        rule.binding?.takeIf {
            rule.requirement != PoTokenRequirement.NONE &&
                rule.providers.any { provider -> provider in providerKinds }
        }
}
