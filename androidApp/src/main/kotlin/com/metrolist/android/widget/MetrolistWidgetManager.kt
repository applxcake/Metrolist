/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MetrolistWidgetManager(
    private val context: Context,
    private val playlistWidgetManager: PlaylistWidgetManager,
    private val imageLoader: ImageLoader,
) {
    private var cachedArtworkUri: String? = null
    private var cachedAlbumArt: Bitmap? = null
    private var cachedCircularAlbumArt: Bitmap? = null

    @Volatile
    private var lastWidgetState =
        WidgetState(
            title = context.getString(R.string.not_playing),
            artist = context.getString(R.string.tap_to_play),
            artworkUri = null,
            isPlaying = false,
            isLiked = false,
            duration = 0,
            currentPosition = 0,
        )

    suspend fun updateWidgets(
        title: String,
        artist: String,
        artworkUri: String?,
        isPlaying: Boolean,
        isLiked: Boolean,
        duration: Long = 0,
        currentPosition: Long = 0,
    ) {
        lastWidgetState = WidgetState(title, artist, artworkUri, isPlaying, isLiked, duration, currentPosition)
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val albumArt = getCachedAlbumArt(artworkUri)
        val circularAlbumArt = cachedCircularAlbumArt

        val musicWidgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, MusicWidgetReceiver::class.java))
        musicWidgetIds.forEach { widgetId ->
            val options = appWidgetManager.getAppWidgetOptions(widgetId)
            appWidgetManager.updateAppWidget(
                widgetId,
                createRemoteViewsForSize(options, title, artist, albumArt, isPlaying, isLiked, duration, currentPosition),
            )
        }

        val turntableWidgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TurntableWidgetReceiver::class.java))
        if (turntableWidgetIds.isNotEmpty()) {
            val turntableViews = createTurntableRemoteViews(circularAlbumArt, isPlaying, isLiked)
            turntableWidgetIds.forEach { appWidgetManager.updateAppWidget(it, turntableViews) }
        }

        playlistWidgetManager.updateWidgets(title, artist, artworkUri, isPlaying, isLiked, duration, currentPosition)
    }

    suspend fun updateIdleMusicWidgets(appWidgetIds: IntArray) {
        updateMusicWidgets(appWidgetIds, idleWidgetState())
    }

    private suspend fun updateMusicWidgets(
        appWidgetIds: IntArray,
        state: WidgetState,
    ) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val albumArt = getCachedAlbumArt(state.artworkUri)
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(
                widgetId,
                createRemoteViewsForSize(
                    appWidgetManager.getAppWidgetOptions(widgetId),
                    state.title,
                    state.artist,
                    albumArt,
                    state.isPlaying,
                    state.isLiked,
                    state.duration,
                    state.currentPosition,
                ),
            )
        }
    }

    suspend fun updateIdleTurntableWidgets(appWidgetIds: IntArray) {
        updateTurntableWidgets(appWidgetIds, idleWidgetState())
    }

    private suspend fun updateTurntableWidgets(
        appWidgetIds: IntArray,
        state: WidgetState,
    ) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        getCachedAlbumArt(state.artworkUri)
        val views = createTurntableRemoteViews(cachedCircularAlbumArt, state.isPlaying, state.isLiked)
        appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
    }

    private fun idleWidgetState() =
        WidgetState(
            title = context.getString(R.string.not_playing),
            artist = context.getString(R.string.tap_to_play),
            artworkUri = null,
            isPlaying = false,
            isLiked = false,
            duration = 0,
            currentPosition = 0,
        )

    private fun createRemoteViewsForSize(
        options: Bundle,
        title: String,
        artist: String,
        albumArt: Bitmap?,
        isPlaying: Boolean,
        isLiked: Boolean,
        duration: Long,
        currentPosition: Long,
    ): RemoteViews {
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        return when {
            minHeight < 150 && minWidth < 280 -> createCompactControlsRemoteViews(isPlaying)
            minHeight < 150 -> createCompactWideRemoteViews(title, artist, albumArt, isPlaying)
            minWidth < 360 -> createCompactSquareRemoteViews(title, artist, albumArt, isPlaying)
            else -> createRemoteViews(title, artist, albumArt, isPlaying, isLiked, duration, currentPosition)
        }
    }

    private fun createRemoteViews(
        title: String,
        artist: String,
        albumArt: Bitmap?,
        isPlaying: Boolean,
        isLiked: Boolean,
        duration: Long,
        currentPosition: Long,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_music_player)
        views.setTextViewText(R.id.widget_song_title, title)
        views.setTextViewText(R.id.widget_artist_name, artist)
        views.setImageViewBitmap(R.id.widget_album_art, albumArt?.let { getRoundedCornerBitmap(it, 48f) } ?: getRoundedDefaultIcon(48f))
        views.setImageViewResource(R.id.widget_play_pause, if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
        views.setImageViewResource(
            R.id.widget_like_button,
            if (isLiked) R.drawable.ic_widget_heart_nav else R.drawable.ic_widget_heart_outline_nav,
        )
        views.setInt(R.id.widget_progress_fill, "setImageLevel", progressLevel(duration, currentPosition))
        views.setOnClickPendingIntent(android.R.id.background, getOpenAppIntent())
        views.setOnClickPendingIntent(R.id.widget_album_art, getOpenAppIntent())
        views.setOnClickPendingIntent(R.id.widget_prev_container, getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PREVIOUS, 1))
        views.setOnClickPendingIntent(R.id.widget_play_pause_container, getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PLAY_PAUSE, 2))
        views.setOnClickPendingIntent(R.id.widget_next_container, getMusicWidgetIntent(MusicWidgetReceiver.ACTION_NEXT, 3))
        views.setOnClickPendingIntent(R.id.widget_like_button, getMusicWidgetIntent(MusicWidgetReceiver.ACTION_LIKE, 4))
        return views
    }

    private fun createCompactControlsRemoteViews(isPlaying: Boolean): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_compact_controls)
        views.setImageViewResource(
            R.id.widget_controls_play_pause,
            if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        views.setOnClickPendingIntent(android.R.id.background, getOpenAppIntent())
        views.setOnClickPendingIntent(
            R.id.widget_controls_prev_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PREVIOUS, 10),
        )
        views.setOnClickPendingIntent(
            R.id.widget_controls_play_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PLAY_PAUSE, 11),
        )
        views.setOnClickPendingIntent(
            R.id.widget_controls_next_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_NEXT, 12),
        )
        return views
    }

    private fun createCompactSquareRemoteViews(
        title: String,
        artist: String,
        albumArt: Bitmap?,
        isPlaying: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_compact_square)
        views.setTextViewText(R.id.widget_square_song_title, title)
        views.setTextViewText(R.id.widget_square_artist_name, artist)
        views.setImageViewBitmap(
            R.id.widget_square_album_art,
            albumArt?.let { getRoundedCornerBitmap(it, 48f) } ?: getRoundedDefaultIcon(48f),
        )
        views.setImageViewResource(
            R.id.widget_square_play_pause,
            if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        views.setOnClickPendingIntent(android.R.id.background, getOpenAppIntent())
        views.setOnClickPendingIntent(R.id.widget_square_album_art, getOpenAppIntent())
        views.setOnClickPendingIntent(
            R.id.widget_square_prev_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PREVIOUS, 20),
        )
        views.setOnClickPendingIntent(
            R.id.widget_square_play_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PLAY_PAUSE, 21),
        )
        views.setOnClickPendingIntent(
            R.id.widget_square_next_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_NEXT, 22),
        )
        return views
    }

    private fun createCompactWideRemoteViews(
        title: String,
        artist: String,
        albumArt: Bitmap?,
        isPlaying: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_compact_wide)
        views.setTextViewText(R.id.widget_wide_song_title, title)
        views.setTextViewText(R.id.widget_wide_artist_name, artist)
        views.setImageViewBitmap(
            R.id.widget_wide_album_art,
            albumArt?.let { getRoundedCornerBitmap(it, 48f) } ?: getRoundedDefaultIcon(48f),
        )
        views.setImageViewResource(
            R.id.widget_wide_play_pause,
            if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        views.setOnClickPendingIntent(android.R.id.background, getOpenAppIntent())
        views.setOnClickPendingIntent(R.id.widget_wide_album_art, getOpenAppIntent())
        views.setOnClickPendingIntent(
            R.id.widget_wide_prev_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PREVIOUS, 30),
        )
        views.setOnClickPendingIntent(
            R.id.widget_wide_play_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PLAY_PAUSE, 31),
        )
        views.setOnClickPendingIntent(
            R.id.widget_wide_next_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_NEXT, 32),
        )
        return views
    }

    private fun createTurntableRemoteViews(
        circularAlbumArt: Bitmap?,
        isPlaying: Boolean,
        isLiked: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_turntable)
        views.setImageViewBitmap(R.id.widget_turntable_album_art, circularAlbumArt ?: getCircularDefaultIcon())
        views.setImageViewResource(
            R.id.widget_turntable_play_pause,
            if (isPlaying) R.drawable.ic_widget_pause_secondary else R.drawable.ic_widget_play_secondary,
        )
        views.setImageViewResource(
            R.id.widget_turntable_like_icon,
            if (isLiked) R.drawable.ic_widget_heart_nav else R.drawable.ic_widget_heart_outline_nav,
        )
        views.setOnClickPendingIntent(R.id.widget_turntable_album_art, getOpenAppIntent())
        views.setOnClickPendingIntent(
            R.id.widget_turntable_play_container,
            getTurntableIntent(TurntableWidgetReceiver.ACTION_TURNTABLE_PLAY_PAUSE, 6),
        )
        views.setOnClickPendingIntent(
            R.id.widget_turntable_prev_button,
            getTurntableIntent(TurntableWidgetReceiver.ACTION_TURNTABLE_PREVIOUS, 7),
        )
        views.setOnClickPendingIntent(
            R.id.widget_turntable_next_button,
            getTurntableIntent(TurntableWidgetReceiver.ACTION_TURNTABLE_NEXT, 8),
        )
        views.setOnClickPendingIntent(
            R.id.widget_turntable_like_button,
            getTurntableIntent(MusicWidgetReceiver.ACTION_LIKE, 9),
        )
        return views
    }

    private suspend fun getCachedAlbumArt(artworkUri: String?): Bitmap? {
        if (artworkUri != null && artworkUri == cachedArtworkUri && cachedAlbumArt != null) return cachedAlbumArt
        val albumArt = artworkUri?.let { loadAlbumArt(it, 300) }
        cachedArtworkUri = artworkUri
        cachedAlbumArt = albumArt
        cachedCircularAlbumArt = albumArt?.let { getCircularBitmap(it) }
        return albumArt
    }

    private suspend fun loadAlbumArt(
        artworkUri: String,
        size: Int,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(artworkUri)
                        .size(size, size)
                        .allowHardware(false)
                        .crossfade(false)
                        .build()
                imageLoader.execute(request).image?.toBitmap()
            }.getOrNull()
        }

    private fun getRoundedCornerBitmap(
        bitmap: Bitmap,
        cornerRadius: Float,
    ): Bitmap {
        val size = minOf(bitmap.width, bitmap.height)
        val xOffset = (bitmap.width - size) / 2
        val yOffset = (bitmap.height - size) / 2
        val squareBitmap = Bitmap.createBitmap(bitmap, xOffset, yOffset, size, size)
        val output = createBitmap(size, size)
        val canvas = Canvas(output)
        val paint =
            Paint().apply {
                isAntiAlias = true
                isFilterBitmap = true
                shader = BitmapShader(squareBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), cornerRadius, cornerRadius, paint)
        if (squareBitmap != bitmap) squareBitmap.recycle()
        return output
    }

    private fun getCircularBitmap(bitmap: Bitmap): Bitmap {
        val size = minOf(bitmap.width, bitmap.height)
        val xOffset = (bitmap.width - size) / 2
        val yOffset = (bitmap.height - size) / 2
        val squareBitmap = Bitmap.createBitmap(bitmap, xOffset, yOffset, size, size)
        val output = createBitmap(size, size)
        val canvas = Canvas(output)
        val paint =
            Paint().apply {
                isAntiAlias = true
                isFilterBitmap = true
                shader = BitmapShader(squareBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
        val radius = size / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        if (squareBitmap != bitmap) squareBitmap.recycle()
        return output
    }

    private fun getRoundedDefaultIcon(cornerRadius: Float): Bitmap {
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        val bitmap = createBitmap(300, 300)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, 300, 300)
        drawable.draw(canvas)
        return getRoundedCornerBitmap(bitmap, cornerRadius)
    }

    private fun getCircularDefaultIcon(): Bitmap {
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        val bitmap = createBitmap(300, 300)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, 300, 300)
        drawable.draw(canvas)
        return getCircularBitmap(bitmap)
    }

    private fun progressLevel(
        duration: Long,
        currentPosition: Long,
    ): Int = if (duration > 0) ((currentPosition.toDouble() / duration.toDouble()) * 10000).toInt().coerceIn(0, 10000) else 0

    private fun getOpenAppIntent(): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun getMusicWidgetIntent(
        action: String,
        requestCode: Int,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, WidgetActionReceiver::class.java).apply { this.action = action },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun getTurntableIntent(
        action: String,
        requestCode: Int,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, WidgetActionReceiver::class.java).apply { this.action = action },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private data class WidgetState(
        val title: String,
        val artist: String,
        val artworkUri: String?,
        val isPlaying: Boolean,
        val isLiked: Boolean,
        val duration: Long,
        val currentPosition: Long,
    )
}
