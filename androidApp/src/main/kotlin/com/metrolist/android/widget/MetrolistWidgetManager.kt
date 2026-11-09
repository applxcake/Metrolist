/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.metrolist.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class MetrolistWidgetManager(
    private val context: Context,
    private val playlistWidgetManager: PlaylistWidgetManager,
    private val imageLoader: ImageLoader,
) {
    // Keep cache writes and widget publication in request order across IO suspensions.
    private val updateMutex = Mutex()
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

    internal suspend fun updateWidgets(
        title: String,
        artist: String,
        artworkUri: String?,
        isPlaying: Boolean,
        isLiked: Boolean,
        duration: Long = 0,
        currentPosition: Long = 0,
        controls: WidgetControls = WidgetControls(),
    ) = updateMutex.withLock {
        withContext(Dispatchers.IO) {
            lastWidgetState = WidgetState(title, artist, artworkUri, isPlaying, isLiked, duration, currentPosition)
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val musicWidgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, MusicWidgetReceiver::class.java))
            val turntableWidgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TurntableWidgetReceiver::class.java))
            if (musicWidgetIds.isNotEmpty() || turntableWidgetIds.isNotEmpty()) {
                val albumArt = getCachedAlbumArt(artworkUri)
                musicWidgetIds.forEach { widgetId ->
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    appWidgetManager.updateAppWidget(
                        widgetId,
                        createRemoteViewsForSize(options, title, artist, albumArt, isPlaying, isLiked, duration, currentPosition, controls),
                    )
                }

                if (turntableWidgetIds.isNotEmpty()) {
                    val turntableViews = createTurntableRemoteViews(getCachedCircularAlbumArt(albumArt), isPlaying, isLiked)
                    turntableWidgetIds.forEach { appWidgetManager.updateAppWidget(it, turntableViews) }
                }
            }

            playlistWidgetManager.updateWidgets(title, artist, artworkUri, isPlaying, isLiked, duration, currentPosition)
        }
    }

    suspend fun updateIdleMusicWidgets(appWidgetIds: IntArray) =
        updateMutex.withLock {
            if (appWidgetIds.isEmpty()) return@withLock
            withContext(Dispatchers.IO) {
                updateMusicWidgets(appWidgetIds, idleWidgetState())
            }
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

    suspend fun updateIdleTurntableWidgets(appWidgetIds: IntArray) =
        updateMutex.withLock {
            if (appWidgetIds.isEmpty()) return@withLock
            withContext(Dispatchers.IO) {
                updateTurntableWidgets(appWidgetIds, idleWidgetState())
            }
        }

    private suspend fun updateTurntableWidgets(
        appWidgetIds: IntArray,
        state: WidgetState,
    ) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val albumArt = getCachedAlbumArt(state.artworkUri)
        val views = createTurntableRemoteViews(getCachedCircularAlbumArt(albumArt), state.isPlaying, state.isLiked)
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
        controls: WidgetControls = WidgetControls(),
    ): RemoteViews {
        fun create(
            width: Int,
            height: Int,
        ): RemoteViews {
            val policy = musicWidgetSizePolicy(width, height, context.resources.configuration.fontScale)
            val views =
                when (policy.layout) {
                    MusicWidgetLayout.CONTROLS -> {
                        createCompactControlsRemoteViews(isPlaying)
                    }

                    MusicWidgetLayout.WIDE -> {
                        createCompactWideRemoteViews(title, artist, albumArt, isPlaying).apply {
                            setViewVisibility(R.id.widget_wide_artwork, if (policy.showArtwork) View.VISIBLE else View.GONE)
                        }
                    }

                    MusicWidgetLayout.SQUARE -> {
                        createCompactSquareRemoteViews(title, artist, albumArt, isPlaying).apply {
                            setViewVisibility(R.id.widget_square_album_art, if (policy.showArtwork) View.VISIBLE else View.GONE)
                        }
                    }

                    MusicWidgetLayout.PLAYER -> {
                        createRemoteViews(title, artist, albumArt, isPlaying, isLiked, duration, currentPosition)
                    }
                }
            val ids =
                when (policy.layout) {
                    MusicWidgetLayout.CONTROLS -> {
                        intArrayOf(
                            R.id.widget_controls_play_container,
                            R.id.widget_controls_prev_container,
                            R.id.widget_controls_next_container,
                        )
                    }

                    MusicWidgetLayout.WIDE -> {
                        intArrayOf(
                            R.id.widget_wide_play_container,
                            R.id.widget_wide_prev_container,
                            R.id.widget_wide_next_container,
                        )
                    }

                    MusicWidgetLayout.SQUARE -> {
                        intArrayOf(
                            R.id.widget_square_play_container,
                            R.id.widget_square_prev_container,
                            R.id.widget_square_next_container,
                        )
                    }

                    MusicWidgetLayout.PLAYER -> {
                        intArrayOf(
                            R.id.widget_play_pause_container,
                            R.id.widget_prev_container,
                            R.id.widget_next_container,
                        )
                    }
                }
            val icons =
                when (policy.layout) {
                    MusicWidgetLayout.CONTROLS -> {
                        intArrayOf(
                            R.id.widget_controls_play_pause,
                            R.id.widget_controls_prev,
                            R.id.widget_controls_next,
                        )
                    }

                    MusicWidgetLayout.WIDE -> {
                        intArrayOf(R.id.widget_wide_play_pause, R.id.widget_wide_prev, R.id.widget_wide_next)
                    }

                    MusicWidgetLayout.SQUARE -> {
                        intArrayOf(R.id.widget_square_play_pause, R.id.widget_square_prev, R.id.widget_square_next)
                    }

                    MusicWidgetLayout.PLAYER -> {
                        intArrayOf(R.id.widget_play_pause, R.id.widget_prev, R.id.widget_next)
                    }
                }
            bindControl(views, ids[0], if (isPlaying) R.string.pause else R.string.play, controls.canPlayPause, icons[0])
            bindControl(views, ids[1], R.string.previous, controls.canPrevious, icons[1])
            bindControl(views, ids[2], R.string.next, controls.canNext, icons[2])
            if (policy.layout == MusicWidgetLayout.PLAYER) {
                bindControl(views, R.id.widget_like_button, if (isLiked) R.string.unlike else R.string.action_like, controls.canLike)
            }
            return views
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            if (!sizes.isNullOrEmpty()) {
                return RemoteViews(sizes.distinct().associateWith { create(it.width.toInt(), it.height.toInt()) })
            }
        }
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minWidth)
        val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minHeight)
        return RemoteViews(create(maxWidth, minHeight), create(minWidth, maxHeight))
    }

    private fun bindControl(
        views: RemoteViews,
        id: Int,
        label: Int,
        enabled: Boolean,
        iconId: Int = id,
    ) {
        views.setContentDescription(id, context.getString(label))
        views.setBoolean(id, "setEnabled", enabled)
        views.setInt(iconId, "setImageAlpha", if (enabled) 255 else 97)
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
        views.setImageViewBitmap(R.id.widget_album_art, albumArt?.let { getRoundedCornerBitmap(it) } ?: getRoundedDefaultIcon())
        views.setImageViewResource(R.id.widget_play_pause, if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
        views.setInt(R.id.widget_play_pause_container, "setBackgroundResource", playButtonBackground(isPlaying, inGroup = false))
        views.setInt(R.id.widget_like_container, "setBackgroundResource", likeButtonBackground(isLiked))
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
        views.setInt(R.id.widget_controls_play_container, "setBackgroundResource", playButtonBackground(isPlaying, inGroup = true))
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
            albumArt?.let { getRoundedCornerBitmap(it) } ?: getRoundedDefaultIcon(),
        )
        views.setImageViewResource(
            R.id.widget_square_play_pause,
            if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        views.setInt(R.id.widget_square_play_container, "setBackgroundResource", playButtonBackground(isPlaying, inGroup = true))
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
            albumArt?.let { getRoundedCornerBitmap(it) } ?: getRoundedDefaultIcon(),
        )
        views.setImageViewResource(
            R.id.widget_wide_play_pause,
            if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        views.setInt(R.id.widget_wide_play_container, "setBackgroundResource", playButtonBackground(isPlaying, inGroup = true))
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
            if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        views.setInt(R.id.widget_turntable_play_container, "setBackgroundResource", playButtonBackground(isPlaying, inGroup = false))
        views.setInt(R.id.widget_turntable_like_button, "setBackgroundResource", likeButtonBackground(isLiked))
        views.setImageViewResource(
            R.id.widget_turntable_like_icon,
            if (isLiked) R.drawable.ic_widget_heart_nav else R.drawable.ic_widget_heart_outline_nav,
        )
        views.setOnClickPendingIntent(R.id.widget_turntable_album_art, getOpenAppIntent())
        views.setOnClickPendingIntent(
            R.id.widget_turntable_play_container,
            getMusicWidgetIntent(TurntableWidgetReceiver.ACTION_TURNTABLE_PLAY_PAUSE, 6),
        )
        views.setOnClickPendingIntent(
            R.id.widget_turntable_prev_button,
            getMusicWidgetIntent(TurntableWidgetReceiver.ACTION_TURNTABLE_PREVIOUS, 7),
        )
        views.setOnClickPendingIntent(
            R.id.widget_turntable_next_button,
            getMusicWidgetIntent(TurntableWidgetReceiver.ACTION_TURNTABLE_NEXT, 8),
        )
        views.setOnClickPendingIntent(
            R.id.widget_turntable_like_button,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_LIKE, 9),
        )
        return views
    }

    private suspend fun getCachedAlbumArt(artworkUri: String?): Bitmap? {
        if (artworkUri != null && artworkUri == cachedArtworkUri && cachedAlbumArt != null) return cachedAlbumArt
        val albumArt = artworkUri?.let { loadAlbumArt(it, 300) }
        cachedArtworkUri = artworkUri
        cachedAlbumArt = albumArt
        cachedCircularAlbumArt = null
        return albumArt
    }

    private fun getCachedCircularAlbumArt(albumArt: Bitmap?): Bitmap? =
        cachedCircularAlbumArt ?: albumArt?.let(::getCookieBitmap)?.also { cachedCircularAlbumArt = it }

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

    private fun getRoundedDefaultIcon(): Bitmap {
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        val bitmap = createBitmap(300, 300)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, 300, 300)
        drawable.draw(canvas)
        return getRoundedCornerBitmap(bitmap)
    }

    private fun getCircularDefaultIcon(): Bitmap {
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        val bitmap = createBitmap(300, 300)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, 300, 300)
        drawable.draw(canvas)
        return getCookieBitmap(bitmap)
    }

    private fun getOpenAppIntent(): PendingIntent = openAppPendingIntent(context, 0)

    private fun getMusicWidgetIntent(
        action: String,
        requestCode: Int,
    ): PendingIntent = widgetActionPendingIntent(context, action, requestCode)
}
