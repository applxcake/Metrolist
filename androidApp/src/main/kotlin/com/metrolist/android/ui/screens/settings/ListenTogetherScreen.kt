package com.metrolist.android.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.listen_together_share_logs
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.ui.listentogether.ListenTogetherBlockedUsersScreen as SharedListenTogetherBlockedUsersScreen
import com.metrolist.shared.ui.listentogether.ListenTogetherLogsScreen as SharedListenTogetherLogsScreen
import com.metrolist.shared.ui.listentogether.ListenTogetherScreen as SharedListenTogetherScreen
import com.metrolist.shared.ui.listentogether.ListenTogetherServerScreen as SharedListenTogetherServerScreen
import com.metrolist.shared.ui.listentogether.ListenTogetherSettingsScreen as SharedListenTogetherSettingsScreen

@Composable
fun ListenTogetherScreen(
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    val context = LocalContext.current
    val copiedMessage = stringResource(Res.string.copied)
    SharedListenTogetherScreen(
        manager = LocalListenTogetherManager.current,
        onNavigateBack = onNavigateBack,
        onNavigateToSettings = onNavigateToSettings,
        onCopyText = { label, text -> context.copyToClipboard(label, text, copiedMessage) },
        onEventMessage = { message, isFailure ->
            Toast.makeText(context, message, if (isFailure) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
        },
        bottomInset = LocalMiniPlayerBottomInset.current,
    )
}

@Composable
fun ListenTogetherSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToServer: () -> Unit,
    onNavigateToBlockedUsers: () -> Unit,
    onNavigateToLogs: () -> Unit,
) {
    SharedListenTogetherSettingsScreen(
        manager = LocalListenTogetherManager.current,
        onNavigateBack = onNavigateBack,
        onNavigateToServer = onNavigateToServer,
        onNavigateToBlockedUsers = onNavigateToBlockedUsers,
        onNavigateToLogs = onNavigateToLogs,
        bottomInset = LocalMiniPlayerBottomInset.current,
    )
}

@Composable
fun ListenTogetherServerScreen(onNavigateBack: () -> Unit) {
    SharedListenTogetherServerScreen(
        manager = LocalListenTogetherManager.current,
        onNavigateBack = onNavigateBack,
        bottomInset = LocalMiniPlayerBottomInset.current,
    )
}

@Composable
fun ListenTogetherBlockedUsersScreen(onNavigateBack: () -> Unit) {
    SharedListenTogetherBlockedUsersScreen(
        manager = LocalListenTogetherManager.current,
        onNavigateBack = onNavigateBack,
        bottomInset = LocalMiniPlayerBottomInset.current,
    )
}

@Composable
fun ListenTogetherLogsScreen(onNavigateBack: () -> Unit) {
    val listenTogetherShareLogsText = stringResource(Res.string.listen_together_share_logs)

    val context = LocalContext.current
    val copiedMessage = stringResource(Res.string.copied)
    SharedListenTogetherLogsScreen(
        manager = LocalListenTogetherManager.current,
        onNavigateBack = onNavigateBack,
        onCopyText = { label, text -> context.copyToClipboard(label, text, copiedMessage) },
        onShareText = { logText ->
            val shareIntent =
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, logText)
                }
            context.startActivitySafely(
                Intent.createChooser(shareIntent, listenTogetherShareLogsText),
            )
        },
        bottomInset = LocalMiniPlayerBottomInset.current,
    )
}

private fun Context.copyToClipboard(
    label: String,
    text: String,
    copiedMessage: String,
) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(this, copiedMessage, Toast.LENGTH_SHORT).show()
}
