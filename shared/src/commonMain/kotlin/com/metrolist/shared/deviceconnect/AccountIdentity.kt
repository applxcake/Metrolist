/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Account identity for DeviceConnect.
 *
 * "Same account" is enforced by deriving a stable secret from the signed-in
 * YouTube Music account and comparing a public fingerprint + an authenticated
 * challenge. The secret itself is NEVER transmitted.
 *
 * When the user is NOT signed in, a shared anonymous secret is used so that
 * unauthenticated devices on the same LAN can still pair (open mode). This
 * loosens the security model: any anonymous device can pair with any other
 * anonymous device.
 */

package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings

object AccountIdentity {
    /** Shared secret for open mode (user not signed in). All anonymous devices use it. */
    private const val ANONYMOUS_SECRET = "metrolist-deviceconnect-anonymous-v1"

    /**
     * Stable material used to derive keys/fingerprints. When the user is signed in this is
     * a per-account secret (only same-account devices pair). When not signed in it falls back
     * to the shared [ANONYMOUS_SECRET] so unauthenticated devices can still pair. Never null.
     */
    fun accountSecret(): String {
        val material =
            buildList {
                val cookie = Settings.shared.innerTubeCookie
                val dataSyncId = Settings.shared.dataSyncId
                val accountEmail = Settings.shared.accountEmail
                if (cookie.isNotBlank()) add("cookie:$cookie")
                if (dataSyncId.isNotBlank()) add("sync:$dataSyncId")
                if (accountEmail.isNotBlank()) add("email:$accountEmail")
            }.joinToString("|")
        return material.ifBlank { ANONYMOUS_SECRET }
    }

    /** True when the active secret is the shared anonymous one (user not signed in). */
    fun isAnonymous(secret: String = accountSecret()): Boolean = secret == ANONYMOUS_SECRET

    /** Public, non-secret fingerprint of the account secret. */
    fun accountFingerprint(secret: String): String = DeviceCrypto.sha256(secret.encodeToByteArray()).toBase64()

    /** Authenticated proof that the peer shares the account secret for this session key. */
    fun accountProof(
        sessionKey: ByteArray,
        secret: String,
    ): String = DeviceCrypto.hmacSha256(sessionKey, secret.encodeToByteArray()).toBase64()

    fun verifyAccountProof(
        sessionKey: ByteArray,
        secret: String,
        proof: String,
    ): Boolean =
        try {
            accountProof(sessionKey, secret) == proof
        } catch (_: Exception) {
            false
        }
}
