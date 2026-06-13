package com.metrolist.android.ui.components

import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.settings.Settings
import com.metrolist.android.R
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.android.ui.component.rememberSettingsIconTones

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountPanel(
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }
    val accountName = authManager.accountName
    val accountEmail = authManager.accountEmail
    val accountImageUrl = authManager.accountThumbnail
    val iconTones = rememberSettingsIconTones()
    val palette = MaterialTheme.colorScheme
    val tonicColors = Pair(palette.onPrimaryContainer, palette.primaryContainer)

    fun tone(name: String) =
        if (Settings.shared.useColorfulIcons) {
            iconTones[name] ?: iconTones.getValue("neutral")
        } else tonicColors

    var showLoginChoice by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showToken by remember { mutableStateOf(false) }

    Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onDismiss() })
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 72.dp, start = 16.dp, end = 16.dp)
                    .clip(RoundedCornerShape(28.dp)),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Metrolist",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = MetrolistIcons.Filled.Close,
                                contentDescription = stringResource(R.string.close),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Account Section
                    Material3SettingsGroup(
                        items = listOf(
                            Material3SettingsItem(
                                leadingContent = {
                                    if (isLoggedIn && accountImageUrl.isNotEmpty()) {
                                        AsyncImage(
                                            url = accountImageUrl,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = MetrolistIcons.Outlined.Person,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                },
                                title = {
                                    Text(
                                        text = if (isLoggedIn && accountName.isNotBlank()) accountName else stringResource(
                                            R.string.login
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                description = if (isLoggedIn && accountEmail.isNotEmpty()) {
                                    { Text(accountEmail, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                } else null,
                                trailingContent = {
                                    if (isLoggedIn) {
                                        OutlinedButton(
                                            onClick = { showLogoutDialog = true },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            )
                                        ) {
                                            Text(stringResource(R.string.action_logout))
                                        }
                                    }
                                },
                                onClick = {
                                    if (!isLoggedIn) {
                                        showLoginChoice = true
                                    }
                                }
                            )
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Advanced Login
                    Material3SettingsGroup(
                        items = buildList {
                            add(
                                Material3SettingsItem(
                                    icon = MetrolistIconsBrand.Token,
                                    iconContainerColor = tone("rose").second,
                                    iconTint = tone("rose").first,
                                    title = {
                                        Text(
                                            when {
                                                !isLoggedIn -> stringResource(R.string.advanced_login)
                                                showToken -> "Tap again to view token"
                                                else -> "View token"
                                            }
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
                                    }
                                )
                            )
                            if (isLoggedIn) {
                                add(
                                    Material3SettingsItem(
                                        icon = MetrolistIcons.Outlined.Person,
                                        iconContainerColor = tone("blue").second,
                                        iconTint = tone("blue").first,
                                        title = { Text("Personalized content") },
                                        trailingContent = {
                                            ExpressiveSwitch(
                                                checked = Settings.shared.useLoginForBrowse,
                                                onCheckedChange = {
                                                    Settings.shared.useLoginForBrowse = it
                                                    authManager.setUseLoginForBrowse(it)
                                                }
                                            )
                                        },
                                        onClick = {
                                            Settings.shared.useLoginForBrowse = !Settings.shared.useLoginForBrowse
                                            authManager.setUseLoginForBrowse(Settings.shared.useLoginForBrowse)
                                        }
                                    )
                                )
                                add(
                                    Material3SettingsItem(
                                        icon = MetrolistIcons.Outlined.Sync,
                                        iconContainerColor = tone("teal").second,
                                        iconTint = tone("teal").first,
                                        title = { Text("Auto-sync with account") },
                                        trailingContent = {
                                            ExpressiveSwitch(
                                                checked = Settings.shared.ytmSync,
                                                onCheckedChange = { Settings.shared.ytmSync = it }
                                            )
                                        },
                                        onClick = { Settings.shared.ytmSync = !Settings.shared.ytmSync }
                                    )
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // App Actions
                    Material3SettingsGroup(
                        items = buildList {
                            add(
                                Material3SettingsItem(
                                    icon = MetrolistIcons.Outlined.Extension,
                                    iconContainerColor = tone("cyan").second,
                                    iconTint = tone("cyan").first,
                                    title = { Text(stringResource(R.string.integrations)) },
                                    onClick = {
                                        onDismiss()
                                        onNavigateToIntegrations()
                                    }
                                )
                            )
                            add(
                                Material3SettingsItem(
                                    icon = MetrolistIcons.Outlined.Settings,
                                    iconContainerColor = tone("neutral").second,
                                    iconTint = tone("neutral").first,
                                    title = { Text(stringResource(R.string.settings)) },
                                    onClick = {
                                        onDismiss()
                                        onNavigateToSettings()
                                    }
                                )
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(16.dp))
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
                                onDismiss()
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
                                onDismiss()
                            },
                        ) {
                            Text(stringResource(R.string.account_login_choice_token))
                        }
                    },
                )
            }
        }
    }
