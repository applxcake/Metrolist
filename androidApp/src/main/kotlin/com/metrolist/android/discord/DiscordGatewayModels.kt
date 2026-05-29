package com.metrolist.android.discord

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class GatewayPayload(
    val op: Int,
    val d: JsonElement? = null,
    val s: Long? = null,
    val t: String? = null,
)

@Serializable
data class GatewayActivity(
    val name: String,
    val type: Int = 2,
    val details: String? = null,
    val state: String? = null,
    val timestamps: GatewayActivityTimestamps? = null,
    val assets: GatewayActivityAssets? = null,
    @SerialName("application_id") val applicationId: String? = null,
    val instance: Boolean = false,
)

@Serializable
data class GatewayActivityTimestamps(
    val start: Long? = null,
    val end: Long? = null,
)

@Serializable
data class GatewayActivityAssets(
    @SerialName("large_image") val largeImage: String? = null,
    @SerialName("large_text") val largeText: String? = null,
    @SerialName("small_image") val smallImage: String? = null,
    @SerialName("small_text") val smallText: String? = null,
)
