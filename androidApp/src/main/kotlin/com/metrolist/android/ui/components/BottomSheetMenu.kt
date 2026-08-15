package com.metrolist.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetMenu(
    isOpen: Boolean,
    onClose: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
) {
    if (!isOpen) return

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        val context = LocalContext.current
        val authManager = remember(context) { AuthManager() }
        val accountName = authManager.accountName
        val accountHandle = authManager.accountChannelHandle
        val accountImageUrl = authManager.accountThumbnail
        val isLoggedIn = authManager.isLoggedIn
        val palette = MaterialTheme.colorScheme

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Top,
        ) {
            // Profile header area
            if (isLoggedIn) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                        contentAlignment = Alignment.Center,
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
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            text = accountName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurface,
                        )
                        if (accountHandle.isNotEmpty()) {
                            Text(
                                text = accountHandle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onLogout) {
                        Icon(MetrolistIcons.AutoMirrored.Outlined.Logout, contentDescription = "Logout")
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.guest),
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
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            onClose()
                            onNavigateToLogin()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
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
            }

            Spacer(Modifier.height(8.dp))
            SectionLabel(stringResource(R.string.side_menu_section_app))

            NavigationMenuItems(
                onNavigateToHistory = { onClose(); onNavigateToHistory() },
                onNavigateToStatistics = { onClose(); onNavigateToStatistics() },
                onNavigateToIntegrations = { onClose(); onNavigateToIntegrations() },
                onNavigateToSettings = { onClose(); onNavigateToSettings() },
            )

            if (!isLoggedIn) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        onClose()
                        onNavigateToTokenLogin()
                    },
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.token_login_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceVariant,
                    )
                }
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
    val menuItems = remember {
        listOf(
            MenuItem(
                icon = MetrolistIcons.Filled.History,
                label = R.string.history,
                onClick = onNavigateToHistory,
            ),
            MenuItem(
                icon = MetrolistIcons.Filled.BarChart4Bars,
                label = R.string.statistics,
                onClick = onNavigateToStatistics,
            ),
            MenuItem(
                icon = MetrolistIcons.Outlined.Extension,
                label = R.string.integrations,
                onClick = onNavigateToIntegrations,
            ),
            MenuItem(
                icon = MetrolistIcons.Outlined.Settings,
                label = R.string.settings,
                onClick = onNavigateToSettings,
            ),
        )
    }

    menuItems.forEach { item ->
        ExpressiveMenuItem(
            icon = item.icon,
            label = stringResource(item.label),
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
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(16.dp))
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
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, bottom = 8.dp, top = 16.dp),
    )
}

private data class MenuItem(
    val icon: ImageVector,
    val label: Int,
    val onClick: () -> Unit,
)
