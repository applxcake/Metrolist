package com.metrolist.android.onboarding

import androidx.compose.ui.graphics.vector.ImageVector

internal enum class OnboardingPage {
    WELCOME,
    MIGRATION,
    MIGRATION_COMPLETE,
    CRASH_REPORTS,
    NOTIFICATIONS,
    FINISH,
}

internal enum class OnboardingDestination {
    HOME,
    LOGIN,
    BACKUP_RESTORE,
}

internal data class OnboardingAccount(
    val service: String,
    val displayName: String,
    val imageUrl: String?,
    val fallbackIcon: ImageVector,
    val fetchGoogleImage: Boolean = false,
    val fetchLastFmImage: Boolean = false,
)

internal data class OnboardingPageContent(
    val page: OnboardingPage,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val step: Int,
    val stepCount: Int,
    val primaryLabel: String,
    val secondaryLabel: String?,
    val isWorking: Boolean,
    val error: String?,
    val accounts: List<OnboardingAccount> = emptyList(),
    val onPrimary: () -> Unit,
    val onSecondary: (() -> Unit)?,
    val onBack: (() -> Unit)?,
    val onLogin: () -> Unit,
    val onRestore: () -> Unit,
)
