package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_description
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_open
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_title
import com.metrolist.shared.generated.resources.devtools_playback_client_automatic
import com.metrolist.shared.generated.resources.devtools_playback_client_automatic_description
import com.metrolist.shared.generated.resources.devtools_playback_client_legend
import com.metrolist.shared.generated.resources.devtools_playback_client_legend_access
import com.metrolist.shared.generated.resources.devtools_playback_client_legend_access_description
import com.metrolist.shared.generated.resources.devtools_playback_client_legend_content
import com.metrolist.shared.generated.resources.devtools_playback_client_legend_content_description
import com.metrolist.shared.generated.resources.devtools_playback_client_sabr_first
import com.metrolist.shared.generated.resources.devtools_playback_client_sabr_first_description
import com.metrolist.shared.generated.resources.devtools_playback_direct_clients
import com.metrolist.shared.generated.resources.devtools_playback_direct_clients_description
import com.metrolist.shared.generated.resources.devtools_playback_sabr_clients
import com.metrolist.shared.generated.resources.devtools_playback_sabr_clients_description
import com.metrolist.shared.generated.resources.devtools_title
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.strategy.compactCapabilitySummary
import org.jetbrains.compose.resources.stringResource

@Composable
fun DevtoolsSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlaybackBenchmark: () -> Unit,
) {
    val storedClientId = Settings.shared.devtoolsPlaybackClient
    val initialClientId =
        storedClientId.takeIf {
            PlaybackClientCatalog.isDevtoolsSelectionAllowed(it)
        } ?: PlaybackClientCatalog.AUTOMATIC_ID
    var selectedClientId by remember { mutableStateOf(initialClientId) }
    LaunchedEffect(initialClientId, storedClientId) {
        if (initialClientId != storedClientId) {
            Settings.shared.devtoolsPlaybackClient = initialClientId
        }
    }

    val automaticOption =
        ClientRow(
            id = PlaybackClientCatalog.AUTOMATIC_ID,
            title = stringResource(Res.string.devtools_playback_client_automatic),
            description = stringResource(Res.string.devtools_playback_client_automatic_description),
        )
    val sabrFirstOption =
        ClientRow(
            id = PlaybackClientCatalog.SABR_FIRST_ID,
            title = stringResource(Res.string.devtools_playback_client_sabr_first),
            description = stringResource(Res.string.devtools_playback_client_sabr_first_description),
            isSabr = true,
        )
    val clientOptions =
        remember {
            PlaybackClientCatalog.devtoolsOverrideOptions.map { option ->
                ClientRow(
                    id = option.id,
                    title = option.displayName,
                    description =
                        "${option.client.clientName} · ${option.client.clientVersion}\n" +
                            option.manifest.compactCapabilitySummary,
                    isSabr = option.client.useSabr,
                )
            }
        }
    val directOptions = listOf(automaticOption) + clientOptions.filterNot(ClientRow::isSabr)
    val sabrOptions = listOf(sabrFirstOption) + clientOptions.filter(ClientRow::isSabr)

    SettingsSubScreen(
        title = stringResource(Res.string.devtools_title),
        onNavigateBack = onNavigateBack,
    ) {
        PlaybackEventLogSection()
        SettingsSubScreenGroup(
            title = stringResource(Res.string.devtools_playback_benchmark_title),
            description = stringResource(Res.string.devtools_playback_benchmark_description),
        ) {
            SettingsSubScreenItemRow(
                item =
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.devtools_playback_benchmark_open),
                        onClick = onNavigateToPlaybackBenchmark,
                    ),
                isFirst = true,
                isLast = true,
            )
        }
        ClientCapabilityLegend()
        ClientRadioGroup(
            title = stringResource(Res.string.devtools_playback_direct_clients),
            description = stringResource(Res.string.devtools_playback_direct_clients_description),
            options = directOptions,
            selectedClientId = selectedClientId,
            onSelect = { clientId ->
                selectedClientId = clientId
                Settings.shared.devtoolsPlaybackClient = clientId
            },
        )
        ClientRadioGroup(
            title = stringResource(Res.string.devtools_playback_sabr_clients),
            description = stringResource(Res.string.devtools_playback_sabr_clients_description),
            options = sabrOptions,
            selectedClientId = selectedClientId,
            onSelect = { clientId ->
                selectedClientId = clientId
                Settings.shared.devtoolsPlaybackClient = clientId
            },
        )
    }
}

@Composable
internal fun ClientCapabilityLegend() {
    SettingsSubScreenGroup(title = stringResource(Res.string.devtools_playback_client_legend)) {
        SettingsSubScreenItemRow(
            item =
                SettingsSubScreenItem(
                    title = stringResource(Res.string.devtools_playback_client_legend_content),
                    description = stringResource(Res.string.devtools_playback_client_legend_content_description),
                ),
            isFirst = true,
        )
        SettingsSubScreenItemRow(
            item =
                SettingsSubScreenItem(
                    title = stringResource(Res.string.devtools_playback_client_legend_access),
                    description = stringResource(Res.string.devtools_playback_client_legend_access_description),
                ),
            isLast = true,
        )
    }
}

@Composable
private fun ClientRadioGroup(
    title: String,
    description: String,
    options: List<ClientRow>,
    selectedClientId: String,
    onSelect: (String) -> Unit,
) {
    SettingsSubScreenGroup(title = title, description = description) {
        ClientRows(options) { option ->
            SettingsSubScreenItem(
                title = option.title,
                description = option.description,
                enabled = option.enabled,
                trailingContent = {
                    RadioButton(
                        selected = selectedClientId == option.id,
                        enabled = option.enabled,
                        onClick = null,
                    )
                },
                onClick = { onSelect(option.id) },
            )
        }
    }
}

@Composable
private fun ClientRows(
    options: List<ClientRow>,
    item: @Composable (ClientRow) -> SettingsSubScreenItem,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            SettingsSubScreenItemRow(
                item = item(option),
                isFirst = index == 0,
                isLast = index == options.lastIndex,
            )
        }
    }
}

private data class ClientRow(
    val id: String,
    val title: String,
    val description: String,
    val isSabr: Boolean = false,
    val enabled: Boolean = true,
)
