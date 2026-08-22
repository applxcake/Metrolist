package com.metrolist.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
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
    val accountImageUrl = authManager.accountThumbnail
    val palette = MaterialTheme.colorScheme
    val tonicColors = Pair(palette.onPrimaryContainer, palette.primaryContainer)
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showToken by remember { mutableStateOf(false) }
    var showListeningActivity by remember { mutableStateOf(false) }
    val firstActionFocusRequester = remember { FocusRequester() }

    RequestTvFocus(firstActionFocusRequester, showLogoutDialog)

    Box(
        modifier =
            Modifier
                .fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
        )
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 72.dp, start = 16.dp, end = 16.dp)
                    .clip(RoundedCornerShape(28.dp)),
            shape = MaterialTheme.shapes.large,
            color = palette.surface,
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier =
                    Modifier
                        .padding(vertical = 12.dp)
                        .focusGroup()
                        .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.tvFocusHighlight(CircleShape)) {
                        Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(R.string.close))
                    }
                }

                Spacer(Modifier.height(8.dp))
                Material3SettingsGroup(
                    horizontalPadding = 0.dp,
                    items =
                        listOf(
                            Material3SettingsItem(
                                leadingContent = {
                                    if (isLoggedIn && accountImageUrl.isNotEmpty()) {
                                        AsyncImage(
                                            url = accountImageUrl,
                                            contentDescription = null,
                                            modifier = Modifier.size(40.dp).clip(CircleShape),
                                        )
                                    } else {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(palette.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                MetrolistIcons.Outlined.Person,
                                                contentDescription = null,
                                                tint = palette.onPrimaryContainer,
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    }
                                },
                                title = {
                                    Text(
                                        if (isLoggedIn && accountName.isNotBlank()) accountName else stringResource(R.string.login),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                description =
                                    if (isLoggedIn && accountEmail.isNotEmpty()) {
                                        { Text(accountEmail, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    } else {
                                        null
                                    },
                                trailingContent = {
                                    if (isLoggedIn) {
                                        OutlinedButton(
                                            onClick = { showLogoutDialog = true },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.error),
                                            border = BorderStroke(1.dp, palette.error),
                                        ) {
                                            Text(stringResource(R.string.action_logout))
                                        }
                                    }
                                },
                                onClick = {
                                    if (!isLoggedIn) {
                                        onDismiss()
                                        onNavigateToLogin()
                                    }
                                },
                                modifier = Modifier.focusRequester(firstActionFocusRequester),
                            ),
                        ),
                )

                Spacer(Modifier.height(8.dp))
                Material3SettingsGroup(
                    horizontalPadding = 0.dp,
                    items =
                        buildList {
                            add(
                                Material3SettingsItem(
                                    icon = MetrolistIconsBrand.Token,
                                    iconContainerColor = tonicColors.second,
                                    iconTint = tonicColors.first,
                                    title = {
                                        Text(
                                            when {
                                                !isLoggedIn -> stringResource(R.string.token_login_title)
                                                showToken -> stringResource(R.string.side_menu_view_token_confirm)
                                                else -> stringResource(R.string.side_menu_view_token)
                                            },
                                        )
                                    },
                                    onClick = {
                                        if (!isLoggedIn) {
                                            onDismiss()
                                            onNavigateToTokenLogin()
                                        } else if (!showToken) {
                                            showToken = true
                                        } else {
                                            onDismiss()
                                            onNavigateToTokenLogin()
                                        }
                                    },
                                ),
                            )
                            if (isLoggedIn) {
                                add(
                                    Material3SettingsItem(
                                        icon = MetrolistIcons.Outlined.Person,
                                        iconContainerColor = tonicColors.second,
                                        iconTint = tonicColors.first,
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
                                )
                                add(
                                    Material3SettingsItem(
                                        icon = MetrolistIcons.Outlined.Sync,
                                        iconContainerColor = tonicColors.second,
                                        iconTint = tonicColors.first,
                                        title = { Text(stringResource(R.string.side_menu_auto_sync)) },
                                        trailingContent = {
                                            ExpressiveSwitch(
                                                checked = Settings.shared.ytmSync,
                                                onCheckedChange = { Settings.shared.ytmSync = it },
                                            )
                                        },
                                        onClick = { Settings.shared.ytmSync = !Settings.shared.ytmSync },
                                    ),
                                )
                                add(
                                    Material3SettingsItem(
                                        icon = MetrolistIcons.Outlined.AccountCircle,
                                        iconContainerColor = tonicColors.second,
                                        iconTint = tonicColors.first,
                                        title = { Text(stringResource(R.string.switch_youtube_channel)) },
                                        onClick = {
                                            onDismiss()
                                            onNavigateToSwitchChannel()
                                        },
                                    ),
                                )
                            }
                        },
                )

                Spacer(Modifier.height(8.dp))
                Material3SettingsGroup(
                    horizontalPadding = 0.dp,
                    items =
                        buildList {
                            add(
                                Material3SettingsItem(
                                    icon = MetrolistIcons.Outlined.Extension,
                                    iconContainerColor = tonicColors.second,
                                    iconTint = tonicColors.first,
                                    title = { Text(stringResource(R.string.integrations)) },
                                    onClick = {
                                        onDismiss()
                                        onNavigateToIntegrations()
                                    },
                                ),
                            )
                            val lastFmUsername = Settings.shared.lastFmUsername
                            if (lastFmUsername.isNotBlank()) {
                                add(
                                    Material3SettingsItem(
                                        icon = MetrolistIconsBrand.LastFm,
                                        iconContainerColor = tonicColors.second,
                                        iconTint = tonicColors.first,
                                        title = { Text(stringResource(R.string.lastfm_profile)) },
                                        description = {
                                            Text(
                                                if (Settings.shared.lastFmActivityEnabled) {
                                                    stringResource(R.string.lastfm_activity_on)
                                                } else {
                                                    stringResource(R.string.lastfm_activity_off)
                                                },
                                            )
                                        },
                                        onClick = {
                                            showListeningActivity = true
                                        },
                                    ),
                                )
                            }
                            add(
                                Material3SettingsItem(
                                    icon = MetrolistIcons.Outlined.Settings,
                                    iconContainerColor = tonicColors.second,
                                    iconTint = tonicColors.first,
                                    title = { Text(stringResource(R.string.settings)) },
                                    onClick = {
                                        onDismiss()
                                        onNavigateToSettings()
                                    },
                                ),
                            )
                        },
                )
                Spacer(Modifier.height(16.dp))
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

        if (showListeningActivity) {
            ListeningActivitySheet(
                onDismissRequest = { showListeningActivity = false },
            )
        }
    }
}
