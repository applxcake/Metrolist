package com.metrolist.shared.auth

import com.metrolist.innertubex.models.response.AccountsListResponse
import com.metrolist.shared.ui.sanitizeDataSyncId

fun AccountsListResponse.Account.selectionDataSyncId(currentDataSyncId: String): String? =
    if (isSelected) {
        currentDataSyncId
    } else {
        dataSyncId?.let(::sanitizeDataSyncId)?.takeIf(String::isNotBlank)
            ?: pageId?.takeIf(String::isNotBlank)
    }
