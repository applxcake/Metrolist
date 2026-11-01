package com.metrolist.shared.utils

import java.util.Locale

/** Updated by each host before it applies an app display language. */
object SystemLocale {
    @Volatile
    var current: Locale = Locale.getDefault()
}

internal actual fun systemCountryCode(): String = SystemLocale.current.country
