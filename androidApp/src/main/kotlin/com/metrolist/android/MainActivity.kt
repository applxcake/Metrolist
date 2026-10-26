package com.metrolist.android

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import com.metrolist.android.locale.AppLocale
import com.metrolist.android.onboarding.OnboardingDestination
import com.metrolist.android.onboarding.OnboardingScreen
import com.metrolist.android.ui.MetrolistApp
import com.metrolist.android.ui.screens.settings.DiscordLoginFlow
import com.metrolist.android.ui.theme.MetrolistTheme
import com.metrolist.android.utils.isAndroidTv
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.defaultOpenTabRoot
import com.metrolist.shared.ui.LocalIsInPipMode
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.theme.appearanceDensity
import kotlinx.coroutines.launch
import java.util.UUID

internal class NavigationRestorationViewModel : ViewModel() {
    val saveKey: String = UUID.randomUUID().toString()
    private var contentStarted = false

    fun shouldResetLibraryFilter(defaultOpenTab: String): Boolean {
        val freshStart = !contentStarted
        contentStarted = true
        return freshStart && defaultOpenTabRoot(defaultOpenTab) == "LIBRARY"
    }
}

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_SEARCH = "com.metrolist.music.action.SEARCH"
        const val ACTION_DOWNLOADS = "com.metrolist.music.action.DOWNLOADS"
        const val ACTION_LISTEN_TOGETHER = "com.metrolist.music.action.LISTEN_TOGETHER"
        const val ACTION_LIBRARY = "com.metrolist.music.action.LIBRARY"
        const val ACTION_UPDATES = "com.metrolist.music.action.UPDATES"
        const val ACTION_LOGIN = "com.metrolist.music.action.LOGIN"
        const val ACTION_BACKUP_RESTORE = "com.metrolist.music.action.BACKUP_RESTORE"
        const val ACTION_RECOGNITION = "com.metrolist.music.action.RECOGNITION"
        const val ACTION_OPEN_WIDGET_TARGET = "com.metrolist.music.action.OPEN_WIDGET_TARGET"
        const val EXTRA_WIDGET_TARGET_TYPE = "widget_target_type"
        const val EXTRA_WIDGET_TARGET_ID = "widget_target_id"
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    private val incomingIntentState = mutableStateOf<Intent?>(null)
    private val isInPipModeState = mutableStateOf(false)
    private val navigationRestoration: NavigationRestorationViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val app = application as App
        val waitingForRestore = app.restoringBackup
        installSplashScreen().setKeepOnScreenCondition { !app.startup.isReady }
        super.onCreate(savedInstanceState)
        incomingIntentState.value = intent
        isInPipModeState.value = isInPictureInPictureMode
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        lifecycleScope.launch {
            app.startup.await()
            if (waitingForRestore) {
                // Reattach with the restored app locale before creating content.
                recreate()
                return@launch
            }
            app.restoreDeviceConnectIfEnabled()
            showContent()
        }
    }

    private fun showContent() {
        if (navigationRestoration.shouldResetLibraryFilter(Settings.shared.defaultOpenTab)) {
            Settings.shared.libraryFilter = LibraryFilterType.DEFAULT
        }
        setContent {
            val systemDensity = LocalDensity.current
            val windowSize = LocalWindowInfo.current.containerDpSize
            val density =
                appearanceDensity(
                    systemDensity = systemDensity,
                    smallestDimensionDp = minOf(windowSize.width, windowSize.height).value,
                    enableLandscapeScaling = Settings.shared.enableLandscapeScaling,
                    userDensityScale = Settings.shared.densityScaleFactor,
                )
            CompositionLocalProvider(
                LocalIsInPipMode provides isInPipModeState.value,
                LocalDensity provides density,
            ) {
                val app = application as App
                var onboardingComplete by remember { mutableStateOf(app.onboardingManager.isComplete) }
                if (onboardingComplete) {
                    MetrolistApp(
                        navigationSaveKey = navigationRestoration.saveKey,
                        incomingIntent = incomingIntentState.value,
                        onExitApp = ::finish,
                        onIncomingIntentConsumed = { consumed ->
                            if (incomingIntentState.value === consumed) {
                                incomingIntentState.value = null
                                if (consumed.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
                                    setIntent(Intent(this, MainActivity::class.java))
                                }
                            }
                        },
                    )
                } else {
                    val tvDevice = remember { isAndroidTv() }
                    CompositionLocalProvider(LocalIsTv provides tvDevice) {
                        MetrolistTheme {
                            OnboardingScreen(
                                migration = app.legacyInstallMigration,
                                hasLegacyInstallationOverride = app.hadLegacyInstallationAtStartup,
                                onComplete = { sendCrashReports, destination ->
                                    app.completeOnboarding(sendCrashReports)
                                    incomingIntentState.value =
                                        when (destination) {
                                            OnboardingDestination.HOME -> incomingIntentState.value
                                            OnboardingDestination.LOGIN -> Intent(ACTION_LOGIN)
                                            OnboardingDestination.BACKUP_RESTORE -> Intent(ACTION_BACKUP_RESTORE)
                                        }
                                    onboardingComplete = true
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingIntentState.value = intent
        if (DiscordLoginFlow.isActive && intent.data?.scheme == "metrolist-auth" && intent.data?.host == "discord") {
            DiscordLoginFlow.callbackIntent.value = intent
        }
    }
}
