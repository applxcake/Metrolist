/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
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
    fun aesGcmRoundTrip() {
        if (!deviceConnectCryptoAvailable) return
        val key = DeviceCrypto.hkdfSha256("k".encodeToByteArray(), null, "i".encodeToByteArray())
        val plain = "secret payload".encodeToByteArray()
        val ct = DeviceCrypto.aesGcmEncrypt(key, plain)
        assertTrue(ct.size > plain.size)
        val back = DeviceCrypto.aesGcmDecrypt(key, ct)
        assertContentEquals(plain, back)
    }

    @Test
    fun aesGcmFailsWithWrongKey() {
        if (!deviceConnectCryptoAvailable) return
        val key1 = DeviceCrypto.hkdfSha256("a".encodeToByteArray(), null, "i".encodeToByteArray())
        val key2 = DeviceCrypto.hkdfSha256("b".encodeToByteArray(), null, "i".encodeToByteArray())
        val ct = DeviceCrypto.aesGcmEncrypt(key1, "x".encodeToByteArray())
        var threw = false
        try {
            DeviceCrypto.aesGcmDecrypt(key2, ct)
        } catch (_: Exception) {
            threw = true
        }
        assertTrue(threw)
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
