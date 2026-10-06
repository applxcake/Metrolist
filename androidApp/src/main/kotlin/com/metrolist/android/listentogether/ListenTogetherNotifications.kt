package com.metrolist.android.listentogether

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.shared.listentogether.ListenTogetherApprovalNotification
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.listentogether.listenTogetherApprovalNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

internal class ListenTogetherNotifications(
    private val context: Context,
    private val manager: ListenTogetherManager,
    scope: CoroutineScope,
) {
    val screenVisible = MutableStateFlow(false)
    private val notifications = NotificationManagerCompat.from(context)
    private var posted = emptyMap<String, ListenTogetherApprovalNotification>()

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notifications.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.listen_together), NotificationManager.IMPORTANCE_HIGH),
            )
        }
        // Notifications may survive process death, but approval actions require the live room session.
        notifications.activeNotifications.filter { it.tag?.startsWith("metrolist-approval://") == true }.forEach {
            notifications.cancel(it.tag, it.id)
        }
        scope.launch {
            combine(
                combine(manager.role, manager.isInRoom) { role, inRoom -> if (inRoom) role else ListenTogetherRoomRole.NONE },
                manager.roomState,
                manager.pendingJoinRequests,
                manager.pendingSuggestions,
                screenVisible,
            ) { role, room, joins, suggestions, visible ->
                listenTogetherApprovalNotifications(role, room?.roomCode, visible, joins, suggestions)
            }.collect { requests ->
                val current = requests.associateBy { it.notificationUri().toString() }
                (posted.keys - current.keys).forEach { notifications.cancel(it, 0) }
                val delivered = current.filter { (tag, request) -> posted[tag] == request || post(tag, request) }
                posted = delivered
            }
        }
    }

    fun respond(intent: Intent) {
        if (intent.action != ACTION_APPROVE && intent.action != ACTION_REJECT) return
        val request =
            listenTogetherApprovalNotifications(
                manager.role.value,
                manager.roomState.value
                    ?.roomCode
                    .takeIf { manager.isInRoom.value },
                screenVisible = false,
                manager.pendingJoinRequests.value,
                manager.pendingSuggestions.value,
            ).firstOrNull { it.notificationUri() == intent.data } ?: return
        val approve = intent.action == ACTION_APPROVE
        if (request.isSuggestion) {
            if (approve) manager.approveSuggestion(request.requestId) else manager.rejectSuggestion(request.requestId)
        } else {
            if (approve) manager.approveJoin(request.requestId) else manager.rejectJoin(request.requestId)
        }
        notifications.cancel(request.notificationUri().toString(), 0)
    }

    private fun post(
        tag: String,
        request: ListenTogetherApprovalNotification,
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val text = listOfNotNull(request.username, request.trackTitle).joinToString("\n")
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setSubText(context.getString(R.string.listen_together))
                .setContentTitle(
                    context.getString(
                        if (request.isSuggestion) R.string.listen_together_pending_suggestions else R.string.listen_together_pending_users,
                    ),
                ).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(
                    PendingIntent.getActivity(
                        context,
                        0,
                        Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_LISTEN_TOGETHER),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                ).setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .addAction(0, context.getString(R.string.approve), action(request, ACTION_APPROVE))
                .addAction(0, context.getString(R.string.reject), action(request, ACTION_REJECT))
                .build()
        return try {
            notifications.notify(tag, 0, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun action(
        request: ListenTogetherApprovalNotification,
        action: String,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ListenTogetherNotificationReceiver::class.java).setAction(action).setData(request.notificationUri()),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun ListenTogetherApprovalNotification.notificationUri(): Uri =
        Uri
            .Builder()
            .scheme("metrolist-approval")
            .authority(roomCode)
            .appendPath(if (isSuggestion) "suggestion" else "join")
            .appendPath(requestId)
            .build()

    companion object {
        private const val CHANNEL_ID = "listen_together_approvals"
        private const val ACTION_APPROVE = "com.metrolist.android.action.APPROVE_LISTEN_TOGETHER"
        private const val ACTION_REJECT = "com.metrolist.android.action.REJECT_LISTEN_TOGETHER"
    }
}

class ListenTogetherNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        AndroidListenTogetherManager.respondToNotification(intent)
        intent.dataString?.let { NotificationManagerCompat.from(context).cancel(it, 0) }
    }
}
