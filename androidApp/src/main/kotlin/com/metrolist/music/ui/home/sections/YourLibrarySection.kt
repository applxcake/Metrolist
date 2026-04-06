package com.metrolist.music.ui.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.music.ui.components.primitives.ArtworkImage
import com.metrolist.music.ui.components.primitives.SectionHeader
import com.metrolist.shared.model.PlaylistItem

@Composable
fun YourLibrarySection(
    playlists: List<UserPlaylist>,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (playlists.isEmpty()) return

    Column(modifier = modifier) {
        SectionHeader(
            title = "Your YouTube library",
            onSeeAll = { onNavigate("library") },
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(playlists) { playlist ->
                LibraryPlaylistCard(
                    playlist = playlist,
                    onClick = { onNavigate(playlist.id) },
                )
            }
        }
    }
}

data class UserPlaylist(
    val id: String,
    val name: String,
    val thumbnailUrl: String?,
    val songCount: Int?,
    val author: String? = null,
    val isAutoPlaylist: Boolean = false,
)

@Composable
private fun LibraryPlaylistCard(
    playlist: UserPlaylist,
    onClick: () -> Unit,
) {
    val backgroundColor =
        if (playlist.isAutoPlaylist) {
            // Gradient-like colors for auto playlists
            when (playlist.id) {
                "LM", "liked", "LP_LIKED" -> Color(0xFFFF6B9D)
                else -> MaterialTheme.colorScheme.primaryContainer
            }
        } else {
            MaterialTheme.colorScheme.primaryContainer
        }

    Card(
        onClick = onClick,
        modifier =
            Modifier
                .width(140.dp)
                .height(160.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            // Thumbnail area
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(12.dp),
            ) {
                if (playlist.thumbnailUrl != null) {
                    ArtworkImage(
                        url = playlist.thumbnailUrl,
                        modifier = Modifier.fillMaxSize(),
                        shape = MaterialTheme.shapes.small,
                    )
                } else {
                    // Default icon based on playlist type
                    Icon(
                        imageVector =
                            when (playlist.id) {
                                "LM", "liked", "LP_LIKED" -> Icons.Default.Favorite
                                else -> Icons.Default.MusicNote
                            },
                        contentDescription = null,
                        tint = Color.White,
                        modifier =
                            Modifier
                                .size(48.dp)
                                .align(Alignment.Center),
                    )
                }
            }

            // Text info
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = playlist.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color =
                        if (backgroundColor !=
                            MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                )

                val subtitle =
                    when {
                        playlist.isAutoPlaylist -> "Auto playlist"
                        playlist.author != null -> playlist.author
                        else -> "Playlist"
                    }
                val trackCount = playlist.songCount?.let { "• $it tracks" } ?: ""

                Text(
                    text = "$subtitle $trackCount".trim(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (backgroundColor !=
                            MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Color.White.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
        }
    }
}
