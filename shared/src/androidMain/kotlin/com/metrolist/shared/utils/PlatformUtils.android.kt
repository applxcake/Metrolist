package com.metrolist.shared.utils

actual fun restartApp() {
    // Platform-specific restart logic
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()
