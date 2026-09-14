/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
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
        assertTrue(runCatching { DeviceCrypto.aesGcmDecrypt(key2, ct) }.isFailure)
    }

    @Test
    fun mixedAccountHintsUseMatchingDataSyncId() {
        val sessionKey = DeviceCrypto.hkdfSha256("sk".encodeToByteArray(), null, "i".encodeToByteArray())
        val left = AccountIdentity.canonicalAccount("SAPISID=private-a", "sync || channel", "User@Example.com")
        val right = AccountIdentity.canonicalAccount("SAPISID=private-b", "sync", "")
        val leftPublicKey = byteArrayOf(1)

        assertEquals(
            AccountAuthDecision.CONFIRM,
            AccountIdentity.authDecision(
                sessionKey,
                right,
                AccountIdentity.accountHints(left),
                AccountIdentity.accountProof(sessionKey, left.proofSecret, leftPublicKey),
                leftPublicKey,
            ),
        )

        val emailOnly = AccountIdentity.canonicalAccount("SAPISID=private-a", "", "user@example.com")
        val syncOnly = AccountIdentity.canonicalAccount("SAPISID=private-b", "sync", "")
        assertEquals(
            AccountAuthDecision.CONFIRM,
            AccountIdentity.authDecision(
                sessionKey,
                syncOnly,
                AccountIdentity.accountHints(emailOnly),
                AccountIdentity.accountProof(sessionKey, emailOnly.proofSecret, leftPublicKey),
                leftPublicKey,
            ),
        )
    }

    @Test
    fun mixedHintHandshakeCompletesEncryptedConfirmationLifecycle() {
        if (!deviceConnectCryptoAvailable) return
        val leftKeys = DeviceCrypto.generateEcKeyPair()
        val rightKeys = DeviceCrypto.generateEcKeyPair()
        val leftSession = DeviceCrypto.deriveSharedSecret(leftKeys.privateKeyPkcs8, rightKeys.publicKeyUncompressed)
        val rightSession = DeviceCrypto.deriveSharedSecret(rightKeys.privateKeyPkcs8, leftKeys.publicKeyUncompressed)
        val sessionKey = DeviceCrypto.hkdfSha256(leftSession, null, "metrolist-device-connect-v1".encodeToByteArray())
        val rightSessionKey = DeviceCrypto.hkdfSha256(rightSession, null, "metrolist-device-connect-v1".encodeToByteArray())
        val leftDirections = deriveDirectionalSessionKeys(sessionKey, leftKeys.publicKeyUncompressed, rightKeys.publicKeyUncompressed)
        val rightDirections = deriveDirectionalSessionKeys(rightSessionKey, rightKeys.publicKeyUncompressed, leftKeys.publicKeyUncompressed)
        val leftAccount = AccountIdentity.canonicalAccount("SAPISID=private-a", "sync || channel", "user@example.com")
        val rightAccount = AccountIdentity.canonicalAccount("SAPISID=private-b", "sync", "")
        val proof =
            AuthProofPayload(
                accountHints = AccountIdentity.accountHints(leftAccount),
                challenge = AccountIdentity.accountProof(sessionKey, leftAccount.proofSecret, leftKeys.publicKeyUncompressed),
                deviceId = "left",
                deviceName = "Left",
            )
        val proofWire =
            DcWire(
                type = DcMessageTypes.AUTH_PROOF,
                payload =
                    encryptAuthenticatedPayload(
                        leftDirections.outgoing,
                        DcMessageTypes.AUTH_PROOF,
                        1,
                        DcJson.encodeToString(proof),
                    ),
                encrypted = true,
                seq = 1,
            )
        val receivedProof =
            decodePayload(
                DcMessageTypes.AUTH_PROOF,
                decryptAuthenticatedPayload(rightDirections.incoming, proofWire),
            ) as AuthProofPayload
        val rightProof =
            AuthProofPayload(
                accountHints = AccountIdentity.accountHints(rightAccount),
                challenge = AccountIdentity.accountProof(rightSessionKey, rightAccount.proofSecret, rightKeys.publicKeyUncompressed),
                deviceId = "right",
                deviceName = "Right",
            )
        val receivedRightProof =
            decodePayload(
                DcMessageTypes.AUTH_PROOF,
                decryptAuthenticatedPayload(
                    leftDirections.incoming,
                    DcWire(
                        type = DcMessageTypes.AUTH_PROOF,
                        payload =
                            encryptAuthenticatedPayload(
                                rightDirections.outgoing,
                                DcMessageTypes.AUTH_PROOF,
                                1,
                                DcJson.encodeToString(rightProof),
                            ),
                        encrypted = true,
                        seq = 1,
                    ),
                ),
            ) as AuthProofPayload

        assertContentEquals(sessionKey, rightSessionKey)
        assertEquals(
            AccountAuthDecision.CONFIRM,
            AccountIdentity.authDecision(
                rightSessionKey,
                rightAccount,
                receivedProof.accountHints,
                receivedProof.challenge,
                leftKeys.publicKeyUncompressed,
            ),
        )
        assertEquals(
            AccountAuthDecision.CONFIRM,
            AccountIdentity.authDecision(
                sessionKey,
                leftAccount,
                receivedRightProof.accountHints,
                receivedRightProof.challenge,
                rightKeys.publicKeyUncompressed,
            ),
        )
        assertEquals(AccountIdentity.confirmationCode(sessionKey), AccountIdentity.confirmationCode(rightSessionKey))

        val approvalWire =
            DcWire(
                type = DcMessageTypes.AUTH_RESULT,
                payload =
                    encryptAuthenticatedPayload(
                        rightDirections.outgoing,
                        DcMessageTypes.AUTH_RESULT,
                        2,
                        DcJson.encodeToString(AuthResultPayload(accepted = true)),
                    ),
                encrypted = true,
                seq = 2,
            )
        val approval =
            decodePayload(
                DcMessageTypes.AUTH_RESULT,
                decryptAuthenticatedPayload(leftDirections.incoming, approvalWire),
            ) as AuthResultPayload
        val peerApproval =
            decodePayload(
                DcMessageTypes.AUTH_RESULT,
                decryptAuthenticatedPayload(
                    rightDirections.incoming,
                    DcWire(
                        type = DcMessageTypes.AUTH_RESULT,
                        payload =
                            encryptAuthenticatedPayload(
                                leftDirections.outgoing,
                                DcMessageTypes.AUTH_RESULT,
                                2,
                                DcJson.encodeToString(AuthResultPayload(accepted = true)),
                            ),
                        encrypted = true,
                        seq = 2,
                    ),
                ),
            ) as AuthResultPayload
        assertTrue(approval.accepted)
        assertTrue(peerApproval.accepted)
    }

    @Test
    fun publicAccountIdentityCannotAuthenticateAnAttacker() {
        val sessionKey = DeviceCrypto.hkdfSha256("sk".encodeToByteArray(), null, "i".encodeToByteArray())
        val account = AccountIdentity.canonicalAccount("SAPISID=private", "sync", "user@example.com")
        val attackerPublicKey = byteArrayOf(2)
        val forgedProof = AccountIdentity.accountProof(sessionKey, "user@example.com", attackerPublicKey)
        val reflectedProof = AccountIdentity.accountProof(sessionKey, account.proofSecret, byteArrayOf(1))

        assertEquals(
            AccountAuthDecision.CONFIRM,
            AccountIdentity.authDecision(
                sessionKey,
                account,
                AccountIdentity.accountHints(account),
                forgedProof,
                attackerPublicKey,
            ),
        )
        assertEquals(
            AccountAuthDecision.CONFIRM,
            AccountIdentity.authDecision(
                sessionKey,
                account,
                AccountIdentity.accountHints(account),
                reflectedProof,
                attackerPublicKey,
            ),
        )
    }

    @Test
    fun privateCredentialProofAuthenticatesAndAccountMismatchRejects() {
        val sessionKey = DeviceCrypto.hkdfSha256("sk".encodeToByteArray(), null, "i".encodeToByteArray())
        val account = AccountIdentity.canonicalAccount("SAPISID=private; PREF=public", "sync", "")
        val conflictingAccount = AccountIdentity.canonicalAccount("SAPISID=private; PREF=other", "other-sync", "")
        val peerPublicKey = byteArrayOf(1)
        val proof = AccountIdentity.accountProof(sessionKey, account.proofSecret, peerPublicKey)

        assertEquals(
            AccountAuthDecision.TRUSTED,
            AccountIdentity.authDecision(sessionKey, account, AccountIdentity.accountHints(account), proof, peerPublicKey),
        )
        assertEquals(
            AccountAuthDecision.REJECT,
            AccountIdentity.authDecision(
                sessionKey,
                account,
                AccountIdentity.accountHints(conflictingAccount),
                proof,
                peerPublicKey,
            ),
        )
    }

    @Test
    fun bothSignedOutDevicesUseDocumentedOpenMode() {
        val sessionKey = DeviceCrypto.hkdfSha256("sk".encodeToByteArray(), null, "i".encodeToByteArray())
        val left = AccountIdentity.canonicalAccount("PREF=stale", "old-sync", "old@example.com")
        val right = AccountIdentity.canonicalAccount("", "", "")
        val leftPublicKey = byteArrayOf(1)

        assertTrue(left.anonymous)
        assertEquals(left, right)
        assertEquals(
            AccountAuthDecision.TRUSTED,
            AccountIdentity.authDecision(
                sessionKey,
                right,
                AccountIdentity.accountHints(left),
                AccountIdentity.accountProof(sessionKey, left.proofSecret, leftPublicKey),
                leftPublicKey,
            ),
        )
    }

    @Test
    fun confirmationCodeMatchesForSharedSessionOnly() {
        val sessionKey = DeviceCrypto.hkdfSha256("sk".encodeToByteArray(), null, "i".encodeToByteArray())
        val code = AccountIdentity.confirmationCode(sessionKey)

        assertEquals(6, code.length)
        assertTrue(code.all(Char::isDigit))
        assertEquals(code, AccountIdentity.confirmationCode(sessionKey))
        val otherKey = DeviceCrypto.hkdfSha256("other".encodeToByteArray(), null, "i".encodeToByteArray())
        assertNotEquals(code, AccountIdentity.confirmationCode(otherKey))
    }

    @Test
    fun directionalKeysRejectReflectedFrames() {
        if (!deviceConnectCryptoAvailable) return
        val sessionKey = DeviceCrypto.hkdfSha256("key".encodeToByteArray(), null, "root".encodeToByteArray())
        val first = deriveDirectionalSessionKeys(sessionKey, byteArrayOf(1), byteArrayOf(2))
        val second = deriveDirectionalSessionKeys(sessionKey, byteArrayOf(2), byteArrayOf(1))
        val payload = "{\"accepted\":true}"
        val wire =
            DcWire(
                DcMessageTypes.AUTH_RESULT,
                encryptAuthenticatedPayload(first.outgoing, DcMessageTypes.AUTH_RESULT, 1, payload),
                encrypted = true,
                seq = 1,
            )

        assertContentEquals(first.outgoing, second.incoming)
        assertContentEquals(first.incoming, second.outgoing)
        assertEquals(payload, decryptAuthenticatedPayload(second.incoming, wire))
        assertFails { decryptAuthenticatedPayload(first.incoming, wire) }
    }

    @Test
    fun encryptedPayloadAuthenticatesItsSequence() {
        if (!deviceConnectCryptoAvailable) return
        val key = DeviceCrypto.hkdfSha256("key".encodeToByteArray(), null, "info".encodeToByteArray())
        val payload = "{\"accepted\":true}"
        val wire =
            DcWire(
                DcMessageTypes.AUTH_RESULT,
                encryptAuthenticatedPayload(key, DcMessageTypes.AUTH_RESULT, 7, payload),
                encrypted = true,
                seq = 7,
            )

        assertEquals(payload, decryptAuthenticatedPayload(key, wire))
        assertFails { decryptAuthenticatedPayload(key, wire.copy(seq = 8)) }
        assertFails { decryptAuthenticatedPayload(key, wire.copy(type = DcMessageTypes.BYE)) }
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
                accountHints = mapOf("email" to "fp"),
                challenge = "ch",
                deviceId = "dev1",
                deviceName = "Phone",
            )
        val inner = DcJson.encodeToString(proof)
        val decoded = decodePayload(DcMessageTypes.AUTH_PROOF, inner) as AuthProofPayload
        assertEquals("fp", decoded.accountHints["email"])
        assertEquals("dev1", decoded.deviceId)
    }
}
