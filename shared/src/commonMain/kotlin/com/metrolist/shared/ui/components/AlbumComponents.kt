package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.currentGridThumbnailHeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.minutes_short
import com.metrolist.shared.generated.resources.n_song
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.albumTotalDuration
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.artistLinksText
import com.metrolist.shared.ui.theme.uiEnhanced
import org.jetbrains.compose.resources.pluralStringResource

@Composable
fun AlbumHeader(
    album: AlbumItem,
    songs: List<SongItem>,
    isWide: Boolean,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onMoreOptions: (() -> Unit)? = null,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    playLabel: String,
    shuffleLabel: String,
    description: String?,
    showMoreLabel: String,
    showLessLabel: String,
    isMedium: Boolean = false,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchAvailable: Boolean = true,
) {
    when {
        isWide -> {
            AlbumHeaderWide(
                album = album,
                songs = songs,
                onArtistClick = onArtistClick,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                onDownload = onDownload,
                onMoreOptions = onMoreOptions,
                onFavorite = onFavorite,
                isFavorite = isFavorite,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                description = description,
                showMoreLabel = showMoreLabel,
                showLessLabel = showLessLabel,
                isSearchOpen = isSearchOpen,
                onToggleSearch = onToggleSearch,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                isSearchAvailable = isSearchAvailable,
            )
        }

        isMedium -> {
            AlbumHeaderMedium(
                album = album,
                songs = songs,
                onArtistClick = onArtistClick,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                onDownload = onDownload,
                onMoreOptions = onMoreOptions,
                onFavorite = onFavorite,
                isFavorite = isFavorite,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                description = description,
                showMoreLabel = showMoreLabel,
                showLessLabel = showLessLabel,
                isSearchOpen = isSearchOpen,
                onToggleSearch = onToggleSearch,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                isSearchAvailable = isSearchAvailable,
            )
        }

        else -> {
            AlbumHeaderCompact(
                album = album,
                songs = songs,
                onArtistClick = onArtistClick,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                onDownload = onDownload,
                onMoreOptions = onMoreOptions,
                onFavorite = onFavorite,
                isFavorite = isFavorite,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                description = description,
                showMoreLabel = showMoreLabel,
                showLessLabel = showLessLabel,
                isSearchOpen = isSearchOpen,
                onToggleSearch = onToggleSearch,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                isSearchAvailable = isSearchAvailable,
            )
        }
    }
}

@Composable
fun AlbumHeaderMedium(
    album: AlbumItem,
    songs: List<SongItem>,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onMoreOptions: (() -> Unit)? = null,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    playLabel: String,
    shuffleLabel: String,
    description: String?,
    showMoreLabel: String,
    showLessLabel: String,
    modifier: Modifier = Modifier,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchAvailable: Boolean = true,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = album.thumbnail ?: "",
            modifier = Modifier.size(176.dp).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
            contentScale = ContentScale.Crop,
        )
        AlbumInfoCard(
            album = album,
            songs = songs,
            onArtistClick = onArtistClick,
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onDownload = onDownload,
            onMoreOptions = onMoreOptions,
            onFavorite = onFavorite,
            isFavorite = isFavorite,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
            description = description,
            showMoreLabel = showMoreLabel,
            showLessLabel = showLessLabel,
            modifier = Modifier.weight(1f),
            buttonHeight = 40.dp,
            isSearchOpen = isSearchOpen,
            onToggleSearch = onToggleSearch,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            isSearchAvailable = isSearchAvailable,
        )
    }
}

