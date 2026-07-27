/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.runtime.compositionLocalOf

// CompositionLocal for settings search query - defined here for settings screens to access
val LocalSettingsSearchQuery = compositionLocalOf { "" }
