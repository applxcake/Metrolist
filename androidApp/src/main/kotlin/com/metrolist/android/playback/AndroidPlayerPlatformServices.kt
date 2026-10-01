package com.metrolist.android.playback

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.metrolist.android.ui.theme.PlayerColorExtractor
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.api.artwork.DirectCanvasProvider
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.viewmodels.PlayerArtworkColors
import com.metrolist.shared.viewmodels.PlayerPlatformServices
import com.metrolist.shared.youtube.extraction.models.automaticVideoMaxHeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidPlayerPlatformServices(
    private val context: Context,
    private val imageLoader: ImageLoader,
    private val directCanvasProvider: DirectCanvasProvider,
) : PlayerPlatformServices {
    override suspend fun extractArtworkColors(
        songId: String,
        thumbnailUrl: String,
    ): PlayerArtworkColors? {
        val request =
            ImageRequest
                .Builder(context)
                .data(thumbnailUrl)
                .size(100, 100)
                .memoryCacheKey("gradient_$songId")
                .build()
        val result = imageLoader.execute(request) as? SuccessResult ?: return null
        // Copy to ensure it's not a Hardware bitmap which Palette can't read
        val bitmap = result.image.toBitmap().copy(Bitmap.Config.ARGB_8888, false) ?: return null
        val palette =
            withContext(Dispatchers.Default) {
                Palette
                    .from(bitmap)
                    .maximumColorCount(8)
                    .resizeBitmapArea(100 * 100)
                    .generate()
            }
        val primaryColor =
            (palette.dominantSwatch?.rgb ?: palette.vibrantSwatch?.rgb ?: palette.mutedSwatch?.rgb)
                ?.let(::Color)
                ?: DefaultThemeColor
        return PlayerArtworkColors(
            dominant = primaryColor,
            gradient = PlayerColorExtractor.extractGradientColors(palette, primaryColor.toArgb()),
        )
    }

    override fun shareText(text: String) {
        val intent =
            Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override suspend fun spotifyCanvas(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long?,
        primaryArtist: String?,
    ): String? = directCanvasProvider.getSpotifyCanvas(title, artist, durationMs, album, primaryArtist)

    override fun musicVideoCanvasHints(song: SongItem): ContentHints =
        song
            .toAndroidContentHints(wantVideo = true)
            .copy(maxVideoHeight = androidVideoMaxHeight(MusicVideoQuality.AUTO, automaticVideoMaxHeight()))
}
