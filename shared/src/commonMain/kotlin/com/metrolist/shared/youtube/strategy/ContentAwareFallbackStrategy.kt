package com.metrolist.shared.youtube.strategy

import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints

class ContentAwareFallbackStrategy : ClientFallbackStrategy {
    private enum class ContentType {
        NORMAL,
        KIDS,
        EXPLICIT,
        UPLOADED,
        LIVE,
        AGE_RESTRICTED,
    }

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
        val rejected = mutableListOf<RejectedClient>()
        request.hints.playbackClientOverrideId?.let(PlaybackClientCatalog::find)?.let { option ->
            val rejectionReasons = selectionRejectionReasons(option.manifest, request, checkContentSupport = false)
            if (!option.isExcluded(request.excludedClients, request.availablePoTokenProviders)) {
                return ClientSelectionResult(
                    candidates =
                        listOf(
                            SelectedClient(
                                client = option.client,
                                manifest = option.manifest,
                                reasons = listOf("manual override") + rejectionReasons.map { "ignored: $it" },
                            ),
                        ),
                )
            }
            rejected +=
                RejectedClient(
                    option.manifest,
                    rejectionReasons.ifEmpty { listOf("manual override recently failed") },
                )
        }

        val chain = chainFor(request.hints.contentType())
        val orderedChain =
            if (request.transportPreference == PlaybackTransportPreference.SABR) {
                chain.filter(::isSabr) + chain.filterNot(::isSabr)
            } else {
                chain
            }
        val candidates =
            orderedChain.mapNotNull { manifestId ->
                val manifest = PlaybackClientCatalog.findManifest(manifestId) ?: return@mapNotNull null
                if (manifest.isExcluded(request.excludedClients, request.availablePoTokenProviders)) {
                    return@mapNotNull null
                }
                val rejectionReasons = selectionRejectionReasons(manifest, request)
                if (rejectionReasons.isNotEmpty()) {
                    rejected += RejectedClient(manifest, rejectionReasons)
                    return@mapNotNull null
                }
                SelectedClient(
                    client = manifest.client,
                    manifest = manifest,
                    reasons = listOf("fixed client chain"),
                )
            }
        return ClientSelectionResult(
            candidates = candidates,
            rejected = rejected.distinctBy { it.manifest.id }.sortedBy { it.manifest.id },
        )
    }

    private fun selectionRejectionReasons(
        manifest: PlaybackClientManifest,
        request: ClientSelectionRequest,
        checkContentSupport: Boolean = true,
    ): List<String> =
        contentRejectionReasons(manifest, request.hints, checkContentSupport) +
            authenticationRejectionReasons(manifest, request) +
            capabilityRejectionReasons(manifest, request)

    private fun contentRejectionReasons(
        manifest: PlaybackClientManifest,
        hints: ContentHints,
        checkContentSupport: Boolean,
    ): List<String> =
        buildList {
            if (checkContentSupport && manifest.content.supportFor(hints) == CapabilitySupport.UNSUPPORTED) {
                add("content type unsupported")
            }
        }

    private fun authenticationRejectionReasons(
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
        }

    private fun capabilityRejectionReasons(
        manifest: PlaybackClientManifest,
        request: ClientSelectionRequest,
    ): List<String> =
        buildList {
            if (manifest.lifecycle == ClientLifecycle.BROKEN) {
                add("client marked broken")
            }
            if (request.hints.wantVideo &&
                manifest.transports.none { it == PlaybackTransport.DIRECT || it == PlaybackTransport.SABR }
            ) {
                add("transport cannot satisfy video request")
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

    private fun PlaybackClientOption.isExcluded(
        excludedClients: Set<String>,
        availablePoTokenProviders: Set<PoTokenProviderKind>,
    ): Boolean = manifest.isExcluded(excludedClients, availablePoTokenProviders)

    private fun PlaybackClientManifest.isExcluded(
        excludedClients: Set<String>,
        availablePoTokenProviders: Set<PoTokenProviderKind>,
    ): Boolean =
        client.clientName in excludedClients ||
            id in excludedClients ||
            run {
                val noPoExcluded = PlaybackClientCatalog.profileIds(this, usedPoToken = false).any { it in excludedClients }
                val poExcluded = PlaybackClientCatalog.profileIds(this, usedPoToken = true).any { it in excludedClients }
                val tokenRules = listOf(poTokens.player, poTokens.gvs)
                val canUsePoTokens =
                    tokenRules.any { rule ->
                        rule.requirement != PoTokenRequirement.NONE &&
                            rule.providers.any { it in availablePoTokenProviders }
                    }
                val requiresPoTokens = tokenRules.any { it.requirement == PoTokenRequirement.REQUIRED }
                (noPoExcluded && poExcluded) ||
                    (!canUsePoTokens && noPoExcluded) ||
                    (requiresPoTokens && poExcluded)
            }

    private fun ContentHints.contentType(): ContentType =
        when {
            isUploaded == true -> ContentType.UPLOADED
            isLive == true -> ContentType.LIVE
            isAgeRestricted == true -> ContentType.AGE_RESTRICTED
            isKidsContent == true -> ContentType.KIDS
            isExplicit == true -> ContentType.EXPLICIT
            else -> ContentType.NORMAL
        }

    private fun chainFor(contentType: ContentType): List<String> =
        when (contentType) {
            ContentType.UPLOADED, ContentType.AGE_RESTRICTED -> RESTRICTED_CHAIN
            ContentType.LIVE -> LIVE_CHAIN
            ContentType.KIDS -> KIDS_CHAIN
            ContentType.EXPLICIT -> EXPLICIT_CHAIN
            ContentType.NORMAL -> DEFAULT_CHAIN
        }

    private fun isSabr(manifestId: String): Boolean = PlaybackClientCatalog.findManifest(manifestId)?.client?.useSabr == true

    private companion object {
        val DEFAULT_CHAIN =
            listOf(
                "VISIONOS_0_1",
                "WEB_EMBEDDED_PLAYER",
                "WEB_REMIX",
                "WEB_CREATOR",
                "TVHTML5_SIMPLY",
                "WEB_KIDS",
                "WEB_REMIX_SABR",
                "WEB_SABR",
                "MWEB_SABR",
                "VISIONOS_SABR",
                "WEB_SAFARI_SABR",
                "TVHTML5_SIMPLY_SABR",
            )
        val EXPLICIT_CHAIN =
            listOf(
                "WEB_REMIX",
                "WEB_EMBEDDED_PLAYER",
                "WEB_CREATOR",
                "VISIONOS_0_1",
                "TVHTML5_SIMPLY",
                "WEB_KIDS",
                "WEB_REMIX_SABR",
                "WEB_SABR",
                "MWEB_SABR",
                "WEB_SAFARI_SABR",
                "VISIONOS_SABR",
                "TVHTML5_SIMPLY_SABR",
            )
        val KIDS_CHAIN =
            listOf(
                "WEB_EMBEDDED_PLAYER",
                "WEB_REMIX",
                "WEB_CREATOR",
                "WEB_KIDS",
                "TVHTML5_SIMPLY",
                "VISIONOS_0_1",
                "WEB_REMIX_SABR",
                "WEB_SABR",
                "MWEB_SABR",
                "WEB_SAFARI_SABR",
                "TVHTML5_SIMPLY_SABR",
                "VISIONOS_SABR",
            )
        val RESTRICTED_CHAIN =
            listOf(
                "WEB_REMIX",
                "WEB_CREATOR",
                "WEB_EMBEDDED_PLAYER",
                "TVHTML5_SIMPLY",
                "VISIONOS_0_1",
                "WEB_KIDS",
                "WEB_REMIX_SABR",
                "WEB_SABR",
                "MWEB_SABR",
                "WEB_SAFARI_SABR",
                "TVHTML5_SIMPLY_SABR",
                "VISIONOS_SABR",
            )
        val LIVE_CHAIN =
            listOf(
                "WEB_REMIX",
                "WEB_CREATOR",
                "TVHTML5_SIMPLY",
                "WEB_EMBEDDED_PLAYER",
                "VISIONOS_0_1",
                "WEB_KIDS",
                "WEB_REMIX_SABR",
                "WEB_SABR",
                "MWEB_SABR",
                "WEB_SAFARI_SABR",
                "TVHTML5_SIMPLY_SABR",
                "VISIONOS_SABR",
            )
    }
}
