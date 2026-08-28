package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.desktop.backup.DesktopBackupRestoreManager
import com.metrolist.desktop.spotifyimport.DesktopSpotifyImportFlow
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_data
import com.metrolist.shared.generated.resources.backup_created
import com.metrolist.shared.generated.resources.backup_failed
import com.metrolist.shared.generated.resources.backup_filename
import com.metrolist.shared.generated.resources.backup_picker_title
import com.metrolist.shared.generated.resources.backup_restore
import com.metrolist.shared.generated.resources.backup_sensitive_message
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.could_not_open_file_picker
import com.metrolist.shared.generated.resources.create_backup
import com.metrolist.shared.generated.resources.create_backup_countdown
import com.metrolist.shared.generated.resources.create_backup_desc
import com.metrolist.shared.generated.resources.create_backup_dialog_title
import com.metrolist.shared.generated.resources.import_from_spotify
import com.metrolist.shared.generated.resources.import_from_spotify_desc
import com.metrolist.shared.generated.resources.import_playlist
import com.metrolist.shared.generated.resources.restore
import com.metrolist.shared.generated.resources.restore_backup
import com.metrolist.shared.generated.resources.restore_backup_confirm
import com.metrolist.shared.generated.resources.restore_backup_desc
import com.metrolist.shared.generated.resources.restore_failed
import com.metrolist.shared.generated.resources.restore_replaces_data
import com.metrolist.shared.generated.resources.restoring_backup
import com.metrolist.shared.generated.resources.sensitive_backup
import com.metrolist.shared.generated.resources.sign_in_before_spotify_import
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.io.File
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun BackupRestoreSettingsScreen(colorScheme: ColorScheme) {
    val scope = rememberCoroutineScope()
    val database: MusicDatabase = koinInject()
    var showBackupWarning by remember { mutableStateOf(false) }
    var warningSeconds by remember { mutableIntStateOf(5) }
    var restoreFile by remember { mutableStateOf<File?>(null) }
    var isRestoring by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var showSpotifyImport by remember { mutableStateOf(false) }

    val appData = stringResource(Res.string.app_data)
    val restorePickerTitle = stringResource(Res.string.backup_picker_title)
    val createBackupDialogTitle = stringResource(Res.string.create_backup_dialog_title)
    val backupFilename = stringResource(Res.string.backup_filename)
    val backupCreated = stringResource(Res.string.backup_created)
    val couldNotOpenFilePickerFmt = stringResource(Res.string.could_not_open_file_picker, "%1\$s")
    val backupFailedFmt = stringResource(Res.string.backup_failed, "%1\$s")
    val signInBeforeSpotifyImport = stringResource(Res.string.sign_in_before_spotify_import)
    val restoreFailedFmt = stringResource(Res.string.restore_failed, "%1\$s")

    LaunchedEffect(showBackupWarning) {
        if (showBackupWarning) {
            warningSeconds = 5
            while (warningSeconds > 0) {
                delay(1_000.milliseconds)
                warningSeconds--
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(Res.string.backup_restore), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Material3SettingsGroup(
            title = appData,
            colorScheme = colorScheme,
            searchKeywords = listOf("backup", "restore", "export", "import"),
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text(stringResource(Res.string.create_backup)) },
                        description = { Text(stringResource(Res.string.create_backup_desc)) },
                        onClick = { showBackupWarning = true },
                    ),
                    Material3SettingsItem(
                        title = { Text(stringResource(Res.string.restore_backup)) },
                        description = { Text(stringResource(Res.string.restore_backup_desc)) },
                        onClick = {
                            scope.launch {
                                runCatching {
                                    FileKit.openFilePicker(
                                        type = FileKitType.File(listOf("zip")),
                                        dialogSettings = FileKitDialogSettings(title = restorePickerTitle),
                                    )
                                }.onSuccess { selected -> restoreFile = selected?.file }
                                    .onFailure { status = couldNotOpenFilePickerFmt.format(it.message ?: "") }
                            }
                        },
                    ),
                ),
        )
        Material3SettingsGroup(
            title = stringResource(Res.string.import_playlist),
            colorScheme = colorScheme,
            searchKeywords = listOf("spotify", "playlist", "import", "transfer"),
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text(stringResource(Res.string.import_from_spotify)) },
                        description = { Text(stringResource(Res.string.import_from_spotify_desc)) },
                        onClick = {
                            if (GlobalYouTubeRepository.instance.canManagePlaylists()) {
                                status = null
                                showSpotifyImport = true
                            } else {
                                status = signInBeforeSpotifyImport
                            }
                        },
                    ),
                ),
        )
        status?.let {
            Text(
                it,
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                color = colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showBackupWarning) {
        AlertDialog(
            onDismissRequest = { showBackupWarning = false },
            title = { Text(stringResource(Res.string.sensitive_backup)) },
            text = {
                Text(
                    stringResource(Res.string.backup_sensitive_message),
                    color = colorScheme.error,
                )
            },
            confirmButton = {
                Button(
                    enabled = warningSeconds == 0,
                    onClick = {
                        showBackupWarning = false
                        scope.launch {
                            runCatching {
                                FileKit.openFileSaver(
                                    suggestedName = backupFilename,
                                    defaultExtension = "zip",
                                    allowedExtensions = setOf("zip"),
                                    dialogSettings = FileKitDialogSettings(title = createBackupDialogTitle),
                                )
                            }.onSuccess { selected ->
                                val destination = selected?.file ?: return@onSuccess
                                val result = withContext(Dispatchers.IO) { DesktopBackupRestoreManager.backup(destination) }
                                status = result.fold({ backupCreated }, { backupFailedFmt.format(it.message ?: "") })
                            }.onFailure { status = couldNotOpenFilePickerFmt.format(it.message ?: "") }
                        }
                    },
                ) {
                    Text(
                        if (warningSeconds ==
                            0
                        ) {
                            stringResource(Res.string.create_backup)
                        } else {
                            stringResource(Res.string.create_backup_countdown, warningSeconds)
                        },
                    )
                }
            },
            dismissButton = { TextButton(onClick = { showBackupWarning = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }

    restoreFile?.let { file ->
        AlertDialog(
            onDismissRequest = { restoreFile = null },
            title = { Text(stringResource(Res.string.restore_backup_confirm)) },
            text = {
                Text(
                    stringResource(Res.string.restore_replaces_data),
                )
            },
            confirmButton = {
                Button(onClick = {
                    restoreFile = null
                    isRestoring = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { DesktopBackupRestoreManager.stageRestore(file) }
                        result
                            .onSuccess { DesktopBackupRestoreManager.restart().getOrThrow() }
                            .onFailure {
                                isRestoring = false
                                status = restoreFailedFmt.format(it.message ?: "")
                            }
                    }
                }) { Text(stringResource(Res.string.restore)) }
            },
            dismissButton = { TextButton(onClick = { restoreFile = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }

    if (isRestoring) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    ContainedLoadingIndicator()
                    Text(stringResource(Res.string.restoring_backup), textAlign = TextAlign.Center)
                }
            }
        }
    }

    if (showSpotifyImport) {
        DesktopSpotifyImportFlow(
            database = database,
            onDismissRequest = { showSpotifyImport = false },
            onStatus = { status = it },
        )
    }
}
