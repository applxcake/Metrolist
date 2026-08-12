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
        Text("Backup and restore", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Material3SettingsGroup(
            title = "App data",
            colorScheme = colorScheme,
            searchKeywords = listOf("backup", "restore", "export", "import"),
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Create backup") },
                        description = { Text("Export all settings, accounts, credentials, and library data") },
                        onClick = { showBackupWarning = true },
                    ),
                    Material3SettingsItem(
                        title = { Text("Restore backup") },
                        description = { Text("Import an Android or desktop Metrolist backup and restart") },
                        onClick = {
                            scope.launch {
                                runCatching {
                                    FileKit.openFilePicker(
                                        type = FileKitType.File(listOf("zip")),
                                        dialogSettings = FileKitDialogSettings(title = "Restore Metrolist backup"),
                                    )
                                }.onSuccess { selected -> restoreFile = selected?.file }
                                    .onFailure { status = "Could not open file picker: ${it.message}" }
                            }
                        },
                    ),
                ),
        )
        Material3SettingsGroup(
            title = "Playlist imports",
            colorScheme = colorScheme,
            searchKeywords = listOf("spotify", "playlist", "import", "transfer"),
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Import from Spotify") },
                        description = { Text("Choose Spotify playlists, review their songs, and copy them to YouTube Music") },
                        onClick = {
                            if (GlobalYouTubeRepository.instance.canManagePlaylists()) {
                                status = null
                                showSpotifyImport = true
                            } else {
                                status = "Sign in to YouTube Music before importing Spotify playlists."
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
            title = { Text("Sensitive backup") },
            text = {
                Text(
                    "Backups contain your API keys, account credentials, authentication cookies, session tokens, and other sensitive information. Anyone with this file WILL be able to access your accounts. Store it securely and NEVER SHARE IT.",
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
                                    suggestedName = "metrolist-backup",
                                    defaultExtension = "zip",
                                    allowedExtensions = setOf("zip"),
                                    dialogSettings = FileKitDialogSettings(title = "Create Metrolist backup"),
                                )
                            }.onSuccess { selected ->
                                val destination = selected?.file ?: return@onSuccess
                                val result = withContext(Dispatchers.IO) { DesktopBackupRestoreManager.backup(destination) }
                                status = result.fold({ "Backup created" }, { "Backup failed: ${it.message}" })
                            }.onFailure { status = "Could not open file picker: ${it.message}" }
                        }
                    },
                ) { Text(if (warningSeconds == 0) "Create backup" else "Create backup ($warningSeconds)") }
            },
            dismissButton = { TextButton(onClick = { showBackupWarning = false }) { Text("Cancel") } },
        )
    }

    restoreFile?.let { file ->
        AlertDialog(
            onDismissRequest = { restoreFile = null },
            title = { Text("Restore backup?") },
            text = {
                Text(
                    "This replaces your current settings, credentials, accounts, and library data. Metrolist will restart automatically.",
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
                                status = "Restore failed: ${it.message}"
                            }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { restoreFile = null }) { Text("Cancel") } },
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
                    Text("Restoring your backup…\nMetrolist will restart automatically.", textAlign = TextAlign.Center)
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
