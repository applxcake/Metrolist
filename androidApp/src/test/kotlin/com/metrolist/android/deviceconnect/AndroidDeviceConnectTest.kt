package com.metrolist.android.deviceconnect

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AndroidDeviceConnectTest {
    @Test
    fun requiresLocalNetworkPermissionStartingAtApi37() {
        assertNull(deviceConnectLocalNetworkPermission(36))
        assertEquals(
            Manifest.permission.ACCESS_LOCAL_NETWORK,
            deviceConnectLocalNetworkPermission(37),
        )
    }
}
