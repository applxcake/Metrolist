package com.metrolist.shared.ui.components.lyrics

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.background_color
import com.metrolist.shared.generated.resources.blurred_artwork
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.customize_colors
import com.metrolist.shared.generated.resources.gradient
import com.metrolist.shared.generated.resources.logo
import com.metrolist.shared.generated.resources.lyrics_share_artwork_failed
import com.metrolist.shared.generated.resources.lyrics_share_color
import com.metrolist.shared.generated.resources.lyrics_share_failed
import com.metrolist.shared.generated.resources.lyrics_share_select_lines
import com.metrolist.shared.generated.resources.lyrics_share_text
import com.metrolist.shared.generated.resources.player_background_style
import com.metrolist.shared.generated.resources.preview
import com.metrolist.shared.generated.resources.secondary_text_color
import com.metrolist.shared.generated.resources.settings_solid
import com.metrolist.shared.generated.resources.share_as_image
import com.metrolist.shared.generated.resources.share_as_text
import com.metrolist.shared.generated.resources.share_lyrics
import com.metrolist.shared.generated.resources.text_color
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun LyricsShareDialog(
    lyrics: List<LyricsEntry>,
    songId: String,
    title: String,
    artist: String,
    artworkUrl: String?,
    exportLabel: String,
    onExport: suspend (ImageBitmap) -> Boolean,
    onShareText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val lines = remember { lyrics.toList() }
    var selected by remember { mutableStateOf(emptySet<Int>()) }
    var preview by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val text = selectedLyricsText(lines, selected)
    val shareText = stringResource(Res.string.lyrics_share_text, text, title, artist, "https://music.youtube.com/watch?v=$songId")
    var style by remember {
        mutableStateOf(
            LyricsImageStyle(
                alignment =
                    when (Settings.shared.lyricsTextPosition) {
                        "LEFT" -> TextAlign.Left
                        "RIGHT" -> TextAlign.Right
                        else -> TextAlign.Center
                    },
            ),
        )
    }
    val context = LocalPlatformContext.current
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var blurredArtwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var palette by remember { mutableStateOf(emptyList<Color>()) }
    var loadingArtwork by remember { mutableStateOf(artworkUrl != null) }
    var artworkFailed by remember { mutableStateOf(false) }
    LaunchedEffect(artworkUrl) {
        try {
            if (artworkUrl != null) {
                val result =
                    SingletonImageLoader.get(context).execute(
                        ImageRequest
                            .Builder(context)
                            .data(artworkUrl)
                            .size(1024)
                            .build(),
                    )
                val image = result.image?.toImageBitmap()
                if (image != null) {
                    val prepared = withContext(Dispatchers.Default) { prepareLyricsArtwork(image) }
                    artwork = image
                    palette = prepared.first
                    blurredArtwork = prepared.second
                } else {
                    artworkFailed = true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            artworkFailed = true
        } finally {
            loadingArtwork = false
        }
    }
    val measurer = rememberTextMeasurer()
    val logo = painterResource(Res.drawable.logo)
    val appName = stringResource(Res.string.app_name)
    val direction = LocalLayoutDirection.current
    var bitmap by remember(text, style, artwork, preview) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(text, style, artwork, preview, loadingArtwork) {
        if (preview && !loadingArtwork) {
            failed = false
            try {
                bitmap = renderLyricsImage(text, title, artist, appName, artwork, blurredArtwork, palette, style, measurer, logo, direction)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(if (preview) Res.string.customize_colors else Res.string.share_lyrics)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!preview) {
                    Text(stringResource(Res.string.lyrics_share_select_lines, LYRICS_SHARE_LINE_LIMIT))
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        itemsIndexed(lines) { index, line ->
                            if (line.text.isNotBlank()) {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .toggleable(
                                                value = index in selected,
                                                enabled = index in selected || selected.size < LYRICS_SHARE_LINE_LIMIT,
                                                role = Role.Checkbox,
                                                onValueChange = { selected = toggleLyricsShareLine(selected, index) },
                                            ).padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(checked = index in selected, onCheckedChange = null)
                                    Text(line.text, modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                            bitmap?.let { Image(it, stringResource(Res.string.preview), Modifier.fillMaxWidth()) }
                            if (bitmap == null && !failed) CircularProgressIndicator()
                        }
                        if (artworkFailed) Text(stringResource(Res.string.lyrics_share_artwork_failed))
                        Text(stringResource(Res.string.player_background_style))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LyricsImageBackground.entries.forEach { background ->
                                FilterChip(
                                    selected = style.background == background,
                                    enabled = !busy && (background == LyricsImageBackground.SOLID || artwork != null),
                                    onClick = { style = style.copy(background = background) },
                                    label = {
                                        Text(
                                            stringResource(
                                                when (background) {
                                                    LyricsImageBackground.SOLID -> Res.string.settings_solid
                                                    LyricsImageBackground.BLUR -> Res.string.blurred_artwork
                                                    LyricsImageBackground.GRADIENT -> Res.string.gradient
                                                },
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                        LyricsColorSwatches(
                            stringResource(Res.string.background_color),
                            (
                                palette +
                                    listOf(
                                        Color(0xFF242424),
                                        Color(0xFF121212),
                                        Color.White,
                                        Color.Black,
                                        Color(0xFFF5F5F5),
                                    )
                            ).distinct(),
                            style.backgroundColor,
                            !busy,
                        ) { style = style.copy(backgroundColor = it) }
                        LyricsColorSwatches(
                            stringResource(Res.string.text_color),
                            (palette + listOf(Color.White, Color.Black, Color(0xFF1DB954))).distinct(),
                            style.textColor,
                            !busy,
                        ) { style = style.copy(textColor = it) }
                        LyricsColorSwatches(
                            stringResource(Res.string.secondary_text_color),
                            (
                                palette.map { it.copy(alpha = 0.7f) } +
                                    listOf(Color.White.copy(alpha = 0.7f), Color.Black.copy(alpha = 0.7f), Color(0xFF1DB954))
                            ).distinct(),
                            style.secondaryColor,
                            !busy,
                        ) { style = style.copy(secondaryColor = it) }
                    }
                }
                if (failed) Text(stringResource(Res.string.lyrics_share_failed), color = MaterialTheme.colorScheme.error)
                if (busy) CircularProgressIndicator(Modifier.size(24.dp))
            }
        },
        confirmButton = {
            if (preview) {
                TextButton(enabled = bitmap != null && !busy, onClick = {
                    val image = bitmap ?: return@TextButton
                    busy = true
                    failed = false
                    scope.launch {
                        try {
                            if (onExport(image)) onDismiss()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            busy = false
                        }
                    }
                }) { Text(exportLabel) }
            } else {
                TextButton(enabled = text.isNotBlank(), onClick = { preview = true }) { Text(stringResource(Res.string.share_as_image)) }
                TextButton(enabled = text.isNotBlank(), onClick = {
                    onShareText(shareText)
                    onDismiss()
                }) { Text(stringResource(Res.string.share_as_text)) }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = {
                if (preview) {
                    preview = false
                    failed = false
                } else {
                    onDismiss()
                }
            }) {
                Text(stringResource(if (preview) Res.string.back else Res.string.cancel))
            }
        },
    )
}

@Composable
private fun LyricsColorSwatches(
    label: String,
    colors: List<Color>,
    selected: Color,
    enabled: Boolean,
    onSelect: (Color) -> Unit,
) {
    Text(label, style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        colors.forEach { color ->
            val description = stringResource(Res.string.lyrics_share_color, label, color.toArgb().toUInt().toString(16))
            Box(
                Modifier
                    .size(48.dp)
                    .semantics { contentDescription = description }
                    .selectable(selected = color == selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(color) })
                    .padding(6.dp)
                    .background(color, RoundedCornerShape(8.dp))
                    .border(
                        2.dp,
                        if (color ==
                            selected
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        RoundedCornerShape(8.dp),
                    ),
            )
        }
    }
}
