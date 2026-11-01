@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.auth.AuthState
import com.metrolist.innertubex.models.AccountInfo
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account_sign_in
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.generated.resources.login_failed_with_error
import com.metrolist.shared.generated.resources.save_changes
import com.metrolist.shared.generated.resources.token_adv_login_description
import com.metrolist.shared.generated.resources.token_login_error_empty_cookie
import com.metrolist.shared.generated.resources.token_login_error_missing_auth_cookie
import com.metrolist.shared.generated.resources.token_login_error_parsed_missing_auth
import com.metrolist.shared.generated.resources.token_login_hide_token
import com.metrolist.shared.generated.resources.token_login_sensitive_warning_generic
import com.metrolist.shared.generated.resources.token_login_sensitive_warning_title
import com.metrolist.shared.generated.resources.token_login_show_token
import com.metrolist.shared.generated.resources.token_login_title
import com.metrolist.shared.generated.resources.token_login_token_label
import com.metrolist.shared.generated.resources.token_login_token_placeholder
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.ui.TokenLoginBody
import com.metrolist.shared.ui.TokenLoginText
import com.metrolist.shared.ui.buildTokenText
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.hasAuthCookie
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.parseToken
import com.metrolist.shared.ui.resolveCredentials
import com.metrolist.shared.ui.sanitizeCookie
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun TokenLoginDialog(
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()

    var rawToken by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var hasSavedToken by remember { mutableStateOf(Settings.shared.innerTubeCookie.isNotBlank()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val savedCookie = Settings.shared.innerTubeCookie
        var savedVisitorData = Settings.shared.visitorData
        val savedDataSyncId = Settings.shared.dataSyncId
        val savedAuthUser = Settings.shared.innerTubeAuthUser

        if (savedVisitorData.isBlank()) {
            try {
                val freshVisitorData = GlobalInnerTube.instance.fetchFreshVisitorData()
                if (!freshVisitorData.isNullOrBlank()) {
                    savedVisitorData = freshVisitorData
                }
            } catch (_: Exception) {
            }
        }

        hasSavedToken = savedCookie.isNotBlank()
        rawToken =
            buildTokenText(
                savedCookie,
                savedVisitorData,
                savedDataSyncId,
                savedAuthUser,
                accountName = Settings.shared.accountName,
                accountEmail = Settings.shared.accountEmail,
                accountChannelHandle = Settings.shared.accountChannelHandle,
            )
        showToken = false
    }

    val tokenLoginText = desktopTokenLoginText()
    val strSaveChanges = stringResource(Res.string.save_changes)
    val strSignIn = stringResource(Res.string.account_sign_in)

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = { Icon(MetrolistIcons.Outlined.Token, contentDescription = null) },
        title = {
            Text(
                text = tokenLoginText.title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScrollWithDrag(rememberScrollState())
                        .padding(top = 8.dp),
            ) {
                TokenLoginBody(
                    text = tokenLoginText,
                    rawToken = rawToken,
                    onRawTokenChange = { newValue ->
                        rawToken = newValue
                        errorMessage = null
                        val parsedCookie = parseToken(newValue).cookie

                        if (parsedCookie.isNotEmpty() && !hasAuthCookie(parsedCookie)) {
                            errorMessage = tokenLoginText.parsedCookieMissingAuthError
                        }
                    },
                    showToken = showToken,
                    onShowTokenChange = { showToken = it },
                    errorMessage = errorMessage,
                    primaryAction = if (hasSavedToken) strSaveChanges else strSignIn,
                    isSaving = isSaving,
                    onSave = {
                        val parsedToken = parseToken(rawToken)
                        val normalizedCookie = sanitizeCookie(parsedToken.cookie)
                        if (normalizedCookie.isBlank()) {
                            errorMessage = tokenLoginText.emptyCookieError
                            return@TokenLoginBody
                        }

                        if (!hasAuthCookie(normalizedCookie)) {
                            errorMessage = tokenLoginText.missingAuthCookieError
                            return@TokenLoginBody
                        }

                        isSaving = true
                        coroutineScope.launch {
                            try {
                                val credentials =
                                    parsedToken.resolveCredentials(
                                        existingCookie = Settings.shared.innerTubeCookie,
                                        existingVisitorData = Settings.shared.visitorData,
                                        existingDataSyncId = Settings.shared.dataSyncId,
                                        existingAuthUser = Settings.shared.innerTubeAuthUser,
                                        existingAccountInfo =
                                            AccountInfo(
                                                Settings.shared.accountName,
                                                Settings.shared.accountEmail,
                                                Settings.shared.accountChannelHandle,
                                                Settings.shared.accountThumbnail,
                                            ),
                                    )
                                AuthState.updateAuth(
                                    cookie = credentials.cookie,
                                    visitorData = credentials.visitorData,
                                    dataSyncId = credentials.dataSyncId,
                                    authUser = credentials.authUser,
                                    accountInfo = credentials.accountInfo,
                                )
                                onSaved()
                            } catch (_: Exception) {
                                errorMessage = tokenLoginText.loginFailed
                                isSaving = false
                            }
                        }
                    },
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = { if (!isSaving) onDismiss() },
                enabled = !isSaving,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}

@Composable
private fun desktopTokenLoginText(): TokenLoginText =
    TokenLoginText(
        title = stringResource(Res.string.token_login_title),
        back = stringResource(Res.string.back),
        parsedCookieMissingAuthError = stringResource(Res.string.token_login_error_parsed_missing_auth),
        emptyCookieError = stringResource(Res.string.token_login_error_empty_cookie),
        missingAuthCookieError = stringResource(Res.string.token_login_error_missing_auth_cookie),
        loginFailed = stringResource(Res.string.login_failed_with_error, stringResource(Res.string.error)),
        sensitiveWarningTitle = stringResource(Res.string.token_login_sensitive_warning_title),
        sensitiveWarning = stringResource(Res.string.token_login_sensitive_warning_generic),
        description = stringResource(Res.string.token_adv_login_description),
        showToken = stringResource(Res.string.token_login_show_token),
        hideToken = stringResource(Res.string.token_login_hide_token),
        tokenLabel = stringResource(Res.string.token_login_token_label),
        tokenPlaceholder = stringResource(Res.string.token_login_token_placeholder),
        signIn = stringResource(Res.string.account_sign_in),
        saveChanges = stringResource(Res.string.save_changes),
    )
