package com.metrolist.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GlobalPlaybackStatusStrip(state: GlobalPlaybackStatus?) {
    val visible = state != null
    LaunchedEffect(state?.id, state?.expiresAtElapsedMillis) {
        val expiresAt = state?.expiresAtElapsedMillis ?: return@LaunchedEffect
        delay((expiresAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
        GlobalPlaybackStatusCoordinator.expire(state.id)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val current = state ?: return@AnimatedVisibility
        val label = stringResource(current.labelRes())
        val transientProgress = remember(current.id) { Animatable(0f) }
        LaunchedEffect(current.id, current.expiresAtElapsedMillis) {
            val expiresAt = current.expiresAtElapsedMillis ?: return@LaunchedEffect
            transientProgress.animateTo(
                targetValue = 1f,
                animationSpec =
                    tween(
                        durationMillis = (expiresAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L).toInt(),
                        easing = LinearEasing,
                    ),
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .consumeWindowInsets(WindowInsets.statusBars)
                    .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            if (current.expiresAtElapsedMillis == null) {
                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
            } else {
                LinearWavyProgressIndicator(
                    progress = { transientProgress.value },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                )
            }
        }
    }
}

private fun GlobalPlaybackStatus.labelRes(): Int =
    when (kind) {
        GlobalPlaybackStatusKind.Offline -> R.string.playback_status_offline
        GlobalPlaybackStatusKind.Refreshing -> R.string.playback_status_refreshing
        GlobalPlaybackStatusKind.Recovering -> R.string.playback_status_recovering
        GlobalPlaybackStatusKind.Recovered -> R.string.playback_status_recovered
        GlobalPlaybackStatusKind.Connected -> R.string.playback_status_connected
        GlobalPlaybackStatusKind.Failed -> R.string.playback_status_failed
    }
