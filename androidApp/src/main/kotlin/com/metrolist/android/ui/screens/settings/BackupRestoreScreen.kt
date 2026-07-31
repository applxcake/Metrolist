package com.metrolist.android.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.R
import com.metrolist.android.backup.BackupRestoreManager
import com.metrolist.android.playlistimport.PlaylistImportManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun BackupRestoreScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val database: MusicDatabase = koinInject()
    val applicationScope: CoroutineScope = koinInject()
    val scope = rememberCoroutineScope()
    val manager =
        remember(context, database, applicationScope) {
            BackupRestoreManager(context.applicationContext, database, applicationScope)
        }
    val playlistImportManager =
        remember(context, database) {
            PlaylistImportManager(context.applicationContext, database, GlobalYouTubeRepository.instance)
        }
    val playlists by database.dao().allPlaylists().collectAsState(emptyList())
    val editablePlaylists = playlists.filter { it.isEditable }
    var isBusy by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var showBackupWarning by remember { mutableStateOf(false) }
    var warningSeconds by remember { mutableStateOf(5) }
    var showYouTubeImportDialog by remember { mutableStateOf(false) }
    var youtubePlaylistUrl by remember { mutableStateOf("") }
    var pendingPlaylistImport by remember { mutableStateOf<PendingPlaylistImport?>(null) }
    var importPlaylistName by remember { mutableStateOf("") }
    var importAsSynced by remember { mutableStateOf(false) }
    var selectedDestinationPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }

    LaunchedEffect(showBackupWarning) {
        if (showBackupWarning) {
            warningSeconds = 5
            while (warningSeconds > 0) {
                delay(1_000.milliseconds)
                warningSeconds--
            }
        }
    }

    val backupSuccess = stringResource(R.string.backup_create_success)
    val backupFailed = stringResource(R.string.backup_create_failed)

    val createBackupLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/zip"),
        ) { uri ->
            if (uri != null) {
                selectedDestinationPlaylist = null
                importAsSynced = false
                scope.launch {
                    isBusy = true
                    val result = manager.backup(uri)
                    isBusy = false
                    Toast.makeText(context, if (result.isSuccess) backupSuccess else backupFailed, Toast.LENGTH_SHORT).show()
                }
            }
        }

    val restoreLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            restoreUri = uri
        }
    val csvImportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    isBusy = true
                    playlistImportManager
                        .readCsv(uri)
                        .onSuccess { tracks ->
                            val name =
                                uri.lastPathSegment
                                    ?.substringAfterLast(
                                        '/',
                                    )?.substringBeforeLast('.')
                                    .orEmpty()
                                    .ifBlank { "Imported playlist" }
                            pendingPlaylistImport = PendingPlaylistImport.Csv(name, tracks)
                            importPlaylistName = name
                        }.onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                    isBusy = false
                }
            }
        }

    if (showBackupWarning) {
        AlertDialog(
            onDismissRequest = { showBackupWarning = false },
            title = { Text(stringResource(R.string.backup_sensitive_title)) },
            text = {
                Text(
                    stringResource(R.string.backup_sensitive_message),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = warningSeconds == 0,
                    onClick = {
                        showBackupWarning = false
                        runCatching { createBackupLauncher.launch("metrolist-backup.zip") }
                    },
                ) {
                    Text(
                        if (warningSeconds ==
                            0
                        ) {
                            stringResource(R.string.action_backup)
                        } else {
                            "${stringResource(R.string.action_backup)} ($warningSeconds)"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupWarning = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoreUri = null
                        scope.launch {
                            isBusy = true
                            isRestoring = true
                            val result = manager.restore(uri)
                            isBusy = false
                            isRestoring = false
                            result.exceptionOrNull()?.let { error ->
                                restoreError = error.restoreMessage(context)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreUri = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    restoreError?.let { message ->
        AlertDialog(
            onDismissRequest = { restoreError = null },
            title = { Text(stringResource(R.string.restore_failed)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { restoreError = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    if (showYouTubeImportDialog) {
        AlertDialog(
            onDismissRequest = { showYouTubeImportDialog = false },
            title = { Text(stringResource(R.string.import_youtube_playlist)) },
            text = {
                OutlinedTextField(
                    value = youtubePlaylistUrl,
                    onValueChange = { youtubePlaylistUrl = it },
                    label = { Text(stringResource(R.string.playlist_url)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = youtubePlaylistUrl.isNotBlank(),
                    onClick = {
                        showYouTubeImportDialog = false
                        selectedDestinationPlaylist = null
                        importAsSynced = false
                        scope.launch {
                            isBusy = true
                            playlistImportManager
                                .loadYouTubePlaylist(youtubePlaylistUrl)
                                .onSuccess { (title, songs) ->
                                    pendingPlaylistImport = PendingPlaylistImport.YouTube(title, songs)
                                    importPlaylistName = title
                                }.onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                            isBusy = false
                        }
                    },
                ) { Text(stringResource(R.string.load_playlist)) }
            },
            dismissButton = {
                TextButton(onClick = { showYouTubeImportDialog = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    pendingPlaylistImport?.let { pending ->
        AlertDialog(
            onDismissRequest = {
                pendingPlaylistImport = null
                selectedDestinationPlaylist = null
            },
            title = { Text(stringResource(R.string.import_playlist)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = importPlaylistName,
                        onValueChange = { importPlaylistName = it },
                        label = { Text(stringResource(R.string.playlist_name)) },
                        enabled = selectedDestinationPlaylist == null,
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedDestinationPlaylist == null && !importAsSynced,
                            onClick = {
                                selectedDestinationPlaylist = null
                                importAsSynced = false
                            },
                            label = { Text(stringResource(R.string.local_playlist)) },
                        )
                        FilterChip(
                            selected = selectedDestinationPlaylist == null && importAsSynced,
                            onClick = {
                                selectedDestinationPlaylist = null
                                importAsSynced = true
                            },
                            label = { Text(stringResource(R.string.youtube_music)) },
                        )
                    }
                    if (pending is PendingPlaylistImport.YouTube && editablePlaylists.isNotEmpty()) {
                        Text(stringResource(R.string.or_choose_existing_playlist))
                        editablePlaylists.take(6).forEach { playlist ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                RadioButton(
                                    selected = selectedDestinationPlaylist?.id == playlist.id,
                                    onClick = { selectedDestinationPlaylist = playlist },
                                )
                                Text(playlist.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedDestinationPlaylist != null || importPlaylistName.isNotBlank(),
                    onClick = {
                        pendingPlaylistImport = null
                        scope.launch {
                            isBusy = true
                            val songs =
                                when (pending) {
                                    is PendingPlaylistImport.Csv -> playlistImportManager.resolveCsvTracks(pending.tracks)
                                    is PendingPlaylistImport.YouTube -> pending.songs
                                }
                            val destination =
                                selectedDestinationPlaylist?.let(PlaylistImportManager.Destination::EXISTING)
                                    ?: if (importAsSynced) {
                                        PlaylistImportManager.Destination.NEW_SYNCED
                                    } else {
                                        PlaylistImportManager.Destination.NEW_LOCAL
                                    }
                            playlistImportManager
                                .import(importPlaylistName, songs, destination)
                                .onSuccess {
                                    Toast
                                        .makeText(
                                            context,
                                            resources.getString(R.string.playlist_import_success, songs.size),
                                            Toast.LENGTH_LONG,
                                        ).show()
                                }.onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                            selectedDestinationPlaylist = null
                            isBusy = false
                        }
                    },
                ) { Text(stringResource(R.string.import_playlist)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingPlaylistImport = null
                        selectedDestinationPlaylist = null
                    },
                ) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    if (isRestoring) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        ) {
            Surface(shape = androidx.compose.material3.MaterialTheme.shapes.extraLarge) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    ContainedLoadingIndicator()
                    Text(
                        stringResource(R.string.restore_in_progress),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    SettingsSubScreen(
        title = stringResource(R.string.backup_restore_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.backup_restore_title),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.action_backup),
                        description =
                            if (isBusy) {
                                stringResource(
                                    R.string.backup_restore_busy,
                                )
                            } else {
                                stringResource(R.string.backup_restore_export_desc)
                            },
                        enabled = !isBusy,
                        onClick = { showBackupWarning = true },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.action_restore),
                        description =
                            if (isBusy) {
                                stringResource(
                                    R.string.backup_restore_busy,
                                )
                            } else {
                                stringResource(R.string.backup_restore_import_desc)
                            },
                        enabled = !isBusy,
                        onClick = { runCatching { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) } },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_csv_playlist),
                        description = stringResource(R.string.import_csv_playlist_description),
                        enabled = !isBusy,
                        onClick = { csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain")) },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_youtube_playlist),
                        description = stringResource(R.string.import_youtube_playlist_description),
                        enabled = !isBusy,
                        onClick = { showYouTubeImportDialog = true },
                    ),
                ),
        )
    }
}

private fun Throwable.restoreMessage(context: android.content.Context): String =
    when (this) {
        is BackupRestoreManager.IncompatibleBackupException -> {
            context.getString(
                R.string.restore_database_incompatible,
                backupVersion,
                currentVersion,
            )
        }

        is BackupRestoreManager.RestoreFailedException -> {
            context.getString(
                R.string.restore_failed_detail,
                context.getString(stage.descriptionResource),
                cause?.message?.takeIf(String::isNotBlank) ?: context.getString(R.string.restore_error_unknown),
            )
        }

        else -> {
            context.getString(
                R.string.restore_failed_detail,
                context.getString(R.string.restore_stage_reading_backup),
                message?.takeIf(String::isNotBlank) ?: context.getString(R.string.restore_error_unknown),
            )
        }
    }

private val BackupRestoreManager.RestoreStage.descriptionResource: Int
    get() =
        when (this) {
            BackupRestoreManager.RestoreStage.READING_BACKUP -> R.string.restore_stage_reading_backup
            BackupRestoreManager.RestoreStage.READING_SETTINGS -> R.string.restore_stage_reading_settings
            BackupRestoreManager.RestoreStage.VALIDATING_DATABASE -> R.string.restore_stage_validating_database
            BackupRestoreManager.RestoreStage.CONVERTING_DATABASE -> R.string.restore_stage_converting_database
            BackupRestoreManager.RestoreStage.STOPPING_APP -> R.string.restore_stage_stopping_app
            BackupRestoreManager.RestoreStage.INSTALLING_DATABASE -> R.string.restore_stage_installing_database
            BackupRestoreManager.RestoreStage.VERIFYING_DATABASE -> R.string.restore_stage_verifying_database
            BackupRestoreManager.RestoreStage.APPLYING_SETTINGS -> R.string.restore_stage_applying_settings
            BackupRestoreManager.RestoreStage.RESTARTING_APP -> R.string.restore_stage_restarting_app
        }

private sealed interface PendingPlaylistImport {
    val suggestedName: String

    data class Csv(
        override val suggestedName: String,
        val tracks: List<PlaylistImportManager.CsvTrack>,
    ) : PendingPlaylistImport

    data class YouTube(
        override val suggestedName: String,
        val songs: List<SongItem>,
    ) : PendingPlaylistImport
}
