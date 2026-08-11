package com.metrolist.shared.api.innertube

import com.metrolist.shared.api.innertube.models.PoTokenBinding
import com.metrolist.shared.youtube.strategy.AuthenticationPolicy
import com.metrolist.shared.youtube.strategy.ClientSelectionMode
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog
import com.metrolist.shared.youtube.strategy.PoTokenProviderKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SignedOutPlaybackProbePlanTest {
    private val plans =
        SignedOutPlaybackProbePlanner.create(
            providerKinds = setOf(PoTokenProviderKind.WEB_BOTGUARD),
        )

    @Test
    fun coversEveryAuthNoneOrOptionalPlaybackManifest() {
        val expected =
            PlaybackClientCatalog.manifests
                .filter {
                    it.selectionMode !in setOf(ClientSelectionMode.API_ONLY, ClientSelectionMode.DISABLED) &&
                        it.authentication != AuthenticationPolicy.REQUIRED
                }.map { it.id }

        assertEquals(expected, plans.map { it.manifest.id })
        assertTrue(plans.none { it.manifest.id == "WEB" })
        assertTrue(plans.none { it.manifest.id == "WEB_CREATOR" })
        assertTrue(plans.none { it.manifest.id == "ANDROID_CREATOR" })
    }

    @Test
    fun neverSubstitutesWebTokensForNativeAttestation() {
        assertEquals(
            SignedOutTokenStrategy.UNAVAILABLE_REQUIRED_PROVIDER,
            plan("ANDROID_SABR").tokenStrategy,
        )
        assertEquals(
            SignedOutTokenStrategy.UNAVAILABLE_REQUIRED_PROVIDER,
            plan("IOS_SABR").tokenStrategy,
        )
        assertEquals(
            SignedOutTokenStrategy.TOKENLESS,
            plan("ANDROID_VR_SABR").tokenStrategy,
        )
    }

    @Test
    fun usesManifestBindingsForWebTokens() {
        val simply = plan("TVHTML5_SIMPLY_SABR")
        assertEquals(SignedOutTokenStrategy.REQUIRED, simply.tokenStrategy)
        assertEquals(PoTokenBinding.VISITOR_DATA, simply.playerBinding)
        assertEquals(PoTokenBinding.VIDEO_ID, simply.gvsBinding)

        val tv = plan("TVHTML5_SABR")
        assertEquals(SignedOutTokenStrategy.OPTIONAL_FALLBACK, tv.tokenStrategy)
        assertEquals(PoTokenBinding.VIDEO_ID, tv.playerBinding)
        assertEquals(PoTokenBinding.VIDEO_ID, tv.gvsBinding)
    }

    private fun plan(id: String): SignedOutClientProbePlan = plans.single { it.manifest.id == id }
}
