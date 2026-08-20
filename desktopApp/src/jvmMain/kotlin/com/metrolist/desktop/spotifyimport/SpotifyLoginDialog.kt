package com.metrolist.desktop.spotifyimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.metrolist.desktop.ui.components.WebViewUnavailableContent
import com.metrolist.desktop.ui.components.rememberLinuxWebKitAvailable
import com.metrolist.desktop.utils.prepareSpotifyWebViewDataDirectory
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_cancel
import com.metrolist.shared.generated.resources.action_close
import com.metrolist.shared.generated.resources.spotify_login_button
import com.metrolist.shared.generated.resources.spotify_login_failed_message
import com.metrolist.shared.generated.resources.spotify_login_open
import com.metrolist.shared.generated.resources.spotify_login_ready
import com.metrolist.shared.generated.resources.spotify_login_sign_in
import com.metrolist.shared.generated.resources.spotify_login_title
import com.metrolist.shared.generated.resources.spotify_login_unavailable
import com.metrolist.shared.generated.resources.spotify_login_waiting
import com.metrolist.shared.generated.resources.spotify_session_read_failed
import com.metrolist.shared.generated.resources.spotify_session_sign_in
import com.metrolist.shared.generated.resources.spotify_webview_not_writable
import com.metrolist.shared.spotifyimport.spotifySessionCookie
import com.metrolist.shared.utils.OsUtil
import io.github.kdroidfilter.webview.web.LoadingState
import io.github.kdroidfilter.webview.web.WebView
import io.github.kdroidfilter.webview.web.rememberWebViewNavigator
import io.github.kdroidfilter.webview.web.rememberWebViewState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.stringResource
import java.io.File
import java.util.concurrent.atomic.AtomicReference

@Composable
internal fun SpotifyLoginDialog(
    onDismissRequest: () -> Unit,
    onSessionCookie: (String) -> Unit,
) {
    DialogWindow(
        onCloseRequest = onDismissRequest,
        title = stringResource(Res.string.spotify_login_title),
        state = rememberDialogState(width = 720.dp, height = 760.dp),
        visible = true,
    ) {
        val webKitAvailable = rememberLinuxWebKitAvailable()
        if (OsUtil.isWindows) {
            SpotifyWindowsHelperContent(onDismissRequest, onSessionCookie)
        } else if (!webKitAvailable) {
            WebViewUnavailableContent(
                title = stringResource(Res.string.spotify_login_unavailable),
                onDismissRequest = onDismissRequest,
            )
        } else {
            SpotifyWebViewContent(onDismissRequest, onSessionCookie)
        }
    }
}

@Composable
private fun SpotifyWebViewContent(
    onDismissRequest: () -> Unit,
    onSessionCookie: (String) -> Unit,
) {
    val webViewDataDirectory = remember { runCatching { prepareSpotifyWebViewDataDirectory().absolutePath } }
    if (webViewDataDirectory.isFailure) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(Res.string.spotify_webview_not_writable))
            Text(webViewDataDirectory.exceptionOrNull()?.message.orEmpty(), color = MaterialTheme.colorScheme.error)
            Button(onClick = onDismissRequest) { Text(stringResource(Res.string.action_close)) }
        }
        return
    }

    val webViewState =
        rememberWebViewState(SPOTIFY_LOGIN_URL).apply {
            webSettings.desktopWebSettings.dataDirectory = webViewDataDirectory.getOrNull()
            webSettings.customUserAgentString = buildBrowserUserAgent()
        }
    val navigator = rememberWebViewNavigator()
    var completed by remember { mutableStateOf(false) }
    var extractionError by remember { mutableStateOf<String?>(null) }
    val sessionReadFailed = stringResource(Res.string.spotify_session_read_failed)

    LaunchedEffect(webViewState) {
        snapshotFlow { webViewState.loadingState }
            .filterIsInstance<LoadingState.Finished>()
            .collect {
                if (completed) return@collect
                val url = webViewState.lastLoadedUrl.orEmpty()
                if (!url.startsWith(SPOTIFY_OPEN_URL)) return@collect
                runCatching {
                    val cookies =
                        webViewState.cookieManager.getCookies(SPOTIFY_OPEN_URL) +
                            webViewState.cookieManager.getCookies("https://spotify.com")
                    spotifySessionCookie(cookies.joinToString("; ") { "${it.name}=${it.value}" })
                }.onSuccess { cookie ->
                    if (cookie != null) {
                        webViewState.cookieManager.removeAllCookies()
                        completed = true
                        onSessionCookie(cookie)
                    }
                }.onFailure { error ->
                    extractionError = error.message ?: sessionReadFailed
                }
            }
    }

    Box(Modifier.fillMaxSize()) {
        WebView(
            state = webViewState,
            navigator = navigator,
            modifier = Modifier.fillMaxSize(),
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            tonalElevation = 3.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    extractionError ?: stringResource(Res.string.spotify_session_sign_in),
                    modifier = Modifier.weight(1f),
                    color = if (extractionError == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onDismissRequest) { Text(stringResource(Res.string.action_cancel)) }
            }
        }
    }
}

