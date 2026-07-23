package com.metrolist.android

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.metrolist.android.ui.MetrolistApp
import com.metrolist.android.ui.screens.settings.DiscordLoginFlow
import com.metrolist.shared.settings.Settings

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_SEARCH = "com.metrolist.music.action.SEARCH"
        const val ACTION_LIBRARY = "com.metrolist.music.action.LIBRARY"
        const val ACTION_UPDATES = "com.metrolist.music.action.UPDATES"
        const val ACTION_OPEN_WIDGET_TARGET = "com.metrolist.music.action.OPEN_WIDGET_TARGET"
        const val EXTRA_WIDGET_TARGET_TYPE = "widget_target_type"
        const val EXTRA_WIDGET_TARGET_ID = "widget_target_id"
    }

    private val incomingIntentState = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        incomingIntentState.value = intent
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val highRefreshRate = Settings.shared.enableHighRefreshRate
            SideEffect {
                val preferredRefreshRate =
                    if (highRefreshRate) {
                        window.decorView.display
                            ?.supportedModes
                            ?.maxOfOrNull { it.refreshRate } ?: 0f
                    } else {
                        0f
                    }

                window.attributes =
                    window.attributes.apply {
                        this.preferredRefreshRate = preferredRefreshRate
                    }
            }
            MetrolistApp(
                incomingIntent = incomingIntentState.value,
                onExitApp = ::finish,
                onIncomingIntentConsumed = { consumed ->
                    if (incomingIntentState.value === consumed) {
                        incomingIntentState.value = null
                    }
                },
            )
        }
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
