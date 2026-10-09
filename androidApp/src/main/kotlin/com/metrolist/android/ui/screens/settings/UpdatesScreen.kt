package com.metrolist.android.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.metrolist.android.ui.utils.formatFileSize
import com.metrolist.android.update.AppUpdateManager
import com.metrolist.android.update.AppUpdateState
import com.metrolist.android.update.GitHubRelease
import com.metrolist.android.update.UpdateFailure
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.general
import com.metrolist.shared.generated.resources.percent_symbol
import com.metrolist.shared.generated.resources.update_pending
import com.metrolist.shared.generated.resources.updates_auto_check
import com.metrolist.shared.generated.resources.updates_changelog
import com.metrolist.shared.generated.resources.updates_changelogs
import com.metrolist.shared.generated.resources.updates_check
import com.metrolist.shared.generated.resources.updates_checking
import com.metrolist.shared.generated.resources.updates_date
import com.metrolist.shared.generated.resources.updates_digest_failed
import com.metrolist.shared.generated.resources.updates_download_failed
import com.metrolist.shared.generated.resources.updates_download_progress
import com.metrolist.shared.generated.resources.updates_error
import com.metrolist.shared.generated.resources.updates_install
import com.metrolist.shared.generated.resources.updates_installer_failed
import com.metrolist.shared.generated.resources.updates_last_check
import com.metrolist.shared.generated.resources.updates_no_updates
import com.metrolist.shared.generated.resources.updates_notifications
import com.metrolist.shared.generated.resources.updates_pending_title
import com.metrolist.shared.generated.resources.updates_release_unavailable
import com.metrolist.shared.generated.resources.updates_retry
import com.metrolist.shared.generated.resources.updates_size
import com.metrolist.shared.generated.resources.updates_status_current
import com.metrolist.shared.generated.resources.updates_title
import com.metrolist.shared.generated.resources.updates_version
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.text.DateFormat
import java.util.Date
import com.metrolist.shared.settings.Settings as AppSettings

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdatesScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by AppUpdateManager.state.collectAsState()
    val releases by AppUpdateManager.releases.collectAsState()
    var expandedRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var installAfterPermission by remember { mutableStateOf<AppUpdateState.Downloaded?>(null) }
    var autoInstallHandled by rememberSaveable { mutableStateOf(false) }
    var installerError by remember { mutableStateOf(false) }

    val installPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            installAfterPermission?.let { downloaded ->
                if (AppUpdateManager.canInstallPackages(context)) {
                    installerError = !AppUpdateManager.install(context, downloaded.file)
                    installAfterPermission = null
                }
            }
        }
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            AppSettings.shared.updateNotifications = granted
        }

    fun install(downloaded: AppUpdateState.Downloaded) {
        installerError = false
        if (AppUpdateManager.canInstallPackages(context)) {
            installerError = !AppUpdateManager.install(context, downloaded.file)
        } else {
            installAfterPermission = downloaded
            val permissionIntent =
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    "package:${context.packageName}".toUri(),
                )
            installerError =
                runCatching {
                    check(permissionIntent.resolveActivity(context.packageManager) != null)
                    installPermissionLauncher.launch(permissionIntent)
                }.isFailure
        }
    }

    LaunchedEffect(Unit) {
        if (state is AppUpdateState.Idle) AppUpdateManager.check(context)
    }
    LaunchedEffect(state) {
        val downloaded = state as? AppUpdateState.Downloaded ?: return@LaunchedEffect
        if (!autoInstallHandled) {
            autoInstallHandled = true
            install(downloaded)
        }
    }

    SettingsSubScreen(
        title = stringResource(Res.string.updates_title),
        onNavigateBack = onNavigateBack,
    ) {
        UpdateStatusCard(state)

        if (installerError) {
            Text(
                text = stringResource(Res.string.updates_installer_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        SettingsSubScreenGroup(
            title = stringResource(Res.string.general),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(Res.string.updates_auto_check),
                        checked = AppSettings.shared.checkForUpdates,
                        onCheckedChange = { AppSettings.shared.checkForUpdates = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(Res.string.updates_notifications),
                        checked = AppSettings.shared.updateNotifications,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                AppSettings.shared.updateNotifications = enabled
                            }
                        },
                    ),
                ),
        )

        when (val current = state) {
            AppUpdateState.Checking -> {
                CheckingContent()
            }

            is AppUpdateState.Available -> {
                UpdateDetails(
                    release = current.release,
                    buttonText = stringResource(Res.string.action_download),
                    onAction = { scope.launch { AppUpdateManager.download(context, current.release) } },
                )
            }

            is AppUpdateState.Downloading -> {
                UpdateDetails(
                    release = current.release,
                    progress = current.progress,
                    buttonText =
                        stringResource(
                            Res.string.updates_download_progress,
                            current.progress,
                            stringResource(Res.string.percent_symbol),
                        ),
                    onAction = null,
                )
            }

            is AppUpdateState.Downloaded -> {
                UpdateDetails(
                    release = current.release,
                    buttonText = stringResource(Res.string.updates_install),
                    onAction = { install(current) },
                )
            }

            is AppUpdateState.Error -> {
                ErrorContent(current.failure) {
                    val release = current.release
                    scope.launch {
                        if (release == null || current.failure == UpdateFailure.CHECK) {
                            AppUpdateManager.check(context)
                        } else {
                            AppUpdateManager.download(context, release)
                        }
                    }
                }
            }

            AppUpdateState.Idle, is AppUpdateState.UpToDate -> {
                UpToDateContent {
                    scope.launch { AppUpdateManager.check(context) }
                }
            }
        }

        if (releases.isNotEmpty()) {
            SettingsSubScreenGroup(title = stringResource(Res.string.updates_changelogs)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    releases.forEach { release ->
                        ReleaseRow(release) { expandedRelease = release }
                    }
                }
            }
        }
    }

    expandedRelease?.let { release ->
        ReleaseNotesSheet(release = release, onDismiss = { expandedRelease = null })
    }
}

