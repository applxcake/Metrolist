/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * DeviceConnect wire protocol.
 *
 * Transport: WebSocket text frames carrying a JSON [DcWire] envelope. The payload
 * is either:
 *  - cleartext JSON (only for [DcMessageTypes.HELLO], which carries the ephemeral
 *    ECDH public key), or
 *  - base64( IV(12) || AES-GCM ciphertext ) of a sequence-bound JSON payload (every other message).
 *
 * This is an independent protocol from ListenTogether (whose proto is read-only);
 * we reuse the *patterns* (envelope + kotlinx-serialization) only.
 */

package com.metrolist.shared.deviceconnect

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object DcMessageTypes {
    const val HELLO = "hello"
    const val AUTH_PROOF = "auth_proof"
    const val AUTH_RESULT = "auth_result"
    const val DEVICE_INFO = "device_info"
    const val PING = "ping"
    const val PONG = "pong"
    const val COMMAND = "command"
    const val TRANSFER_REQUEST = "transfer_request"
    const val TRANSFER_ACCEPT = "transfer_accept"
    const val STATE_SYNC = "state_sync"
    const val BYE = "bye"

    /** Message types whose payload is AES-GCM encrypted (everything except HELLO). */
    val ENCRYPTED_TYPES =
        setOf(
            AUTH_PROOF,
            AUTH_RESULT,
            DEVICE_INFO,
            PING,
            PONG,
            COMMAND,
            TRANSFER_REQUEST,
            TRANSFER_ACCEPT,
            STATE_SYNC,
            BYE,
        )
}

/** Wire envelope. [encrypted]=false only for HELLO. [seq] is a monotonic per-sender
 *  counter (0 for cleartext HELLO) authenticated inside every encrypted payload. */
@Serializable
data class DcWire(
    val type: String,
    val payload: String,
    val encrypted: Boolean = false,
    val seq: Long = 0,
)

internal data class DirectionalSessionKeys(
    val outgoing: ByteArray,
    val incoming: ByteArray,
)

@Serializable
private data class AuthenticatedPayload(
    val type: String,
    val seq: Long,
    val json: String,
)

@Serializable
data class HelloPayload(
    /** base64 of the uncompressed P-256 public key. */
    val publicKey: String,
)

@Serializable
data class AuthProofPayload(
    /** Public, non-secret fingerprints keyed by account-hint type. */
    val accountHints: Map<String, String>,
    /** Base64 HMAC proving possession of private account/session credentials. */
    val challenge: String,
    val deviceId: String,
    val deviceName: String,
)

@Serializable
data class AuthResultPayload(
    val accepted: Boolean,
    val reason: String = "",
)

@Serializable
data class DeviceInfoPayload(
    val deviceId: String,
    val deviceName: String,
    val model: String,
    val isActive: Boolean,
)

@Serializable
data class PingPayload(
    val t: Long,
)

@Serializable
data class PongPayload(
    val t: Long,
)

@Serializable
data class CommandPayload(
    val action: String,
    val position: Long = 0,
    val volume: Float = -1f,
    val trackId: String = "",
)

@Serializable
data class TransferRequestPayload(
    val deviceId: String,
)

@Serializable
data class TransferAcceptPayload(
    val deviceId: String,
)

@Serializable
data class StateSyncPayload(
    val trackId: String,
    val title: String,
    val artist: String,
    val position: Long,
    val isPlaying: Boolean,
    val volume: Float,
)

@Serializable
data class ByePayload(
    val reason: String = "",
)

/** Shared JSON instance (lenient: ignore unknown keys for forward compatibility). */
val DcJson =
    Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

internal fun deriveDirectionalSessionKeys(
    sessionKey: ByteArray,
    localPublicKey: ByteArray,
    peerPublicKey: ByteArray,
): DirectionalSessionKeys {
    require(!localPublicKey.contentEquals(peerPublicKey)) { "Peer public key matches local key" }
    val localKeyIsFirst = compareUnsigned(localPublicKey, peerPublicKey) < 0
    val firstToSecond = DeviceCrypto.hkdfSha256(sessionKey, null, "device-connect-first-to-second-v1".encodeToByteArray())
    val secondToFirst = DeviceCrypto.hkdfSha256(sessionKey, null, "device-connect-second-to-first-v1".encodeToByteArray())
    return if (localKeyIsFirst) {
        DirectionalSessionKeys(firstToSecond, secondToFirst)
    } else {
        DirectionalSessionKeys(secondToFirst, firstToSecond)
    }
}

private fun compareUnsigned(
    left: ByteArray,
    right: ByteArray,
): Int {
    for (index in 0 until minOf(left.size, right.size)) {
        val difference = (left[index].toInt() and 0xff) - (right[index].toInt() and 0xff)
        if (difference != 0) return difference
    }
    return left.size.compareTo(right.size)
}

internal fun encryptAuthenticatedPayload(
    key: ByteArray,
    type: String,
    seq: Long,
    json: String,
): String =
    DeviceCrypto
        .aesGcmEncrypt(key, DcJson.encodeToString(AuthenticatedPayload(type, seq, json)).encodeToByteArray())
        .toBase64()

internal fun decryptAuthenticatedPayload(
    key: ByteArray,
    wire: DcWire,
): String {
    val payload =
        DcJson.decodeFromString<AuthenticatedPayload>(
            DeviceCrypto.aesGcmDecrypt(key, wire.payload.fromBase64()).decodeToString(),
        )
    require(payload.type == wire.type && payload.seq == wire.seq) { "Encrypted envelope mismatch" }
    return payload.json
}

/** Decode a decrypted payload JSON string into its typed model based on [type]. */
fun decodePayload(
    type: String,
    json: String,
): Any? =
    when (type) {
        DcMessageTypes.HELLO -> DcJson.decodeFromString<HelloPayload>(json)
        DcMessageTypes.AUTH_PROOF -> DcJson.decodeFromString<AuthProofPayload>(json)
        DcMessageTypes.AUTH_RESULT -> DcJson.decodeFromString<AuthResultPayload>(json)
        DcMessageTypes.DEVICE_INFO -> DcJson.decodeFromString<DeviceInfoPayload>(json)
        DcMessageTypes.PING -> DcJson.decodeFromString<PingPayload>(json)
        DcMessageTypes.PONG -> DcJson.decodeFromString<PongPayload>(json)
        DcMessageTypes.COMMAND -> DcJson.decodeFromString<CommandPayload>(json)
        DcMessageTypes.TRANSFER_REQUEST -> DcJson.decodeFromString<TransferRequestPayload>(json)
        DcMessageTypes.TRANSFER_ACCEPT -> DcJson.decodeFromString<TransferAcceptPayload>(json)
        DcMessageTypes.STATE_SYNC -> DcJson.decodeFromString<StateSyncPayload>(json)
        DcMessageTypes.BYE -> DcJson.decodeFromString<ByePayload>(json)
        else -> null
    }
