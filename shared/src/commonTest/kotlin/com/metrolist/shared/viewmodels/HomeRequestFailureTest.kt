package com.metrolist.shared.viewmodels

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.supervisorScope
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HomeRequestFailureTest {
    @Test
    fun homeRequestsUseBackgroundDispatcher() =
        runBlocking {
            assertEquals(
                Dispatchers.Default,
                homeRequestResult { currentCoroutineContext()[ContinuationInterceptor] }.getOrThrow(),
            )
        }

    @Test
    fun failedParallelBrowseDoesNotCrashTheSupervisor() =
        runBlocking {
            supervisorScope {
                val request = async { homeRequestResult<Int> { error("browse failed") } }
                assertEquals("browse failed", request.await().exceptionOrNull()?.message)
            }
        }

    @Test
    fun cancelledBrowseIsNotConvertedToAnEmptySection() =
        runBlocking<Unit> {
            assertFailsWith<CancellationException> {
                homeRequestResult<Int> { throw CancellationException("cancelled") }
            }
        }
}
