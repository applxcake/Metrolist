package com.metrolist.shared.ui.utils

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, application = Application::class, sdk = [33])
class DevicePerformanceTest {
    @Test
    fun classificationIsSharedAcrossCallSitesAndContexts() {
        var systemQueries = 0

        fun context() =
            object : ContextWrapper(RuntimeEnvironment.getApplication()) {
                override fun getApplicationContext(): Context = this

                override fun getSystemService(name: String): Any? {
                    if (name == Context.ACTIVITY_SERVICE) systemQueries++
                    return super.getSystemService(name)
                }
            }
        val initial = isLowEndDevice(context())
        repeat(100) { assertEquals(initial, shouldReduceVisualEffects(context())) }
        assertTrue(systemQueries <= 1)
    }

    @Test
    fun physicalMemorySeparatesDevicesWithTheSameAppHeapLimit() {
        val gib = 1024L * 1024 * 1024
        assertTrue(isLowEndHardware(false, (2.8 * gib).toLong())) // Redmi 9A, despite isLowRamDevice=false.
        assertTrue(isLowEndHardware(false, 4 * gib))
        assertFalse(isLowEndHardware(false, 12 * gib)) // A 192 MB app heap does not downgrade a flagship.
        assertFalse(isLowEndHardware(false, 16 * gib))
        assertTrue(isLowEndHardware(true, 6 * gib))
        assertFalse(isLowEndHardware(false, 0)) // An unavailable measurement is not evidence of low memory.
    }
}
