package com.metrolist.shared.api

import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_OMV
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private val officialVideoTitleRegex =
    Regex("""\bofficial\s+(?:music\s+)?(?:video|mv)\b""", RegexOption.IGNORE_CASE)

internal fun String.inferredMusicVideoType(): String? = MUSIC_VIDEO_TYPE_OMV.takeIf { officialVideoTitleRegex.containsMatchIn(this) }

internal fun JsonObject.hasExplicitBadge(): Boolean =
    hasExplicitBadgeArray(this["badges"]?.jsonArray) ||
        hasExplicitBadgeArray(this["subtitleBadges"]?.jsonArray)

internal fun JsonObject.musicVideoType(): String? = findStringValue("musicVideoType")

private fun JsonElement.findStringValue(key: String): String? =
    when (this) {
        is JsonObject -> {
            (this[key] as? JsonPrimitive)?.content
                ?: values.firstNotNullOfOrNull { it.findStringValue(key) }
        }

        is JsonArray -> {
            firstNotNullOfOrNull { it.findStringValue(key) }
        }

        else -> {
            null
        }
    }

private fun hasExplicitBadgeArray(array: JsonArray?): Boolean =
    array?.any { badge ->
        badge.jsonObject["musicInlineBadgeRenderer"]
            ?.jsonObject
            ?.get("icon")
            ?.jsonObject
            ?.get("iconType")
            ?.jsonPrimitive
            ?.content == "MUSIC_EXPLICIT_BADGE"
    } == true

