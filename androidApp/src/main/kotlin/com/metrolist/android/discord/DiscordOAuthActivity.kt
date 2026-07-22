package com.metrolist.android.discord

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import timber.log.Timber

class DiscordOAuthActivity : Activity() {

    companion object {
        private const val TAG = "DiscordSvc"

        @Volatile
        private var deferred: CompletableDeferred<AuthCodeResult>? = null

        @Volatile
        private var expectedState: String? = null

        fun newDeferred(expected: String) {
            expectedState = expected
            deferred = CompletableDeferred()
        }

        suspend fun awaitCode(timeoutMs: Long = 120_000L): AuthCodeResult {
            val d = deferred ?: throw CancellationException("No pending authorization")
            return withTimeout(timeoutMs) { d.await() }
        }

        fun cancelPending() {
            deferred?.let { d ->
                if (!d.isCompleted) {
                    d.completeExceptionally(CancellationException("Authorization cancelled by user"))
                }
            }
        }

        fun reset() {
            deferred = null
            expectedState = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        Timber.tag(TAG).i("OAuthActivity: intent=%s", intent?.action)

        if (deferred == null || expectedState == null) {
            Timber.tag(TAG).w("OAuthActivity: no pending authorization, ignoring")
            finish()
            return
        }

        val uri = intent?.data ?: run {
            Timber.tag(TAG).w("OAuthActivity: no URI in intent")
            finish()
            return
        }

        val code = uri.getQueryParameter("code")
        val state = uri.getQueryParameter("state") ?: ""
        val error = uri.getQueryParameter("error")

        // Validate state before completing the deferred, even on errors,
        // to prevent malicious apps from sending forged intents.
        val expected = expectedState
        if (expected != null && state != expected) {
            Timber.tag(TAG).w(
                "OAuthActivity: state mismatch (expected=%s, got=%s)",
                expected.take(8),
                state.take(8),
            )
            deferred?.completeExceptionally(DiscordAuthException.StateMismatch())
            finish()
            return
        }

        if (error != null) {
            Timber.tag(TAG).w("OAuthActivity: error=%s", error)
            deferred?.completeExceptionally(
                DiscordAuthException.UserCancelled("Authorization denied: $error"),
            )
            finish()
            return
        }

        if (code == null) {
            Timber.tag(TAG).w("OAuthActivity: missing code")
            deferred?.completeExceptionally(
                DiscordAuthException.InvalidGrant("Missing authorization code"),
            )
            finish()
            return
        }

        Timber.tag(TAG).i("OAuthActivity: received code (length=%d)", code.length)
        deferred?.complete(AuthCodeResult(code = code, state = state))
        finish()
    }
}
