package com.metrolist.android.utils

import android.content.res.Configuration
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomotiveDeviceTest {
    @Test
    fun automotiveFeatureIdentifiesAutomotiveDevice() {
        assertTrue(isAndroidAutomotive(hasAutomotiveFeature = true, currentModeType = Configuration.UI_MODE_TYPE_NORMAL))
    }

    @Test
    fun carModeIdentifiesConnectedCar() {
        assertTrue(isAndroidAutomotive(hasAutomotiveFeature = false, currentModeType = Configuration.UI_MODE_TYPE_CAR))
    }

    @Test
    fun normalDeviceIsNotAutomotive() {
        assertFalse(isAndroidAutomotive(hasAutomotiveFeature = false, currentModeType = Configuration.UI_MODE_TYPE_NORMAL))
    }
}
