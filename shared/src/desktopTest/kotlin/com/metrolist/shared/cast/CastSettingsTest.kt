package com.metrolist.shared.cast

import androidx.compose.runtime.snapshots.Snapshot
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class CastSettingsTest {
    @Test
    fun disabledCastNeverCreatesDiscoveryOrConnectsAnyProtocol() =
        runBlocking {
            val settings = Settings(MapSettings()).apply { castEnabled = false }
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            var discoveryCreations = 0
            val manager =
                JvmCastManager(
                    scope = scope,
                    discoveryFactory = {
                        discoveryCreations++
                        error("Disabled discovery was initialized")
                    },
                    localAddresses = { error("Disabled discovery queried network interfaces") },
                    appVersion = "test",
                    settings = settings,
                )
            try {
                manager.startDiscovery()
                val media =
                    CastMedia(
                        "test",
                        null,
                        PlaybackResource(
                            "id",
                            "https://example.invalid/audio",
                            emptyMap(),
                            null,
                            Instant.DISTANT_FUTURE,
                        ),
                        1000L,
                    )
                CastProtocol.entries.forEach { protocol ->
                    assertFalse(manager.cast(CastDevice("id", "test", protocol, "invalid", 0), media, 0L, true, 1f))
                }
                assertEquals(0, discoveryCreations)
                assertEquals(CastState(), manager.state.value)
                assertTrue(manager.devices.value.isEmpty())
            } finally {
                manager.release()
                scope.cancel()
            }
        }

    @Test
    fun disablingStopsDiscoveryClearsDevicesAndAllowsLaterReenable() =
        runBlocking {
            val settings = Settings(MapSettings())
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var started = CompletableDeferred<Unit>()
            val stopped = CompletableDeferred<Unit>()
            val discovery =
                object : MdnsCastDiscovery {
                    override fun start(
                        onDeviceFound: (CastDevice) -> Unit,
                        onDeviceLost: (String) -> Unit,
                    ) {
                        onDeviceFound(CastDevice("id", "test", CastProtocol.SONOS, "invalid", 0))
                        started.complete(Unit)
                    }

                    override fun stop() {
                        stopped.complete(Unit)
                    }
                }
            val manager = JvmCastManager(scope, { discovery }, { emptyList() }, "test", settings)
            try {
                manager.startDiscovery()
                withTimeout(5000) { started.await() }
                assertEquals(1, manager.devices.value.size)
                settings.castEnabled = false
                Snapshot.sendApplyNotifications()
                withTimeout(5000) { stopped.await() }
                // release the observer's remaining cleanup before restarting discovery.
                withTimeout(5000) {
                    manager.devices.first { it.isEmpty() }
                }
                manager.startDiscovery()
                assertTrue(manager.devices.value.isEmpty())
                settings.castEnabled = true
                Snapshot.sendApplyNotifications()
                started = CompletableDeferred()
                manager.startDiscovery()
                withTimeout(5000) { started.await() }
                assertEquals(1, manager.devices.value.size)
            } finally {
                manager.release()
                scope.cancel()
            }
        }
}
