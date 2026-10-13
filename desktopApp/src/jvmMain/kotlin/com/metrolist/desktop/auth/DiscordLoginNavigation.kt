package com.metrolist.desktop.auth

import com.metrolist.shared.discord.DiscordAuthSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean

internal class DiscordLoginNavigation(
    private val session: DiscordAuthSession,
    private val scope: CoroutineScope,
    private val exchangeCode: suspend (String) -> Unit,
    private val onComplete: () -> Unit,
    private val onDismissRequest: () -> Unit,
) {
    private val redirect = URI(session.redirectUri)
    private val completed = AtomicBoolean(false)

    fun onNavigate(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return true
        if (uri.scheme != redirect.scheme || uri.rawAuthority != redirect.rawAuthority || uri.rawPath != redirect.rawPath) {
            return true
        }
        if (!completed.compareAndSet(false, true)) return false
        scope.launch {
            try {
                val parameters =
                    uri.rawQuery.orEmpty().split('&').filter { '=' in it }.associate {
                        val parts = it.split('=', limit = 2)
                        URLDecoder.decode(parts[0], StandardCharsets.UTF_8) to
                            URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                    }
                val code = parameters["code"]
                if (parameters.containsKey("error") || code.isNullOrBlank() || parameters["state"] != session.state) {
                    onDismissRequest()
                    return@launch
                }
                exchangeCode(code)
                onComplete()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                onDismissRequest()
            }
        }
        return false
    }
}
