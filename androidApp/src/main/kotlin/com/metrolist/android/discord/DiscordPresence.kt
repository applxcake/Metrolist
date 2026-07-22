package com.metrolist.android.discord

import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

enum class ActivityType(
    val code: Int,
) {
    Playing(0),
    Streaming(1),
    Listening(2),
    Watching(3),
    Custom(4),
    Competing(5),
}

enum class PresenceStatus(
    val wire: String,
) {
    Online("online"),
    Idle("idle"),
    Dnd("dnd"),
    Invisible("invisible"),
}

data class ActivityPayload(
    val name: String = "",
    val type: Int,
    val details: String? = null,
    val state: String? = null,
    val url: String? = null,
    val largeImage: String? = null,
    val largeText: String? = null,
    val largeUrl: String? = null,
    val smallImage: String? = null,
    val smallText: String? = null,
    val smallUrl: String? = null,
    val inviteCoverImage: String? = null,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val buttons: List<Pair<String, String>> = emptyList(),
)

object DiscordPresence {
    fun buildActivity(
        name: String = "",
        type: ActivityType,
        details: String? = null,
        state: String? = null,
        url: String? = null,
        largeImage: String? = null,
        largeText: String? = null,
        largeUrl: String? = null,
        smallImage: String? = null,
        smallText: String? = null,
        smallUrl: String? = null,
        inviteCoverImage: String? = null,
        startMs: Long? = null,
        endMs: Long? = null,
        buttons: List<Pair<String, String>> = emptyList(),
    ): ActivityPayload =
        ActivityPayload(
            name = name,
            type = type.code,
            details = details,
            state = state,
            url = url,
            largeImage = largeImage,
            largeText = largeText,
            largeUrl = largeUrl,
            smallImage = smallImage,
            smallText = smallText,
            smallUrl = smallUrl,
            inviteCoverImage = inviteCoverImage,
            startMs = startMs,
            endMs = endMs,
            buttons = buttons,
        ).also {
            Timber.tag(TAG).d(
                "buildActivity: name=%s, type=%d, details=%s, state=%s, buttons=%d, hasLargeImage=%s, hasSmallImage=%s",
                name,
                type.code,
                details?.take(40),
                state?.take(40),
                buttons.size,
                largeImage != null,
                smallImage != null,
            )
        }

    fun buildPresenceUpdate(
        status: PresenceStatus,
        afk: Boolean = false,
        since: Long = 0,
        activities: List<ActivityPayload>,
    ): String {
        val d = JSONObject()
        d.put("since", since)
        d.put("activities", JSONArray().apply { activities.forEach { put(activityToJson(it)) } })
        d.put("status", status.wire)
        d.put("afk", afk)

        val root = JSONObject()
        root.put("op", 3)
        root.put("d", d)
        val json = root.toString()
        Timber.tag(TAG).v("buildPresenceUpdate: activities=%d, status=%s", activities.size, status.wire)
        return json
    }

    private fun activityToJson(activity: ActivityPayload): JSONObject {
        val obj = JSONObject()
        obj.put("name", activity.name)
        obj.put("type", activity.type)
        obj.put("created_at", System.currentTimeMillis())
        activity.details?.let { obj.put("details", it) }
        activity.state?.let { obj.put("state", it) }
        activity.url?.let { obj.put("url", it) }

        if (activity.startMs != null || activity.endMs != null) {
            val timestamps = JSONObject()
            activity.startMs?.let { timestamps.put("start", it) }
            activity.endMs?.let { timestamps.put("end", it) }
            obj.put("timestamps", timestamps)
        }

        if (activity.largeImage != null || activity.smallImage != null) {
            val assets = JSONObject()
            activity.largeImage?.let { assets.put("large_image", it) }
            activity.largeText?.let { assets.put("large_text", it) }
            activity.largeUrl?.let { assets.put("large_url", it) }
            activity.smallImage?.let { assets.put("small_image", it) }
            activity.smallText?.let { assets.put("small_text", it) }
            activity.smallUrl?.let { assets.put("small_url", it) }
            activity.inviteCoverImage?.let { assets.put("invite_cover_image", it) }
            obj.put("assets", assets)
        }

        if (activity.buttons.isNotEmpty()) {
            val labels = JSONArray()
            val urls = JSONArray()
            activity.buttons.forEach { (label, url) ->
                labels.put(label)
                urls.put(url)
            }
            obj.put("buttons", labels)
            val metadata = JSONObject()
            metadata.put("button_urls", urls)
            obj.put("metadata", metadata)
        }

        return obj
    }

    private const val TAG = "DiscordSvc"
}
