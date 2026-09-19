package com.metrolist.desktop.youtube

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.milliseconds

class DesktopPageBoundTokenRuntimeTest {
    @Test
    fun failedInitializationRemainsUnavailableAfterHostDisposal() =
        runBlocking {
            val runtime = DesktopPageBoundTokenRuntime()
            runtime.failInitialization(IllegalStateException("Host setup failed"))
            runtime.detach()
            assertFalse(runtime.available)
            assertFalse(runtime.requested.value)
            withTimeout(1_000.milliseconds) {
                assertFailsWith<IllegalStateException> { runtime.evaluate("unused") }
                runtime.reset()
            }
        }
}
