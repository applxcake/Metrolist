package com.metrolist.shared.ui

import com.metrolist.innertubex.models.AccountInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TokenLoginFormTest {
    private val saved =
        TokenLoginCredentials(
            cookie = "SAPISID=secret",
            visitorData = "visitor",
            dataSyncId = "sync",
            authUser = "2",
            accountInfo = AccountInfo("Listener", "listener@example.invalid", "@listener", null),
        )

    @Test
    fun importReusesExistingAccountReplacementRules() {
        val imported = saved.copy(cookie = "SAPISID=other", authUser = "3")
        val form = saved.importToken(imported.toTokenText())!!
        val parsed = parseToken(form.toTokenText())
        assertEquals(imported.cookie, parsed.cookie)
        assertEquals(imported.visitorData, parsed.visitorData)
        assertEquals(imported.dataSyncId, parsed.dataSyncId)
        assertEquals(imported.authUser, parsed.authUser)
        // Existing parsing rules discard unchanged metadata when the account changes.
        assertEquals("", parsed.accountName)
    }

    @Test
    fun combinedTokenCanBeCopiedToAFreshDevice() {
        val empty = TokenLoginCredentials("", "", "", "0", AccountInfo("", null, null, null))
        assertEquals(saved, empty.importToken(saved.toTokenText()))
    }

    @Test
    fun rawCookieImportKeepsMetadataOnlyForTheSameSession() {
        assertEquals(saved, saved.importToken(saved.cookie))
        val changed = saved.importToken("SAPISID=another")!!
        assertEquals("", changed.visitorData)
        assertEquals("", changed.dataSyncId)
        assertEquals("0", changed.authUser)
        assertEquals(AccountInfo("", null, null, null), changed.accountInfo)
    }

    @Test
    fun invalidClipboardDataDoesNotProduceAReplacement() {
        assertNull(saved.importToken(""))
        assertNull(saved.importToken("not a token"))
        assertNull(saved.importToken("APISID=unsupported"))
        assertNull(saved.importToken("SAPISID="))
    }

    @Test
    fun formUsesCookieRulesAndRejectsMalformedAccountIndexes() {
        assertTrue(saved.isValid())
        assertTrue(saved.copy(cookie = "__Secure-1PAPISID=secret", authUser = "").isValid())
        assertFalse(saved.copy(cookie = "SID=secret").isValid())
        assertFalse(saved.copy(authUser = "-1").isValid())
        assertFalse(saved.copy(authUser = "2x").isValid())
    }

    @Test
    fun normalizedDraftDetectsNoOpEditsAndAllowsClearingOptionalFields() {
        assertEquals(saved, saved.copy(cookie = "  SAPISID=secret; ", visitorData = "visi\ntor").resolveAgainst(saved))
        val cleared = saved.copy(visitorData = "", dataSyncId = "", authUser = "").resolveAgainst(saved)
        assertEquals("", cleared.visitorData)
        assertEquals("", cleared.dataSyncId)
        assertEquals("0", cleared.authUser)
        assertEquals(AccountInfo("", null, null, null), cleared.accountInfo)
    }

    @Test
    fun newAccountDetailsSurviveImportAndExport() {
        val replacement = saved.copy(cookie = "SAPISID=new", accountInfo = AccountInfo("New", "new@example.invalid", "@new", null))
        assertEquals(replacement, saved.importToken(replacement.toTokenText()))
        assertEquals(replacement, replacement.resolveAgainst(saved))
    }
}
