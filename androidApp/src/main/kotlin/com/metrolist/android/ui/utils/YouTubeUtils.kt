/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.utils

fun String.resize(): String {
    val regex = "=[swh]\\d+.*".toRegex()

    return this.replace(regex, "=s1200-c-rj")
}
