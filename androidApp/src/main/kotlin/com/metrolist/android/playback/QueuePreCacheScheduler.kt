package com.metrolist.android.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

internal class QueuePreCacheScheduler(
    private val scope: CoroutineScope,
) {
    private var cacheJob: Job? = null
    private var cacheRequest: (suspend () -> Unit)? = null
    private var preparations = 0

    fun schedule(cache: suspend () -> Unit) {
        cacheRequest = cache
        if (preparations == 0 && cacheJob?.isActive != true) startCache()
    }

    suspend fun <T> prepare(preparation: suspend () -> T): T {
        preparations++
        val interruptedCache = cacheJob
        try {
            interruptedCache?.cancelAndJoin()
            return preparation()
        } finally {
            preparations--
            if (preparations == 0) startCache()
        }
    }

    fun cancel() {
        cacheRequest = null
        cacheJob?.cancel()
    }

    private fun startCache() {
        val request = cacheRequest ?: return
        cacheJob =
            scope.launch {
                try {
                    request()
                } finally {
                    cacheJob = null
                    if (preparations == 0) {
                        if (cacheRequest === request) cacheRequest = null
                        startCache()
                    }
                }
            }
    }
}
