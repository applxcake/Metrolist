@file:Suppress("FunctionName")

package com.metrolist.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.playback.IosPlaybackController
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.ui.mobile.IosLoginScreen
import com.metrolist.shared.ui.mobile.MobileApp
import com.metrolist.shared.ui.settings.SettingsChoice
import com.metrolist.shared.utils.formatHistoryMonth
import com.metrolist.shared.youtube.playback.IosPageBoundTokenHost
import com.metrolist.shared.youtube.playback.IosPlaybackNetworkMonitor
import com.metrolist.shared.youtube.playback.StreamResolver
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.koin.mp.KoinPlatform
import platform.Foundation.NSLocale
import platform.Foundation.NSLocaleCountryCode
import platform.Foundation.NSLocaleIdentifier
import platform.Foundation.availableLocaleIdentifiers
import platform.Foundation.countryCode
import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.Foundation.preferredLanguages
import platform.UIKit.UIViewController

private val oauthCallbackUrlChannel = Channel<String>(Channel.BUFFERED)
private val oauthCallbackUrls = oauthCallbackUrlChannel.receiveAsFlow()

fun handleOpenUrl(url: String) {
    oauthCallbackUrlChannel.trySend(url)
}

@Composable
fun MetrolistIOSApp() {
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) {
        val networkMonitor = IosPlaybackNetworkMonitor()
        networkMonitor.start()
        onDispose { networkMonitor.stop() }
    }
    val koin = remember { KoinPlatform.getKoin() }
    val database = remember(koin) { koin.get<MusicDatabase>() }
    val playbackController =
        remember(koin, scope) {
            IosPlaybackController(koin.get<MusicPlayer>(), koin.get<StreamResolver>(), database, scope)
        }
    val localeChoices = remember { iosContentLocaleChoices() }
    val systemLocale =
        remember {
            val current = NSLocale.currentLocale
            val preferred =
                (NSLocale.preferredLanguages.firstOrNull() as? String)
                    ?.takeIf(String::isNotBlank)
                    ?.let(::NSLocale)
                    ?: current
            preferred.languageCode.orEmpty() to current.countryCode.orEmpty()
        }

    Box(Modifier.fillMaxSize()) {
        MobileApp(
            database = database,
            playbackController = playbackController,
            resolveAndPlayVideo = playbackController::resolveAndPlayVideo,
            systemLanguage = systemLocale.first,
            systemCountry = systemLocale.second,
            contentLanguageChoices = localeChoices.first,
            contentCountryChoices = localeChoices.second,
            formatHistoryMonth = { formatHistoryMonth(it) },
            oauthCallbackUrls = oauthCallbackUrls,
            loginContent = { switching, onBack, onComplete, onTokenLogin ->
                IosLoginScreen(switching, onBack, onComplete, onTokenLogin)
            },
        )
        IosPageBoundTokenHost()
    }
}

private fun iosContentLocaleChoices(): Pair<List<SettingsChoice>, List<SettingsChoice>> {
    val locale = NSLocale.currentLocale
    val languages =
        BuildConfig.BUNDLED_LANGUAGE_TAGS
            .split(',')
            .filter(String::isNotBlank)
            .map { code -> SettingsChoice(code, locale.displayNameForKey(NSLocaleIdentifier, code) ?: code) }
            .sortedBy(SettingsChoice::label)
    val countries =
        NSLocale.availableLocaleIdentifiers
            .asSequence()
            .filterIsInstance<String>()
            .mapNotNull { identifier -> NSLocale(identifier).countryCode }
            .distinct()
            .map { code -> SettingsChoice(code, locale.displayNameForKey(NSLocaleCountryCode, code) ?: code) }
            .sortedBy(SettingsChoice::label)
            .toList()
    return languages to countries
}

fun MainViewController(): UIViewController = ComposeUIViewController { MetrolistIOSApp() }
