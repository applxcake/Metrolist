/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import android.app.Notification
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList

/** Requests Android 16+ Live Update presentation while media is actively playing. */
@UnstableApi
internal class PromotedMediaNotificationProvider(
    private val delegate: DefaultMediaNotificationProvider,
) : MediaNotification.Provider {
    constructor(context: Context) : this(DefaultMediaNotificationProvider(context))

    override fun createNotification(
        mediaSession: MediaSession,
        mediaButtonPreferences: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback,
    ): MediaNotification =
        delegate
            .createNotification(
                mediaSession,
                mediaButtonPreferences,
                actionFactory,
            ) { updated -> onNotificationChangedCallback.onNotificationChanged(updated.promoteIfPlaying(mediaSession)) }
            .promoteIfPlaying(mediaSession)

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        extras: Bundle,
    ): Boolean = delegate.handleCustomCommand(session, action, extras)

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo = delegate.notificationChannelInfo

    private fun MediaNotification.promoteIfPlaying(mediaSession: MediaSession): MediaNotification {
        if (Build.VERSION.SDK_INT < 36 || !mediaSession.player.isPlaying) return this
        notification.flags = notification.flags or Notification.FLAG_ONGOING_EVENT
        notification.extras.putBoolean(NotificationCompat.EXTRA_REQUEST_PROMOTED_ONGOING, true)
        return this
    }
}
