package com.metrolist.shared.ui.navigation

import androidx.compose.runtime.compositionLocalOf

val LocalRootContentActive = compositionLocalOf { true }

/** True while an opaque surface (the expanded player, picture-in-picture) fully covers the navigation content. */
val LocalContentObscured = compositionLocalOf { false }
