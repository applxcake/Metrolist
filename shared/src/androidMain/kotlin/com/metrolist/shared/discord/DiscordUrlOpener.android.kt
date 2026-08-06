package com.metrolist.shared.discord

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent

fun Context.openDiscordUrl(url: String) {
    if (url.startsWith("https://discord.com/oauth2/authorize")) {
        val actionUri = Uri.parse(url.replace("https://discord.com", "discord://action"))
        try {
            startActivity(Intent(Intent.ACTION_VIEW, actionUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
        }
    } else {
        val discordUri = buildDiscordSchemeUri(url)
        if (discordUri != null) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, discordUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
            }
        }
    }

    val customTabsPackage = CustomTabsClient.getPackageName(this, null)
    if (customTabsPackage != null) {
        val customTabsIntent = CustomTabsIntent.Builder().build()
        customTabsIntent.launchUrl(this, Uri.parse(url))
        return
    }

    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

actual fun openDiscordUrl(
    url: String,
    context: Any?,
) {
    val ctx = context as? Context ?: return
    ctx.openDiscordUrl(url)
}

private fun buildDiscordSchemeUri(url: String): Uri? =
    when {
        url.startsWith("https://discord.com/") -> Uri.parse(url.replace("https://", "discord://"))
        url.startsWith("https://discord.gg/") -> Uri.parse(url.replace("https://", "discord://"))
        url.startsWith("https://discord.gift/") -> Uri.parse(url.replace("https://", "discord://"))
        url.startsWith("https://discord.new/") -> Uri.parse(url.replace("https://", "discord://"))
        else -> null
    }
