package com.metrolist.shared.auth

import com.metrolist.innertubex.models.response.AccountsListResponse
import com.metrolist.shared.ui.sanitizeDataSyncId

fun AccountsListResponse.Account.selectionDataSyncId(currentDataSyncId: String): String? =
    currentDataSyncId
        .takeIf { isSelected }
        ?.let(::sanitizeDataSyncId)
        ?.takeIf(String::isNotBlank)
        ?: dataSyncId?.let(::sanitizeDataSyncId)?.takeIf(String::isNotBlank)
        ?: pageId?.takeIf(String::isNotBlank)
