package com.metrolist.shared.utils

import com.metrolist.shared.BuildConfig

actual object Logger {
    private val enabled = BuildConfig.DEBUG

    actual fun d(
        tag: String,
        message: String,
    ) {
        if (!enabled) return
        LogBridge.sink?.invoke("DEBUG", tag, message, null)
    }

    actual fun i(
        tag: String,
        message: String,
    ) {
        if (!enabled) return
        LogBridge.sink?.invoke("INFO", tag, message, null)
    }

    actual fun w(
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        if (!enabled) return
        LogBridge.sink?.invoke("WARN", tag, message, throwable)
    }

    actual fun e(
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        if (!enabled) return
        LogBridge.sink?.invoke("ERROR", tag, message, throwable)
    }
}
