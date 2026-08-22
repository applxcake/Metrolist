package com.metrolist.shared.utils

// Desktop doesn't have easy access to AppLogger from shared without circular dependency or careful setup.
// For now, use simple println or bridge it.
actual object Logger {
    actual fun d(
        tag: String,
        message: String,
    ) {
        // Debug output is intentionally disabled on desktop.
    }

    actual fun i(
        tag: String,
        message: String,
    ) {
        println("[$tag] [INFO] $message")
    }

    actual fun w(
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        println("[$tag] [WARN] $message")
        throwable?.printStackTrace()
    }

    actual fun e(
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        println("[$tag] [ERROR] $message")
        throwable?.printStackTrace()
    }
}
