package com.metrolist.shared.deviceconnect

import com.metrolist.shared.deviceconnect.DeviceConnectManager.PeerDevice
import com.metrolist.shared.deviceconnect.DeviceConnectManager.PeerState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DeviceConnectApprovalTest {
    @Test
    fun approvalSelectsOnlyTheDisplayedPendingConnectionEvenWhenDeviceIdsAndCodesMatch() {
        val displayed =
            PeerDevice(
                id = "claimed-peer-id",
                name = "Peer",
                host = "127.0.0.1",
                port = 8000,
                state = PeerState.APPROVAL_REQUIRED,
                pairingCode = "123456",
                connectionId = "incoming-1",
            )
        val duplicate = displayed.copy(connectionId = "incoming-2")
        assertEquals(listOf(displayed), listOf(displayed, duplicate).filter(displayed::matchesPendingApproval))
        assertFalse(displayed.matchesPendingApproval(displayed.copy(pairingCode = "654321")))
        assertFalse(displayed.matchesPendingApproval(displayed.copy(state = PeerState.DISCONNECTED)))
        assertFalse(displayed.matchesPendingApproval(displayed.copy(state = PeerState.CONNECTED)))
        assertFalse(displayed.copy(state = PeerState.DISCOVERED).matchesPendingApproval(displayed))
        assertFalse(displayed.copy(connectionId = null).matchesPendingApproval(displayed.copy(connectionId = null)))
    }
}
