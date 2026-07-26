package com.metrolist.android.ui.components

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalSharedTransitionScope
import com.metrolist.android.LocalSideMenuVisibilityScope
import com.metrolist.android.R
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SideMenu(
    progress: Float,
    isOpen: Boolean,
    onClose: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToSwitchChannel: () -> Unit,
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
    val palette = MaterialTheme.colorScheme
    val tonicColors = Pair(palette.onPrimaryContainer, palette.primaryContainer)

    var showLogoutDialog by remember { mutableStateOf(false) }
    var horizontalSwipe by remember(isOpen) { mutableFloatStateOf(0f) }
    val swipeDismissThreshold = with(LocalDensity.current) { 72.dp.toPx() }
    val layoutDirection = LocalLayoutDirection.current
    val morphAvatar = isOpen
    val scrimColor = if (Settings.shared.pureBlack) Color.Black else palette.surfaceContainerLow
    val showWelcome = remember { !Settings.shared.sideMenuWelcomeSeen }
    val initialFocusRequester = remember { FocusRequester() }

    RequestTvFocus(initialFocusRequester, isOpen, isLoggedIn)

    LaunchedEffect(Unit) {
        Settings.shared.sideMenuWelcomeSeen = true
    }

    Column(
        modifier =
            modifier
                .fillMaxHeight()
                .background(scrimColor)
                .pointerInput(isOpen, swipeDismissThreshold) {
                    if (isOpen) {
                        detectHorizontalDragGestures(
                            onDragStart = { horizontalSwipe = 0f },
                            onDragCancel = { horizontalSwipe = 0f },
                            onDragEnd = {
                                if (horizontalSwipe >= swipeDismissThreshold) onClose()
                                horizontalSwipe = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                val outwardDrag = if (layoutDirection == LayoutDirection.Ltr) dragAmount else -dragAmount
                                horizontalSwipe = (horizontalSwipe + outwardDrag).coerceAtLeast(0f)
                                change.consume()
                            },
                        )
                    }
                }.verticalScroll(rememberScrollState())
                .focusGroup()
                .graphicsLayer { alpha = progress }
                .padding(top = 64.dp, bottom = 28.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                val sharedScope = LocalSharedTransitionScope.current
                val menuVisibilityScope = LocalSideMenuVisibilityScope.current
                val avatarSharedModifier =
                    if (sharedScope != null && menuVisibilityScope != null && morphAvatar) {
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
                            .background(if (Settings.shared.pureBlack) Color.Black else palette.surfaceContainer)
                            .clickable {
                                if (!isLoggedIn) {
                                    onClose()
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
                            MetrolistIcons.Outlined.AccountCircle,
                            contentDescription = null,
                            tint = palette.onSurfaceVariant,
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
                    modifier = Modifier.focusRequester(initialFocusRequester).tvFocusHighlight(RoundedCornerShape(14.dp)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.error),
                    border = BorderStroke(1.dp, palette.error),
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
                    onClick = {
                        onClose()
                        onNavigateToLogin()
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(initialFocusRequester).tvFocusHighlight(RoundedCornerShape(14.dp)),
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
                    onClick = {
                        onClose()
                        onNavigateToTokenLogin()
                    },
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
        if (isLoggedIn) {
            SectionLabel(stringResource(R.string.account))
            SideMenuItem(
                icon = MetrolistIconsBrand.Token,
                iconTint = tonicColors.first,
                label = stringResource(R.string.token_login_title),
                onClick = {
                    onClose()
                    onNavigateToTokenLogin()
                },
            )
            SideMenuItem(
                icon = MetrolistIcons.Outlined.AccountCircle,
                iconTint = tonicColors.first,
                label = stringResource(R.string.switch_youtube_channel),
                onClick = {
                    onClose()
                    onNavigateToSwitchChannel()
                },
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(
                color = palette.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
        SectionLabel(stringResource(R.string.side_menu_section_app))
        SideMenuItem(
            icon = MetrolistIcons.Outlined.Extension,
            iconTint = tonicColors.first,
            label = stringResource(R.string.integrations),
            onClick = {
                onClose()
                onNavigateToIntegrations()
            },
        )
        SideMenuItem(
            icon = MetrolistIcons.Outlined.Settings,
            iconTint = tonicColors.first,
            label = stringResource(R.string.settings),
            onClick = {
                onClose()
                onNavigateToSettings()
            },
        )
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
                .tvFocusHighlight(RoundedCornerShape(percent = 50))
                .clip(RoundedCornerShape(percent = 50))
                .clickable(onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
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
