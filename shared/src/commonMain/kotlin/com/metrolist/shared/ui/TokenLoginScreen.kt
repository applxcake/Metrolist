package com.metrolist.shared.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.auth.hasSupportedYouTubeAuthCookie
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.BlockScreenshots
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Duration.Companion.milliseconds

val COOKIE_REGEX =
    Regex("""\*\*\*INNERTUBE COOKIE\*\*\*\s*=?\s*(.*?)(?=\n\*\*\*|$)""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
val VISITOR_DATA_REGEX =
    Regex("""\*\*\*VISITOR DATA\*\*\*\s*=?\s*(.*?)(?=\n\*\*\*|$)""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
val DATASYNC_ID_REGEX =
    Regex("""\*\*\*DATASYNC ID\*\*\*\s*=?\s*(.*?)(?=\n\*\*\*|$)""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
val AUTH_USER_REGEX =
    Regex(
        """(?:\*\*\*AUTH USER\*\*\*|x-goog-authuser|X-Goog-AuthUser|SESSION_INDEX)["']?\s*[:=]?\s*["']?([0-9]+)""",
        setOf(RegexOption.IGNORE_CASE),
    )

data class ParsedToken(
    val cookie: String,
    val visitorData: String,
    val dataSyncId: String,
    val authUser: String,
)

data class TokenLoginText(
    val title: String,
    val back: String,
    val parsedCookieMissingAuthError: String,
    val emptyCookieError: String,
    val missingAuthCookieError: String,
    val loginFailed: (String) -> String,
    val sensitiveWarningTitle: String,
    val sensitiveWarning: String,
    val description: String,
    val showToken: String,
    val hideToken: String,
    val tokenLabel: String,
    val tokenPlaceholder: String,
    val signIn: String,
    val saveChanges: String,
)

fun sanitizeCookie(cookie: String): String = normalizeCookieInput(cookie).removeSuffix(";").trim()

fun normalizeCookieInput(input: String): String {
    val value = input.trim()
    if (value.isEmpty()) return ""

    val jsonCookies =
        runCatching {
            val root = Json.parseToJsonElement(value)
            val cookies =
                when (root) {
                    is JsonArray -> root
                    is JsonObject -> root["cookies"] as? JsonArray ?: return@runCatching emptyList()
                    else -> return@runCatching emptyList()
                }
            cookies
                .mapNotNull { element ->
                    val cookie = element.jsonObject
                    val domain = cookie["domain"]?.jsonPrimitive?.contentOrNull
                    if (!isYouTubeCookieDomain(domain)) return@mapNotNull null
                    val name =
                        cookie["name"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?.trim()
                            .orEmpty()
                    val cookieValue = cookie["value"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    cookieEntry(name, cookieValue)
                }
        }.getOrNull()
    if (jsonCookies != null) return jsonCookies.joinToString("; ")

    val headerCookies = mutableListOf<String>()
    val netscapeCookies = mutableListOf<String>()
    value.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        when {
            line.startsWith("Cookie:", ignoreCase = true) -> {
                line
                    .substringAfter(':')
                    .trim()
                    .takeIf(String::isNotBlank)
                    ?.let(headerCookies::add)
            }

            line.startsWith("Set-Cookie:", ignoreCase = true) -> {
                line
                    .substringAfter(':')
                    .substringBefore(';')
                    .trim()
                    .takeIf(String::isNotBlank)
                    ?.let(headerCookies::add)
            }

            line.count { it == '\t' } >= 6 -> {
                val fields = line.split('\t')
                val domain = fields.firstOrNull()?.removePrefix("#HttpOnly_")
                if (!isYouTubeCookieDomain(domain)) return@forEach
                val name = fields.getOrNull(fields.lastIndex - 1)?.trim().orEmpty()
                val cookieValue = fields.lastOrNull()?.trim().orEmpty()
                cookieEntry(name, cookieValue)?.let(netscapeCookies::add)
            }
        }
    }
    if (headerCookies.isNotEmpty()) return headerCookies.joinToString("; ")
    if (netscapeCookies.isNotEmpty()) return netscapeCookies.joinToString("; ")

    return value
        .removePrefix("Cookie:")
        .removePrefix("cookie:")
        .trim()
}

private val cookieNamePattern = Regex("[!#$%&'*+.^_`|~0-9A-Za-z-]+")

private fun cookieEntry(
    name: String?,
    value: String?,
): String? {
    if (name.isNullOrBlank() || !cookieNamePattern.matches(name) || value == null) return null
    if (value.any { it <= '\u001F' || it == '\u007F' || it == ';' }) return null
    return "$name=$value"
}

private fun isYouTubeCookieDomain(domain: String?): Boolean {
    val normalized = domain?.trim()?.removePrefix(".")?.lowercase() ?: return false
    return normalized == "youtube.com" || normalized.endsWith(".youtube.com")
}

fun sanitizeDataSyncId(dataSyncId: String): String =
    dataSyncId
        .trim()
        .substringBefore("||")
        .ifBlank {
            dataSyncId.trim().substringAfter("||", "").trim()
        }

fun sanitizeVisitorData(visitorData: String): String = visitorData.trim().removePrefix("=").trim()

fun sanitizeAuthUser(authUser: String): String = authUser.filter { it.isDigit() }.ifBlank { "0" }

fun hasAuthCookie(cookie: String): Boolean = hasSupportedYouTubeAuthCookie(cookie)

fun parseToken(token: String): ParsedToken {
    val cookie =
        COOKIE_REGEX
            .find(token)
            ?.groupValues
            ?.get(1)
            ?.let(::sanitizeCookie)
            ?: if (!token.contains("***")) sanitizeCookie(token) else ""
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
    val authUser =
        AUTH_USER_REGEX
            .find(token)
            ?.groupValues
            ?.get(1)
            ?.let(::sanitizeAuthUser) ?: "0"
    return ParsedToken(cookie, visitorData, dataSyncId, authUser)
}

fun buildTokenText(
    cookie: String,
    visitorData: String,
    dataSyncId: String,
    authUser: String = "0",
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
        val sanitizedAuthUser = sanitizeAuthUser(authUser)
        if (sanitizedAuthUser != "0") {
            add("***AUTH USER*** =$sanitizedAuthUser")
        }
        add("***ACCOUNT NAME*** =$accountName")
        add("***ACCOUNT EMAIL*** =$accountEmail")
        add("***ACCOUNT CHANNEL HANDLE*** =$accountChannelHandle")
    }.joinToString("\n")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenLoginScreen(
    text: TokenLoginText,
    onNavigateBack: () -> Unit,
    bottomContentPadding: Dp = 0.dp,
) {
    val authManager = remember { AuthManager() }
    val coroutineScope = rememberCoroutineScope()

    var rawToken by remember { mutableStateOf("") }
    var cookie by remember { mutableStateOf("") }
    var visitorData by remember { mutableStateOf("") }
    var dataSyncId by remember { mutableStateOf("") }
    var authUser by remember { mutableStateOf("0") }
    var showToken by remember { mutableStateOf(false) }
    var hasSavedToken by remember { mutableStateOf(authManager.innerTubeCookie.isNotBlank()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val primaryAction = if (hasSavedToken) text.saveChanges else text.signIn

    if (showToken) {
        BlockScreenshots()
    }

    LaunchedEffect(Unit) {
        val savedCookie = authManager.innerTubeCookie
        var savedVisitorData = authManager.visitorData
        val savedDataSyncId = authManager.dataSyncId
        val savedAuthUser = authManager.authUser

        if (savedVisitorData.isBlank()) {
            try {
                val freshVisitorData = GlobalInnerTube.instance.fetchFreshVisitorData()
                if (!freshVisitorData.isNullOrBlank()) {
                    savedVisitorData = freshVisitorData
                }
            } catch (_: Exception) {
            }
        }

        cookie = savedCookie
        visitorData = savedVisitorData
        dataSyncId = savedDataSyncId
        authUser = savedAuthUser
        hasSavedToken = savedCookie.isNotBlank()
        rawToken =
            buildTokenText(
                savedCookie,
                savedVisitorData,
                savedDataSyncId,
                savedAuthUser,
                accountName = authManager.accountName,
                accountEmail = authManager.accountEmail,
                accountChannelHandle = authManager.accountChannelHandle,
            )
        showToken = false
    }

    Box {
        Scaffold(
            modifier = if (isSaving) Modifier.clearAndSetSemantics { } else Modifier,
            topBar = {
                TopAppBar(
                    title = { Text(text.title) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = text.back,
                            )
                        }
                    },
                )
            },
        ) { paddingValues ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier =
                        Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 24.dp + bottomContentPadding)
                            .verticalScroll(rememberScrollState()),
                ) {
                    TokenLoginBody(
                        text = text,
                        rawToken = rawToken,
                        onRawTokenChange = { newValue ->
                            rawToken = newValue
                            errorMessage = null
                            val parsedToken = parseToken(newValue)
                            val parsedCookie = parsedToken.cookie
                            cookie = parsedCookie
                            visitorData = parsedToken.visitorData
                            dataSyncId = parsedToken.dataSyncId
                            authUser = parsedToken.authUser

                            if (parsedCookie.isNotEmpty() && !hasAuthCookie(parsedCookie)) {
                                errorMessage = text.parsedCookieMissingAuthError
                            }
                        },
                        showToken = showToken,
                        onShowTokenChange = { showToken = it },
                        errorMessage = errorMessage,
                        primaryAction = primaryAction,
                        isSaving = isSaving,
                        onSave = {
                            val normalizedCookie = sanitizeCookie(cookie)
                            if (normalizedCookie.isBlank()) {
                                errorMessage = text.emptyCookieError
                                return@TokenLoginBody
                            }

                            if (!hasAuthCookie(normalizedCookie)) {
                                errorMessage = text.missingAuthCookieError
                                return@TokenLoginBody
                            }

                            isSaving = true
                            coroutineScope.launch {
                                try {
                                    authManager.saveCredentials(
                                        cookie = normalizedCookie,
                                        visitorData = sanitizeVisitorData(visitorData),
                                        dataSyncId = sanitizeDataSyncId(dataSyncId),
                                        accountInfo = AccountInfo("", null, null, null),
                                        authUser = sanitizeAuthUser(authUser),
                                    )

                                    withTimeoutOrNull(10_000L.milliseconds) {
                                        authManager.fetchAndSaveAccountInfo()
                                    }
                                    SongLikeState.refreshLikesFromRemoteAsync()
                                    isSaving = false
                                    onNavigateBack()
                                } catch (e: Exception) {
                                    errorMessage = text.loginFailed(e.message ?: e.javaClass.simpleName)
                                    isSaving = false
                                }
                            }
                        },
                    )
                }
            }
        }
        if (isSaving) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            ) {
                LoadingScreen(label = primaryAction)
            }
        }
    }
}

