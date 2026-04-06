/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.music.R
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToLastFM: () -> Unit,
    onNavigateToDiscord: () -> Unit,
    onNavigateToListenTogether: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val palette = MaterialTheme.colorScheme

    val iconTones =
        remember(palette) {
            mapOf(
                "amber" to Pair(Color(0xFF8A4B00), Color(0xFFFFE0B2)),
                "orange" to Pair(Color(0xFF8C3D00), Color(0xFFFFD7BF)),
                "pink" to Pair(Color(0xFF9C1458), Color(0xFFFFD0E6)),
                "rose" to Pair(Color(0xFF8E0D5F), Color(0xFFFFC7E3)),
                "purple" to Pair(Color(0xFF5A3BB2), Color(0xFFE0D4FF)),
                "cyan" to Pair(Color(0xFF005B73), Color(0xFFBEEBFF)),
                "gold" to Pair(Color(0xFF73510B), Color(0xFFFFE9A8)),
                "blue" to Pair(Color(0xFF0057B8), Color(0xFFD6E4FF)),
                "neutral" to Pair(palette.onSurfaceVariant, palette.surfaceContainerHighest),
            )
        }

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
                        color = Color(0xFFDEE3E6),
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
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp),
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
