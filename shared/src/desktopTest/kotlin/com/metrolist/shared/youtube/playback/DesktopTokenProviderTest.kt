package com.metrolist.shared.youtube.playback

import com.metrolist.shared.youtube.strategy.PoTokenProviderKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopTokenProviderTest {
    @Test
    fun defaultEndpointIsManagedLoopbackProvider() {
        val endpoint = DesktopPoTokenEndpoint.parse(null)

        assertEquals("http://127.0.0.1:4416", endpoint.baseUrl)
        assertEquals("127.0.0.1", endpoint.host)
        assertEquals(4416, endpoint.port)
        assertTrue(endpoint.managed)
    }

    @Test
    fun configuredLoopbackProviderIsExternal() {
        val endpoint = DesktopPoTokenEndpoint.parse("http://127.0.0.1:4417/")

        assertEquals("http://127.0.0.1:4417", endpoint.baseUrl)
        assertEquals(4417, endpoint.port)
        assertFalse(endpoint.managed)
        assertEquals(
            setOf(PoTokenProviderKind.WEB_BOTGUARD),
            endpoint.providerKinds(setOf(PoTokenProviderKind.WEB_BOTGUARD)),
        )
        assertEquals(
            setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION),
            endpoint.providerKinds(setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION)),
        )
    }

    @Test
    fun managedProviderCannotClaimExternalAttestationCapabilities() {
        val endpoint = DesktopPoTokenEndpoint.parse(null)

        assertEquals(
            setOf(PoTokenProviderKind.WEB_BOTGUARD),
            endpoint.providerKinds(setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION)),
        )
    }

    @Test
    fun externalProviderRejectsMissingOrNativeCapabilities() {
        val endpoint = DesktopPoTokenEndpoint.parse("http://127.0.0.1:4417")

        assertFailsWith<IllegalArgumentException> { endpoint.providerKinds(emptySet()) }
        assertFailsWith<IllegalArgumentException> {
            endpoint.providerKinds(setOf(PoTokenProviderKind.ANDROID_DROIDGUARD))
        }
    }

    @Test
    fun rejectsNonLoopbackOrAmbiguousProviderUrls() {
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("https://127.0.0.1:4416") }
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("http://localhost:4416") }
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("http://127.0.0.1:4416/provider") }
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("http://example.com:4416") }
    }
}
