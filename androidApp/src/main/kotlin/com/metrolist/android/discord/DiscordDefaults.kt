package com.metrolist.android.discord

import com.metrolist.android.App
import com.metrolist.android.R

object DiscordDefaults {
    const val YOUTUBE_WATCH_URL = "https://music.youtube.com/watch?v="

    val BUTTON1_LABEL: String
        get() = App.instance.getString(R.string.discord_button1_text_default)
    const val BUTTON1_URL_TEMPLATE = "{song.url}"

    val BUTTON2_LABEL: String
        get() = App.instance.getString(R.string.discord_button2_text_default)
    const val BUTTON2_URL = "https://github.com/MetrolistGroup/Metrolist"

    const val STATE_TEMPLATE = "{artist.name}"
    const val DETAILS_TEMPLATE = "{song.name}"

    const val ACTIVITY_TYPE = "2"
    const val ACTIVITY_NAME = ""

    const val ACTIVITY_TYPE_LISTENING = "2"
    const val ACTIVITY_TYPE_PLAYING = "0"
    const val ACTIVITY_TYPE_WATCHING = "3"
    const val ACTIVITY_TYPE_COMPETING = "5"

    val UNKNOWN_ARTIST: String
        get() = App.instance.getString(R.string.discord_unknown_artist)
    val UNKNOWN_ALBUM: String
        get() = App.instance.getString(R.string.discord_unknown_album)

    const val DISCORD_OAUTH_AUTHORIZE = "https://discord.com/oauth2/authorize"
    const val DISCORD_OAUTH_TOKEN = "https://discord.com/api/v10/oauth2/token"
    const val DISCORD_REDIRECT_URI = "metrolist-auth://discord/callback"

    const val DISCORD_SCOPES = "openid sdk.social_layer_presence"
}
