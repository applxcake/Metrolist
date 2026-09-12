package com.metrolist.shared.discord

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual fun openDiscordUrl(
    url: String,
    context: Any?,
) {
    val appUrlString =
        when {
            url.startsWith("https://discord.com/oauth2/authorize") -> {
                url.replace("https://discord.com", "discord://action")
            }

            url.startsWith("https://discord.com/") ||
                url.startsWith("https://discord.gg/") ||
                url.startsWith("https://discord.gift/") ||
                url.startsWith("https://discord.new/") -> {
                url.replace("https://", "discord://")
            }

            else -> {
                null
            }
        }

    val appUrl = appUrlString?.let { NSURL.URLWithString(it) }
    if (appUrl != null && UIApplication.sharedApplication.canOpenURL(appUrl)) {
        UIApplication.sharedApplication.openURL(appUrl)
        return
    }

    val webUrl = NSURL.URLWithString(url) ?: return
    UIApplication.sharedApplication.openURL(webUrl)
}
