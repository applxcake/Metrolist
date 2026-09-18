package com.metrolist.android

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.play.core.splitcompat.SplitCompat
import com.metrolist.android.LocalIsInPipMode
import com.metrolist.android.locale.AppLocale
import com.metrolist.android.onboarding.OnboardingDestination
import com.metrolist.android.onboarding.OnboardingScreen
import com.metrolist.android.ui.MetrolistApp
import com.metrolist.android.ui.screens.settings.DiscordLoginFlow
import com.metrolist.android.ui.theme.MetrolistTheme
import com.metrolist.android.utils.isAndroidTv

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_SEARCH = "com.metrolist.music.action.SEARCH"
        const val ACTION_LIBRARY = "com.metrolist.music.action.LIBRARY"
        const val ACTION_UPDATES = "com.metrolist.music.action.UPDATES"
        const val ACTION_LOGIN = "com.metrolist.music.action.LOGIN"
        const val ACTION_BACKUP_RESTORE = "com.metrolist.music.action.BACKUP_RESTORE"
        const val ACTION_OPEN_WIDGET_TARGET = "com.metrolist.music.action.OPEN_WIDGET_TARGET"
        const val EXTRA_WIDGET_TARGET_TYPE = "widget_target_type"
        const val EXTRA_WIDGET_TARGET_ID = "widget_target_id"
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
        SplitCompat.installActivity(this)
    }

    private val incomingIntentState = mutableStateOf<Intent?>(null)
    private val isInPipModeState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        (application as App).restoreDeviceConnectIfEnabled()
        incomingIntentState.value = intent
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            isInPipModeState.value = isInPictureInPictureMode
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val view = LocalView.current
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val hideSystemBars = isLandscape && !isInPipModeState.value
            DisposableEffect(view, hideSystemBars) {
                WindowCompat.getInsetsController(window, view).apply {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (hideSystemBars) {
                        hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        show(WindowInsetsCompat.Type.systemBars())
                    }
                }
                onDispose {}
            }

            CompositionLocalProvider(LocalIsInPipMode provides isInPipModeState.value) {
                val app = application as App
                var onboardingComplete by remember { mutableStateOf(app.onboardingManager.isComplete) }
                if (onboardingComplete) {
                    MetrolistApp(
                        incomingIntent = incomingIntentState.value,
                        onExitApp = ::finish,
                        onIncomingIntentConsumed = { consumed ->
                            if (incomingIntentState.value === consumed) {
                                incomingIntentState.value = null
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
