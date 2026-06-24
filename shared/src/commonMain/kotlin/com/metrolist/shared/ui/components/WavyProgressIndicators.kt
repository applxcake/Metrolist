/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ContainedLoadingIndicator as M3ContainedLoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Contained loading indicator using the Material3 Expressive component.
 * Shows a circular spinner with a track circle behind it.
 * Delegates to the platform's M3E ContainedLoadingIndicator.
 */
@Composable
fun ContainedLoadingIndicator(
    modifier: Modifier = Modifier,
) {
    M3ContainedLoadingIndicator(
        modifier = modifier,
    )
}

/**
 * Full-screen loading state with a contained loading indicator centered.
 */
@Composable
fun LoadingScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        M3ContainedLoadingIndicator()
    }
}

/**
 * Wavy circular progress indicator used for song interval display.
 * Shows a pulsing/wavy animated ring around the interval indicator.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WavyCircularProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
    trackColor: androidx.compose.ui.graphics.Color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
) {
    androidx.compose.material3.CircularWavyProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color,
        trackColor = trackColor,
    )
}
