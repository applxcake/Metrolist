package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.metrolist.desktop.ui.WaylandDensityProvider
import com.metrolist.desktop.ui.components.WebViewUnavailableContent
import com.metrolist.desktop.ui.components.rememberLinuxWebKitAvailable
import com.metrolist.desktop.utils.prepareDesktopWebViewDataDirectory
import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.api.innertube.models.response.AccountsListResponse
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.Strings
import com.metrolist.shared.ui.components.AccountPickerList
import com.metrolist.shared.ui.hasAuthCookie
import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.utils.clearWebCookies
import io.github.kdroidfilter.webview.cookie.Cookie
import io.github.kdroidfilter.webview.web.LoadingState
import io.github.kdroidfilter.webview.web.WebView
import io.github.kdroidfilter.webview.web.rememberWebViewNavigator
import io.github.kdroidfilter.webview.web.rememberWebViewState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

private enum class LoginStage {
    Authenticating,
    CheckingAccounts,
    SelectingAccount,
    SwitchingAccount,
    Completing,
}

@Composable
fun LoginDialog(
    onDismissRequest: () -> Unit,
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String, authUser: String) -> Unit,
    isSwitchingChannel: Boolean = false,
) {
    var loginCompleted by remember { mutableStateOf(false) }
    var cleanupRequested by remember { mutableStateOf(false) }
    var cleanupError by remember { mutableStateOf<String?>(null) }
    var cleanupAttempt by remember { mutableStateOf(0) }
    val requestDismiss: () -> Unit = {
        if (loginCompleted || isSwitchingChannel) {
            onDismissRequest()
        } else {
            cleanupRequested = true
            cleanupError = null
            cleanupAttempt += 1
        }
    }

    DialogWindow(
        onCloseRequest = requestDismiss,
        title = if (isSwitchingChannel) "Switch YouTube channel" else "Sign In - YouTube Music",
        state = rememberDialogState(width = 600.dp, height = 700.dp),
        visible = true,
    ) {
        WaylandDensityProvider {
            val webKitAvailable = rememberLinuxWebKitAvailable()
            if (cleanupRequested) {
                LaunchedEffect(cleanupAttempt) {
                    delay(250L)
                    val result = withContext(Dispatchers.IO) { runCatching { clearWebCookies() } }
                    result.onSuccess { onDismissRequest() }
                    result.onFailure {
                        cleanupError = it.message ?: "The WebView login profile could not be removed."
                    }
                }
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement =
                        androidx.compose.foundation.layout.Arrangement
                            .spacedBy(12.dp),
                ) {
                    Text(if (cleanupError == null) "Clearing the unfinished sign-in session..." else "Sign-in session cleanup failed.")
                    cleanupError?.let { Text(it) }
                    if (cleanupError != null) {
                        Button(
                            onClick = {
                                cleanupError = null
                                cleanupAttempt++
                            },
                        ) {
                            Text("Retry cleanup")
                        }
                    }
                }
            } else if (OsUtil.isWindows) {
                WindowsHelperContent(
                    onAuthDataExtracted = { cookie, visitorData, dataSyncId, authUser ->
                        loginCompleted = true
                        onAuthDataExtracted(cookie, visitorData, dataSyncId, authUser)
                    },
                    onDismissRequest = onDismissRequest,
                )
            } else if (!webKitAvailable) {
                WebViewUnavailableContent(
                    title = if (isSwitchingChannel) "Channel switch unavailable" else "YouTube sign-in unavailable",
                    onDismissRequest = onDismissRequest,
                )
            } else {
                WebViewContent(
                    onAuthDataExtracted = { cookie, visitorData, dataSyncId, authUser ->
                        loginCompleted = true
                        onAuthDataExtracted(cookie, visitorData, dataSyncId, authUser)
                    },
                    onDismissRequest = requestDismiss,
                    isSwitchingChannel = isSwitchingChannel,
                )
            }
        }
    }
}