@Composable
private fun UpdateStatusCard(state: AppUpdateState) {
    val available =
        when (state) {
            is AppUpdateState.Available -> state.release
            is AppUpdateState.Downloading -> state.release
            is AppUpdateState.Downloaded -> state.release
            is AppUpdateState.Error -> state.release
            else -> null
        }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(stringResource(Res.string.updates_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text =
                    if (available == null) {
                        stringResource(Res.string.updates_status_current, AppUpdateManager.currentVersion)
                    } else {
                        stringResource(Res.string.update_pending)
                    },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UpToDateContent(onCheck: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            stringResource(Res.string.updates_no_updates),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        InfoCard(
            primary = stringResource(Res.string.updates_version),
            value = AppUpdateManager.currentVersion,
            secondary = stringResource(Res.string.updates_last_check),
            secondaryValue =
                AppSettings.shared.lastUpdateCheckTimestamp
                    .takeIf { it > 0 }
                    ?.let {
                        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it))
                    }.orEmpty(),
        )
        Button(onClick = onCheck, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(stringResource(Res.string.updates_check))
        }
    }
}

@Composable
private fun CheckingContent() {
    Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ContainedLoadingIndicator()
            Text(stringResource(Res.string.updates_checking))
        }
    }
}

@Composable
private fun ErrorContent(
    failure: UpdateFailure,
    onRetry: () -> Unit,
) {
    val message =
        when (failure) {
            UpdateFailure.NO_APK -> stringResource(Res.string.updates_release_unavailable)
            UpdateFailure.DIGEST -> stringResource(Res.string.updates_digest_failed)
            UpdateFailure.DOWNLOAD -> stringResource(Res.string.updates_download_failed)
            UpdateFailure.CHECK -> stringResource(Res.string.updates_error)
        }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(message, color = MaterialTheme.colorScheme.error)
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.updates_retry)) }
    }
}

@Composable
private fun UpdateDetails(
    release: GitHubRelease,
    progress: Int? = null,
    buttonText: String,
    onAction: (() -> Unit)?,
) {
    val asset = release.apk
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            stringResource(Res.string.updates_pending_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        InfoCard(
            primary = stringResource(Res.string.updates_version),
            value = release.version,
            secondary = stringResource(Res.string.updates_size),
            secondaryValue = asset?.size?.let(::formatFileSize).orEmpty(),
            tertiary = stringResource(Res.string.updates_date),
            tertiaryValue = release.publishedAt?.substringBefore('T').orEmpty(),
        )
        progress?.let {
            LinearProgressIndicator(progress = { it / 100f }, modifier = Modifier.fillMaxWidth())
        }
        Text(stringResource(Res.string.updates_changelog), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        GitHubMarkdown(release.body.orEmpty())
        Button(enabled = onAction != null, onClick = { onAction?.invoke() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(buttonText)
        }
    }
}

@Composable
private fun InfoCard(
    primary: String,
    value: String,
    secondary: String? = null,
    secondaryValue: String? = null,
    tertiary: String? = null,
    tertiaryValue: String? = null,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(24.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Text(primary, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (secondary != null || tertiary != null) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    secondary?.let { LabeledValue(it, secondaryValue.orEmpty(), Modifier.weight(1f)) }
                    tertiary?.let { LabeledValue(it, tertiaryValue.orEmpty(), Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun LabeledValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(label, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ReleaseRow(
    release: GitHubRelease,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(8.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(release.version, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(release.publishedAt?.substringBefore('T').orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
