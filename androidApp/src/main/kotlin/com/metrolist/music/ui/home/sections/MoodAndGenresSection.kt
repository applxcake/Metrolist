package com.metrolist.music.ui.home.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.android.HomeViewModel
import com.metrolist.music.ui.components.primitives.SectionHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodAndGenresSection(
    genres: List<HomeViewModel.Genre>,
    onGenreClick: (String) -> Unit,
    onSeeAll: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (genres.isEmpty()) return

    Column(modifier = modifier) {
        SectionHeader(
            title = "Mood and Genres",
            onSeeAll = onSeeAll,
        )

        FlowRow(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 2,
        ) {
            genres.take(8).forEach { genre ->
                Surface(
                    onClick = { onGenreClick(genre.id) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = genre.name,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
