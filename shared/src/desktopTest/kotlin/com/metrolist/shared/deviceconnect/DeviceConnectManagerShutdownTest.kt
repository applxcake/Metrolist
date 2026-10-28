package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackNetworkState
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class DeviceConnectManagerShutdownTest {
    @Test
    fun oldEnabledInstallationRequiresDevtoolsOptInAndRevocationClosesTheServer() =
        runBlocking {
            val settings = Settings(MapSettings()).apply { deviceConnectEnabled = true }
            val manager = testManager(settings)
            try {
                manager.restoreIfEnabled(Unit)
                manager.enable(Unit)
                assertFalse(manager.state.value.serverRunning)
                assertTrue(settings.deviceConnectEnabled)
                assertFalse(manager.remote.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))

                settings.setDevtoolsEnabled(true)
                assertFalse(manager.state.value.serverRunning)
                settings.deviceConnectExperimentalEnabled = true
                assertTrue(settings.deviceConnectAvailable)
                withTimeout(5.seconds) { manager.state.first { it.serverRunning } }
                val playback = ShutdownPlaybackPort()
                manager.remote.attach(playback)
                settings.deviceConnectExperimentalEnabled = false
                withTimeout(5.seconds) { manager.state.first { !it.serverRunning } }
                assertTrue(playback.state.playing)
                assertTrue(settings.deviceConnectEnabled)

                settings.deviceConnectExperimentalEnabled = true
                withTimeout(5.seconds) { manager.state.first { it.serverRunning } }
                settings.setDevtoolsEnabled(false)
                withTimeout(5.seconds) { manager.state.first { !it.serverRunning } }
                assertFalse(settings.deviceConnectExperimentalEnabled)
                assertTrue(settings.deviceConnectEnabled)
                assertFalse(manager.remote.isActive)
                assertFalse(manager.remote.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                assertTrue(
                    manager.state.value.pairingRequests
                        .isEmpty(),
                )
            } finally {
                manager.release()
            }
        }

    @Test
    fun enabledManagerWithNoPeersDoesNotRepeatNetworkMaintenance() =
        runBlocking {
            val addresses = AtomicInteger()
            val manager =
                DeviceConnectManager(
                    settings = optedInSettings(),
                    identityProvider = ::testIdentity,
                    localInfoProvider = { DeviceInfoPayload("idle-device", "Idle", "Test") },
                    localAddressProvider = {
                        addresses.incrementAndGet()
                        emptySet()
                    },
                )
            try {
                manager.enable(Unit)
                val initial = addresses.get()
                delay(5_250)
                assertTrue(
                    manager.state.value.peers
                        .isEmpty(),
                )
                assertEquals(initial, addresses.get())
            } finally {
                manager.release()
            }
        }

    @Test
    fun releasesEnabledDesktopManagerPromptly() =
        runBlocking {
            val settings = optedInSettings()
            val manager = testManager(settings)
            var released = false
            val elapsed =
                try {
                    measureTime {
                        manager.enable(Unit)
                        assertTrue(settings.deviceConnectEnabled)
                        manager.release()
                        released = true
                    }
                } finally {
                    if (!released) manager.release()
                }

            assertTrue(elapsed < 5.seconds, "Device Connect release took $elapsed")
        }

    @Test
    fun disablingDeviceConnectPreservesLocalPlaybackAndReleasesControls() =
        runBlocking {
            val settings = optedInSettings()
            val manager = testManager(settings)
            val playback = ShutdownPlaybackPort()
            try {
                manager.enable(Unit)
                manager.remote.attach(playback)

                manager.disable()
                withTimeout(5.seconds) { manager.state.first { !it.enabled } }

                assertTrue(playback.state.playing)
                assertFalse(manager.remote.isActive)
                assertFalse(manager.remote.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
            } finally {
                manager.release()
            }
        }

    @Test
    fun renamingEnabledDeviceRestartsDiscoveryWithTheLatestName() =
        runBlocking {
            val settings = optedInSettings()
            val manager =
                DeviceConnectManager(
                    settings = settings,
                    identityProvider = ::testIdentity,
                    localInfoProvider = {
                        DeviceInfoPayload(
                            "local-device",
                            settings.deviceConnectDeviceName.ifBlank { "Local" },
                            "Test",
                        )
                    },
                )
            try {
                manager.enable(Unit)
                withTimeout(5.seconds) {
                    manager.state.first { state ->
                        state.log.count { it.message == "Service discovery started." } == 1
                    }
                }

                manager.updateDeviceName("Renamed")

                withTimeout(5.seconds) {
                    manager.state.first { state ->
                        state.localDeviceName == "Renamed" &&
                            state.log.count { it.message == "Service discovery started." } == 2
                    }
                }
                Unit
            } finally {
                manager.release()
            }
        }

    @Test
    fun renamingDuringStartupRestartsDiscoveryWithLatestName() =
        runBlocking {
            val settings = optedInSettings()
            val startupCaptured = CountDownLatch(1)
            val resumeStartup = CountDownLatch(1)
            val manager =
                DeviceConnectManager(
                    settings = settings,
                    identityProvider = ::testIdentity,
                    localInfoProvider = {
                        val info =
                            DeviceInfoPayload(
                                "local-device",
                                settings.deviceConnectDeviceName.ifBlank { "Local" },
                                "Test",
                            )
                        if (startupCaptured.count > 0) {
                            startupCaptured.countDown()
                            check(resumeStartup.await(5, TimeUnit.SECONDS))
                        }
                        info
                    },
                )
            val startup = async(Dispatchers.Default) { manager.enable(Unit) }
            try {
                assertTrue(startupCaptured.await(5, TimeUnit.SECONDS))
                manager.updateDeviceName("Renamed")
                resumeStartup.countDown()
                startup.await()

                withTimeout(5.seconds) {
                    manager.state.first { state ->
                        state.localDeviceName == "Renamed" &&
                            state.log.count { it.message == "Service discovery started." } == 2
                    }
                }
                Unit
            } finally {
                resumeStartup.countDown()
                startup.cancel()
                manager.release()
            }
        }

    @Test
    fun networkAddressChangeRebindsDiscovery() =
        runBlocking {
            val settings = optedInSettings()
            val addresses = AtomicReference(setOf("192.168.1.20"))
            val manager =
                DeviceConnectManager(
                    settings = settings,
                    identityProvider = ::testIdentity,
                    localInfoProvider = { DeviceInfoPayload("local-device", "Local", "Test") },
                    localAddressProvider = addresses::get,
                )
            try {
                manager.enable(Unit)
                assertTrue(manager.state.value.localAddress in addresses.get())

                addresses.set(setOf("192.168.1.20", "192.168.2.20"))
                PlaybackNetworkStateStore.publish(PlaybackNetworkState("changed-addresses"))
                withTimeout(12.seconds) {
                    manager.state.first { state ->
                        state.localAddress in addresses.get() &&
                            state.log.count { it.message == "Service discovery started." } >= 2
                    }
                }
                Unit
            } finally {
                manager.release()
            }
        }

    @Test
    fun desiredSettingControlsPermissionRestoreAndReleasePreservesIt() =
        runBlocking {
            val settings = optedInSettings()
            val manager = testManager(settings)
            var released = false
            try {
                manager.restoreIfEnabled(Unit, canUseLocalNetwork = false)
                assertFalse(manager.state.value.requiresPermission)

                settings.deviceConnectEnabled = true
                manager.restoreIfEnabled(Unit, canUseLocalNetwork = false)
                assertTrue(manager.state.value.requiresPermission)
                assertFalse(manager.state.value.enabled)

                manager.disable()
                assertFalse(settings.deviceConnectEnabled)

                settings.deviceConnectEnabled = true
                manager.release()
                released = true
                assertTrue(settings.deviceConnectEnabled)
            } finally {
                if (!released) manager.release()
            }
        }

    @Test
    fun restoreStartsOnlyWhenSaved() =
        runBlocking {
            val settings = optedInSettings()
            val manager = testManager(settings)
            try {
                manager.restoreIfEnabled(Unit)
                assertFalse(manager.state.value.serverRunning)

                settings.deviceConnectEnabled = true
                manager.restoreIfEnabled(Unit)
                assertTrue(manager.state.value.enabled)
                assertTrue(manager.state.value.serverRunning)
            } finally {
                manager.release()
            }
        }

    @Test
    fun discoveryFailureIsVisibleAndClearedOnShutdown() =
        runBlocking {
            val manager = testManager(optedInSettings())
            try {
                manager.enable(null)
                assertTrue(manager.state.value.serverRunning)
                assertTrue(manager.state.value.discoveryFailed)
                manager.disable()
                withTimeout(5.seconds) { manager.state.first { !it.serverRunning } }
                assertFalse(manager.state.value.discoveryFailed)
            } finally {
                manager.release()
            }
        }

    @Test
    fun bindFailureDoesNotPublishRunningState() =
        runBlocking {
            val settings = optedInSettings()
            ServerSocket(0).use { occupied ->
                val manager =
                    DeviceConnectManager(
                        settings = settings,
                        identityProvider = ::testIdentity,
                        localInfoProvider = { DeviceInfoPayload("local-device", "Local", "Test") },
                        requestedServerPort = occupied.localPort,
                    )
                try {
                    manager.enable(Unit)
                    assertTrue(settings.deviceConnectEnabled)
                    assertFalse(manager.state.value.enabled)
                    assertFalse(manager.state.value.serverRunning)
                    assertTrue(manager.state.value.serverFailed)
                    occupied.close()
                    manager.enable(Unit)
                    assertTrue(manager.state.value.serverRunning)
                    assertFalse(manager.state.value.serverFailed)
                } finally {
                    manager.release()
                }
            }
        }

    @Test
    fun startupFailureKeepsEnabledIntent() =
        runBlocking {
            val settings = optedInSettings()
            val manager =
                DeviceConnectManager(
                    settings = settings,
                    identityProvider = ::testIdentity,
                    localInfoProvider = {
                        assertTrue(settings.deviceConnectEnabled)
                        error("forced startup failure")
                    },
                )
            try {
                assertFailsWith<IllegalStateException> { manager.enable(Unit) }
                assertTrue(settings.deviceConnectEnabled)
                assertFalse(manager.state.value.enabled)
                assertFalse(manager.state.value.serverRunning)
            } finally {
                manager.release()
            }
        }
}

private fun optedInSettings() =
    Settings(MapSettings()).apply {
        setDevtoolsEnabled(true)
        deviceConnectExperimentalEnabled = true
    }

private fun testManager(settings: Settings) =
    DeviceConnectManager(
        settings = settings,
        identityProvider = ::testIdentity,
        localInfoProvider = { DeviceInfoPayload("local-device", "Local", "Test") },
    )

private fun testIdentity() = AccountIdentitySnapshot("", "", anonymous = true, resolved = true)

private class ShutdownPlaybackPort : DeviceConnectPlaybackPort {
    var state = DcLocalPlaybackState(playing = true)

    override suspend fun snapshot(): DcLocalPlaybackState = state

    override suspend fun apply(
        snapshot: DcPlaybackSnapshot,
        positionMs: Long,
        shouldCommit: () -> Boolean,
    ) {
        if (shouldCommit()) state = snapshot.playback.copy(positionMs = positionMs)
    }

    private var controlling = false

    override suspend fun setControllerPlayback(playback: DcLocalPlaybackState?) {
        if (playback != null || controlling) state = playback ?: state.copy(playing = false)
        controlling = playback != null
    }

    override suspend fun setPlaying(playing: Boolean) {
        state = state.copy(playing = playing)
    }

    override suspend fun seekTo(positionMs: Long) {
        state = state.copy(positionMs = positionMs)
    }

    override suspend fun setSpeed(speed: Float) {
        state = state.copy(speed = speed)
    }

    override suspend fun setAudioOutputEnabled(enabled: Boolean) = Unit
}
