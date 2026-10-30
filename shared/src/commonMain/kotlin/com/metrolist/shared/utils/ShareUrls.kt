package com.metrolist.shared.utils

import com.metrolist.shared.settings.Settings

object ShareUrls {
    const val METROLIST_DOMAIN = "https://feat-redesign2-metrosite.metrolist.workers.dev"

    fun currentCustomDomain(): String {
        val configured = Settings.shared.customShareDomain.trim()
        return if (configured.isNotEmpty()) configured.removeSuffix("/") else METROLIST_DOMAIN
    }

    fun song(
        videoId: String,
        useMetrolistDomain: Boolean = false,
    ): String =
        if (useMetrolistDomain) {
            "${currentCustomDomain()}/watch?v=$videoId"
        } else {
            "https://music.youtube.com/watch?v=$videoId"
        }

    fun party(
        roomCode: String,
        usePartyParam: Boolean = true,
    ): String =
        if (usePartyParam) {
            "${currentCustomDomain()}/party?r=$roomCode"
        } else {
            "${currentCustomDomain()}/listen?code=$roomCode"
        }

    fun playlist(
        playlistId: String,
        useMetrolistDomain: Boolean = false,
    ): String =
        if (useMetrolistDomain) {
            "${currentCustomDomain()}/playlist?list=$playlistId"
        } else {
            "https://music.youtube.com/playlist?list=$playlistId"
        }

    fun album(
        albumId: String,
        useMetrolistDomain: Boolean = false,
    ): String =
        if (useMetrolistDomain) {
            "${currentCustomDomain()}/browse/$albumId"
        } else {
            "https://music.youtube.com/browse/$albumId"
        }

    fun artist(
        artistId: String,
        useMetrolistDomain: Boolean = false,
    ): String =
        if (useMetrolistDomain) {
            "${currentCustomDomain()}/channel/$artistId"
        } else {
            "https://music.youtube.com/channel/$artistId"
        }
}
