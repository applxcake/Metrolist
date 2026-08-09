package com.metrolist.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkInspectorBypassTest {
    @Test
    fun bypassesSignedMediaHosts() {
        assertTrue(shouldBypassNetworkInspector("rr2---sn.example.googlevideo.com", "/videoplayback"))
        assertTrue(shouldBypassNetworkInspector("googlevideo.com", "/videoplayback"))
        assertFalse(shouldBypassNetworkInspector("notgooglevideo.com", "/videoplayback"))
    }
}