@Composable
private fun WindowsHelperContent(
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String, authUser: String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var status by remember { mutableStateOf("Ready to start login.") }
    var isRunning by remember { mutableStateOf(false) }

    val launchHelper = {
        coroutineScope.launch {
            try {
                isRunning = true
                status = "Launching external login window..."
                val tempFile = java.io.File.createTempFile("metro_auth_", ".json")

                // Resolve helper path
                val helperExeName = "metro-wv2-helper.exe"
                val resourcesDir = System.getProperty("compose.application.resources.dir")
                val helperExe =
                    if (resourcesDir != null) {
                        val dir = java.io.File(resourcesDir)
                        // Try resources/windows/ or resources/ directly
                        java.io.File(dir, "windows/$helperExeName").takeIf { it.exists() }
                            ?: java.io.File(dir, helperExeName)
                    } else {
                        // Dev mode fallback
                        java.io.File("desktopApp/src/desktopMain/resources/windows/$helperExeName").takeIf { it.exists() }
                            ?: java.io.File("src/desktopMain/resources/windows/$helperExeName")
                    }

                if (helperExe == null || !helperExe.exists()) {
                    status = "Error: Helper not found. Searched in resources and fallback paths."
                    isRunning = false
                    return@launch
                }

                val pb = ProcessBuilder(helperExe.absolutePath, "--output", tempFile.absolutePath)
                val process = pb.start()

                withContext(Dispatchers.IO) {
                    process.waitFor()
                }

                if (tempFile.exists() && tempFile.length() > 0) {
                    val content = tempFile.readText()
                    val json = Json.parseToJsonElement(content).jsonObject
                    val authData =
                        AuthData(
                            cookie = json["cookie"]?.jsonPrimitive?.content ?: "",
                            visitorData = json["visitorData"]?.jsonPrimitive?.content ?: "",
                            dataSyncId = json["dataSyncId"]?.jsonPrimitive?.content ?: "",
                            authUser = json["authUser"]?.jsonPrimitive?.content ?: "0",
                        )
                    if (authData.cookie.isNotBlank()) {
                        status = "Login successful! Syncing..."
                        onAuthDataExtracted(authData.cookie, authData.visitorData, authData.dataSyncId, authData.authUser)
                    } else {
                        status = "Login window closed without finishing."
                    }
                    tempFile.delete()
                } else {
                    status = "Login window closed or failed."
                }
            } catch (e: Exception) {
                status = "Helper failed: ${e.message}"
            } finally {
                isRunning = false
            }
        }
    }

    // Auto-launch on first appearance
    LaunchedEffect(Unit) {
        launchHelper()
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Windows Login Helper", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        Text(status, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(32.dp))

        if (!isRunning) {
            Button(onClick = { launchHelper() }) {
                Text("Start Login Process")
            }
        } else {
            androidx.compose.material3.CircularProgressIndicator()
        }

        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onDismissRequest) {
            Text("Cancel")
        }
    }
}

