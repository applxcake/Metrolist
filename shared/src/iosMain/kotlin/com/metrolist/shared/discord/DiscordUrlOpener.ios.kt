package com.metrolist.shared.discord

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual fun openDiscordUrl(
    url: String,
    context: Any?,
) {
    val targetUrl =
        if (url.startsWith("https://discord.com/oauth2/authorize")) {
            url.replace("https://discord.com", "discord://action")
        } else {
            url
        }

    val nsUrl = NSURL.URLWithString(targetUrl) ?: return
    UIApplication.sharedApplication.openURL(nsUrl)
}
