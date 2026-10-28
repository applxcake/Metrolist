package com.metrolist.shared.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class LoggerBridgeTest {
    @Test
    fun sharedDiagnosticsReachTheDesktopPolicyForEverySeverity() {
        val previous = LogBridge.sink
        val levels = mutableListOf<String>()
        try {
            LogBridge.sink = { level, _, _, _ -> levels += level }
            Logger.d("Test", "Debug")
            Logger.i("Test", "Info")
            Logger.w("Test", "Warning")
            Logger.e("Test", "Error")
            assertEquals(listOf("DEBUG", "INFO", "WARN", "ERROR"), levels)
        } finally {
            LogBridge.sink = previous
        }
    }
}
