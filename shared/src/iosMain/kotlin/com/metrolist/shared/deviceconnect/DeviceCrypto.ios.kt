package com.metrolist.shared.deviceconnect

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CCHmac
import platform.CoreCrypto.kCCHmacAlgSHA256
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecRandomDefault

@OptIn(ExperimentalForeignApi::class)
actual object DeviceCrypto {
    actual fun generateEcKeyPair(): EcKeyPair =
        EcKeyPair(
            publicKeyUncompressed = ByteArray(65),
            privateKeyPkcs8 = ByteArray(32),
        )

    actual fun deriveSharedSecret(
        privateKeyPkcs8: ByteArray,
        peerPublicUncompressed: ByteArray,
    ): ByteArray = ByteArray(32)

    actual fun hkdfSha256(
        ikm: ByteArray,
        salt: ByteArray?,
        info: ByteArray,
    ): ByteArray = ByteArray(32)

    actual fun aesGcmEncrypt(
        key: ByteArray,
        plaintext: ByteArray,
    ): ByteArray = plaintext

    actual fun aesGcmDecrypt(
        key: ByteArray,
        data: ByteArray,
    ): ByteArray = data

    actual fun hmacSha256(
        key: ByteArray,
        data: ByteArray,
    ): ByteArray =
        ByteArray(32).also { result ->
            key.usePinned { pinnedKey ->
                data.usePinned { pinnedData ->
                    result.usePinned { pinnedResult ->
                        CCHmac(
                            kCCHmacAlgSHA256,
                            if (key.isEmpty()) null else pinnedKey.addressOf(0),
                            key.size.toULong(),
                            if (data.isEmpty()) null else pinnedData.addressOf(0),
                            data.size.toULong(),
                            pinnedResult.addressOf(0),
                        )
                    }
                }
            }
        }

    actual fun sha256(data: ByteArray): ByteArray = ByteArray(32)

    actual fun secureRandomBytes(n: Int): ByteArray {
        val bytes = ByteArray(n)
        if (n > 0) {
            bytes.usePinned { pinned ->
                SecRandomCopyBytes(kSecRandomDefault, n.toULong(), pinned.addressOf(0))
            }
        }
        return bytes
    }
}
