package com.metrolist.music.ui.home.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.music.ui.components.primitives.ArtworkImage
import com.metrolist.music.ui.components.primitives.SectionHeader
import com.metrolist.shared.model.PlaylistItem

@Composable
fun RecapSection(
    playlists: List<PlaylistItem>,
    onSeeAll: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (playlists.isEmpty()) return

    Column(modifier = modifier) {
        SectionHeader(
            title = "Recap",
            onSeeAll = onSeeAll,
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(playlists, key = { it.id }) { playlist ->
                RecapCard(
                    playlist = playlist,
                    onClick = { /* Navigate to playlist */ },
                )
            }
        }
    }
}

@Composable
private fun RecapCard(
    playlist: PlaylistItem,
    onClick: () -> Unit,
) {
    val recapColors =
        listOf(
            Color(0xFF6750A4),
            Color(0xFF9C4146),
            Color(0xFF386A20),
            Color(0xFF00639B),
            Color(0xFF7D5260),
        )

    // Use hash of ID to pick a consistent color
    val colorIndex = playlist.id.hashCode().absoluteValue % recapColors.size
    val backgroundColor = recapColors[colorIndex]

    Card(
        modifier =
            Modifier
                .width(120.dp)
                .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = backgroundColor,
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .width(120.dp)
                    .height(120.dp),
        ) {
            // Recap icon
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Recap",
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(20.dp),
                tint = Color.White,
            )

            // Year or title
            Text(
                text = extractYearFromTitle(playlist.title) ?: "Recap",
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .padding(8.dp),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )

            // Track count if available
            playlist.songCount?.let { count ->
                Text(
                    text = "$count tracks",
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        }
    }
}

private fun extractYearFromTitle(title: String): String? {
    // Try to extract year from titles like "2025 Recap", "Your 2024 Recap", etc.
    val yearRegex = Regex("\\b(20\\d{2})\\b")
    return yearRegex.find(title)?.groupValues?.get(1)
}

private val Int.absoluteValue: Int
    get() = if (this < 0) -this else this
