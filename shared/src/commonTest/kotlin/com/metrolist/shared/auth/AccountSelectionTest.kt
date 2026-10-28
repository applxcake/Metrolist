package com.metrolist.shared.auth

import com.metrolist.innertubex.models.response.AccountsListResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AccountSelectionTest {
    @Test
    fun tokenOnlyAccountsUseTheirOwnIdentity() {
        val account = AccountsListResponse.Account("Channel", null, null, null, false, null, "page", "channel||account")
        assertEquals("channel", account.selectionDataSyncId("previous"))
        assertEquals("page", account.copy(dataSyncId = "||").selectionDataSyncId("previous"))
        assertNull(account.copy(dataSyncId = null, pageId = null).selectionDataSyncId("previous"))
        assertEquals("previous", account.copy(isSelected = true).selectionDataSyncId("previous"))
    }
}
