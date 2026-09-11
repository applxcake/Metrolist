package com.metrolist.desktop.deviceconnect

import com.metrolist.shared.deviceconnect.DeviceConnectManager

object DesktopDeviceConnect {
    val manager = DeviceConnectManager(serverPort = DEVICE_CONNECT_PORT)
}

private const val DEVICE_CONNECT_PORT = 4321
