package com.metrolist.shared.auth

import com.metrolist.innertubex.models.response.AccountsListResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AccountSelectionTest {
    @Test
    fun reselectingAnAccountRepairsMissingIdentityWithoutGuessingAnotherChannel() {
        val account = AccountsListResponse.Account("Channel", null, null, null, true, null, "page", "channel||account")
        for (missing in listOf("", " ", "||")) {
            assertEquals("channel", account.selectionDataSyncId(missing))
            assertEquals("account", account.copy(dataSyncId = "||account", pageId = null).selectionDataSyncId(missing))
            assertEquals("page", account.copy(dataSyncId = null).selectionDataSyncId(missing))
            assertNull(account.copy(dataSyncId = null, pageId = null).selectionDataSyncId(missing))
        }
        assertEquals("existing-channel", account.selectionDataSyncId("existing-channel||account"))
    }

    @Test
    fun tokenOnlyAccountsUseTheirOwnIdentity() {
        val account = AccountsListResponse.Account("Channel", null, null, null, false, null, "page", "channel||account")
        assertEquals("channel", account.selectionDataSyncId("previous"))
        assertEquals("page", account.copy(dataSyncId = "||").selectionDataSyncId("previous"))
        assertNull(account.copy(dataSyncId = null, pageId = null).selectionDataSyncId("previous"))
        assertEquals("previous", account.copy(isSelected = true).selectionDataSyncId("previous"))
    }
}
