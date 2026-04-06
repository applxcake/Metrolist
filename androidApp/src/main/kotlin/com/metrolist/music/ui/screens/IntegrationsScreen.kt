/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.music.R
import com.metrolist.music.constants.EnableDiscordRPCKey
import com.metrolist.music.discord.DiscordLoginDialog
import com.metrolist.music.discord.DiscordTokenManager
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.rememberPreference
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationsScreen(onNavigateBack: () -> Unit) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var enableDiscordRpc by rememberPreference(EnableDiscordRPCKey, false)
    var showLoginDialog by remember { mutableStateOf(false) }
    var tokenConfigured by remember { mutableStateOf(false) }
    var maskedToken by remember { mutableStateOf<String?>(null) }

    val tokenManager = remember { DiscordTokenManager(context) }

    LaunchedEffect(enableDiscordRpc, tokenManager) {
        if (enableDiscordRpc) {
            val token = tokenManager.getToken()
            tokenConfigured = token != null
            maskedToken = token?.let { DiscordTokenManager.maskToken(it) }
        } else {
            tokenConfigured = false
            maskedToken = null
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Integrations") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Material3SettingsGroup(
                title = stringResource(R.string.discord_rpc_title),
                items = listOf(
                    Material3SettingsItem(
                        icon = Icons.Default.Notifications,
                        title = { Text(stringResource(R.string.discord_rpc_enable)) },
                        description = { Text(stringResource(R.string.discord_rpc_description)) },
                        trailingContent = {
                            Switch(
                                checked = enableDiscordRpc,
                                onCheckedChange = { enabled ->
                                    enableDiscordRpc = enabled
                                }
                            )
                        }
                    )
                )
            )

            if (enableDiscordRpc) {
                val discordItems = buildList {
                    if (!tokenConfigured) {
                        add(
                            Material3SettingsItem(
                                icon = Icons.Default.Notifications,
                                title = { Text(stringResource(R.string.discord_rpc_login)) },
                                onClick = { showLoginDialog = true }
                            )
                        )
                    } else {
                        add(
                            Material3SettingsItem(
                                icon = Icons.Default.Lock,
                                title = { Text(stringResource(R.string.discord_rpc_token_configured)) },
                                description = { maskedToken?.let { Text(it) } }
                            )
                        )
                        add(
                            Material3SettingsItem(
                                icon = Icons.Default.Delete,
                                title = { Text(stringResource(R.string.discord_rpc_remove_token)) },
                                onClick = {
                                    scope.launch {
                                        tokenManager.clearToken()
                                        tokenConfigured = false
                                        maskedToken = null
                                    }
                                }
                            )
                        )
                    }
                }

                Material3SettingsGroup(
                    items = discordItems
                )

                Text(
                    text = stringResource(R.string.discord_rpc_tos_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }

    if (showLoginDialog) {
        DiscordLoginDialog(
            onDismiss = { showLoginDialog = false },
            onTokenCaptured = { token ->
                scope.launch {
                    val saved = tokenManager.saveToken(token)
                    if (saved) {
                        tokenConfigured = true
                        maskedToken = DiscordTokenManager.maskToken(token)
                    }
                }
                showLoginDialog = false
            }
        )
    }
}
