package com.metrolist.android.discord

import kotlinx.coroutines.CancellationException
import timber.log.Timber
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

data class AuthCodeResult(val code: String, val state: String)

class LoopbackAuthServer(private val expectedState: String) {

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

    private val lock = Object()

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
                    val client = try {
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
                val queryParams = if (queryStart >= 0) {
                    parseQueryString(path.substring(queryStart + 1))
                } else {
                    emptyMap()
                }

                val body = when {
                    path.startsWith("/callback") -> handleCallback(queryParams)
                    else -> "<html><body><h1>Metrolist</h1><p>Discord OAuth loopback.</p></body></html>"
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
                lock.notifyAll()
            }
            return "<html><body><h1>Authorization Denied</h1><p>Discord returned: $errorParam</p></body></html>"
        }

        if (code == null) {
            Timber.tag(TAG).w("loopback: callback missing code")
            synchronized(lock) {
                error = DiscordAuthException.InvalidGrant("Missing authorization code")
                lock.notifyAll()
            }
            return "<html><body><h1>Authorization Failed</h1><p>Missing authorization code.</p></body></html>"
        }

        if (state != expectedState) {
            Timber.tag(TAG).w("loopback: state mismatch (expected=%s, got=%s)",
                expectedState.take(8), state?.take(8))
            synchronized(lock) {
                error = DiscordAuthException.StateMismatch()
                lock.notifyAll()
            }
            return "<html><body><h1>Authorization Failed</h1><p>State validation failed.</p></body></html>"
        }

        Timber.tag(TAG).i("loopback: callback valid code (length=%d)", code.length)
        synchronized(lock) {
            result = AuthCodeResult(code = code, state = state)
            lock.notifyAll()
        }
        return "<html><body><h1>Authorization Complete</h1><p>You can close this tab and return to Metrolist.</p></body></html>"
    }

    private fun parseQueryString(query: String): Map<String, String> {
        return query.split("&").associate { part ->
            val idx = part.indexOf('=')
            if (idx >= 0) {
                urlDecode(part.substring(0, idx)) to urlDecode(part.substring(idx + 1))
            } else {
                urlDecode(part) to ""
            }
        }
    }

    private fun urlDecode(s: String): String {
        return java.net.URLDecoder.decode(s, "UTF-8")
    }

    suspend fun awaitCode(timeoutMs: Long = 120_000L): AuthCodeResult {
        val deadline = System.currentTimeMillis() + timeoutMs
        synchronized(lock) {
            while (result == null && error == null) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0) {
                    throw CancellationException("Auth callback timed out")
                }
                lock.wait(remaining)
            }
            error?.let { throw it }
            return result!!
        }
    }

    fun cancel() {
        synchronized(lock) {
            if (result == null && error == null) {
                Timber.tag(TAG).i("loopback: cancelling authorization")
                error = CancellationException("Authorization cancelled by user")
                lock.notifyAll()
            }
        }
    }

    fun stop() {
        Timber.tag(TAG).i("loopback: stopping")
        runCatching { serverSocket?.close() }
        serverSocket = null
    }
}
