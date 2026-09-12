package com.metrolist.shared.auth

import com.metrolist.innertubex.models.AccountInfo
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.russhwolf.settings.MapSettings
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