@Composable
private fun AlbumHeaderCompact(
    album: AlbumItem,
    songs: List<SongItem>,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onMoreOptions: (() -> Unit)? = null,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    playLabel: String,
    shuffleLabel: String,
    description: String?,
    showMoreLabel: String,
    showLessLabel: String,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchAvailable: Boolean = true,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = CollectionHeaderHorizontalPadding)
                .padding(top = 8.dp, bottom = 8.dp),
    ) {
        AsyncImage(
            url = album.thumbnail ?: "",
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(collectionCoverShape()),
            contentScale = ContentScale.Crop,
        )

        Spacer(Modifier.height(16.dp))

        CollectionInfoCard {
            Text(
                text = album.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artistLinksText(album.artists, onArtistClick) ?: AnnotatedString(""),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = albumMetadataText(album, songs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // The description arrives after the header; grow into it instead of snapping the list down.
            AnimatedVisibility(
                visible = !description.isNullOrBlank(),
                enter =
                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                        fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit =
                    shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    ExpandableText(
                        text = description.orEmpty(),
                        collapsedMaxLines = 2,
                        showMoreText = showMoreLabel,
                        showLessText = showLessLabel,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            MediaHeaderActions(
                buttonHeight = 40.dp,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                onDownload = onDownload,
                onMoreOptions = onMoreOptions,
                onFavorite = onFavorite,
                isFavorite = isFavorite,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                isSearchOpen = isSearchOpen,
                onToggleSearch = onToggleSearch,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                isSearchAvailable = isSearchAvailable,
            )
        }
    }
}

@Composable
private fun albumMetadataText(
    album: AlbumItem,
    songs: List<SongItem>,
): String {
    val songCount = album.songCount ?: songs.size
    val songsCountText = pluralStringResource(Res.plurals.n_song, songCount, songCount)
    val minutes = albumTotalDuration(album, songs)?.div(60)?.toInt()
    val durationText = minutes?.let { pluralStringResource(Res.plurals.minutes_short, it, it) }
    return buildString {
        songs.firstNotNullOfOrNull { it.genre?.takeIf(String::isNotBlank) }?.let { append("$it • ") }
        album.year?.let { append("$it • ") }
        append(songsCountText)
        if (durationText != null) append(" • $durationText")
    }
}

@Composable
private fun AlbumHeaderWide(
    album: AlbumItem,
    songs: List<SongItem>,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onMoreOptions: (() -> Unit)? = null,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    playLabel: String,
    shuffleLabel: String,
    description: String?,
    showMoreLabel: String,
    showLessLabel: String,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchAvailable: Boolean = true,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        AsyncImage(
            url = album.thumbnail ?: "",
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(uiEnhanced(8.dp, 20.dp))),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.height(16.dp))
        AlbumInfoCard(
            album = album,
            songs = songs,
            onArtistClick = onArtistClick,
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onDownload = onDownload,
            onMoreOptions = onMoreOptions,
            onFavorite = onFavorite,
            isFavorite = isFavorite,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
            description = description,
            showMoreLabel = showMoreLabel,
            showLessLabel = showLessLabel,
            modifier = Modifier.fillMaxWidth(),
            isSearchOpen = isSearchOpen,
            onToggleSearch = onToggleSearch,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            isSearchAvailable = isSearchAvailable,
        )
    }
}

@Composable
private fun AlbumInfoCard(
    album: AlbumItem,
    songs: List<SongItem>,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onMoreOptions: (() -> Unit)? = null,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    playLabel: String,
    shuffleLabel: String,
    description: String?,
    showMoreLabel: String,
    showLessLabel: String,
    modifier: Modifier,
    buttonHeight: Dp = 48.dp,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchAvailable: Boolean = true,
) {
    Surface(
        modifier = modifier,
        shape = collectionInfoCardShape(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artistLinksText(album.artists, onArtistClick) ?: AnnotatedString(""),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val metadata = albumMetadataText(album, songs)
            Text(
                text = metadata,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // The description arrives after the header; grow into it instead of snapping the list down.
            AnimatedVisibility(
                visible = !description.isNullOrBlank(),
                enter =
                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                        fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit =
                    shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    ExpandableText(
                        text = description.orEmpty(),
                        collapsedMaxLines = 2,
                        showMoreText = showMoreLabel,
                        showLessText = showLessLabel,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            MediaHeaderActions(
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                onDownload = onDownload,
                onMoreOptions = onMoreOptions,
                onFavorite = onFavorite,
                isFavorite = isFavorite,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                buttonHeight = buttonHeight,
                isSearchOpen = isSearchOpen,
                onToggleSearch = onToggleSearch,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                isSearchAvailable = isSearchAvailable,
            )
        }
    }
}

@Composable
fun OtherVersionItem(
    album: AlbumItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbnailSize = currentGridThumbnailHeight()
    Column(
        modifier =
            modifier
                .width(thumbnailSize)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            url = album.thumbnail ?: "",
            modifier = Modifier.size(thumbnailSize).clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )

        Text(
            text = album.year ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
