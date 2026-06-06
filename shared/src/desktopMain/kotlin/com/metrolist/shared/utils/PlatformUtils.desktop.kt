package com.metrolist.shared.utils

actual fun restartApp() {
    System.exit(0)
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()
