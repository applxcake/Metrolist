package com.metrolist.android.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.backup.BackupRestoreManager
import com.metrolist.shared.db.MusicDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun BackupRestoreScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val database: MusicDatabase = koinInject()
    val applicationScope: CoroutineScope = koinInject()
    val scope = rememberCoroutineScope()
    val manager = remember(context, database, applicationScope) {
        BackupRestoreManager(context.applicationContext, database, applicationScope)
    }
    var isBusy by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showBackupWarning by remember { mutableStateOf(false) }
    var warningSeconds by remember { mutableStateOf(5) }

    LaunchedEffect(showBackupWarning) {
        if (showBackupWarning) {
            warningSeconds = 5
            while (warningSeconds > 0) {
                delay(1_000)
                warningSeconds--
            }
        }
    }

    val backupSuccess = stringResource(R.string.backup_create_success)
    val backupFailed = stringResource(R.string.backup_create_failed)
    val restoreFailed = stringResource(R.string.restore_failed)
    val restoreIncompatible = stringResource(R.string.restore_database_incompatible)

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                val result = manager.backup(uri)
                isBusy = false
                Toast.makeText(context, if (result.isSuccess) backupSuccess else backupFailed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        restoreUri = uri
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
                    Text(if (warningSeconds == 0) stringResource(R.string.action_backup) else "${stringResource(R.string.action_backup)} ($warningSeconds)")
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
                                val message = if (error is BackupRestoreManager.IncompatibleBackupException) {
                                    restoreIncompatible
                                } else {
                                    restoreFailed
                                }
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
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
            items = listOf(
                SettingsSubScreenItem(
                    title = stringResource(R.string.action_backup),
                    description = if (isBusy) stringResource(R.string.backup_restore_busy) else stringResource(R.string.backup_restore_export_desc),
                    enabled = !isBusy,
                    onClick = { showBackupWarning = true },
                ),
                SettingsSubScreenItem(
                    title = stringResource(R.string.action_restore),
                    description = if (isBusy) stringResource(R.string.backup_restore_busy) else stringResource(R.string.backup_restore_import_desc),
                    enabled = !isBusy,
                    onClick = { runCatching { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) } },
                ),
            ),
        )
    }
}
