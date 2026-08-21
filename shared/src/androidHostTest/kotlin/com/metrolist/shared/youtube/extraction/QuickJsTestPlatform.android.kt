package com.metrolist.shared.youtube.extraction

import org.junit.Assume.assumeTrue

internal actual fun assumeQuickJsAvailable() {
    assumeTrue("QuickJS native libraries are unavailable in Android host tests", false)
}
