@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.metrolist.shared.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.uikit.LocalUIViewController
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.localeRegionQualifier
import com.metrolist.shared.settings.mapIosDeviceSettings
import com.metrolist.shared.settings.resolveAppLanguageTag
import com.metrolist.shared.ui.theme.IosFontManager
import com.metrolist.shared.utils.IosApplicationLog
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import kotlinx.cinterop.ExperimentalForeignApi
import org.jetbrains.compose.resources.ComposeEnvironment
import org.jetbrains.compose.resources.DefaultComposeEnvironment
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.LanguageQualifier
import org.jetbrains.compose.resources.LocalComposeEnvironment
import org.jetbrains.compose.resources.RegionQualifier
import org.jetbrains.compose.resources.ResourceEnvironment
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIApplicationWillResignActiveNotification
import platform.UIKit.UIViewController

private const val STATUS_BAR_VISIBILITY_NOTIFICATION = "com.metrolist.statusBarVisibilityChanged"

private object DisabledHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

@OptIn(ExperimentalResourceApi::class, InternalResourceApi::class)
@Composable
actual fun IosAppearanceProvider(content: @Composable () -> Unit) {
    val settings = Settings.shared
    val baseEnvironment = DefaultComposeEnvironment.rememberEnvironment()
    val selectedLanguage = settings.appLanguage
    var systemLocaleRevision by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val observer =
            NSNotificationCenter.defaultCenter.addObserverForName(
                UIApplicationWillEnterForegroundNotification,
                `object` = null,
                queue = NSOperationQueue.mainQueue,
            ) {
                systemLocaleRevision++
            }
        onDispose { NSNotificationCenter.defaultCenter.removeObserver(observer) }
    }
    val systemLanguageTags = remember(systemLocaleRevision) { LocaleList.current.map(Locale::toLanguageTag) }
    val resourceEnvironment =
        remember(selectedLanguage, systemLanguageTags, baseEnvironment) {
            val languageTag = resolveAppLanguageTag(selectedLanguage, systemLanguageTags)
            if (languageTag.isBlank()) {
                null
            } else {
                val locale = Locale(languageTag)
                ResourceEnvironment(
                    LanguageQualifier(locale.language),
                    RegionQualifier(localeRegionQualifier(languageTag)),
                    baseEnvironment.theme,
                    baseEnvironment.density,
                )
            }
        }
    val composeEnvironment =
        remember(resourceEnvironment) {
            resourceEnvironment?.let(::FixedComposeEnvironment) ?: DefaultComposeEnvironment
        }

    // Compose Resources exposes no public app-locale provider; this environment drives every generated string, plural, and image resource.
    CompositionLocalProvider(
        LocalComposeEnvironment provides composeEnvironment,
        LocalHapticFeedback provides if (settings.enableHapticFeedback) LocalHapticFeedback.current else DisabledHapticFeedback,
        content = content,
    )
}

@Composable
actual fun IosPlayerVisibilityEffect(
    expandedPlayerVisible: Boolean,
    lyricsFullscreenVisible: Boolean,
) {
    val settings = Settings.shared
    val deviceSettings =
        mapIosDeviceSettings(
            keepScreenOn = settings.keepScreenOn,
            expandedPlayerVisible = expandedPlayerVisible,
            lyricsFullscreenVisible = lyricsFullscreenVisible,
            immersivePlayer = settings.immersivePlayer,
            hideStatusBarInLyricsFullscreen = settings.lyricsHideStatusBarInFullscreen,
        )
    val application = UIApplication.sharedApplication
    val originalIdleTimerDisabled = remember { application.idleTimerDisabled }
    var appIsActive by remember { mutableStateOf(true) }

    DisposableEffect(application) {
        val notifications = NSNotificationCenter.defaultCenter
        val resignObserver =
            notifications.addObserverForName(
                UIApplicationWillResignActiveNotification,
                `object` = null,
                queue = NSOperationQueue.mainQueue,
            ) {
                appIsActive = false
            }
        val activeObserver =
            notifications.addObserverForName(
                UIApplicationDidBecomeActiveNotification,
                `object` = null,
                queue = NSOperationQueue.mainQueue,
            ) {
                appIsActive = true
            }
        onDispose {
            notifications.removeObserver(resignObserver)
            notifications.removeObserver(activeObserver)
            application.idleTimerDisabled = originalIdleTimerDisabled
            setStatusBarHidden(false)
        }
    }

    SideEffect {
        application.idleTimerDisabled = originalIdleTimerDisabled || (appIsActive && deviceSettings.keepScreenAwake)
        setStatusBarHidden(appIsActive && deviceSettings.hideStatusBar)
    }
}

@Composable
actual fun rememberIosFontActions(
    chooseTitle: String,
    chooseDescription: String,
    resetTitle: String,
    resetDescription: String,
    onImportResult: (String?) -> Unit,
): List<SettingsHostAction> {
    val controller = LocalUIViewController.current
    val settings = Settings.shared
    return listOf(
        SettingsHostAction(
            id = "iosFontChoose",
            title = chooseTitle,
            description = settings.iosCustomFontName.ifBlank { chooseDescription },
            onClick = { IosNativeFiles.pickFont(controller, onImportResult) },
        ),
        SettingsHostAction(
            id = "iosFontReset",
            title = resetTitle,
            description = resetDescription,
            enabled = settings.iosCustomFontFile.isNotBlank(),
            onClick = { IosFontManager.reset() },
        ),
    )
}

@Composable
actual fun rememberIosLogExportAction(
    title: String,
    description: String,
): SettingsHostAction {
    val controller = LocalUIViewController.current
    return SettingsHostAction(
        id = "iosExportLogs",
        title = title,
        description = description,
        onClick = {
            val applicationLog = IosApplicationLog.exportText()
            val playbackLog = PlaybackEventLog.exportText()
            val content = if (applicationLog.isBlank()) playbackLog else "$playbackLog\n\n$applicationLog"
            IosNativeFiles.shareTextFile(controller, "metrolist-diagnostics.txt", content)
        },
    )
}

actual fun applyIosAppLanguage(language: String) {
    Settings.shared.appLanguage = language
}

private class FixedComposeEnvironment(
    private val environment: ResourceEnvironment,
) : ComposeEnvironment {
    @Composable
    override fun rememberEnvironment(): ResourceEnvironment = environment
}

@OptIn(ExperimentalForeignApi::class)
private fun setStatusBarHidden(hidden: Boolean) {
    NSNotificationCenter.defaultCenter.postNotificationName(
        STATUS_BAR_VISIBILITY_NOTIFICATION,
        `object` = NSNumber(bool = hidden),
    )
}
