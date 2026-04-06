package com.metrolist.music.ui.home.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.music.ui.components.primitives.ArtworkImage
import com.metrolist.music.ui.components.primitives.SectionHeader
import com.metrolist.shared.model.PodcastItem

@Composable
fun PodcastsSection(
    podcasts: List<PodcastItem>,
    onPodcastClick: (PodcastItem) -> Unit,
    onSeeAll: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (podcasts.isEmpty()) return

    Column(modifier = modifier) {
        SectionHeader(
            title = "Podcasts for you",
            onSeeAll = onSeeAll,
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(podcasts, key = { it.id }) { podcast ->
                PodcastCard(
                    podcast = podcast,
                    onClick = { onPodcastClick(podcast) },
                )
            }
        }
    }
}

@Composable
private fun PodcastCard(
    podcast: PodcastItem,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(120.dp)
                .clickable(onClick = onClick),
    ) {
        ArtworkImage(
            url = podcast.thumbnail,
            modifier =
                Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = podcast.title,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )

        podcast.author?.let { author ->
            Text(
                text = author,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
