/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.logo
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.screens.AboutContent
import com.metrolist.shared.ui.screens.AboutScreenText
import org.jetbrains.compose.resources.painterResource

private val aboutScreenText =
    AboutScreenText(
        title = "About",
        contributors = "Contributors",
        communityAndInfo = "Community & Info",
        creatorRole = "Creator of Metrolist",
        androidLeadRole = "Lead Android developer",
        desktopLeadRole = "Lead desktop developer",
        discordRichPresenceRole = "Discord Rich Presence",
        androidDevelopmentRole = "Android development",
        desktopDevelopmentRole = "Desktop development",
        macosDevelopmentRole = "macOS development",
        windowsDevelopmentRole = "Windows development",
        lyricsUiServicesRole = "Lyrics UI and services",
        androidDesignerRole = "Android designer",
        wearOsDesignerRole = "Wear OS designer",
        openGithubProfile = "Open GitHub profile",
        sponsorDeveloper = "Sponsor developer",
        discord = "Discord",
        telegram = "Telegram",
        viewRepository = "View Repository",
        license = "License",
        licenseDescription = "Metrolist is licensed under the GPL-3.0 license.",
    )

@Composable
fun AboutScreen(
    colorScheme: ColorScheme,
    onDevtoolsUnlocked: () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    var logoClickCount by remember { mutableIntStateOf(0) }
    var devtoolsUnlocked by remember { mutableStateOf(Settings.shared.devtoolsUnlocked) }

    AboutContent(
        text = aboutScreenText,
        appName = "Metrolist",
        version = BuildConfig.APP_VERSION,
        platformLabel = "DESKTOP",
        logo = painterResource(Res.drawable.logo),
        onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
        colorScheme = colorScheme,
        contentPadding = PaddingValues(32.dp),
        showTitle = true,
        onLogoClick = {
            if (!devtoolsUnlocked) {
                logoClickCount++
                if (logoClickCount >= 3) {
                    logoClickCount = 0
                    devtoolsUnlocked = true
                    Settings.shared.devtoolsUnlocked = true
                    onDevtoolsUnlocked()
                }
            }
        },
    )
}
