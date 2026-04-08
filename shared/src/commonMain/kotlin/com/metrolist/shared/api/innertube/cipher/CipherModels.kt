package com.metrolist.shared.api.innertube.cipher

/**
 * Represents a cipher challenge type for YouTube player deobfuscation.
 * Based on yt-dlp's JsChallengeType enum.
 */
sealed class CipherChallengeType {
    /**
     * N-parameter challenge for throttling prevention.
     * The n parameter in URLs needs to be transformed to prevent throttling.
     */
    data object N : CipherChallengeType()

    /**
     * Signature cipher challenge for URL decryption.
     * The signature parameter needs to be deciphered for valid URLs.
     */
    data object Sig : CipherChallengeType()

    companion object {
        fun fromString(type: String): CipherChallengeType =
            when (type) {
                "n" -> N
                "sig" -> Sig
                else -> throw IllegalArgumentException("Unknown cipher challenge type: $type")
            }
    }
}

/**
 * Represents an N-parameter challenge input.
 *
 * @property challenges List of n-parameter strings to solve
 * @property playerUrl URL of the YouTube player JS file
 */
data class NChallengeInput(
    val challenges: List<String>,
    val playerUrl: String,
)

/**
 * Represents a signature cipher challenge input.
 *
 * @property challenges List of signature strings to solve
 * @property playerUrl URL of the YouTube player JS file
 */
data class SigChallengeInput(
    val challenges: List<String>,
    val playerUrl: String,
)

/**
 * Represents the result of solving an N-parameter challenge.
 *
 * @property results Map of original n values to solved n values
 */
data class NChallengeOutput(
    val results: Map<String, String>,
)

/**
 * Represents the result of solving a signature cipher challenge.
 *
 * @property results Map of original signatures to deciphered signatures
 */
data class SigChallengeOutput(
    val results: Map<String, String>,
)

/**
 * Represents a cipher challenge request.
 *
 * @property type The type of challenge (N or Sig)
 * @property videoId The YouTube video ID
 * @property input The challenge input data
 */
data class CipherChallengeRequest(
    val type: CipherChallengeType,
    val videoId: String,
    val input: Any, // NChallengeInput or SigChallengeInput
)

/**
 * Represents a cipher challenge response.
 *
 * @property type The type of challenge
 * @property output The challenge output data (NChallengeOutput or SigChallengeOutput)
 * @property error Error message if solving failed
 */
data class CipherChallengeResponse(
    val type: CipherChallengeType,
    val output: Any? = null, // NChallengeOutput or SigChallengeOutput
    val error: String? = null,
) {
    val isSuccess: Boolean get() = error == null
}
