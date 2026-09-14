/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Account identity for DeviceConnect.
 *
 * A public account identifier is used only to reject known account mismatches. Authentication
 * uses secret YouTube cookie material when it happens to match across devices; otherwise the
 * encrypted session requires explicit short-authentication-string confirmation by both users.
 */

package com.metrolist.shared.deviceconnect

import com.metrolist.shared.auth.hasSupportedYouTubeAuthCookie
import com.metrolist.shared.auth.supportedYouTubeAuthCookies
import com.metrolist.shared.settings.Settings

internal data class DeviceConnectAccount(
    val publicHints: Map<String, String>,
    val proofSecret: String,
    val anonymous: Boolean,
)

internal enum class AccountAuthDecision {
    TRUSTED,
    CONFIRM,
    REJECT,
}

internal object AccountIdentity {
    /** Shared secret for documented open mode. All signed-out devices intentionally use it. */
    private const val ANONYMOUS_SECRET = "metrolist-deviceconnect-anonymous-v1"
    private const val SESSION_HINT = "session"
    private const val EMAIL_HINT = "email"
    private const val DATA_SYNC_HINT = "dataSync"
    private const val CONFIRMATION_CODE_DIGITS = 6

    fun account(): DeviceConnectAccount =
        canonicalAccount(
            cookie = Settings.shared.innerTubeCookie,
            dataSyncId = Settings.shared.dataSyncId,
            accountEmail = Settings.shared.accountEmail,
        )

    /** Builds account material without ever treating public email/dataSync identifiers as secrets. */
    internal fun canonicalAccount(
        cookie: String,
        dataSyncId: String,
        accountEmail: String,
    ): DeviceConnectAccount {
        if (!hasSupportedYouTubeAuthCookie(cookie)) {
            return DeviceConnectAccount(
                publicHints = mapOf(SESSION_HINT to "anonymous"),
                proofSecret = ANONYMOUS_SECRET,
                anonymous = true,
            )
        }

        val proofSecret =
            supportedYouTubeAuthCookies(cookie)
                .entries
                .sortedBy { it.key }
                .joinToString(";") { (name, value) -> "$name=$value" }
        val syncId =
            dataSyncId
                .trim()
                .substringBefore("||")
                .trim()
                .ifBlank { dataSyncId.trim().substringAfter("||", "").trim() }
        val email = accountEmail.trim().lowercase()
        val publicHints =
            buildMap {
                put(SESSION_HINT, "authenticated")
                if (email.isNotBlank()) put(EMAIL_HINT, email)
                if (syncId.isNotBlank()) put(DATA_SYNC_HINT, syncId)
            }
        return DeviceConnectAccount(publicHints, "youtube-cookie:$proofSecret", anonymous = false)
    }

    fun accountHints(account: DeviceConnectAccount): Map<String, String> =
        account.publicHints.mapValues { (kind, value) ->
            DeviceCrypto.sha256("$kind\u0000$value".encodeToByteArray()).toBase64()
        }

    /** Proves possession of private account/session material, never knowledge of a public identity. */
    fun accountProof(
        sessionKey: ByteArray,
        proofSecret: String,
        senderPublicKey: ByteArray,
    ): String =
        DeviceCrypto
            .hmacSha256(
                proofSecret.encodeToByteArray(),
                "device-connect-account-proof-v2".encodeToByteArray() + sessionKey + senderPublicKey,
            ).toBase64()

    fun authDecision(
        sessionKey: ByteArray,
        account: DeviceConnectAccount,
        peerHints: Map<String, String>,
        peerProof: String,
        peerPublicKey: ByteArray,
    ): AccountAuthDecision {
        val localHints = accountHints(account)
        val comparableHints = localHints.keys intersect peerHints.keys
        if (comparableHints.any { localHints[it] != peerHints[it] }) return AccountAuthDecision.REJECT
        return if (verifyAccountProof(sessionKey, account.proofSecret, peerProof, peerPublicKey)) {
            AccountAuthDecision.TRUSTED
        } else if (account.anonymous) {
            AccountAuthDecision.REJECT
        } else {
            AccountAuthDecision.CONFIRM
        }
    }

    fun confirmationCode(sessionKey: ByteArray): String {
        val digest = DeviceCrypto.sha256(sessionKey + "device-connect-confirm-v1".encodeToByteArray())
        val value = digest.take(4).fold(0L) { result, byte -> (result shl 8) or (byte.toLong() and 0xff) }
        return (value % 1_000_000).toString().padStart(CONFIRMATION_CODE_DIGITS, '0')
    }

    private fun verifyAccountProof(
        sessionKey: ByteArray,
        proofSecret: String,
        proof: String,
        senderPublicKey: ByteArray,
    ): Boolean =
        try {
            accountProof(sessionKey, proofSecret, senderPublicKey).fromBase64().constantTimeEquals(proof.fromBase64())
        } catch (_: Exception) {
            false
        }

    private fun ByteArray.constantTimeEquals(other: ByteArray): Boolean {
        if (size != other.size) return false
        var difference = 0
        indices.forEach { difference = difference or (this[it].toInt() xor other[it].toInt()) }
        return difference == 0
    }
}
