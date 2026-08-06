package com.metrolist.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.shared.api.lastfm.LastFmObsession
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import com.metrolist.shared.viewmodels.HomeViewModel.LastFmArtistMatch

private val LastFmRed = Color(0xFFD51007)
private const val LASTFM_PLACEHOLDER_HASH = "2a96cbd8b46e442fc41c2b86b821562f"

@Composable
fun LastFmSection(
    artistMatches: List<LastFmArtistMatch>,
    obsession: LastFmObsession?,
    onArtistClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle(
            title = stringResource(R.string.lastfm_home_title),
            onClick = null,
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MetrolistIconsBrand.LastFm,
                contentDescription = stringResource(R.string.brand_lastfm),
                tint = LastFmRed,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.lastfm_source_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (obsession != null) {
            ObsessionCard(
                obsession = obsession,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 0.dp),
        ) {
            items(artistMatches, key = { it.name }) { match ->
                LastFmArtistCard(
                    match = match,
                    onClick = { onArtistClick(match.name) },
                )
            }
        }
    }
}

@Composable
private fun ObsessionCard(
    obsession: LastFmObsession,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(
                    RoundedCornerShape(12.dp),
                ).background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val obsessionUrl =
            obsession.imageUrl
                ?.takeUnless { it.contains(LASTFM_PLACEHOLDER_HASH) }
        if (obsessionUrl != null) {
            AsyncImage(
                url = obsessionUrl,
                contentDescription = null,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.lastfm_obsession_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = obsession.track,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = obsession.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier.size(34.dp, 26.dp).clip(RoundedCornerShape(100.dp)).background(LastFmRed),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MetrolistIconsBrand.LastFm,
                contentDescription = stringResource(R.string.brand_lastfm),
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun LastFmArtistCard(
    match: LastFmArtistMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.width(120.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val imageUrl =
            match.lastFmImageUrl
                ?.takeUnless { it.contains(LASTFM_PLACEHOLDER_HASH) }

        if (imageUrl != null) {
            AsyncImage(
                url = imageUrl,
                contentDescription = match.name,
                modifier = Modifier.size(120.dp).aspectRatio(1f).clip(RoundedCornerShape(LargeItemCornerRadius)),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier =
                    Modifier
                        .size(120.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(LargeItemCornerRadius))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MetrolistIconsBrand.LastFm,
                    contentDescription = match.name,
                    tint = LastFmRed.copy(alpha = 0.3f),
                    modifier = Modifier.size(48.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = match.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )

        val subtitle =
            buildList {
                match.playcount?.let { add(stringResource(R.string.lastfm_play_count, it)) }
            }.joinToString(" · ")

        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
