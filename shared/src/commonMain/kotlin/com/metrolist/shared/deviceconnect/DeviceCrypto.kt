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
 * @param publicKeyUncompressed X.509 encoded uncompressed public key (65 bytes for P-256).
 * @param privateKeyPkcs8 PKCS#8 encoded private key.
 */
class EcKeyPair(
    val publicKeyUncompressed: ByteArray,
    val privateKeyPkcs8: ByteArray,
)

expect object DeviceCrypto {
    fun generateEcKeyPair(): EcKeyPair

    fun deriveSharedSecret(
        privateKeyPkcs8: ByteArray,
        peerPublicUncompressed: ByteArray,
    ): ByteArray

    fun hkdfSha256(
        ikm: ByteArray,
        salt: ByteArray?,
        info: ByteArray,
    ): ByteArray

    fun aesGcmEncrypt(
        key: ByteArray,
        plaintext: ByteArray,
    ): ByteArray

    fun aesGcmDecrypt(
        key: ByteArray,
        data: ByteArray,
    ): ByteArray

    fun hmacSha256(
        key: ByteArray,
        data: ByteArray,
    ): ByteArray

    fun sha256(data: ByteArray): ByteArray

    fun secureRandomBytes(n: Int): ByteArray
}
