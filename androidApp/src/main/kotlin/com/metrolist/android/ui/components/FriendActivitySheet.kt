package com.metrolist.android.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.FriendEntry
import com.metrolist.shared.viewmodels.relativeTimeText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendActivitySheet(
    friend: FriendEntry,
    onDismissRequest: () -> Unit,
    onPlaySong: (SongItem) -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var isResolving by remember { mutableStateOf(false) }
    var resolvedSong by remember { mutableStateOf<SongItem?>(null) }
    var resolutionFailed by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier.padding(bottom = 32.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val avatarUrl = friend.avatarUrl
                if (avatarUrl != null) {
                    AsyncImage(
                        url = avatarUrl,
                        contentDescription = friend.name,
                        modifier =
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier =
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = friend.name.firstOrNull()?.uppercase() ?: "?",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                Spacer(Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.lastfm_friend_activity_title, friend.name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.lastfm_friend_you_follow, friend.name),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            friend.profileUrl?.let { url ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                context.startActivitySafely(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        MetrolistIcons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = stringResource(R.string.lastfm_friend_go_to_profile),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            friend.track?.let { track ->
                friend.artist?.let { artist ->
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                    ) {
                        val timeText by remember(friend.isNowPlaying, friend.lastPlayedAtSeconds) {
                            derivedStateOf {
                                if (friend.isNowPlaying) {
                                    ""
                                } else {
                                    friend.lastPlayedAtSeconds?.let { seconds ->
                                        val nowSeconds = System.currentTimeMillis() / 1000
                                        val elapsed = nowSeconds - seconds
                                        relativeTimeText(elapsed)
                                    } ?: ""
                                }
                            }
                        }

                        if (friend.isNowPlaying) {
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
                            val albumCoverUrl = friend.albumCoverUrl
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

                            if (isResolving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else if (resolvedSong != null) {
                                IconButton(
                                    onClick = {
                                        resolvedSong?.let { song ->
                                            onPlaySong(song)
                                        }
                                    },
                                ) {
                                    Icon(
                                        MetrolistIcons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.lastfm_friend_play_on_ytm),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else if (!resolutionFailed) {
                                IconButton(
                                    onClick = {
                                        isResolving = true
                                        scope.launch {
                                            try {
                                                val query = "$track $artist"
                                                val results =
                                                    GlobalYouTubeRepository.instance.searchFiltered(
                                                        query,
                                                        SearchFilter.SONG,
                                                    )
                                                val songItem = results.items.filterIsInstance<SongItem>().firstOrNull()
                                                resolvedSong = songItem
                                                if (songItem == null) {
                                                    resolutionFailed = true
                                                }
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (_: Exception) {
                                                resolutionFailed = true
                                            } finally {
                                                isResolving = false
                                            }
                                        }
                                    },
                                ) {
                                    Icon(
                                        MetrolistIcons.Outlined.Search,
                                        contentDescription = stringResource(R.string.lastfm_friend_play_on_ytm),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (resolutionFailed) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.lastfm_friend_not_found),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}
