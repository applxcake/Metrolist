package com.metrolist.shared.api

import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.api.innertube.models.response.AccountMenuResponse
import com.metrolist.shared.api.innertube.models.response.AccountsListResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private val accountResponseJson = Json { ignoreUnknownKeys = true }

internal fun parseAccountsListResponse(rawBody: String): List<AccountsListResponse.Account> {
    val root = accountResponseJson.parseToJsonElement(rawBody).jsonObject
    val typed =
        runCatching {
            accountResponseJson.decodeFromJsonElement<AccountsListResponse>(root).extractAccounts()
        }.getOrDefault(emptyList())
    return (typed + root.parseAccountsListFallback()).distinctBy { account ->
        account.pageId ?: account.dataSyncId ?: account.signinUrl ?: account.channelHandle ?: account.name
    }
}

internal fun parseAccountInfoResponse(rawBody: String): AccountInfo? {
    val root = accountResponseJson.parseToJsonElement(rawBody).jsonObject
    val typed =
        runCatching {
            accountResponseJson
                .decodeFromJsonElement<AccountMenuResponse>(root)
                .actions
                .firstOrNull()
                ?.openPopupAction
                ?.popup
                ?.multiPageMenuRenderer
                ?.header
                ?.activeAccountHeaderRenderer
                ?.toAccountInfo()
        }.getOrNull()
    return typed ?: root.parseAccountInfoFallback()
}

internal fun JsonObject.parseAccountInfoFallback(): AccountInfo? {
    val header = findObject("activeAccountHeaderRenderer") ?: return null
    val name = header.textFromRuns("accountName") ?: return null
    return AccountInfo(
        name = name,
        email = header.textFromRuns("email"),
        channelHandle = header.textFromRuns("channelHandle"),
        thumbnailUrl = header.thumbnailUrl(),
    )
}

private fun JsonElement.findObject(key: String): JsonObject? =
    when (this) {
        is JsonObject -> {
            (this[key] as? JsonObject) ?: values.firstNotNullOfOrNull { it.findObject(key) }
        }

        is JsonArray -> {
            firstNotNullOfOrNull { it.findObject(key) }
        }

        else -> {
            null
        }
    }

internal fun JsonObject.parseAccountsListFallback(): List<AccountsListResponse.Account> {
    val accounts = mutableListOf<AccountsListResponse.Account>()
    collectAccountItems(this, accounts)
    return accounts
}

private fun collectAccountItems(
    element: JsonElement,
    accounts: MutableList<AccountsListResponse.Account>,
) {
    when (element) {
        is JsonObject -> {
            val renderer = element["accountItem"]?.jsonObject ?: element["accountItemRenderer"]?.jsonObject
            renderer?.toAccount()?.let(accounts::add)
            element.values.forEach { collectAccountItems(it, accounts) }
        }

        is JsonArray -> {
            element.forEach { collectAccountItems(it, accounts) }
        }

        else -> {}
    }
}

private fun JsonObject.toAccount(): AccountsListResponse.Account? {
    val name = textFromRuns("accountName") ?: return null
    val endpoint = findSelectActiveIdentityEndpoint(this)
    return AccountsListResponse.Account(
        name = name,
        byline = textFromRuns("accountByline"),
        channelHandle = textFromRuns("channelHandle"),
        thumbnailUrl = thumbnailUrl(),
        isSelected = this["isSelected"]?.jsonPrimitive?.contentOrNull?.toBoolean() ?: false,
        signinUrl = endpoint?.tokenValue("accountSigninToken", "signinUrl"),
        pageId = endpoint?.tokenValue("pageIdToken", "pageId"),
        dataSyncId = endpoint?.tokenValue("datasyncIdToken", "datasyncIdToken"),
    )
}

private fun JsonObject.textFromRuns(key: String): String? =
    this[key]
        ?.jsonObject
        ?.get("runs")
        ?.jsonArray
        ?.firstOrNull()
        ?.jsonObject
        ?.get("text")
        ?.jsonPrimitive
        ?.contentOrNull
        ?: this[key]
            ?.jsonObject
            ?.get("simpleText")
            ?.jsonPrimitive
            ?.contentOrNull

private fun JsonObject.thumbnailUrl(): String? =
    this["accountPhoto"]
        ?.jsonObject
        ?.get("thumbnails")
        ?.jsonArray
        ?.lastOrNull()
        ?.jsonObject
        ?.get("url")
        ?.jsonPrimitive
        ?.contentOrNull

private fun JsonObject.tokenValue(
    tokenKey: String,
    valueKey: String,
): String? =
    this["supportedTokens"]
        ?.jsonArray
        ?.firstNotNullOfOrNull { token ->
            token.jsonObject[tokenKey]
                ?.jsonObject
                ?.get(valueKey)
                ?.jsonPrimitive
                ?.contentOrNull
        }

private fun findSelectActiveIdentityEndpoint(element: JsonElement): JsonObject? =
    when (element) {
        is JsonObject -> {
            element["selectActiveIdentityEndpoint"]?.jsonObject
                ?: element["serviceEndpoint"]?.jsonObject?.get("selectActiveIdentityEndpoint")?.jsonObject
                ?: element.values.firstNotNullOfOrNull(::findSelectActiveIdentityEndpoint)
        }

        is JsonArray -> {
            element.firstNotNullOfOrNull(::findSelectActiveIdentityEndpoint)
        }

        else -> {
            null
        }
    }