@Composable
private fun SpotifyWindowsHelperContent(
    onDismissRequest: () -> Unit,
    onSessionCookie: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    val loginWaiting = stringResource(Res.string.spotify_login_waiting)
    val loginFailed = stringResource(Res.string.spotify_login_failed_message)

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(Res.string.spotify_login_sign_in), style = MaterialTheme.typography.headlineSmall)
        Text(status ?: stringResource(Res.string.spotify_login_ready), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                enabled = !isRunning,
                onClick = {
                    scope.launch {
                        isRunning = true
                        status = loginWaiting
                        val result = runSpotifyWindowsHelper()
                        result.onSuccess(onSessionCookie).onFailure {
                            status = it.message ?: loginFailed
                            isRunning = false
                        }
                    }
                },
            ) {
                Text(stringResource(if (isRunning) Res.string.spotify_login_open else Res.string.spotify_login_button))
            }
            TextButton(onClick = onDismissRequest) { Text(stringResource(Res.string.action_cancel)) }
        }
    }
}

private suspend fun runSpotifyWindowsHelper(): Result<String> =
    withContext(Dispatchers.IO) {
        val helper = resolveWindowsLoginHelper()
        try {
            check(helper.exists()) { "The Windows login helper was not found. Rebuild metro-wv2-helper." }
            val output = File.createTempFile("metro_spotify_auth_", ".json")
            val processReference = AtomicReference<Process?>()
            val cancellationHandle =
                currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                    if (cause is CancellationException) processReference.get()?.destroyForcibly()
                }
            try {
                val process =
                    ProcessBuilder(helper.absolutePath, "--output", output.absolutePath, "--provider", "spotify")
                        .redirectErrorStream(true)
                        .start()
                processReference.set(process)
                process.inputStream.bufferedReader().use { it.readText() }
                currentCoroutineContext().ensureActive()
                check(process.waitFor() == 0 && output.isFile) { "The Spotify login window closed before sign-in completed." }
                val cookie =
                    Json
                        .parseToJsonElement(output.readText())
                        .jsonObject["spotifyCookie"]
                        ?.jsonPrimitive
                        ?.content
                require(!cookie.isNullOrBlank()) { "The login helper did not return a Spotify session." }
                Result.success(cookie)
            } finally {
                cancellationHandle?.dispose()
                if (currentCoroutineContext()[Job]?.isCancelled == true) processReference.get()?.destroyForcibly()
                output.delete()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

private fun resolveWindowsLoginHelper(): File {
    val helperName = "metro-wv2-helper.exe"
    val resourcesDirectory = System.getProperty("compose.application.resources.dir")?.let(::File)
    return resourcesDirectory
        ?.let { directory ->
            File(directory, "windows/$helperName").takeIf(File::exists) ?: File(directory, helperName)
        } ?: File("desktopApp/src/desktopMain/resources/windows/$helperName").takeIf(File::exists)
        ?: File("src/desktopMain/resources/windows/$helperName")
}

private fun buildBrowserUserAgent(): String {
    val platformToken =
        when {
            OsUtil.isMac -> "Macintosh; Intel Mac OS X 10_15_7"
            else -> "X11; Linux x86_64"
        }
    return if (OsUtil.isMac) {
        "Mozilla/5.0 ($platformToken) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.5 Safari/605.1.15"
    } else {
        "Mozilla/5.0 ($platformToken) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    }
}

private const val SPOTIFY_OPEN_URL = "https://open.spotify.com/"
private const val SPOTIFY_LOGIN_URL =
    "https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F"