@Composable
private fun WebViewContent(
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String, authUser: String) -> Unit,
    onDismissRequest: () -> Unit,
    isSwitchingChannel: Boolean,
) {
    val webViewDataDirectory =
        remember {
            runCatching { prepareDesktopWebViewDataDirectory().absolutePath }
        }
    webViewDataDirectory.exceptionOrNull()?.let { error ->
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text("YouTube login cannot start because its WebView data directory is not writable.")
            Text(error.message ?: error::class.simpleName.orEmpty())
            Button(onClick = onDismissRequest) { Text("Close") }
        }
        return
    }
    val initialUrl =
        if (isSwitchingChannel) {
            "https://music.youtube.com"
        } else {
            "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"
        }
    val webViewState =
        rememberWebViewState(initialUrl).apply {
            webSettings.desktopWebSettings.dataDirectory = webViewDataDirectory.getOrNull()
            webSettings.desktopWebSettings.initScript = LOGIN_WEBVIEW_INIT_SCRIPT
            webSettings.customUserAgentString = buildBrowserUserAgent()
        }
    val navigator = rememberWebViewNavigator()
    val coroutineScope = rememberCoroutineScope()
    var loginStage by remember { mutableStateOf(LoginStage.Authenticating) }
    var pendingAccounts by remember { mutableStateOf<List<AccountsListResponse.Account>?>(null) }
    var selectedAccount by remember { mutableStateOf<AccountsListResponse.Account?>(null) }
    var hasCompletedLogin by remember { mutableStateOf(false) }
    var completionAttempt by remember { mutableStateOf(0) }
    val authManager = remember { AuthManager() }

    suspend fun extractAuthData(): AuthData? {
        val maxAttempts = 8
        repeat(maxAttempts) { attempt ->
            if (hasCompletedLogin) return null
            if (attempt > 0) delay(1000L)

            val urlCookies =
                try {
                    val musicCookies = webViewState.cookieManager.getCookies("https://music.youtube.com")
                    val youtubeCookies = webViewState.cookieManager.getCookies("https://www.youtube.com")
                    val rootYoutubeCookies = webViewState.cookieManager.getCookies("https://youtube.com")
                    val googleCookies = webViewState.cookieManager.getCookies("https://accounts.google.com")
                    val rootGoogleCookies = webViewState.cookieManager.getCookies("https://google.com")
                    buildCookiePairs(musicCookies, youtubeCookies + rootYoutubeCookies + googleCookies + rootGoogleCookies)
                } catch (e: Exception) {
                    println("[Login] Cookie manager API failed (${e::class.simpleName}: ${e.message})")
                    emptyList()
                }

            val nativeCookies =
                if (!hasAuthCookie(buildCookieString(urlCookies))) {
                    println("[Login] No auth cookies from URL sources (${urlCookies.size} cookies). Trying native...")
                    val native = readNativeCookiePairs(webViewState.cookieManager)
                    println("[Login] Native cookie extraction returned ${native.size} cookies: ${native.map { it.first }}")
                    native
                } else {
                    emptyList()
                }

            val jsCookieString = normalizeJsValue(evaluateJs(navigator, "document.cookie"))
            val jsCookies =
                if (jsCookieString.isNotBlank()) {
                    jsCookieString.split(";").mapNotNull {
                        val parts = it.split("=", limit = 2)
                        val name = parts.getOrNull(0)?.trim() ?: return@mapNotNull null
                        val value = parts.getOrNull(1)?.trim() ?: ""
                        name to value
                    }
                } else {
                    emptyList()
                }

            val allCookies = urlCookies + nativeCookies + jsCookies
            val cookieString = buildCookieString(allCookies)

            val visitorData =
                normalizeJsValue(
                    evaluateJs(
                        navigator,
                        "(window.yt && window.yt.config_ && window.yt.config_.VISITOR_DATA) || ''",
                    ),
                ).ifBlank { cookieValue(cookieString, "VISITOR_INFO1_LIVE") }

            val dataSyncId =
                normalizeJsValue(
                    evaluateJs(
                        navigator,
                        "(window.yt && window.yt.config_ && window.yt.config_.DATASYNC_ID) || ''",
                    ),
                ).substringBefore("||")

            val authUser =
                normalizeJsValue(
                    evaluateJs(
                        navigator,
                        "(window.yt && window.yt.config_ && window.yt.config_.SESSION_INDEX) || '0'",
                    ),
                ).ifBlank { "0" }

            if (hasAuthCookie(cookieString) && visitorData.isNotBlank()) {
                return AuthData(cookieString, visitorData, dataSyncId, authUser)
            }
        }
        return null
    }

    suspend fun finalizeLogin(authData: AuthData) {
        hasCompletedLogin = true
        onAuthDataExtracted(authData.cookie, authData.visitorData, authData.dataSyncId, authData.authUser)
    }

    suspend fun checkAvailableAccounts(authData: AuthData) {
        loginStage = LoginStage.CheckingAccounts
        authManager.saveCredentials(
            cookie = authData.cookie,
            visitorData = authData.visitorData,
            dataSyncId = authData.dataSyncId,
            accountInfo = AccountInfo("", null, null, null),
            authUser = authData.authUser,
        )

        val accounts =
            try {
                GlobalYouTubeRepository.instance.getAccountsList()
            } catch (e: Exception) {
                emptyList()
            }

        if (accounts.size > 1) {
            pendingAccounts = accounts
            selectedAccount = accounts.firstOrNull { it.isSelected } ?: accounts.firstOrNull()
            loginStage = LoginStage.SelectingAccount
        } else {
            finalizeLogin(authData)
        }
    }

    LaunchedEffect(webViewState, navigator, completionAttempt) {
        println("[Login] LaunchedEffect started. loginStage=$loginStage, completionAttempt=$completionAttempt")
        snapshotFlow { webViewState.loadingState }
            .filterIsInstance<LoadingState.Finished>()
            .collect {
                if (hasCompletedLogin) return@collect

                val lastLoadedUrl = webViewState.lastLoadedUrl ?: return@collect
                if (
                    !lastLoadedUrl.startsWith("https://music.youtube.com/") &&
                    lastLoadedUrl != "https://music.youtube.com"
                ) {
                    return@collect
                }

                when (loginStage) {
                    LoginStage.Authenticating -> {
                        val authData = extractAuthData() ?: return@collect
                        checkAvailableAccounts(authData)
                    }

                    LoginStage.SwitchingAccount -> {
                        val authData = extractAuthData() ?: return@collect
                        finalizeLogin(authData)
                    }

                    else -> {
                        // No action for other stages on page finish.
                    }
                }
            }
    }

    Box(Modifier.fillMaxSize()) {
        WebView(
            state = webViewState,
            navigator = navigator,
            modifier = Modifier.fillMaxSize(),
        )

        if (loginStage == LoginStage.SelectingAccount) {
            val accounts = pendingAccounts
            if (accounts != null) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = Strings.account_picker_title,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = Strings.account_picker_subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                    ) {
                        AccountPickerList(
                            accounts = accounts,
                            selectedAccount = selectedAccount,
                            onAccountSelected = { selectedAccount = it },
                        )
                    }
                    Button(
                        onClick = {
                            val account = selectedAccount ?: return@Button
                            if (account.isSelected) {
                                loginStage = LoginStage.Completing
                                coroutineScope.launch {
                                    val authData = extractAuthData() ?: return@launch
                                    finalizeLogin(authData)
                                }
                            } else {
                                val signinUrl = account.signinUrl ?: return@Button
                                val absoluteUrl =
                                    when {
                                        signinUrl.startsWith("http://") || signinUrl.startsWith("https://") -> signinUrl
                                        signinUrl.startsWith("/") -> "https://music.youtube.com$signinUrl"
                                        else -> "https://music.youtube.com/$signinUrl"
                                    }
                                loginStage = LoginStage.SwitchingAccount
                                navigator.loadUrl(absoluteUrl)
                            }
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(Strings.account_picker_confirm)
                    }
                }
            }
        } else if (loginStage != LoginStage.CheckingAccounts && loginStage != LoginStage.Completing) {
            Button(
                onClick = { completionAttempt++ },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            ) {
                Text("Complete sign-in")
            }
        }
    }
}

