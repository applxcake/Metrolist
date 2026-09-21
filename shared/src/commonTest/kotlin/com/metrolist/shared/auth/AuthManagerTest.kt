package com.metrolist.shared.auth

import com.metrolist.innertubex.models.AccountInfo
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AuthManagerTest {
    @Test
    fun staleAccountDiscoveryCannotOverwriteANewerProfile() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val previous = GlobalInnerTube.instance.sessionSnapshot()
            val auth = AuthManager()
            try {
                auth.saveCredentials(
                    "SAPISID=shared",
                    "old-visitor",
                    "old-sync",
                    AccountInfo("Old account", "old@example.invalid", "@old", "old-avatar"),
                    "1",
                )
                val response = CompletableDeferred<AccountInfo?>()
                val fetch = launch(start = CoroutineStart.UNDISPATCHED) { auth.fetchAndSaveAccountInfo { response.await() } }

                auth.saveCredentials(
                    "SAPISID=shared",
                    "new-visitor",
                    "new-sync",
                    AccountInfo("New account", "new@example.invalid", "@new", "new-avatar"),
                    "2",
                )
                response.complete(AccountInfo("Old response", "stale@example.invalid", "@stale", "stale-avatar"))
                fetch.join()

                assertEquals("New account", auth.accountName)
                assertEquals("new@example.invalid", auth.accountEmail)
                assertEquals("@new", auth.accountChannelHandle)
                assertEquals("new-avatar", auth.accountThumbnail)
            } finally {
                GlobalInnerTube.instance.replaceSession(
                    previous.cookie,
                    previous.visitorData,
                    previous.dataSyncId,
                    previous.authUser,
                    previous.useLoginForBrowse,
                )
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun cancelledAccountDiscoveryRestoresTheSessionAndCannotCompleteLogin() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val previous = GlobalInnerTube.instance.sessionSnapshot()
            val auth = AuthManager()
            try {
                auth.saveCredentials("SAPISID=persisted", "persisted-visitor", "persisted-sync", AccountInfo("", null, null, null), "0")
                for (cancelBeforeDiscovery in listOf(false, true)) {
                    var completed = false
                    var entered = false
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        if (cancelBeforeDiscovery) currentCoroutineContext().cancel()
                        auth.withTemporaryCredentials("SAPISID=temporary", "temporary-visitor", "temporary-sync", "1") {
                            entered = true
                            assertEquals("SAPISID=temporary", GlobalInnerTube.instance.cookie)
                            currentCoroutineContext().cancel()
                            emptyList<Unit>()
                        }
                        completed = true
                    }.join()
                    assertFalse(completed)
                    assertEquals(!cancelBeforeDiscovery, entered)
                    assertEquals("SAPISID=persisted", Settings.shared.innerTubeCookie)
                    assertEquals("SAPISID=persisted", GlobalInnerTube.instance.cookie)
                    assertEquals("persisted-visitor", GlobalInnerTube.instance.visitorData)
                    assertEquals("persisted-sync", GlobalInnerTube.instance.dataSyncId)
                    assertEquals("0", GlobalInnerTube.instance.authUser)
                }
            } finally {
                GlobalInnerTube.instance.replaceSession(
                    previous.cookie,
                    previous.visitorData,
                    previous.dataSyncId,
                    previous.authUser,
                    previous.useLoginForBrowse,
                )
                Settings.replaceSharedForTest(null)
            }
        }
}
