package com.metrolist.shared.ui

import com.metrolist.shared.auth.supportedYouTubeAuthCredential
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TokenLoginParsingTest {
    @Test
    fun selectsOneSupportedCredentialDeterministically() {
        assertEquals(
            "primary",
            supportedYouTubeAuthCredential("__Secure-3PAPISID=three; SAPISID=primary"),
        )
        assertEquals("three", supportedYouTubeAuthCredential("__Secure-3PAPISID=three"))
        assertEquals(null, supportedYouTubeAuthCredential("SID=sid; SAPISID="))
    }

    @Test
    fun parsesCookieHeaderWithoutTreatingOtherHeadersAsCookieData() {
        val parsed =
            parseToken(
                """
                Cookie: SID=sid; SAPISID=secret; __Secure-3PAPISID=secure
                X-Goog-AuthUser: 2
                X-Goog-Visitor-Id: visitor
                """.trimIndent(),
            )

        assertEquals("SID=sid; SAPISID=secret; __Secure-3PAPISID=secure", parsed.cookie)
        assertEquals("2", parsed.authUser)
        assertTrue(hasAuthCookie(parsed.cookie))
    }

    @Test
    fun parsesBrowserCookieJsonExport() {
        val parsed =
            parseToken(
                """[{"domain":".youtube.com","name":"SID","value":"sid"},{"domain":"music.youtube.com","name":"SAPISID","value":"secret"}]""",
            )

        assertEquals("SID=sid; SAPISID=secret", parsed.cookie)
        assertTrue(hasAuthCookie(parsed.cookie))
    }

    @Test
    fun parsesWrappedBrowserCookieExport() {
        val parsed =
            parseToken(
                """{"cookies":[{"domain":"youtube.com","name":"SID","value":"sid"},{"domain":".youtube.com","name":"SAPISID","value":"secret"}]}""",
            )

        assertEquals("SID=sid; SAPISID=secret", parsed.cookie)
        assertTrue(hasAuthCookie(parsed.cookie))
    }

    @Test
    fun rejectsApiSidWithoutASapisidHashCookie() {
        assertFalse(hasAuthCookie("SID=sid; APISID=not-sufficient"))
        assertFalse(hasAuthCookie("sapisid=wrong-case"))
        assertTrue(hasAuthCookie("__Secure-3PAPISID=secure"))
    }

    @Test
    fun browserExportsKeepOnlyValidYouTubeCookies() {
        val parsed =
            parseToken(
                """[{"domain":"example.com","name":"SAPISID","value":"unrelated"},{"domain":".youtube.com","name":"SAPISID","value":"valid"},{"domain":"youtube.com","name":"bad;name","value":"injected"}]""",
            )

        assertEquals("SAPISID=valid", parsed.cookie)
    }

    @Test
    fun netscapeExportsKeepOnlyYouTubeDomains() {
        val parsed =
            parseToken(
                """
                .example.com	TRUE	/	TRUE	0	SAPISID	unrelated
                .youtube.com	TRUE	/	TRUE	0	SAPISID	valid
                """.trimIndent(),
            )

        assertEquals("SAPISID=valid", parsed.cookie)
    }

    @Test
    fun parsesHttpOnlyNetscapeYouTubeCookies() {
        val parsed =
            parseToken(
                """
                #HttpOnly_.youtube.com	TRUE	/	TRUE	0	SID	sid
                #HttpOnly_.youtube.com	TRUE	/	TRUE	0	SAPISID	secret
                """.trimIndent(),
            )

        assertEquals("SID=sid; SAPISID=secret", parsed.cookie)
        assertTrue(hasAuthCookie(parsed.cookie))
    }

    @Test
    fun parsesMultipleSetCookieHeadersAndRejectsEmptyAuthCookie() {
        val parsed =
            parseToken(
                """
                Set-Cookie: SID=sid; Path=/; Secure
                Set-Cookie: SAPISID=secret; Path=/; Secure
                """.trimIndent(),
            )

        assertEquals("SID=sid; SAPISID=secret", parsed.cookie)
        assertTrue(hasAuthCookie(parsed.cookie))
        assertFalse(hasAuthCookie("SID=sid; SAPISID="))
    }
}
