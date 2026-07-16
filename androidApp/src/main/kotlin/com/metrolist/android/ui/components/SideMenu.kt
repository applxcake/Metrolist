/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.components

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalSharedTransitionScope
import com.metrolist.android.LocalSideMenuVisibilityScope
import com.metrolist.android.R
import com.metrolist.android.ui.component.rememberSettingsIconTones
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SideMenu(
    visible: Boolean,
    onClose: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }
    val accountName = authManager.accountName
    val accountHandle = authManager.accountChannelHandle
    val accountImageUrl = authManager.accountThumbnail
    val isLoggedIn = authManager.isLoggedIn
    val iconTones = rememberSettingsIconTones()
    val palette = MaterialTheme.colorScheme

    fun tone(name: String) =
        if (Settings.shared.useColorfulIcons) {
            iconTones[name] ?: iconTones.getValue("neutral")
        } else {
            Pair(palette.onPrimaryContainer, palette.primaryContainer)
        }

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showToken by remember { mutableStateOf(false) }

    val scrimColor = if (Settings.shared.pureBlack) Color.Black else palette.surfaceContainerLow

    val showWelcome = remember { !Settings.shared.sideMenuWelcomeSeen }
    LaunchedEffect(Unit) {
        Settings.shared.sideMenuWelcomeSeen = true
    }

    val enterProgress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "menuEnter",
    )

    Column(
        modifier =
            modifier
                .fillMaxHeight()
                .background(scrimColor)
                .verticalScroll(rememberScrollState())
                .graphicsLayer {
                    alpha = enterProgress
                    translationY = (1f - enterProgress) * 28.dp.toPx()
                }
                .padding(top = 64.dp, bottom = 28.dp),
    ) {
        // Header
        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(84.dp),
                contentAlignment = Alignment.Center,
            ) {
                val sharedScope = LocalSharedTransitionScope.current
                val menuVisibilityScope = LocalSideMenuVisibilityScope.current
                val avatarSharedModifier =
                    if (sharedScope != null && menuVisibilityScope != null) {
                        with(sharedScope) {
                            Modifier.sharedElement(
                                sharedContentState = rememberSharedContentState(key = "profileAvatar"),
                                animatedVisibilityScope = menuVisibilityScope,
                                boundsTransform = { _, _ -> tween(durationMillis = 350) },
                            )
                        }
                    } else {
                        Modifier
                    }
                Box(
                    modifier =
                        avatarSharedModifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(palette.primaryContainer)
                            .border(2.dp, palette.primary.copy(alpha = 0.35f), CircleShape)
                            .clickable { if (!isLoggedIn) { onClose(); onNavigateToLogin() } },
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
                            MetrolistIcons.Outlined.AccountCircle,
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(48.dp),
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
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (accountHandle.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = accountHandle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { showLogoutDialog = true },
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor = palette.onSurfaceVariant,
                        ),
                    border = BorderStroke(1.dp, palette.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        MetrolistIcons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_logout),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                Text(
                    text = if (showWelcome) stringResource(R.string.side_menu_welcome) else stringResource(R.string.guest),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.side_menu_sign_in_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant,
                )
                Spacer(Modifier.height(18.dp))
                FilledTonalButton(
                    onClick = { onClose(); onNavigateToLogin() },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        MetrolistIcons.AutoMirrored.Outlined.Login,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.login),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = { onClose(); onNavigateToTokenLogin() },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.advanced_login),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider(
            color = palette.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(12.dp))

        // Account section
        var itemIndex = 0
        SectionLabel(stringResource(R.string.account))
        AnimatedItem(index = itemIndex++, visible = visible) {
            SideMenuItem(
                icon = MetrolistIconsBrand.Token,
                iconTint = tone("rose").first,
                label =
                    when {
                        !isLoggedIn -> stringResource(R.string.advanced_login)
                        showToken -> stringResource(R.string.side_menu_view_token_confirm)
                        else -> stringResource(R.string.side_menu_view_token)
                    },
                onClick = {
                    if (!isLoggedIn) {
                        onClose()
                        onNavigateToTokenLogin()
                    } else if (!showToken) {
                        showToken = true
                    } else {
                        onClose()
                        onNavigateToTokenLogin()
                    }
                },
            )
        }
        if (isLoggedIn) {
            AnimatedItem(index = itemIndex++, visible = visible) {
                SideMenuItem(
                    icon = MetrolistIcons.Outlined.Person,
                    iconTint = tone("blue").first,
                    label = stringResource(R.string.side_menu_personalized_content),
                    trailing = {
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
                )
            }
            AnimatedItem(index = itemIndex++, visible = visible) {
                SideMenuItem(
                    icon = MetrolistIcons.Outlined.Sync,
                    iconTint = tone("teal").first,
                    label = stringResource(R.string.side_menu_auto_sync),
                    trailing = {
                        ExpressiveSwitch(
                            checked = Settings.shared.ytmSync,
                            onCheckedChange = { Settings.shared.ytmSync = it },
                        )
                    },
                    onClick = { Settings.shared.ytmSync = !Settings.shared.ytmSync },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(
            color = palette.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(12.dp))

        // App section
        SectionLabel(stringResource(R.string.side_menu_section_app))
        AnimatedItem(index = itemIndex++, visible = visible) {
            SideMenuItem(
                icon = MetrolistIcons.Outlined.Extension,
                iconTint = tone("cyan").first,
                label = stringResource(R.string.integrations),
                onClick = { onClose(); onNavigateToIntegrations() },
            )
        }
        AnimatedItem(index = itemIndex++, visible = visible) {
            SideMenuItem(
                icon = MetrolistIcons.Outlined.Settings,
                iconTint = tone("neutral").first,
                label = stringResource(R.string.settings),
                onClick = { onClose(); onNavigateToSettings() },
            )
        }

        Spacer(Modifier.height(12.dp))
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
                        onClose()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_logout),
                        color = palette.error,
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
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 28.dp, bottom = 6.dp, top = 4.dp),
    )
}

@Composable
private fun AnimatedItem(
    index: Int,
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec =
            tween(
                durationMillis = 300,
                delayMillis = if (visible) 60 + index * 45 else 0,
            ),
        label = "itemEnter",
    )
    Column(
        modifier =
            Modifier
                .graphicsLayer {
                    alpha = progress
                    translationX = (1f - progress) * 32.dp.toPx()
                },
    ) {
        content()
    }
}

@Composable
private fun SideMenuItem(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(percent = 50))
                .clickable { onClick() }
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}
