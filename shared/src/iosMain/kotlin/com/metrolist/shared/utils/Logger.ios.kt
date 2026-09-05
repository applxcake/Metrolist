package com.metrolist.shared.utils

import com.metrolist.shared.BuildConfig

actual object Logger {
    private val enabled = BuildConfig.DEBUG

    actual fun d(
        tag: String,
        message: String,
    ) {
        if (!enabled) return
        println("D/$tag: $message")
    }

    actual fun i(
        tag: String,
        message: String,
    ) {
        if (!enabled) return
        println("I/$tag: $message")
    }

    actual fun w(
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        if (!enabled) return
        println("W/$tag: $message")
        throwable?.printStackTrace()
    }

    actual fun e(
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        if (!enabled) return
        println("E/$tag: $message")
        throwable?.printStackTrace()
    }
}
