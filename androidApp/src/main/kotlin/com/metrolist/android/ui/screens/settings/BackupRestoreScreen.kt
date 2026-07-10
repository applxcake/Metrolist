package com.metrolist.android.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.android.backup.BackupRestoreManager
import com.metrolist.shared.db.MusicDatabase
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun BackupRestoreScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val database: MusicDatabase = koinInject()
    val scope = rememberCoroutineScope()
    val manager = remember(context, database) { BackupRestoreManager(context.applicationContext, database) }
    var isBusy by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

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
                            val result = manager.restore(uri)
                            isBusy = false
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
                    onClick = { runCatching { createBackupLauncher.launch("metrolist-backup.zip") } },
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
