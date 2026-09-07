package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class DeviceConnectManagerShutdownTest {
    @Test
    fun releasesEnabledDesktopManagerPromptly() =
        runBlocking {
            val settings = Settings(MapSettings())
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
    fun desiredSettingControlsPermissionRestoreAndReleasePreservesIt() =
        runBlocking {
            val settings = Settings(MapSettings())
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
            val settings = Settings(MapSettings())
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
    fun startupFailureKeepsEnabledIntent() =
        runBlocking {
            val settings = Settings(MapSettings())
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

private fun testManager(settings: Settings) =
    DeviceConnectManager(
        settings = settings,
        identityProvider = ::testIdentity,
        localInfoProvider = { DeviceInfoPayload("local-device", "Local", "Test") },
    )

private fun testIdentity() = AccountIdentitySnapshot("", "", anonymous = true, resolved = true)
