/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.android.ui.component.rememberSettingsIconTones

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToLastFM: () -> Unit,
    onNavigateToDiscord: () -> Unit,
    onNavigateToListenTogether: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val iconTones = rememberSettingsIconTones()

    fun tone(name: String) = iconTones[name] ?: iconTones.getValue("neutral")

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.integrations),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 40.sp,
                    )
                },
                navigationIcon = {
                    FilledTonalIconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
                        navigationIconContentColor = Color.Unspecified,
                        titleContentColor = Color.Unspecified,
                        actionIconContentColor = Color.Unspecified,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        val miniPlayerInset = LocalMiniPlayerBottomInset.current
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp + miniPlayerInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Material3SettingsGroup(
                    items =
                        listOf(
                            Material3SettingsItem(
                                Icons.Outlined.AccountTree,
                                title = { Text(stringResource(R.string.discord_integration_title)) },
                                description = { Text(stringResource(R.string.discord_integration_description)) },
                                iconContainerColor = tone("orange").second,
                                iconTint = tone("orange").first,
                                onClick = onNavigateToDiscord,
                            ),
                            Material3SettingsItem(
                                Icons.Outlined.AccountTree,
                                title = { Text(stringResource(R.string.lastfm_integration_title)) },
                                description = { Text(stringResource(R.string.lastfm_integration_description)) },
                                iconContainerColor = tone("rose").second,
                                iconTint = tone("rose").first,
                                onClick = onNavigateToLastFM,
                            ),
                            Material3SettingsItem(
                                Icons.Outlined.PeopleOutline,
                                title = { Text(stringResource(R.string.listen_together_integration_title)) },
                                description = { Text(stringResource(R.string.listen_together_integration_description)) },
                                iconContainerColor = tone("cyan").second,
                                iconTint = tone("cyan").first,
                                onClick = onNavigateToListenTogether,
                            ),
                        ),
                )
            }
        }
    }
}
