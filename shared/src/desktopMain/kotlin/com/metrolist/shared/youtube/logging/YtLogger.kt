package com.metrolist.shared.youtube.logging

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
        println("W/$tag: $message")
    }

    actual fun e(
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        println("E/$tag: $message")
        throwable?.printStackTrace()
    }
}
