/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.android.App
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.android.recognition.MusicRecognitionService
import com.metrolist.android.recognition.RecognitionWidgetService
import com.metrolist.shared.recognition.RecognitionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

class RecognizerWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        refresh(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        refresh(context)
    }

    private fun refresh(context: Context) {
        if (!(context.applicationContext as App).startup.isReady) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                RecognizerWidgets.update(context)
            } catch (error: Exception) {
                Timber.e(error, "Failed to refresh recognizer widgets")
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object RecognizerWidgets : KoinComponent {
    private const val TINY_MAX_WIDTH_DP = 110
    private val imageLoader: ImageLoader by inject()

    suspend fun update(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val widgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, RecognizerWidgetReceiver::class.java))
        if (widgetIds.isEmpty()) return
        val status = MusicRecognitionService.status.value
        val artwork =
            (status as? RecognitionStatus.Success)
                ?.result
                ?.let { it.coverArtUrl ?: it.coverArtHqUrl }
                ?.let { loadArtwork(context, it) }
        widgetIds.forEach { widgetId ->
            val minWidth = appWidgetManager.getAppWidgetOptions(widgetId).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val views =
                if (minWidth in 1 until TINY_MAX_WIDTH_DP) {
                    RemoteViews(context.packageName, R.layout.widget_recognizer_tiny)
                } else {
                    RemoteViews(context.packageName, R.layout.widget_recognizer).also { bindDetails(context, it, status, artwork) }
                }
            bindMic(context, views, status)
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    private fun bindMic(
        context: Context,
        views: RemoteViews,
        status: RecognitionStatus,
    ) {
        val active = status is RecognitionStatus.Listening || status is RecognitionStatus.Processing
        views.setViewVisibility(R.id.widget_recognizer_progress, if (active) View.VISIBLE else View.GONE)
        views.setInt(
            R.id.widget_recognizer_mic_button,
            "setBackgroundResource",
            if (active) R.drawable.widget_mic_active_bg else R.drawable.widget_mic_bg,
        )
        views.setImageViewResource(
            R.id.widget_recognizer_mic_icon,
            if (active) R.drawable.ic_widget_mic_active else R.drawable.ic_widget_mic,
        )
        // Without the permission the app has to ask for it, so the mic opens the recognition screen instead
        val micIntent =
            if (MusicRecognitionService.hasRecordPermission(context)) {
                PendingIntent.getForegroundService(
                    context,
                    REQUEST_TOGGLE,
                    Intent(context, RecognitionWidgetService::class.java).setAction(RecognitionWidgetService.ACTION_TOGGLE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            } else {
                openRecognitionIntent(context)
            }
        views.setOnClickPendingIntent(R.id.widget_recognizer_mic_container, micIntent)
    }

    private fun bindDetails(
        context: Context,
        views: RemoteViews,
        status: RecognitionStatus,
        artwork: Bitmap?,
    ) {
        val (title, subtitle) =
            when (status) {
                RecognitionStatus.Ready -> context.getString(R.string.widget_recognizer_tap_to_search) to null
                RecognitionStatus.Listening -> context.getString(R.string.listening) to null
                RecognitionStatus.Processing -> context.getString(R.string.widget_recognizer_processing) to null
                is RecognitionStatus.Success -> status.result.title to status.result.artist
                is RecognitionStatus.NoMatch -> context.getString(R.string.widget_recognizer_no_match) to null
                is RecognitionStatus.Error -> context.getString(R.string.recognition_failed) to status.message
            }
        views.setTextViewText(R.id.widget_recognizer_title, title)
        views.setTextViewText(R.id.widget_recognizer_subtitle, subtitle.orEmpty())
        views.setViewVisibility(R.id.widget_recognizer_subtitle, if (subtitle.isNullOrBlank()) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_recognizer_album_art, if (artwork != null) View.VISIBLE else View.GONE)
        artwork?.let { views.setImageViewBitmap(R.id.widget_recognizer_album_art, it) }
        val openIntent = openRecognitionIntent(context)
        views.setOnClickPendingIntent(R.id.widget_recognizer_text_area, openIntent)
        views.setOnClickPendingIntent(R.id.widget_recognizer_album_art, openIntent)
    }

    private fun openRecognitionIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_RECOGNITION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private suspend fun loadArtwork(
        context: Context,
        url: String,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(url)
                        .size(240, 240)
                        .allowHardware(false)
                        .build()
                imageLoader
                    .execute(request)
                    .image
                    ?.toBitmap()
                    ?.let(::getRoundedCornerBitmap)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    private const val REQUEST_TOGGLE = 700
    private const val REQUEST_OPEN = 701
}
