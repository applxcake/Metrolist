/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DeviceConnectCryptoTest {
    @Test
    fun ecdhSharedSecretMatches() {
        if (!deviceConnectCryptoAvailable) return
        val a = DeviceCrypto.generateEcKeyPair()
        val b = DeviceCrypto.generateEcKeyPair()
        val sa = DeviceCrypto.deriveSharedSecret(a.privateKeyPkcs8, b.publicKeyUncompressed)
        val sb = DeviceCrypto.deriveSharedSecret(b.privateKeyPkcs8, a.publicKeyUncompressed)
        assertContentEquals(sa, sb)
        assertTrue(sa.isNotEmpty())
    }

    @Test
    fun hkdfIsDeterministic() {
        val ikm = "hello".encodeToByteArray()
        val k1 = DeviceCrypto.hkdfSha256(ikm, null, "info".encodeToByteArray())
        val k2 = DeviceCrypto.hkdfSha256(ikm, null, "info".encodeToByteArray())
        assertEquals(32, k1.size)
        assertContentEquals(k1, k2)
    }

    @Test
    fun hkdfMatchesRfc5869TestVector() {
        val output =
            DeviceCrypto.hkdfSha256(
                ikm = "0b".repeat(22).hexToBytes(),
                salt = "000102030405060708090a0b0c".hexToBytes(),
                info = "f0f1f2f3f4f5f6f7f8f9".hexToBytes(),
            )

        assertContentEquals(
            "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf".hexToBytes(),
            output,
        )
    }

    @Test
    fun aesGcmRoundTrip() {
        if (!deviceConnectCryptoAvailable) return
        val key = DeviceCrypto.hkdfSha256("k".encodeToByteArray(), null, "i".encodeToByteArray())
        val plain = "secret payload".encodeToByteArray()
        val aad = deviceConnectAad(DcMessageTypes.PING, 1)
        val ct = DeviceCrypto.aesGcmEncrypt(key, plain, aad)
        assertTrue(ct.size > plain.size)
        val back = DeviceCrypto.aesGcmDecrypt(key, ct, aad)
        assertContentEquals(plain, back)
    }

    @Test
    fun aesGcmFailsWithWrongKey() {
        if (!deviceConnectCryptoAvailable) return
        val key1 = DeviceCrypto.hkdfSha256("a".encodeToByteArray(), null, "i".encodeToByteArray())
        val key2 = DeviceCrypto.hkdfSha256("b".encodeToByteArray(), null, "i".encodeToByteArray())
        val aad = deviceConnectAad(DcMessageTypes.PING, 1)
        val ct = DeviceCrypto.aesGcmEncrypt(key1, "x".encodeToByteArray(), aad)
        var threw = false
        try {
            DeviceCrypto.aesGcmDecrypt(key2, ct, aad)
        } catch (_: Exception) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun aesGcmRejectsChangedEnvelopeMetadata() {
        val key = DeviceCrypto.hkdfSha256("k".encodeToByteArray(), null, "i".encodeToByteArray())
        val ciphertext =
            DeviceCrypto.aesGcmEncrypt(
                key,
                "payload".encodeToByteArray(),
                deviceConnectAad(DcMessageTypes.PING, 1),
            )

        assertFailsWith<Exception> {
            DeviceCrypto.aesGcmDecrypt(key, ciphertext, deviceConnectAad(DcMessageTypes.PONG, 1))
        }
        assertFailsWith<Exception> {
            DeviceCrypto.aesGcmDecrypt(key, ciphertext, deviceConnectAad(DcMessageTypes.PING, 2))
        }
    }

    @Test
    fun base64RejectsMalformedInput() {
        assertContentEquals("hello".encodeToByteArray(), "aGVsbG8=".fromBase64())
        assertFailsWith<IllegalArgumentException> { "aGV!sbG8=".fromBase64() }
        assertFailsWith<IllegalArgumentException> { "a===".fromBase64() }
    }

    @Test
    fun heartbeatExpiresOnlyAfterTimeout() {
        assertFalse(isHeartbeatExpired(1_000, 21_000, 20_000))
        assertTrue(isHeartbeatExpired(1_000, 21_001, 20_000))
    }

    @Test
    fun handshakeRequiresMutualAuthentication() {
        assertFalse(isHandshakeComplete(peerAuthenticated = false, ourProofAccepted = false))
        assertFalse(isHandshakeComplete(peerAuthenticated = true, ourProofAccepted = false))
        assertFalse(isHandshakeComplete(peerAuthenticated = false, ourProofAccepted = true))
        assertTrue(isHandshakeComplete(peerAuthenticated = true, ourProofAccepted = true))
    }

    @Test
    fun deviceIdsAcceptOnlyBoundedAsciiTokens() {
        assertTrue(isValidDeviceId("abc-DEF_123"))
        assertFalse(isValidDeviceId(""))
        assertFalse(isValidDeviceId("device/id"))
        assertFalse(isValidDeviceId("dévice"))
    }

    @Test
    fun accountProofVerifiesForSameSecret() {
        val secret = "account-material"
        val sessionKey = DeviceCrypto.hkdfSha256("sk".encodeToByteArray(), null, "i".encodeToByteArray())
        val proof = AccountIdentity.accountProof(sessionKey, secret)
        assertTrue(AccountIdentity.verifyAccountProof(sessionKey, secret, proof))
        assertFalse(AccountIdentity.verifyAccountProof(sessionKey, "other", proof))
    }

    @Test
    fun fingerprintsMatchForSameSecret() {
        assertEquals(AccountIdentity.accountFingerprint("same"), AccountIdentity.accountFingerprint("same"))
        assertNotEquals(
            AccountIdentity.accountFingerprint("a"),
            AccountIdentity.accountFingerprint("b"),
        )
    }

    @Test
    fun accountSnapshotTracksCredentialChanges() {
        val oldCookie = Settings.shared.innerTubeCookie
        val oldDataSyncId = Settings.shared.dataSyncId
        val oldEmail = Settings.shared.accountEmail
        val oldChannelHandle = Settings.shared.accountChannelHandle
        try {
            Settings.shared.innerTubeCookie = ""
            Settings.shared.dataSyncId = ""
            Settings.shared.accountEmail = ""
            Settings.shared.accountChannelHandle = ""
            val anonymous = AccountIdentity.snapshot()

            Settings.shared.innerTubeCookie = "SAPISID=test"
            Settings.shared.dataSyncId = "test-sync"
            val signedIn = AccountIdentity.snapshot()

            assertTrue(anonymous.anonymous)
            assertFalse(signedIn.anonymous)
            assertNotEquals(anonymous.fingerprint, signedIn.fingerprint)
        } finally {
            Settings.shared.innerTubeCookie = oldCookie
            Settings.shared.dataSyncId = oldDataSyncId
            Settings.shared.accountEmail = oldEmail
            Settings.shared.accountChannelHandle = oldChannelHandle
        }
    }

    @Test
    fun accountSnapshotIgnoresDeviceSpecificCookies() {
        val oldCookie = Settings.shared.innerTubeCookie
        val oldDataSyncId = Settings.shared.dataSyncId
        val oldEmail = Settings.shared.accountEmail
        val oldChannelHandle = Settings.shared.accountChannelHandle
        try {
            Settings.shared.dataSyncId = "same-account"
            Settings.shared.accountEmail = ""
            Settings.shared.accountChannelHandle = ""
            Settings.shared.innerTubeCookie = "SAPISID=device-a"
            val first = AccountIdentity.snapshot()

            Settings.shared.innerTubeCookie = "SAPISID=device-b"
            val second = AccountIdentity.snapshot()

            assertEquals(first.fingerprint, second.fingerprint)
        } finally {
            Settings.shared.innerTubeCookie = oldCookie
            Settings.shared.dataSyncId = oldDataSyncId
            Settings.shared.accountEmail = oldEmail
            Settings.shared.accountChannelHandle = oldChannelHandle
        }
    }

    @Test
    fun cookieOnlyAccountIsNotAnonymous() {
        val oldCookie = Settings.shared.innerTubeCookie
        val oldDataSyncId = Settings.shared.dataSyncId
        val oldEmail = Settings.shared.accountEmail
        val oldChannelHandle = Settings.shared.accountChannelHandle
        try {
            Settings.shared.dataSyncId = ""
            Settings.shared.accountEmail = ""
            Settings.shared.accountChannelHandle = ""
            Settings.shared.innerTubeCookie = "SAPISID=signed-in-but-unresolved"

            assertFalse(AccountIdentity.snapshot().anonymous)
        } finally {
            Settings.shared.innerTubeCookie = oldCookie
            Settings.shared.dataSyncId = oldDataSyncId
            Settings.shared.accountEmail = oldEmail
            Settings.shared.accountChannelHandle = oldChannelHandle
        }
    }

    @Test
    fun emailAloneIsNotUsedAsAccountProof() {
        val oldCookie = Settings.shared.innerTubeCookie
        val oldDataSyncId = Settings.shared.dataSyncId
        val oldEmail = Settings.shared.accountEmail
        try {
            Settings.shared.innerTubeCookie = ""
            Settings.shared.dataSyncId = ""
            Settings.shared.accountEmail = "person@example.com"

            assertTrue(AccountIdentity.snapshot().anonymous)
        } finally {
            Settings.shared.innerTubeCookie = oldCookie
            Settings.shared.dataSyncId = oldDataSyncId
            Settings.shared.accountEmail = oldEmail
        }
    }

    @Test
    fun protocolSerializationRoundTrip() {
        val hello = DcWire(DcMessageTypes.HELLO, "cHVi", encrypted = false)
        val json = DcJson.encodeToString(hello)
        val back = DcJson.decodeFromString<DcWire>(json)
        assertEquals(hello.type, back.type)
        assertEquals(hello.payload, back.payload)

        val proof =
            AuthProofPayload(
                fingerprint = "fp",
                challenge = "ch",
                deviceId = "dev1",
                deviceName = "Phone",
            )
        val inner = DcJson.encodeToString(proof)
        val decoded = decodePayload(DcMessageTypes.AUTH_PROOF, inner) as AuthProofPayload
        assertEquals("dev1", decoded.deviceId)
    }
}

private fun String.hexToBytes(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
