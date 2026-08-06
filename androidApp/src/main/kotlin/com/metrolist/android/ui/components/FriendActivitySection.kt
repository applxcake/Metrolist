package com.metrolist.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.viewmodels.FriendEntry

private val AvatarSize = 64.dp
private val AlbumArtSize = 28.dp
private val CardWidth = 80.dp
private val AlbumArtShape = RoundedCornerShape(6.dp)
private val NowPlayingBorderWidth = 2.dp

private enum class FriendSectionState { Disabled, Loading, Error, Empty, Content }

@Composable
fun FriendActivitySection(
    friends: List<FriendEntry>,
    isEnabled: Boolean,
    isLoading: Boolean,
    error: String?,
    isVisible: Boolean = true,
    onFriendClick: (FriendEntry) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.side_menu_friend_activity),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 28.dp, bottom = 6.dp, top = 4.dp),
        )

        val sectionState =
            when {
                !isEnabled -> FriendSectionState.Disabled
                friends.isEmpty() && isLoading -> FriendSectionState.Loading
                friends.isEmpty() && error != null -> FriendSectionState.Error
                friends.isEmpty() -> FriendSectionState.Empty
                else -> FriendSectionState.Content
            }

        AnimatedContent(
            targetState = sectionState,
            transitionSpec = {
                fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(120))
            },
            label = "friendSectionState",
        ) { state ->
            when (state) {
                FriendSectionState.Disabled -> {
                    FriendActivityMessage(stringResource(R.string.lastfm_friends_connect_hint))
                }

                FriendSectionState.Loading -> {
                    FriendActivityMessage(stringResource(R.string.lastfm_friends_loading))
                }

                FriendSectionState.Error -> {
                    FriendActivityMessage(stringResource(R.string.lastfm_friends_error))
                }

                FriendSectionState.Empty -> {
                    FriendActivityMessage(stringResource(R.string.lastfm_friends_empty))
                }

                FriendSectionState.Content -> {
                    FriendList(
                        friends = friends,
                        isVisible = isVisible,
                        onFriendClick = onFriendClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendList(
    friends: List<FriendEntry>,
    isVisible: Boolean,
    onFriendClick: (FriendEntry) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(
            items = friends,
            key = { friend -> "${friend.name}_${friend.profileUrl ?: ""}" },
        ) { friend ->
            FriendCard(
                friend = friend,
                isVisible = isVisible,
                onClick = { onFriendClick(friend) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun FriendActivityMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
    )
}

@Composable
private fun FriendCard(
    friend: FriendEntry,
    isVisible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .width(CardWidth)
                .clickable(onClick = onClick)
                .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(AvatarSize)) {
            val pulseAlpha = rememberNowPlayingPulseAlpha(isVisible && friend.isNowPlaying)
            FriendAvatar(
                friend = friend,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (friend.isNowPlaying) {
                                Modifier.border(
                                    width = NowPlayingBorderWidth,
                                    color =
                                        MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha),
                                    shape = CircleShape,
                                )
                            } else {
                                Modifier
                            },
                        ),
            )

            val albumCoverUrl = friend.albumCoverUrl
            if (albumCoverUrl != null) {
                AsyncImage(
                    url = albumCoverUrl,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .size(AlbumArtSize)
                            .align(Alignment.BottomEnd)
                            .clip(AlbumArtShape)
                            .border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.surface,
                                shape = AlbumArtShape,
                            ),
                    contentScale = ContentScale.Crop,
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = friend.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        val trackText = friend.track ?: friend.artist
        if (!trackText.isNullOrBlank()) {
            Text(
                text = trackText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// Static border when hidden or idle; a slow breathing alpha while the friend is live and the
// menu is open. The transition is only remembered in the pulsing branch, so it stops ticking
// the moment the menu closes instead of animating invisibly.
@Composable
private fun rememberNowPlayingPulseAlpha(isPulsing: Boolean): Float {
    if (!isPulsing) return 1f
    val transition = rememberInfiniteTransition(label = "nowPlayingPulse")
    return transition
        .animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "nowPlayingPulseAlpha",
        ).value
}

@Composable
private fun FriendAvatar(
    friend: FriendEntry,
    modifier: Modifier = Modifier,
) {
    val avatarUrl = friend.avatarUrl
    if (avatarUrl != null) {
        AsyncImage(
            url = avatarUrl,
            contentDescription = friend.name,
            modifier = modifier,
            contentScale = ContentScale.Crop,
            shape = CircleShape,
        )
    } else {
        Box(
            modifier =
                modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = friend.name.firstOrNull()?.uppercase() ?: "?",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}
