package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.backup.DesktopBackupRestoreManager
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.logo
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.onboarding.OnboardingContent
import com.metrolist.shared.ui.onboarding.OnboardingPage
import com.metrolist.shared.ui.onboarding.OnboardingPageContent
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource

@Composable
fun DesktopOnboarding(onComplete: (sendCrashReports: Boolean, openLogin: Boolean) -> Unit) {
    val pages = remember { listOf(OnboardingPage.WELCOME, OnboardingPage.CRASH_REPORTS, OnboardingPage.FINISH) }
    var pageIndex by remember { mutableStateOf(0) }
    var sendCrashReports by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val page = pages[pageIndex]

    fun nextPage() {
        error = null
        if (pageIndex < pages.lastIndex) {
            pageIndex++
        } else {
            onComplete(sendCrashReports, false)
        }
    }

    fun restoreBackup() {
        scope.launch {
            error = null
            val selected =
                runCatching {
                    FileKit.openFilePicker(
                        type = FileKitType.File(listOf("zip")),
                        dialogSettings = FileKitDialogSettings(title = "Restore Metrolist backup"),
                    )
                }.getOrElse {
                    error = "Could not open the backup picker: ${it.message}"
                    return@launch
                } ?: return@launch

            isWorking = true
            withContext(Dispatchers.IO) { DesktopBackupRestoreManager.stageRestore(selected.file) }
                .onSuccess {
                    Settings.shared.desktopOnboardingComplete = true
                    Settings.shared.desktopPendingOnboardingSentryConsent = sendCrashReports.toString()
                    DesktopBackupRestoreManager.restart().exceptionOrNull()?.let {
                        error = "The backup is ready, but Metrolist could not restart: ${it.message}"
                        isWorking = false
                    }
                }.onFailure {
                    error = "Restore failed: ${it.message}"
                    isWorking = false
                }
        }
    }

    val content =
        OnboardingPageContent(
            page = page,
            title =
                when (page) {
                    OnboardingPage.WELCOME -> "Music without the noise"
                    OnboardingPage.CRASH_REPORTS -> "Help improve Metrolist"
                    OnboardingPage.FINISH -> "You're all set"
                    else -> kotlin.error("Unsupported desktop onboarding page")
                },
            description =
                when (page) {
                    OnboardingPage.WELCOME -> {
                        "Set up privacy before your first listen."
                    }

                    OnboardingPage.CRASH_REPORTS -> {
                        "Share optional diagnostics through Sentry to help us find and fix problems faster. " +
                            "You can change this anytime in Settings."
                    }

                    OnboardingPage.FINISH -> {
                        "Setup is complete. Start listening, or bring your account and data with you first."
                    }
                },
            icon =
                when (page) {
                    OnboardingPage.WELCOME -> MetrolistIcons.Outlined.MusicNote
                    OnboardingPage.CRASH_REPORTS -> MetrolistIcons.Outlined.Security
                    OnboardingPage.FINISH -> MetrolistIcons.Filled.Check
                },
            step = pageIndex + 1,
            stepCount = pages.size,
            primaryLabel =
                when (page) {
                    OnboardingPage.WELCOME -> "Begin setup"
                    OnboardingPage.CRASH_REPORTS -> "Yes"
                    OnboardingPage.FINISH -> "Finish"
                },
            secondaryLabel = if (page == OnboardingPage.CRASH_REPORTS) "No" else null,
            isWorking = isWorking,
            error = error,
            backLabel = "Back",
            onPrimary = {
                if (page == OnboardingPage.CRASH_REPORTS) sendCrashReports = true
                nextPage()
            },
            onSecondary =
                if (page == OnboardingPage.CRASH_REPORTS) {
                    {
                        sendCrashReports = false
                        nextPage()
                    }
                } else {
                    null
                },
            onBack =
                if (pageIndex > 0) {
                    {
                        error = null
                        pageIndex--
                    }
                } else {
                    null
                },
        )

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        OnboardingContent(
            content = content,
            welcomeContent = { modifier ->
                Image(
                    painter = painterResource(Res.drawable.logo),
                    contentDescription = "Metrolist",
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                    modifier = modifier,
                )
            },
            featureContent = { targetPage ->
                if (targetPage == OnboardingPage.CRASH_REPORTS) {
                    DiagnosticsFeatures()
                } else if (targetPage == OnboardingPage.FINISH) {
                    FinishActions(
                        onLogin = { onComplete(sendCrashReports, true) },
                        onRestore = ::restoreBackup,
                    )
                }
                if (isWorking) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ContainedLoadingIndicator()
                    }
                }
            },
        )
    }
}

@Composable
private fun DiagnosticsFeatures() {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InfoCard(MetrolistIcons.Filled.Check, "Sentry reporting only turns on when you choose Yes.")
        InfoCard(MetrolistIcons.Outlined.Info, "Reports help diagnose crashes, app errors, and playback failures.")
        InfoCard(MetrolistIcons.Outlined.Security, "Credentials, tokens, cookies, and signed URLs are excluded.")
        TextButton(onClick = { runCatching { uriHandler.openUri(PRIVACY_POLICY_URL) } }) {
            Text("Read our privacy policy")
        }
    }
}

@Composable
private fun FinishActions(
    onLogin: () -> Unit,
    onRestore: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(onClick = onLogin, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Icon(MetrolistIcons.AutoMirrored.Filled.Login, contentDescription = null)
            Text("Log in", modifier = Modifier.padding(start = 10.dp))
        }
        OutlinedButton(onClick = onRestore, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Icon(MetrolistIcons.Outlined.SettingsBackupRestore, contentDescription = null)
            Text("Restore from backup", modifier = Modifier.padding(start = 10.dp))
        }
        InfoCard(MetrolistIcons.Outlined.Settings, "Use Settings to make Metrolist yours.")
    }
}

@Composable
private fun InfoCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private const val PRIVACY_POLICY_URL = "https://metrolist.cc/privacy"
