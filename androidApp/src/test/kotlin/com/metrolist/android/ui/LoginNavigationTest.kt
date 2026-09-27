package com.metrolist.android.ui

import com.metrolist.android.ui.screens.LoginNavigationAction
import com.metrolist.android.ui.screens.loginNavigationAction
import org.junit.Assert.assertEquals
import org.junit.Test

class LoginNavigationTest {
    @Test
    fun mainWebViewKeepsWebUrlsAndBlocksExternalSchemes() {
        assertEquals(
            LoginNavigationAction.LOAD_IN_CURRENT_WEBVIEW,
            loginNavigationAction("https://accounts.google.com/signin", "https", isPopup = false),
        )
        assertEquals(
            LoginNavigationAction.BLOCK,
            loginNavigationAction("intent://accounts.google.com", "intent", isPopup = false),
        )
    }

    @Test
    fun popupWaitsOnBlankThenHandsWebRedirectToMainView() {
        assertEquals(
            LoginNavigationAction.LOAD_IN_CURRENT_WEBVIEW,
            loginNavigationAction("about:blank", "about", isPopup = true),
        )
        assertEquals(
            LoginNavigationAction.LOAD_IN_MAIN_WEBVIEW,
            loginNavigationAction("https://accounts.google.com/signin", "https", isPopup = true),
        )
        assertEquals(
            LoginNavigationAction.BLOCK,
            loginNavigationAction("mailto:support@example.com", "mailto", isPopup = true),
        )
    }
}
