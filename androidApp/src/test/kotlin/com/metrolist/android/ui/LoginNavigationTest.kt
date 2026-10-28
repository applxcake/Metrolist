package com.metrolist.android.ui

import com.metrolist.android.ui.screens.LoginNavigationAction
import com.metrolist.android.ui.screens.loginNavigationAction
import org.junit.Assert.assertEquals
import org.junit.Test

class LoginNavigationTest {
    @Test
    fun unrelatedAndLookalikeSitesLeaveTheBrandedLogin() {
        for (url in listOf("https://example.org/login", "https://accounts.google.com.evil.test", "https://evilgoogle.com")) {
            assertEquals(LoginNavigationAction.OPEN_IN_BROWSER, loginNavigationAction(url, "https", false))
            assertEquals(LoginNavigationAction.OPEN_IN_BROWSER, loginNavigationAction(url, "https", true))
        }
        assertEquals(false, isTrustedLoginUrl("https://accounts.spotify.com@evil.test", "https://open.spotify.com"))
        assertEquals(false, isTrustedLoginUrl("http://accounts.spotify.com", "https://open.spotify.com"))
        assertEquals(false, isTrustedLoginUrl("https://accounts.spotify.com:444", "https://open.spotify.com"))
        assertEquals(true, isTrustedLoginUrl("https://accounts.spotify.com/login", "https://open.spotify.com"))
        assertEquals(true, isTrustedLoginUrl("https://accounts.google.com/signin", "https://open.spotify.com"))
        assertEquals(true, isTrustedLoginUrl("https://www.amazon.de/ap/signin", "https://music.amazon.de"))
        assertEquals(false, isTrustedLoginUrl("https://www.amazon.com", "https://music.amazon.de"))
    }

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
