package com.metrolist.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.settings.Settings
import com.metrolist.android.R
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.android.ui.component.rememberSettingsIconTones
import io.ktor.util.collections.getValue
import io.ktor.utils.io.InternalAPI

@Composable
fun AccountPanel(
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }
    val accountName = authManager.accountName
    val accountImageUrl = authManager.accountThumbnail
    val coroutineScope = rememberCoroutineScope()
    val iconTones = rememberSettingsIconTones()
    val palette = MaterialTheme.colorScheme
    val tonicColors = Pair(palette.onPrimaryContainer, palette.primaryContainer)

    fun tone(name: String) =
        if (Settings.shared.useColorfulIcons) {
            iconTones[name] ?: iconTones.getValue("neutral")
        } else tonicColors

    var showLoginChoice by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 16.dp, bottom = 16.dp)
                    .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AccountHeaderCard(
                isLoggedIn = isLoggedIn,
                accountName = accountName,
                accountImageUrl = accountImageUrl,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Material3SettingsGroup(
                items =
                    buildList {
                        if (!isLoggedIn) {
                            add(
                                Material3SettingsItem(
                                    icon = Icons.AutoMirrored.Outlined.Login,
                                    iconContainerColor = tone("orange").second,
                                    iconTint = tone("orange").first,
                                    title = { Text(stringResource(R.string.action_login)) },
                                    description = {
                                        Text(stringResource(R.string.account_login_google_description))
                                    },
                                    onClick = { showLoginChoice = true },
                                ),
                            )
                        } else {
                            add(
                                Material3SettingsItem(
                                    icon = Icons.Outlined.Key,
                                    iconContainerColor = tone("rose").second,
                                    iconTint = tone("rose").first,
                                    title = { Text(stringResource(R.string.advanced_login)) },
                                    description = {
                                        Text(stringResource(R.string.account_login_token_description))
                                    },
                                    onClick = onNavigateToTokenLogin,
                                ),
                            )
                            add(
                                Material3SettingsItem(
                                    icon = Icons.AutoMirrored.Outlined.Logout,
                                    iconContainerColor = tone("amber").second,
                                    iconTint = tone("amber").first,
                                    title = {
                                        Text(
                                            text = stringResource(R.string.action_logout),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = { showLogoutDialog = true },
                                ),
                            )
                        }
                    },
            )

            Spacer(modifier = Modifier.height(12.dp))

            Material3SettingsGroup(
                items =
                    listOf(
                        Material3SettingsItem(
                            icon = Icons.Outlined.History,
                            iconContainerColor = tone("purple").second,
                            iconTint = tone("purple").first,
                            title = { Text(stringResource(R.string.history)) },
                            onClick = onNavigateToHistory,
                        ),
                        Material3SettingsItem(
                            icon = Icons.Outlined.BarChart,
                            iconContainerColor = tone("blue").second,
                            iconTint = tone("blue").first,
                            title = { Text(stringResource(R.string.statistics)) },
                            onClick = onNavigateToStatistics,
                        ),
                    ),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Material3SettingsGroup(
                items =
                    listOf(
                        Material3SettingsItem(
                            icon = Icons.Outlined.Sync,
                            iconContainerColor = tone("cyan").second,
                            iconTint = tone("cyan").first,
                            title = { Text(stringResource(R.string.integrations)) },
                            onClick = onNavigateToIntegrations,
                        ),
                    ),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Material3SettingsGroup(
                items =
                    listOf(
                        Material3SettingsItem(
                            icon = Icons.Outlined.Settings,
                            iconContainerColor = tone("neutral").second,
                            iconTint = tone("neutral").first,
                            title = { Text(stringResource(R.string.settings)) },
                            onClick = onNavigateToSettings,
                        ),
                    ),
            )
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(stringResource(R.string.action_logout)) },
            text = { Text(stringResource(R.string.logout_dialog_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_logout),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showLoginChoice) {
        AlertDialog(
            onDismissRequest = { showLoginChoice = false },
            title = { Text(stringResource(R.string.action_login)) },
            text = { Text(stringResource(R.string.account_login_choice_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLoginChoice = false
                        onNavigateToLogin()
                    },
                ) {
                    Text(stringResource(R.string.account_login_choice_google))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLoginChoice = false
                        onNavigateToTokenLogin()
                    },
                ) {
                    Text(stringResource(R.string.account_login_choice_token))
                }
            },
        )
    }
}

@Composable
private fun AccountHeaderCard(
    isLoggedIn: Boolean,
    accountName: String,
    accountImageUrl: String,
) {
    ElevatedCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccountAvatar(
                isLoggedIn = isLoggedIn,
                accountImageUrl = accountImageUrl,
            )

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text =
                    if (isLoggedIn && accountName.isNotBlank()) {
                        accountName
                    } else {
                        stringResource(R.string.guest)
                    },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun AccountAvatar(
    isLoggedIn: Boolean,
    accountImageUrl: String,
) {
    if (isLoggedIn && accountImageUrl.isNotEmpty()) {
        AsyncImage(
            url = accountImageUrl,
            contentDescription = null,
            modifier =
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )
        return
    }

    Box(
        modifier =
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(32.dp),
        )
    }
}