@Composable
fun TokenLoginBody(
    text: TokenLoginText,
    modifier: Modifier = Modifier,
    rawToken: String,
    onRawTokenChange: (String) -> Unit,
    showToken: Boolean,
    onShowTokenChange: (Boolean) -> Unit,
    errorMessage: String?,
    primaryAction: String,
    isSaving: Boolean = false,
    onSave: () -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = text.description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.Security,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = text.sensitiveWarningTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = text.sensitiveWarning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        key(showToken) {
            OutlinedTextField(
                value = rawToken,
                onValueChange = onRawTokenChange,
                label = { Text(text.tokenLabel) },
                placeholder = { Text(text.tokenPlaceholder) },
                trailingIcon = {
                    IconButton(onClick = { onShowTokenChange(!showToken) }) {
                        Icon(
                            imageVector =
                                if (showToken) {
                                    MetrolistIcons.Filled.VisibilityOff
                                } else {
                                    MetrolistIcons.Filled.Visibility
                                },
                            contentDescription = if (showToken) text.hideToken else text.showToken,
                        )
                    }
                },
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                isError = errorMessage != null,
                supportingText =
                    errorMessage?.let { message ->
                        { Text(message) }
                    },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                        .semantics { errorMessage?.let { error(it) } },
                singleLine = !showToken,
                minLines = if (showToken) 6 else 1,
                maxLines = if (showToken) 10 else 1,
                shape = RoundedCornerShape(16.dp),
            )
        }

        Button(
            onClick = onSave,
            enabled = !isSaving,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
        ) {
            Text(primaryAction)
        }
    }
}
