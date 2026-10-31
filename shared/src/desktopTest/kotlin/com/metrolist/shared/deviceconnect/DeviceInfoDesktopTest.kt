package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.OsUtil
import com.russhwolf.settings.MapSettings
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceInfoDesktopTest {
    private val settings = Settings(MapSettings())

    @BeforeTest
    fun setUp() {
        settings.deviceConnectDeviceId = "test-device"
        Settings.replaceSharedForTest(settings)
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun linuxDefaultNameMatchesTheKernelHostname() {
        if (!OsUtil.isLinux) return
        assertEquals(Files.readString(Path.of("/proc/sys/kernel/hostname")).trim(), getDefaultDeviceName())
    }

    @Test
    fun hostnameIsUsedOnlyForTheDefaultName() {
        val defaultName = getDefaultDeviceName()
        val info = buildLocalDeviceInfo(DeviceConnectDeviceType.DESKTOP)
        assertEquals(defaultName, info.deviceName)
        assertEquals(getDeviceModelString(), info.model)
        assertEquals("test-device", info.deviceId)
        assertEquals("desktop", info.deviceType)
        assertEquals("", settings.deviceConnectDeviceName)

        settings.deviceConnectDeviceName = "Living room"
        assertEquals("Living room", buildLocalDeviceInfo().deviceName)

        settings.deviceConnectDeviceName = ""
        assertEquals(defaultName, buildLocalDeviceInfo().deviceName)

        settings.deviceConnectDeviceName = " \t "
        assertEquals(defaultName, buildLocalDeviceInfo().deviceName)
    }

    @Test
    fun hostnameResolutionPreservesTheNameAndHandlesUnavailableNames() {
        assertEquals("music-workstation", resolveDesktopDeviceName { "music-workstation" })
        assertEquals(getDeviceModelString(), resolveDesktopDeviceName { "" })
        assertEquals(getDeviceModelString(), resolveDesktopDeviceName { " \t " })
        assertEquals(getDeviceModelString(), resolveDesktopDeviceName { error("OS lookup failed") })
        assertEquals(getDeviceModelString(), resolveDesktopDeviceName { throw UnsatisfiedLinkError() })
    }
}
