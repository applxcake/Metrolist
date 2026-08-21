package com.metrolist.shared.utils

import kotlin.system.exitProcess

actual fun restartApp() {
    exitProcess(0)
}

actual fun getUrlHost(url: String): String? = runCatching { java.net.URI(url).host }.getOrNull()
