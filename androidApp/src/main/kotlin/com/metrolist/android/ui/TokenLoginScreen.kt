package com.metrolist.android.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.auth.AuthManager
import com.metrolist.music.R
import com.metrolist.music.ui.component.ExpressiveSwitch
import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.api.innertube.utils.parseCookieString
import com.metrolist.shared.state.GlobalInnerTube
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val COOKIE_REGEX =
    Regex("""\*\*\*INNERTUBE COOKIE\*\*\*\s*=?\s*(.*?)(?=\n\*\*\*|$)""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
private val VISITOR_DATA_REGEX =
    Regex("""\*\*\*VISITOR DATA\*\*\*\s*=?\s*(.*?)(?=\n\*\*\*|$)""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
private val DATASYNC_ID_REGEX =
    Regex("""\*\*\*DATASYNC ID\*\*\*\s*=?\s*(.*?)(?=\n\*\*\*|$)""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

private fun sanitizeCookie(cookie: String): String {
    val withoutPrefix =
        cookie
            .trim()
            .removePrefix("Cookie:")
            .removePrefix("cookie:")
            .trim()
    return withoutPrefix.removeSuffix(";").trim()
}

private fun sanitizeDataSyncId(dataSyncId: String): String =
    dataSyncId
        .trim()
        .substringBefore("||")
        .ifBlank {
            dataSyncId.trim().substringAfter("||", "").trim()
        }

private fun sanitizeVisitorData(visitorData: String): String = visitorData.trim().removePrefix("=").trim()

private fun hasAuthCookie(cookie: String): Boolean {
    val cookieMap = parseCookieString(cookie)
    return cookieMap.containsKey("SAPISID") ||
        cookieMap.containsKey("APISID") ||
        cookieMap.containsKey("__Secure-3PAPISID") ||
        cookieMap.containsKey("__Secure-1PAPISID")
}

private fun parseToken(token: String): Triple<String, String, String> {
    val cookie =
        COOKIE_REGEX
            .find(token)
            ?.groupValues
            ?.get(1)
            ?.let(::sanitizeCookie) ?: ""
    val visitorData =
        VISITOR_DATA_REGEX
            .find(token)
            ?.groupValues
            ?.get(1)
            ?.let(::sanitizeVisitorData) ?: ""
    val dataSyncId =
        DATASYNC_ID_REGEX
            .find(token)
            ?.groupValues
            ?.get(1)
            ?.let(::sanitizeDataSyncId) ?: ""
    return Triple(cookie, visitorData, dataSyncId)
}

private fun buildTokenText(
    cookie: String,
    visitorData: String,
    dataSyncId: String,
    accountName: String = "",
    accountEmail: String = "",
    accountChannelHandle: String = "",
): String =
    buildList {
        val sanitizedCookie = sanitizeCookie(cookie)
        val sanitizedVisitorData = sanitizeVisitorData(visitorData)
        val sanitizedDataSyncId = sanitizeDataSyncId(dataSyncId)

        if (sanitizedCookie.isNotBlank()) {
            add("***INNERTUBE COOKIE*** =$sanitizedCookie")
        }
        if (sanitizedVisitorData.isNotBlank()) {
            add("***VISITOR DATA*** =$sanitizedVisitorData")
        }
        if (sanitizedDataSyncId.isNotBlank()) {
            add("***DATASYNC ID*** =$sanitizedDataSyncId")
        }
        add("***ACCOUNT NAME*** =$accountName")
        add("***ACCOUNT EMAIL*** =$accountEmail")
        add("***ACCOUNT CHANNEL HANDLE*** =$accountChannelHandle")
    }.joinToString("\n")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenLoginScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager(context) }
    val coroutineScope = rememberCoroutineScope()

    val parsedMissingAuthCookieError = stringResource(R.string.token_login_error_parsed_missing_auth)
    val emptyCookieError = stringResource(R.string.token_login_error_empty_cookie)
    val missingAuthCookieError = stringResource(R.string.token_login_error_missing_auth_cookie)
    val tokenLoginErrorFailed = stringResource(R.string.token_login_error_failed)

    var rawToken by remember { mutableStateOf("") }
    var cookie by remember { mutableStateOf("") }
    var visitorData by remember { mutableStateOf("") }
    var dataSyncId by remember { mutableStateOf("") }
    var hasStoredToken by remember { mutableStateOf(false) }
    var showToken by remember { mutableStateOf(false) }
    var showSensitiveWarning by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val savedCookie = authManager.innerTubeCookie
        var savedVisitorData = authManager.visitorData
        val savedDataSyncId = authManager.dataSyncId

        // Ensure visitor data exists - generate if missing
        if (savedVisitorData.isBlank()) {
            try {
                val freshVisitorData = GlobalInnerTube.instance.fetchFreshVisitorData()
                if (!freshVisitorData.isNullOrBlank()) {
                    savedVisitorData = freshVisitorData
                }
            } catch (_: Exception) {
                // Ignore fetch errors
            }
        }

        cookie = savedCookie
        visitorData = savedVisitorData
        dataSyncId = savedDataSyncId
        rawToken =
            buildTokenText(
                savedCookie,
                savedVisitorData,
                savedDataSyncId,
                accountName = authManager.accountName,
                accountEmail = authManager.accountEmail,
                accountChannelHandle = authManager.accountChannelHandle,
            )
        hasStoredToken = savedCookie.isNotBlank()
        showToken = true
        showSensitiveWarning = savedCookie.isNotBlank()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.token_login_title),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 32.sp,
                    )
                },
                navigationIcon = {
                    FilledTonalIconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
                        navigationIconContentColor = Color.Unspecified,
                        titleContentColor = Color.Unspecified,
                        actionIconContentColor = Color.Unspecified,
                    ),
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (showSensitiveWarning) {
                ElevatedCard(
                    colors =
                        CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = stringResource(R.string.token_login_sensitive_warning_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.token_login_sensitive_warning),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = { showSensitiveWarning = false },
                            ) {
                                Text(
                                    stringResource(R.string.dismiss),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.token_adv_login_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.token_login_do_not_share),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.token_login_show_token),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        ExpressiveSwitch(
                            checked = showToken,
                            onCheckedChange = { showToken = it },
                        )
                    }
                }

                if (showToken) {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        OutlinedTextField(
                            value = rawToken,
                            onValueChange = { newValue ->
                                rawToken = newValue
                                errorMessage = null
                                val (parsedCookie, parsedVisitorData, parsedDataSyncId) = parseToken(newValue)
                                cookie = parsedCookie
                                visitorData = parsedVisitorData
                                dataSyncId = parsedDataSyncId

                                if (parsedCookie.isNotEmpty() && !hasAuthCookie(parsedCookie)) {
                                    errorMessage = parsedMissingAuthCookieError
                                }
                            },
                            label = { Text(stringResource(R.string.token_login_token_label)) },
                            placeholder = { Text(stringResource(R.string.token_login_token_placeholder)) },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                            minLines = 8,
                            maxLines = 12,
                            shape = RoundedCornerShape(5.dp),
                        )
                    }

                    errorMessage?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    val topRadius = 8.dp
                    val bottomRadius = 24.dp
                    Button(
                        onClick = {
                            val normalizedCookie = sanitizeCookie(cookie)
                            if (normalizedCookie.isBlank()) {
                                errorMessage = emptyCookieError
                                return@Button
                            }

                            if (!hasAuthCookie(normalizedCookie)) {
                                errorMessage = missingAuthCookieError
                                return@Button
                            }

                            coroutineScope.launch {
                                try {
                                    authManager.saveCredentials(
                                        cookie = normalizedCookie,
                                        visitorData = sanitizeVisitorData(visitorData),
                                        dataSyncId = sanitizeDataSyncId(dataSyncId),
                                        accountInfo = AccountInfo("Loading...", null, null, null),
                                    )

                                    authManager.fetchAndSaveAccountInfo()

                                    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                                    intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                    context.startActivity(intent)
                                    Runtime.getRuntime().exit(0)
                                } catch (e: Exception) {
                                    errorMessage =
                                        tokenLoginErrorFailed.format(
                                            e.message ?: e.javaClass.simpleName,
                                        )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape =
                            RoundedCornerShape(
                                topStart = topRadius,
                                topEnd = topRadius,
                                bottomStart = bottomRadius,
                                bottomEnd = bottomRadius,
                            ),
                    ) {
                        Text(
                            text = stringResource(R.string.save_changes),
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
        }
    }
}
