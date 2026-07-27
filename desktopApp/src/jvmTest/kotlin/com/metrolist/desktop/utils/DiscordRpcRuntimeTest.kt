package com.metrolist.desktop.utils

import dev.firstdark.rpc.DiscordRpc
import kotlin.test.Test
import kotlin.test.assertNotNull

class DiscordRpcRuntimeTest {
    @Test
    fun runtimeDependenciesAreAvailable() {
        assertNotNull(DiscordRpc())
    }
}
