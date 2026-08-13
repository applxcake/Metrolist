package com.metrolist.shared.youtube.playback

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString

internal fun parseChallengeData(rawChallengeData: String): String {
    val scrambled = Json.parseToJsonElement(rawChallengeData).jsonArray
    val challengeData =
        if (scrambled.size > 1 && scrambled[1].jsonPrimitive.isString) {
            Json.parseToJsonElement(descramble(scrambled[1].jsonPrimitive.content)).jsonArray
        } else {
            scrambled[0].jsonArray
        }

    val safeScript =
        challengeData[1]
            .takeIf { it !is JsonNull }
            ?.jsonArray
            ?.find { it.jsonPrimitive.isString }
    val trustedResource =
        challengeData[2]
            .takeIf { it !is JsonNull }
            ?.jsonArray
            ?.find { it.jsonPrimitive.isString }

    return Json.encodeToString(
        JsonObject.serializer(),
        JsonObject(
            mapOf(
                "messageId" to JsonPrimitive(challengeData[0].jsonPrimitive.content),
                "interpreterJavascript" to
                    JsonObject(
                        mapOf(
                            "privateDoNotAccessOrElseSafeScriptWrappedValue" to (safeScript ?: JsonNull),
                            "privateDoNotAccessOrElseTrustedResourceUrlWrappedValue" to (trustedResource ?: JsonNull),
                        ),
                    ),
                "interpreterHash" to JsonPrimitive(challengeData[3].jsonPrimitive.content),
                "program" to JsonPrimitive(challengeData[4].jsonPrimitive.content),
                "globalName" to JsonPrimitive(challengeData[5].jsonPrimitive.content),
                "clientExperimentsStateBlob" to JsonPrimitive(challengeData[7].jsonPrimitive.content),
            ),
        ),
    )
}

internal fun parseIntegrityTokenData(rawIntegrityTokenData: String): Pair<String, Long> {
    val data = Json.parseToJsonElement(rawIntegrityTokenData).jsonArray
    return base64ToU8(data[0].jsonPrimitive.content) to data[1].jsonPrimitive.long
}

internal fun buildAttestationRequest(visitorData: String): String =
    Json.encodeToString(
        JsonObject.serializer(),
        JsonObject(
            mapOf(
                "context" to
                    JsonObject(
                        mapOf(
                            "client" to
                                JsonObject(
                                    mapOf(
                                        "clientName" to JsonPrimitive("WEB"),
                                        "clientVersion" to JsonPrimitive(WEB_CLIENT_VERSION),
                                        "visitorData" to JsonPrimitive(visitorData),
                                    ),
                                ),
                        ),
                    ),
                "engagementType" to JsonPrimitive("ENGAGEMENT_TYPE_UNBOUND"),
            ),
        ),
    )

internal fun parseAttestationInterpreterUrl(rawAttestation: String): String =
    Json
        .parseToJsonElement(rawAttestation)
        .jsonObject["bgChallenge"]
        ?.jsonObject
        ?.get("interpreterUrl")
        ?.jsonObject
        ?.get("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue")
        ?.jsonPrimitive
        ?.content
        ?: throw PoTokenException("Attestation response has no BotGuard interpreter URL")

internal fun parseAttestationChallengeData(
    rawAttestation: String,
    interpreterJavascript: String,
): String {
    val challenge =
        Json
            .parseToJsonElement(rawAttestation)
            .jsonObject["bgChallenge"]
            ?.jsonObject
            ?: throw PoTokenException("Attestation response has no BotGuard challenge")
    val interpreterUrl = parseAttestationInterpreterUrl(rawAttestation)

    return Json.encodeToString(
        JsonObject.serializer(),
        JsonObject(
            mapOf(
                "interpreterJavascript" to
                    JsonObject(
                        mapOf(
                            "privateDoNotAccessOrElseSafeScriptWrappedValue" to JsonPrimitive(interpreterJavascript),
                            "privateDoNotAccessOrElseTrustedResourceUrlWrappedValue" to JsonPrimitive(interpreterUrl),
                        ),
                    ),
                "interpreterHash" to requireNotNull(challenge["interpreterHash"]),
                "program" to requireNotNull(challenge["program"]),
                "globalName" to requireNotNull(challenge["globalName"]),
            ),
        ),
    )
}

internal fun parseWebPageAttestationContext(webPage: String): WebPageAttestationContext =
    extractWebPageAttestationContext(webPage)
        ?: throw PoTokenException("Web page has no paired BotGuard challenge and event ID")

internal fun stringToU8(identifier: String): String = newUint8Array(identifier.encodeToByteArray())

internal fun u8ToBase64(poToken: String): String =
    poToken
        .split(',')
        .map { it.toUByte().toByte() }
        .toByteArray()
        .toByteString()
        .base64()
        .replace('+', '-')
        .replace('/', '_')

private fun descramble(scrambledChallenge: String): String =
    base64ToByteArray(scrambledChallenge)
        .map { (it + 97).toByte() }
        .toByteArray()
        .decodeToString()

private fun base64ToU8(base64: String): String = newUint8Array(base64ToByteArray(base64))

private fun newUint8Array(contents: ByteArray): String = "new Uint8Array([${contents.joinToString(",") { it.toUByte().toString() }}])"

private fun base64ToByteArray(base64: String): ByteArray {
    val normalized =
        base64
            .replace('-', '+')
            .replace('_', '/')
            .replace('.', '=')
    return normalized.decodeBase64()?.toByteArray()
        ?: throw PoTokenException("Cannot decode BotGuard base64 payload")
}

internal const val WEB_CLIENT_VERSION = "2.20260227.01.00"
