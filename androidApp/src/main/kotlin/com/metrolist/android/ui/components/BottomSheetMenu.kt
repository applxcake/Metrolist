package com.metrolist.android.ui.components

import androidx.compose.animation.*;
import androidx.compose.foundation.*;
import androidx.compose.foundation.layout.*;
import androidx.compose.material3.*;
import androidx.compose.runtime.*;
import androidx.compose.ui.*;
import androidx.compose.ui.unit.*
import com.metrolist.android.R
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.viewmodels.FriendsViewModel
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.model.FriendEntry
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.FRIENDS_BACKGROUND_REFRESH_INTERVAL_MS
import com.metrolist.shared.viewmodels.FRIENDS_REFRESH_INTERVAL_MS
import com.metrolist.shared.viewmodels.FriendEntry
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetMenu(
    progress: Float = 1f,
    isOpen: Boolean,
    onClose: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToSwitchChannel: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }
    val accountName = authManager.accountName
    val accountHandle = authManager.accountChannelHandle
    val accountImageUrl = authManager.accountThumbnail
    val isLoggedIn = authManager.isLoggedIn
    val palette = MaterialTheme.colorScheme
    val playerConnection = remember { LocalPlayerConnection.current }

    val friendsViewModel: FriendsViewModel = koinViewModel()
    val friendsState by friendsViewModel.uiState.collectAsState()
    // Note: Friends section removed per design - no placeholder text

    // Scrim behind the bottom sheet
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (isOpen) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)
                } else {
                    Color.Transparent
                }
            )
    )

    // Bottom sheet content
    BottomSheetSheet(
        modifier = Modifier.fillMaxSize(),
        expandable = true,
        halfExpandedPx = 320,
        sheetPeek = BottomSheetPeek.Hidden,
        state = rememberBottomSheetState(
            initialState = if (isOpen) BottomSheetState.Expanded else BottomSheetState.Hidden
        ) { onClose() },
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 24.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Top,
        ) {
            // Profile header area
            if (isLoggedIn) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .padding(bottom = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        if (accountImageUrl.isNotEmpty()) {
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
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = accountName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        textAlign = Alignment.Center,
                    )
                    if (accountHandle.isNotEmpty()) {
                        Text(
                            text = accountHandle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurfaceVariant,
                            textAlign = Alignment.Center,
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(32.dp))
                Text(
                    text = stringResource(R.string.guest),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                    textAlign = Alignment.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.side_menu_sign_in_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant,
                    textAlign = Alignment.Center,
                )
                Spacer(Modifier.height(24.dp))
                FilledTonalButton(
                    onClick = {
                        onClose()
                        onNavigateToLogin()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        MetrolistIcons.AutoMirrored.Outlined.Login,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.login),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            SectionLabel(stringResource(R.string.side_menu_section_app))
            Spacer(Modifier.height(4.dp))
            NavigationMenuItems(
                onNavigateToHistory = onNavigateToHistory,
                onNavigateToStatistics = onNavigateToStatistics,
                onNavigateToIntegrations = onNavigateToIntegrations,
                onNavigateToSettings = onNavigateToSettings,
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(
                color = palette.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(8.dp))

            // Login/token options (only show when not logged in)
            if (!isLoggedIn) {
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        onClose()
                        onNavigateToTokenLogin()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.token_login_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun NavigationMenuItems(
    onNavigateToHistory: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    val palette = MaterialTheme.colorScheme

    val menuItems = remember {
        listOf(
            MenuItem(
                id = "history",
                icon = MetrolistIcons.Filled.History,
                label = stringResource(R.string.history),
                onClick = onNavigateToHistory,
            ),
            MenuItem(
                id = "statistics",
                icon = MetrolistIcons.Filled.BarChart4Bars,
                label = stringResource(R.string.statistics),
                onClick = onNavigateToStatistics,
            ),
            MenuItem(
                id = "integrations",
                icon = MetrolistIcons.Outlined.Extension,
                label = stringResource(R.string.integrations),
                onClick = onNavigateToIntegrations,
            ),
            MenuItem(
                id = "settings",
                icon = MetrolistIcons.Outlined.Settings,
                label = stringResource(R.string.settings),
                onClick = onNavigateToSettings,
            ),
        )
    }

    items(menuItems) { item ->
        ExpressiveMenuItem(
            icon = item.icon,
            label = item.label,
            onClick = item.onClick,
        )
    }
}

@Composable
private fun ExpressiveMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, bottom = 6.dp, top = 4.dp),
    )
}