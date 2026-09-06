/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * DeviceConnect cryptography contract.
 *
 * The actual implementations use platform javax.crypto (Android + Desktop JVM),
 * so no external crypto dependency is required. All functions operate on
 * platform-neutral types (ByteArray / String) so the common code stays pure.
 */

package com.metrolist.shared.deviceconnect

/**
 * An EC P-256 key pair.
 *
 * @param publicKeyUncompressed X.509-encoded P-256 public key. The legacy property name is retained for source compatibility.
 * @param privateKeyPkcs8 PKCS#8 encoded private key.
 */
class EcKeyPair(
    val publicKeyUncompressed: ByteArray,
    val privateKeyPkcs8: ByteArray,
)

expect object DeviceCrypto {
    /** Generate a fresh P-256 key pair. */
    fun generateEcKeyPair(): EcKeyPair

    /** ECDH: derive the raw shared secret from our private key and the peer's public key. */
    fun deriveSharedSecret(
        privateKeyPkcs8: ByteArray,
        peerPublicUncompressed: ByteArray,
    ): ByteArray

    /** HKDF-SHA256 expand to 32 bytes (extract is folded into a HMAC with the salt). */
    fun hkdfSha256(
        ikm: ByteArray,
        salt: ByteArray?,
        info: ByteArray,
    ): ByteArray

    /** AES/GCM/NoPadding encryption. Output = 12-byte IV || ciphertext (with GCM tag). */
    fun aesGcmEncrypt(
        key: ByteArray,
        plaintext: ByteArray,
        associatedData: ByteArray,
    ): ByteArray

    /** AES/GCM/NoPadding decryption of [data] produced by [aesGcmEncrypt]. */
    fun aesGcmDecrypt(
        key: ByteArray,
        data: ByteArray,
        associatedData: ByteArray,
    ): ByteArray

    /** HMAC-SHA256 over [data] with [key]. */
    fun hmacSha256(
        key: ByteArray,
        data: ByteArray,
    ): ByteArray

    /** SHA-256 digest. */
    fun sha256(data: ByteArray): ByteArray

    /** Cryptographically secure random bytes. */
    fun secureRandomBytes(n: Int): ByteArray
}
