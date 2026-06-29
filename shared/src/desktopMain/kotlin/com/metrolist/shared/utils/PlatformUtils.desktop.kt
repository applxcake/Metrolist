package com.metrolist.shared.utils

import kotlin.system.exitProcess

actual fun restartApp() {
    exitProcess(0)
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()
