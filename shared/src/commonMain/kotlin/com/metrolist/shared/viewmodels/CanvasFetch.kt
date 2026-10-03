package com.metrolist.shared.viewmodels

import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal fun CoroutineScope.launchCanvasFetch(block: suspend CoroutineScope.() -> Unit) =
    launch {
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.w("Canvas", "Canvas lookup failed", error)
        }
    }
