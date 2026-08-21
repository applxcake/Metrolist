package com.metrolist.android.ui.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.screens.settings.SettingsSubScreen
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.toSongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun RecognitionHistoryScreen(onNavigateBack: () -> Unit) {
    val database: MusicDatabase = koinInject()
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var confirmClearHistory by remember { mutableStateOf(false) }
    val history by remember(query) {
        if (query.isBlank()) {
            database.dao().recognitionHistory()
        } else {
            database.dao().searchRecognitionHistory(query.trim())
        }
    }.collectAsState(initial = emptyList())

    SettingsSubScreen(
        title = stringResource(R.string.recognition_history),
        onNavigateBack = onNavigateBack,
        contentScrollable = false,
    ) {
        RecognitionHistoryContent(
            history = history,
            query = query,
            onQueryChange = { query = it },
            onPlay = { entry ->
                entry.toSongItem()?.let { playerConnection?.playSong(it, "") }
            },
            onDelete = { entry ->
                scope.launch(Dispatchers.IO) {
                    database.dao().deleteRecognitionHistoryById(entry.id)
                }
            },
            onClear = { confirmClearHistory = true },
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text(stringResource(R.string.clear_recognition_history_question)) },
            text = { Text(stringResource(R.string.clear_recognition_history_description)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearHistory = false
                        scope.launch(Dispatchers.IO) { database.dao().clearRecognitionHistory() }
                    },
                ) {
                    Text(stringResource(R.string.clear), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
