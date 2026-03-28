package com.metrolist.music.ui.home.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.music.ui.components.primitives.ArtworkImage
import com.metrolist.music.ui.components.primitives.PlayOverlayButton
import com.metrolist.music.ui.components.primitives.SectionHeader
import com.metrolist.shared.model.SongItem

@Composable
fun TrendingSection(
    songs: List<SongItem>,
    onPlay: (SongItem) -> Unit,
    onSeeAll: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (songs.isEmpty()) return

    Column(modifier = modifier) {
        SectionHeader(
            title = "Trending",
            onSeeAll = onSeeAll,
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(songs, key = { it.id }) { song ->
                TrendingCard(
                    song = song,
                    onClick = { onPlay(song) },
                )
            }
        }
    }
}

@Composable
private fun TrendingCard(
    song: SongItem,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(160.dp)
                .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box {
            ArtworkImage(
                url = song.thumbnail,
                modifier =
                    Modifier
                        .width(160.dp)
                        .height(160.dp),
                shape = MaterialTheme.shapes.large,
            )

            PlayOverlayButton(
                onClick = onClick,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(40.dp),
                size = 40.dp,
                iconSize = 20.dp,
            )
        }

        Text(
            text = song.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )

        Text(
            text = song.artists.joinToString { it.name },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
