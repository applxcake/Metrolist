package com.metrolist.android.discord

import android.content.Context
import android.text.TextUtils
import androidx.core.text.htmlEncode
import com.metrolist.android.R
import kotlinx.coroutines.CancellationException
import timber.log.Timber
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

data class AuthCodeResult(
    val code: String,
    val state: String,
)

class LoopbackAuthServer(
    context: Context,
    private val expectedState: String,
) {
    private val resources = context.applicationContext.resources

    private companion object {
        const val TAG = "DiscordSvc"
        const val DEFAULT_HOST = "127.0.0.1"
    }

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var result: AuthCodeResult? = null

    @Volatile
    private var error: Throwable? = null

    private val lock = Any()
    private val completion = CountDownLatch(1)

    private fun findAvailablePort(): Int {
        val socket = ServerSocket(0)
        val port = socket.localPort
        socket.close()
        return port
    }

    fun start(): Int {
        val port = findAvailablePort()
        Timber.tag(TAG).i("loopback: starting on %s:%d", DEFAULT_HOST, port)
        val ss = ServerSocket(port)
        ss.reuseAddress = true
        serverSocket = ss

        thread(name = "DiscordLoopbackServer", isDaemon = true) {
            try {
                while (!ss.isClosed) {
                    val client =
                        try {
                            ss.accept()
                        } catch (e: Exception) {
                            if (ss.isClosed) break
                            null
                        }
                    if (client != null) {
                        handleClient(client)
                    }
                }
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "loopback: server thread exception")
            }
        }

        Timber.tag(TAG).i("loopback: started on port %d", port)
        return port
    }

    private fun handleClient(socket: Socket) {
        thread(name = "DiscordLoopbackHandler", isDaemon = true) {
            try {
                socket.soTimeout = 10_000
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = PrintWriter(socket.getOutputStream(), true)

                val requestLine = reader.readLine() ?: return@thread
                Timber.tag(TAG).d("loopback: request=%s", requestLine)

                val path = requestLine.split(" ").getOrElse(1) { "/" }
                val queryStart = path.indexOf('?')
                val queryParams =
                    if (queryStart >= 0) {
                        parseQueryString(path.substring(queryStart + 1))
                    } else {
                        emptyMap()
                    }

                val body =
                    when {
                        path.startsWith("/callback") -> handleCallback(queryParams)
                        else -> resources.getString(R.string.discord_oauth_loopback_page)
                    }

                val bytes = body.toByteArray(Charsets.UTF_8)
                writer.println("HTTP/1.1 200 OK")
                writer.println("Content-Type: text/html; charset=utf-8")
                writer.println("Content-Length: ${bytes.size}")
                writer.println("Connection: close")
                writer.println()
                writer.flush()
                socket.getOutputStream().write(bytes)
                socket.getOutputStream().flush()

                reader.close()
                writer.close()
                socket.close()
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "loopback: handleClient error")
                runCatching { socket.close() }
            }
        }
    }

    private fun handleCallback(params: Map<String, String>): String {
        val code = params["code"]
        val state = params["state"]
        val errorParam = params["error"]

        if (errorParam != null && state == expectedState) {
            Timber.tag(TAG).w("loopback: callback error=%s", errorParam)
            synchronized(lock) {
                error = CancellationException("Authorization denied: $errorParam")
                completion.countDown()
            }
            return resources.getString(
                R.string.discord_oauth_denied_page,
                errorParam.htmlEncode(),
            )
        }

        if (code == null) {
            Timber.tag(TAG).w("loopback: callback missing code")
            synchronized(lock) {
                error = DiscordAuthException.InvalidGrant("Missing authorization code")
                completion.countDown()
            }
            return resources.getString(R.string.discord_oauth_missing_code_page)
        }

        if (state != expectedState) {
            Timber.tag(TAG).w(
                "loopback: state mismatch (expected=%s, got=%s)",
                expectedState.take(8),
                state?.take(8),
            )
            synchronized(lock) {
                error = DiscordAuthException.StateMismatch()
                completion.countDown()
            }
            return resources.getString(R.string.discord_oauth_state_failed_page)
        }

        Timber.tag(TAG).i("loopback: callback valid code (length=%d)", code.length)
        synchronized(lock) {
            result = AuthCodeResult(code = code, state = state)
            completion.countDown()
        }
        return resources.getString(R.string.discord_oauth_complete_page)
    }

    private fun parseQueryString(query: String): Map<String, String> =
        query.split("&").associate { part ->
            val idx = part.indexOf('=')
            if (idx >= 0) {
                urlDecode(part.substring(0, idx)) to urlDecode(part.substring(idx + 1))
            } else {
                urlDecode(part) to ""
            }
        }

    private fun urlDecode(s: String): String = java.net.URLDecoder.decode(s, "UTF-8")

    fun awaitCode(timeoutMs: Long = 120_000L): AuthCodeResult {
        if (!completion.await(timeoutMs, TimeUnit.MILLISECONDS)) {
            throw CancellationException("Auth callback timed out")
        }
        error?.let { throw it }
        return result ?: throw CancellationException("Authorization did not return a code")
    }

    fun cancel() {
        synchronized(lock) {
            if (result == null && error == null) {
                Timber.tag(TAG).i("loopback: cancelling authorization")
                error = CancellationException("Authorization cancelled by user")
                completion.countDown()
            }
        }
    }

    fun stop() {
        Timber.tag(TAG).i("loopback: stopping")
        runCatching { serverSocket?.close() }
        serverSocket = null
    }
}
