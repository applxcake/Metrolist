package com.metrolist.android

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.metrolist.android.ui.MetrolistApp
import com.metrolist.shared.settings.Settings

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val highRefreshRate = Settings.shared.enableHighRefreshRate
            SideEffect {
                val preferredRefreshRate =
                    if (highRefreshRate && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        window.decorView.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
                    } else {
                        0f
                    }

                window.attributes = window.attributes.apply {
                    this.preferredRefreshRate = preferredRefreshRate
                }
            }
            MetrolistApp()
        }
    }
}
