package com.metrolist.android.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.FriendEntry
import com.metrolist.shared.viewmodels.relativeTimeText

private const val LASTFM_PRIVACY_SETTINGS_URL = "https://www.last.fm/settings/privacy"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeningActivitySheet(
    selfEntry: FriendEntry? = null,
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
    var activityEnabled by remember { mutableStateOf(Settings.shared.lastFmActivityEnabled) }
    var discordIntegration by remember { mutableStateOf(Settings.shared.enableDiscordIntegration) }
    val uriHandler = LocalUriHandler.current

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .padding(bottom = 32.dp)
                    .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = stringResource(R.string.lastfm_activity_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )

            Spacer(Modifier.height(16.dp))

            selfEntry?.let { entry ->
                entry.track?.let { track ->
                    entry.artist?.let { artist ->
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                        ) {
                            val timeText by remember(entry.isNowPlaying, entry.lastPlayedAtSeconds) {
                                derivedStateOf {
                                    if (entry.isNowPlaying) {
                                        ""
                                    } else {
                                        entry.lastPlayedAtSeconds?.let { seconds ->
                                            val nowSeconds = System.currentTimeMillis() / 1000
                                            val elapsed = nowSeconds - seconds
                                            relativeTimeText(elapsed)
                                        } ?: ""
                                    }
                                }
                            }

                            if (entry.isNowPlaying) {
                                Text(
                                    text = stringResource(R.string.lastfm_friend_listening_now),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else if (timeText.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.lastfm_friend_last_listened, timeText),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val albumCoverUrl = entry.albumCoverUrl
                                if (albumCoverUrl != null) {
                                    AsyncImage(
                                        url = albumCoverUrl,
                                        contentDescription = null,
                                        modifier =
                                            Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = artist,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                    }
                }
            }

            Material3SettingsGroup(
                items =
                    listOf(
                        Material3SettingsItem(
                            icon = MetrolistIcons.Filled.Visibility,
                            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            title = { Text(stringResource(R.string.lastfm_activity_enable_scrobbling)) },
                            description = { Text(stringResource(R.string.lastfm_activity_enable_scrobbling_desc)) },
                            trailingContent = {
                                ExpressiveSwitch(
                                    checked = activityEnabled,
                                    onCheckedChange = { enabled ->
                                        activityEnabled = enabled
                                        Settings.shared.lastFmActivityEnabled = enabled
                                    },
                                )
                            },
                            onClick = {
                                activityEnabled = !activityEnabled
                                Settings.shared.lastFmActivityEnabled = activityEnabled
                            },
                        ),
                    ),
            )

            Spacer(Modifier.height(8.dp))

            Material3SettingsGroup(
                items =
                    listOf(
                        Material3SettingsItem(
                            icon = MetrolistIcons.Filled.VisibilityOff,
                            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                            title = { Text(stringResource(R.string.lastfm_activity_hide_from_others)) },
                            description = { Text(stringResource(R.string.lastfm_activity_hide_from_others_desc)) },
                            trailingContent = {
                                Text(
                                    text = stringResource(R.string.lastfm_activity_manage_on_lastfm),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            },
                            onClick = {
                                uriHandler.openUri(LASTFM_PRIVACY_SETTINGS_URL)
                            },
                        ),
                    ),
            )

            Spacer(Modifier.height(8.dp))

            Material3SettingsGroup(
                items =
                    listOf(
                        Material3SettingsItem(
                            icon = MetrolistIcons.Outlined.Extension,
                            iconContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = { Text(stringResource(R.string.lastfm_activity_discord_integration)) },
                            description = { Text(stringResource(R.string.lastfm_activity_discord_integration_desc)) },
                            trailingContent = {
                                ExpressiveSwitch(
                                    checked = discordIntegration,
                                    onCheckedChange = { enabled ->
                                        discordIntegration = enabled
                                        Settings.shared.enableDiscordIntegration = enabled
                                    },
                                )
                            },
                            onClick = {
                                discordIntegration = !discordIntegration
                                Settings.shared.enableDiscordIntegration = discordIntegration
                            },
                        ),
                    ),
            )
        }
    }
}
