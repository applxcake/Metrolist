package com.metrolist.shared.api

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal fun JsonObject.hasExplicitBadge(): Boolean =
    hasExplicitBadgeArray(this["badges"]?.jsonArray) ||
        hasExplicitBadgeArray(this["subtitleBadges"]?.jsonArray)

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
