package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints

class ContentAwareFallbackStrategy(
    private val healthTracker: ClientHealthTracker = ClientHealthTracker(),
) : ClientFallbackStrategy {
    override fun resolveClients(hints: ContentHints): List<YouTubeClient> =
        selectClients(
            ClientSelectionRequest(
                hints = hints,
                authenticated = true,
                availablePoTokenProviders = PoTokenProviderKind.entries.toSet(),
                webViewAvailable = true,
            ),
        ).candidates.map(SelectedClient::client)

    override fun selectClients(request: ClientSelectionRequest): ClientSelectionResult {
        request.hints.playbackClientOverrideId?.let(PlaybackClientCatalog::find)?.let { option ->
            val rejectionReasons = hardRejectionReasons(option.manifest, request)
            if (rejectionReasons.isNotEmpty()) {
                return ClientSelectionResult(
                    candidates = emptyList(),
                    rejected = listOf(RejectedClient(option.manifest, rejectionReasons)),
                )
            }
            return ClientSelectionResult(
                candidates =
                    listOf(
                        SelectedClient(
                            client = option.client,
                            manifest = option.manifest,
                            score = Int.MAX_VALUE,
                            reasons = listOf("manual override"),
                        ),
                    ),
            )
        }

        val candidates = mutableListOf<SelectedClient>()
        val rejected = mutableListOf<RejectedClient>()
        PlaybackClientCatalog.automaticManifests.forEach { manifest ->
            val rejectionReasons = hardRejectionReasons(manifest, request)
            if (rejectionReasons.isNotEmpty()) {
                rejected += RejectedClient(manifest, rejectionReasons)
                return@forEach
            }

            val (score, reasons) = score(manifest, request)
            candidates += SelectedClient(manifest.client, manifest, score, reasons)
        }

        return ClientSelectionResult(
            candidates = candidates.sortedWith(compareByDescending<SelectedClient> { it.score }.thenBy { it.manifest?.id }),
            rejected = rejected.sortedBy { it.manifest.id },
        )
    }

    private fun hardRejectionReasons(
        manifest: PlaybackClientManifest,
        request: ClientSelectionRequest,
    ): List<String> =
        buildList {
            if (manifest.authentication == AuthenticationPolicy.REQUIRED && !request.authenticated) {
                add("login required")
            }
            if (request.hints.isUploaded == true && !request.authenticated) {
                add("uploads require login")
            }

            val contentSupport = manifest.content.supportFor(request.hints)
            if (contentSupport == CapabilitySupport.UNSUPPORTED) {
                add("content type unsupported")
            }
            if (request.hints.wantVideo && PlaybackTransport.DIRECT !in manifest.transports) {
                add("audio-only transport cannot satisfy video request")
            }

            if (!request.javaScriptRuntimeAvailable && manifest.request.signatureCipher == JavaScriptRequirement.REQUIRED) {
                add("signature transform unavailable")
            }
            if (!request.javaScriptRuntimeAvailable && manifest.request.nTransform == JavaScriptRequirement.REQUIRED) {
                add("n-transform unavailable")
            }
            if (manifest.request.webView == WebViewRequirement.FULL_PLAYER && !request.webViewAvailable) {
                add("full WebView runtime unavailable")
            }

            val missingTokenRules =
                listOf("player" to manifest.poTokens.player, "GVS" to manifest.poTokens.gvs)
                    .filter { (_, rule) ->
                        rule.requirement == PoTokenRequirement.REQUIRED &&
                            !(request.premium && rule.premiumMayBypass) &&
                            rule.providers.none { it in request.availablePoTokenProviders }
                    }.map { it.first }
            if (missingTokenRules.isNotEmpty()) {
                add("${missingTokenRules.joinToString("+")} PO-token provider unavailable")
            }

            if (request.fastPathOnly) {
                val requiresToken =
                    listOf(manifest.poTokens.player, manifest.poTokens.gvs).any {
                        it.requirement == PoTokenRequirement.REQUIRED && !(request.premium && it.premiumMayBypass)
                    }
                if (requiresToken) add("token generation excluded from fast path")
                if (manifest.request.signatureCipher == JavaScriptRequirement.REQUIRED) {
                    add("signature transform excluded from fast path")
                }
                if (manifest.request.nTransform == JavaScriptRequirement.REQUIRED) {
                    add("n-transform excluded from fast path")
                }
            }
        }

    private fun score(
        manifest: PlaybackClientManifest,
        request: ClientSelectionRequest,
    ): Pair<Int, List<String>> {
        var score = manifest.priority
        val reasons = mutableListOf("base=${manifest.priority}")

        fun adjust(
            value: Int,
            reason: String,
        ) {
            score += value
            reasons += "$reason=${if (value >= 0) "+" else ""}$value"
        }

        when (manifest.content.supportFor(request.hints)) {
            CapabilitySupport.SUPPORTED -> adjust(25, "content")
            CapabilitySupport.LIMITED -> adjust(-12, "content-limited")
            CapabilitySupport.UNKNOWN -> adjust(-4, "content-unknown")
            CapabilitySupport.UNSUPPORTED -> Unit
        }

        val restrictedContent =
            request.hints.isExplicit == true ||
                request.hints.isKidsContent == true ||
                request.hints.isAgeRestricted == true ||
                request.hints.isUploaded == true
        if (restrictedContent && manifest.authentication == AuthenticationPolicy.OPTIONAL) {
            adjust(if (request.authenticated) 18 else -18, if (request.authenticated) "authenticated" else "signed-out")
        }
        if (manifest.authentication == AuthenticationPolicy.REQUIRED) adjust(8, "auth-specialist")

        when (request.transportPreference) {
            PlaybackTransportPreference.AUTO -> {
                if (PlaybackTransport.DIRECT in manifest.transports) adjust(10, "direct-fast-path")
            }

            PlaybackTransportPreference.DIRECT -> {
                adjust(if (PlaybackTransport.DIRECT in manifest.transports) 30 else -30, "direct-preference")
            }

            PlaybackTransportPreference.SABR -> {
                adjust(if (PlaybackTransport.SABR in manifest.transports) 30 else -30, "sabr-preference")
            }

            PlaybackTransportPreference.HLS -> {
                adjust(if (PlaybackTransport.HLS in manifest.transports) 30 else -30, "hls-preference")
            }
        }

        when (manifest.lifecycle) {
            ClientLifecycle.STABLE -> Unit
            ClientLifecycle.CANARY -> adjust(-15, "canary")
            ClientLifecycle.EXPERIMENTAL -> adjust(-10, "experimental")
            ClientLifecycle.UNRELEASED -> adjust(-5, "unreleased")
            ClientLifecycle.DEPRECATED -> adjust(-20, "deprecated")
            ClientLifecycle.BROKEN -> adjust(-100, "broken")
        }

        val tokenRules = listOf(manifest.poTokens.player, manifest.poTokens.gvs)
        val requiredTokenCount = tokenRules.count { it.requirement == PoTokenRequirement.REQUIRED }
        val optionalTokenCount = tokenRules.count { it.requirement == PoTokenRequirement.OPTIONAL }
        if (requiredTokenCount > 0) adjust(-12 * requiredTokenCount, "required-token")
        if (optionalTokenCount > 0) adjust(-4 * optionalTokenCount, "optional-token")

        if (manifest.request.nTransform == JavaScriptRequirement.RESPONSE_DEPENDENT) adjust(-4, "possible-n-transform")
        if (manifest.request.signatureCipher == JavaScriptRequirement.RESPONSE_DEPENDENT) adjust(-3, "possible-cipher")
        when (manifest.request.webView) {
            WebViewRequirement.NONE -> Unit
            WebViewRequirement.OPTIONAL_TOKEN_MINTING -> adjust(-2, "optional-web-runtime")
            WebViewRequirement.REQUIRED_TOKEN_MINTING -> adjust(-8, "token-web-runtime")
            WebViewRequirement.FULL_PLAYER -> adjust(-25, "full-webview")
        }

        val healthAdjustment =
            healthTracker.scoreAdjustment(
                manifest.id,
                ClientHealthScope.from(request.hints, request.authenticated),
            )
        if (healthAdjustment != 0) adjust(healthAdjustment, "runtime-health")
        return score to reasons
    }
}
