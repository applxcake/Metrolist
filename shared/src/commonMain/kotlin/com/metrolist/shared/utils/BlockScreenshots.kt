package com.metrolist.shared.utils

import androidx.compose.runtime.Composable

/**
 * Blocks screenshots and prevents the screen content from appearing in
 * the recents thumbnail / non-secure displays while the calling composable
 * is in the composition. No-op on platforms that do not need it.
 */
@Composable
expect fun BlockScreenshots()
