package com.metrolist.shared.youtube.logging

import timber.log.Timber

actual object YtLogger {
    actual fun d(
        tag: String,
        message: String,
    ) {
        // Keep playback tracing silent by default; warnings/errors still surface.
    }

    actual fun w(
        tag: String,
        message: String,
    ) {
        Timber.tag(tag).w(message)
    }

    actual fun e(
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        if (throwable != null) {
            Timber.tag(tag).e(throwable, message)
        } else {
            Timber.tag(tag).e(message)
        }
    }
}
