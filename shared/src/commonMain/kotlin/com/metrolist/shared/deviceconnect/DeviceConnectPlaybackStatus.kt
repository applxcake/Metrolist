package com.metrolist.shared.deviceconnect

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.device_connect_sync_active
import com.metrolist.shared.generated.resources.device_connect_sync_conflict
import com.metrolist.shared.generated.resources.device_connect_sync_stale_queue
import com.metrolist.shared.generated.resources.device_connect_sync_too_large
import com.metrolist.shared.generated.resources.listen_together_blocked_by_host
import com.metrolist.shared.generated.resources.listen_together_error
import com.metrolist.shared.generated.resources.unavailable
import org.jetbrains.compose.resources.stringResource

@Composable
fun DeviceConnectPlaybackStatus(state: DcSyncState) {
    val resource =
        when (state.error) {
            DcSyncError.CONFLICT, DcSyncError.ROOM_ACTIVE -> {
                Res.string.device_connect_sync_conflict
            }

            DcSyncError.NOT_ALLOWED -> {
                Res.string.listen_together_blocked_by_host
            }

            DcSyncError.STALE_QUEUE -> {
                Res.string.device_connect_sync_stale_queue
            }

            DcSyncError.TOO_LARGE -> {
                Res.string.device_connect_sync_too_large
            }

            DcSyncError.UNAVAILABLE -> {
                Res.string.unavailable
            }

            DcSyncError.INVALID_MESSAGE -> {
                Res.string.listen_together_error
            }

            null -> {
                when {
                    state.sessionId == null -> return
                    !state.playbackAvailable -> Res.string.unavailable
                    else -> Res.string.device_connect_sync_active
                }
            }
        }
    Text(
        text = stringResource(resource),
        style = MaterialTheme.typography.bodySmall,
        color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}
