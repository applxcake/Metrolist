package com.metrolist.shared.utils

import java.util.Locale

internal actual fun systemCountryCode(): String = Locale.getDefault().country