private data class AuthData(
    val cookie: String,
    val visitorData: String,
    val dataSyncId: String,
    val authUser: String,
)

private const val LOGIN_WEBVIEW_INIT_SCRIPT =
    """
    window.open = function(url) {
        if (typeof url === 'string' && url.length > 0) {
            window.location.assign(url);
        }
        return window;
    };
    document.addEventListener('click', function(event) {
        var element = event.target;
        while (element && element.tagName !== 'A') {
            element = element.parentElement;
        }
        if (element && element.target === '_blank' && element.href) {
            event.preventDefault();
            window.location.assign(element.href);
        }
    }, true);
    document.addEventListener('submit', function(event) {
        if (event.target && event.target.target && event.target.target !== '_self') {
            event.target.target = '_self';
        }
    }, true);
    """

private fun normalizeJsValue(value: String?): String {
    val raw = value?.trim()?.trim('"') ?: ""
    return if (raw == "null" || raw == "undefined") "" else raw
}

private suspend fun evaluateJs(
    navigator: io.github.kdroidfilter.webview.web.WebViewNavigator,
    script: String,
): String =
    try {
        withTimeoutOrNull(2000L.milliseconds) {
            suspendCancellableCoroutine { continuation ->
                navigator.evaluateJavaScript(script) { result ->
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                }
            }
        } ?: ""
    } catch (e: Exception) {
        ""
    }

private fun buildBrowserUserAgent(): String {
    val platformToken =
        when {
            OsUtil.isWindows -> "Windows NT 10.0; Win64; x64"
            OsUtil.isMac -> "Macintosh; Intel Mac OS X 10_15_7"
            else -> "X11; Linux x86_64"
        }
    if (OsUtil.isMac) {
        return "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.5 Safari/605.1.15"
    }
    return "Mozilla/5.0 ($platformToken) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
}

private fun buildCookiePairs(
    primaryCookies: List<Cookie>,
    fallbackCookies: List<Cookie>,
): List<Pair<String, String>> {
    val cookieByName = LinkedHashMap<String, String>()
    for (cookie in primaryCookies) {
        if (cookie.name.isNotBlank()) {
            cookieByName[cookie.name] = cookie.value
        }
    }
    for (cookie in fallbackCookies) {
        if (cookie.name.isNotBlank() && !cookieByName.containsKey(cookie.name)) {
            cookieByName[cookie.name] = cookie.value
        }
    }
    return cookieByName.map { it.key to it.value }
}

private fun buildCookieString(cookies: List<Pair<String, String>>): String =
    cookies
        .filter { it.first.isNotBlank() }
        .distinctBy { it.first }
        .joinToString(separator = "; ") { "${it.first}=${it.second}" }

private fun cookieValue(
    cookieString: String,
    name: String,
): String =
    cookieString
        .split(';')
        .asSequence()
        .map(String::trim)
        .firstOrNull { it.startsWith("$name=") }
        ?.substringAfter('=')
        .orEmpty()

private suspend fun readNativeCookiePairs(cookieManager: Any): List<Pair<String, String>> =
    withContext(Dispatchers.IO) {
        runCatching {
            val panelField = cookieManager.javaClass.getDeclaredField("panel").apply { isAccessible = true }
            val panel = panelField.get(cookieManager) ?: return@runCatching emptyList()
            val cookies = panel.javaClass.getMethod("getCookies").invoke(panel) as? List<*> ?: return@runCatching emptyList()
            cookies.mapNotNull { cookie ->
                cookie ?: return@mapNotNull null
                val name = cookie.javaClass.getMethod("getName").invoke(cookie) as? String ?: return@mapNotNull null
                val value = cookie.javaClass.getMethod("getValue").invoke(cookie) as? String ?: return@mapNotNull null
                name to value
            }
        }.getOrDefault(emptyList())
    }
