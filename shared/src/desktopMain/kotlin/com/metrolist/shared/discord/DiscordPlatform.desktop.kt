package com.metrolist.shared.discord

import java.util.Locale

actual fun getSystemLocale(): String = Locale.getDefault().toString()
