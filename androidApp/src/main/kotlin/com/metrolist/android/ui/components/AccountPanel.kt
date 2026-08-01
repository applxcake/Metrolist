package com.metrolist.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.ExpressiveSettingsGroup
import com.metrolist.android.ui.component.ExpressiveSettingsItem
import com.metrolist.android.ui.component.NewAction
import com.metrolist.android.ui.component.NewActionGrid
import com.metrolist.android.ui.component.NewIconButton
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountPanel(
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToSwitchChannel: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }
    val accountName = authManager.accountName
    val accountEmail = authManager.accountEmail
    val accountHandle = authManager.accountChannelHandle
    val accountImageUrl = authManager.accountThumbnail
    val palette = MaterialTheme.colorScheme

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showTokenPrompt by remember { mutableStateOf(false) }
    val firstActionFocusRequester = remember { FocusRequester() }

    RequestTvFocus(firstActionFocusRequester, showLogoutDialog)

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (Settings.shared.pureBlack) Color.Black else palette.surfaceContainerLow,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp)
                    .verticalScroll(rememberScrollState())
                    .focusGroup(),
        ) {
            // Header: App Branding and Close
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary,
                )
                Spacer(Modifier.weight(1f))
                NewIconButton(
                    icon = { Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(R.string.close)) },
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp),
                )
            }

            Spacer(Modifier.height(16.dp))

            // Profile Section
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(palette.surfaceContainer)
                        .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(80.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(palette.surfaceContainerHighest)
                                .clickable {
                                    if (!isLoggedIn) {
                                        onDismiss()
                                        onNavigateToLogin()
                                    }
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoggedIn && accountImageUrl.isNotEmpty()) {
                            AsyncImage(
                                url = accountImageUrl,
                                contentDescription = accountName,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                            )
                        } else {
                            Icon(
                                MetrolistIcons.Outlined.Person,
                                contentDescription = null,
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                if (isLoggedIn) {
                    Text(
                        text = accountName.ifBlank { stringResource(R.string.account) },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (accountHandle.isNotEmpty() || accountEmail.isNotEmpty()) {
                        Text(
                            text = accountHandle.ifBlank { accountEmail },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                } else {
                    Text(
                        text = stringResource(R.string.guest),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.side_menu_sign_in_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(20.dp))

                    TextButton(
                        onClick = {
                            onDismiss()
                            onNavigateToLogin()
                        },
                        colors = ButtonDefaults.textButtonColors(containerColor = palette.primaryContainer, contentColor = palette.onPrimaryContainer),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().tvFocusHighlight(RoundedCornerShape(12.dp)),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.login), fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Quick Actions Grid
            NewActionGrid(
                actions =
                    listOf(
                        NewAction(
                            icon = { Icon(MetrolistIcons.Outlined.Settings, contentDescription = null) },
                            text = stringResource(R.string.settings),
                            onClick = {
                                onDismiss()
                                onNavigateToSettings()
                            },
                        ),
                        NewAction(
                            icon = { Icon(MetrolistIcons.Outlined.Extension, contentDescription = null) },
                            text = stringResource(R.string.integrations),
                            onClick = {
                                onDismiss()
                                onNavigateToIntegrations()
                            },
                        ),
                        NewAction(
                            icon = { Icon(MetrolistIconsBrand.Token, contentDescription = null) },
                            text = if (showTokenPrompt && isLoggedIn) stringResource(R.string.side_menu_view_token_confirm) else stringResource(R.string.token_login_title),
                            onClick = {
                                if (!isLoggedIn) {
                                    onDismiss()
                                    onNavigateToTokenLogin()
                                } else if (!showTokenPrompt) {
                                    showTokenPrompt = true
                                } else {
                                    onDismiss()
                                    onNavigateToTokenLogin()
                                }
                            },
                        ),
                    ),
                columns = 3,
            )

            if (isLoggedIn) {
                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = palette.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(16.dp))

                ExpressiveSettingsGroup(
                    title = stringResource(R.string.account),
                    items =
                        listOf(
                            ExpressiveSettingsItem(
                                icon = MetrolistIcons.Outlined.Person,
                                title = { Text(stringResource(R.string.side_menu_personalized_content)) },
                                trailingContent = {
                                    ExpressiveSwitch(
                                        checked = Settings.shared.useLoginForBrowse,
                                        onCheckedChange = {
                                            Settings.shared.useLoginForBrowse = it
                                            authManager.setUseLoginForBrowse(it)
                                        },
                                    )
                                },
                                onClick = {
                                    Settings.shared.useLoginForBrowse = !Settings.shared.useLoginForBrowse
                                    authManager.setUseLoginForBrowse(Settings.shared.useLoginForBrowse)
                                },
                            ),
                            ExpressiveSettingsItem(
                                icon = MetrolistIcons.Outlined.Sync,
                                title = { Text(stringResource(R.string.side_menu_auto_sync)) },
                                trailingContent = {
                                    ExpressiveSwitch(
                                        checked = Settings.shared.ytmSync,
                                        onCheckedChange = { Settings.shared.ytmSync = it },
                                    )
                                },
                                onClick = { Settings.shared.ytmSync = !Settings.shared.ytmSync },
                            ),
                            ExpressiveSettingsItem(
                                icon = MetrolistIcons.Rounded.Shuffle,
                                title = { Text(stringResource(R.string.switch_youtube_channel)) },
                                onClick = {
                                    onDismiss()
                                    onNavigateToSwitchChannel()
                                },
                            ),
                            ExpressiveSettingsItem(
                                icon = MetrolistIcons.AutoMirrored.Outlined.Logout,
                                title = { Text(stringResource(R.string.action_logout), color = palette.error) },
                                iconTint = palette.error,
                                iconContainerColor = palette.error.copy(alpha = 0.1f),
                                onClick = { showLogoutDialog = true },
                            ),
                        ),
                )
            }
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
                        onDismiss()
                    },
                ) {
                    Text(stringResource(R.string.action_logout), color = palette.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
