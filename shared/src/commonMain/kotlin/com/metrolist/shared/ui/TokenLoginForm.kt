package com.metrolist.shared.ui

internal fun TokenLoginCredentials.hasValidAuthUser(): Boolean = authUser.all { it in '0'..'9' }

internal fun TokenLoginCredentials.isValid(): Boolean = hasAuthCookie(sanitizeCookie(cookie)) && hasValidAuthUser()

internal fun TokenLoginCredentials.toTokenText(): String =
    buildTokenText(
        cookie,
        visitorData,
        dataSyncId,
        authUser,
        accountInfo.name,
        accountInfo.email.orEmpty(),
        accountInfo.channelHandle.orEmpty(),
    )

internal fun TokenLoginCredentials.resolveAgainst(saved: TokenLoginCredentials): TokenLoginCredentials =
    ParsedToken(
        cookie = cookie,
        visitorData = visitorData,
        dataSyncId = dataSyncId,
        authUser = authUser,
        isStructured = true,
        accountName = accountInfo.name,
        accountEmail = accountInfo.email,
        accountChannelHandle = accountInfo.channelHandle,
    ).resolveAgainst(saved)

internal fun TokenLoginCredentials.importToken(text: String): TokenLoginCredentials? {
    val parsed = parseToken(text)
    if (!hasAuthCookie(parsed.cookie)) return null
    return parsed.resolveAgainst(this)
}

private fun ParsedToken.resolveAgainst(saved: TokenLoginCredentials): TokenLoginCredentials =
    resolveCredentials(
        existingCookie = saved.cookie,
        existingVisitorData = saved.visitorData,
        existingDataSyncId = saved.dataSyncId,
        existingAuthUser = saved.authUser,
        existingAccountInfo = saved.accountInfo,
    )
