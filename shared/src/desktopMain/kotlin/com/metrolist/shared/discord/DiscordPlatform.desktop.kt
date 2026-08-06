package com.metrolist.shared.discord

import java.util.Locale

actual fun getSystemLocale(): String = Locale.getDefault().toString()

actual val platformOs: String = "Windows"
actual val platformBrowser: String = "Discord Windows"
actual val platformDevice: String = "Metrolist Desktop"
actual val platformOsVersion: String = System.getProperty("os.version")
actual val platformOsSdkVersion: String = "10.0"
actual val platformUserAgent: String = "Discord-Windows/314013;RNA"
