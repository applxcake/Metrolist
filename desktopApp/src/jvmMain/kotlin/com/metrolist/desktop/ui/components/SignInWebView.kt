/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.net.CookieHandler
import java.net.CookieManager
import java.net.ServerSocket
import java.net.URI
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.milliseconds

private var cookieManager: CookieManager = CookieManager()

fun initCookieManager() {
    cookieManager = CookieManager()
    cookieManager.setCookiePolicy(java.net.CookiePolicy.ACCEPT_ALL)
    if (CookieHandler.getDefault() == null) {
        CookieHandler.setDefault(cookieManager)
    }
}

private suspend fun extractAuthFromCookies(): Triple<String, String, String>? =
    withContext(Dispatchers.IO) {
        try {
            delay(1000.milliseconds)

            val uri = URI.create("https://music.youtube.com/")
            val cookiesMap = cookieManager.get(uri, emptyMap())
            val cookieStr = cookiesMap["Cookie"]?.joinToString("; ")

            val visitorData = extractCookieValue(cookieStr ?: "", "VISITOR_INFO1_LIVE")
            val dataSyncId = extractCookieValue(cookieStr ?: "", "DATASYNC_ID")

            if (!cookieStr.isNullOrBlank() && !visitorData.isNullOrBlank() && !dataSyncId.isNullOrBlank()) {
                Triple(cookieStr, visitorData, dataSyncId.substringBefore("||"))
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

private fun extractCookieValue(
    cookieString: String,
    name: String,
): String? =
    cookieString
        .split(";")
        .map { it.trim() }
        .find { it.startsWith("$name=") }
        ?.substringAfter("=")

@Composable
fun EmbeddedSignInView(
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var statusMessage by remember { mutableStateOf("Preparing sign-in...") }
    var signInComplete by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        initCookieManager()

        val port = findAvailablePort()
        val redirectUri = "http://localhost:$port/callback"
        val authUrl =
            "https://accounts.google.com/o/oauth2/v2/auth?client_id=881714176643.apps.googleusercontent.com&redirect_uri=$redirectUri&response_type=code&scope=https%3A%2F%2Fwww.googleapis.com%2Fauth%2Fyoutube.readonly+https%3A%2F%2Fwww.googleapis.com%2Fauth%2Fytmusic&access_type=offline&prompt=consent"

        thread {
            try {
                val server = ServerSocket(port)
                statusMessage = "Browser opening..."

                Desktop.getDesktop().browse(URI.create(authUrl))

                statusMessage = "Waiting for sign-in completion..."

                server.accept().use { client ->
                    val request = client.getInputStream().bufferedReader().readText()

                    val redirectUrl =
                        if (request.contains("code=")) {
                            "Location: /success"
                        } else {
                            "Location: /pending"
                        }

                    val response =
                        """
                        HTTP/1.1 302 Found
                        $redirectUrl
                        Content-Type: text/html
                        
                        <html><body>
                        <script>window.close();</script>
                        <p>Sign-in complete! You can close this window.</p>
                        </body></html>
                        """.trimIndent()

                    client.getOutputStream().write(response.toByteArray())
                }
                server.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        delay(2000.milliseconds)
        var attempts = 0
        while (attempts < 30 && !signInComplete) {
            val authData = extractAuthFromCookies()
            if (authData != null) {
                onAuthDataExtracted(authData.first, authData.second, authData.third)
                signInComplete = true
                break
            }
            delay(1000.milliseconds)
            attempts++
            statusMessage = "Waiting for sign-in... ($attempts/30)"
        }

        if (!signInComplete) {
            statusMessage = "Sign-in timeout. Please try again."
        }
    }

    Box(
        modifier = modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = statusMessage,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

private fun findAvailablePort(): Int =
    try {
        ServerSocket(0).use { socket ->
            socket.localPort
        }
    } catch (e: Exception) {
        8080
    }
