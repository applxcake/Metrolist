package com.metrolist.android.discord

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
            startActivity(Intent(Intent.ACTION_VIEW, actionUri))
            return
        } catch (_: ActivityNotFoundException) {
        }
    } else {
        val discordUri = buildDiscordSchemeUri(url)
        if (discordUri != null) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, discordUri))
                return
            } catch (_: ActivityNotFoundException) {
            }
        }
    }

    val customTabsPackage = CustomTabsClient.getPackageName(this, null)
    if (customTabsPackage != null) {
        val screenHeight = resources.displayMetrics.heightPixels
        val customTabsIntent =
            CustomTabsIntent
                .Builder()
                .setBookmarksButtonEnabled(false)
                .setDownloadButtonEnabled(false)
                .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
                .setSendToExternalDefaultHandlerEnabled(true)
                .setShowTitle(false)
                .setInitialActivityHeightPx(
                    (screenHeight * 0.9f).toInt(),
                    CustomTabsIntent.ACTIVITY_HEIGHT_FIXED,
                ).build()
        customTabsIntent.launchUrl(this, Uri.parse(url))
        return
    }

    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

private fun buildDiscordSchemeUri(url: String): Uri? =
    when {
        url.startsWith("https://discord.com/") -> {
            Uri.parse(url.replace("https://", "discord://"))
        }

        url.startsWith("https://discord.gg/") -> {
            Uri.parse(url.replace("https://", "discord://"))
        }

        url.startsWith("https://discord.gift/") -> {
            Uri.parse(url.replace("https://", "discord://"))
        }

        url.startsWith("https://discord.new/") -> {
            Uri.parse(url.replace("https://", "discord://"))
        }

        else -> {
            null
        }
    }
