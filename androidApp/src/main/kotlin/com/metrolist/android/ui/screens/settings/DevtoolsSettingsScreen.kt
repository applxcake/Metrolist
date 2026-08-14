package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.playback.PlaybackClientBenchmark
import com.metrolist.android.playback.PlaybackClientBenchmarkResult
import com.metrolist.android.playback.PlaybackClientBenchmarkStage
import com.metrolist.android.playback.parsePlaybackClientBenchmarkSelection
import com.metrolist.android.playback.playbackClientBenchmarkProbes
import com.metrolist.android.playback.serializePlaybackClientBenchmarkSelection
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog
import org.koin.compose.koinInject

@Composable
fun DevtoolsSettingsScreen(onNavigateBack: () -> Unit) {
    val benchmark: PlaybackClientBenchmark = koinInject()
    val benchmarkState by benchmark.state.collectAsState()
    val storedClientId = Settings.shared.devtoolsPlaybackClient
    val initialClientId =
        storedClientId.takeIf {
            it == PlaybackClientCatalog.AUTOMATIC_ID || PlaybackClientCatalog.find(it) != null
        } ?: PlaybackClientCatalog.AUTOMATIC_ID
    var selectedClientId by remember { mutableStateOf(initialClientId) }
    var benchmarkClientIds by remember {
        mutableStateOf(parsePlaybackClientBenchmarkSelection(Settings.shared.devtoolsBenchmarkClients))
    }
    LaunchedEffect(initialClientId, storedClientId) {
        if (initialClientId != storedClientId) {
            Settings.shared.devtoolsPlaybackClient = initialClientId
        }
    }

    val automaticOption =
        ClientRow(
            id = PlaybackClientCatalog.AUTOMATIC_ID,
            title = stringResource(R.string.devtools_playback_client_automatic),
            description = stringResource(R.string.devtools_playback_client_automatic_description),
        )
    val clientOptions =
        remember {
            PlaybackClientCatalog.options.map { option ->
                ClientRow(
                    id = option.id,
                    title = option.displayName,
                    description =
                        listOfNotNull(
                            "${option.client.clientName} · ${option.client.clientVersion}",
                            option.manifest.notes,
                        ).joinToString(" · "),
                    isSabr = option.client.useSabr,
                )
            }
        }
    val directOptions = listOf(automaticOption) + clientOptions.filterNot(ClientRow::isSabr)
    val sabrOptions = clientOptions.filter(ClientRow::isSabr)
    LaunchedEffect(clientOptions) {
        val knownIds = clientOptions.mapTo(mutableSetOf(), ClientRow::id)
        val normalized = benchmarkClientIds.filterTo(linkedSetOf(), knownIds::contains)
        if (normalized != benchmarkClientIds) {
            benchmarkClientIds = normalized
            Settings.shared.devtoolsBenchmarkClients = serializePlaybackClientBenchmarkSelection(normalized)
        }
    }

    SettingsSubScreen(
        title = stringResource(R.string.devtools_title),
        onNavigateBack = onNavigateBack,
    ) {
        PlaybackEventLogSection()
        ClientRadioGroup(
            title = stringResource(R.string.devtools_playback_direct_clients),
            description = stringResource(R.string.devtools_playback_direct_clients_description),
            options = directOptions,
            selectedClientId = selectedClientId,
            onSelect = { clientId ->
                selectedClientId = clientId
                Settings.shared.devtoolsPlaybackClient = clientId
            },
        )
        ClientRadioGroup(
            title = stringResource(R.string.devtools_playback_sabr_clients),
            description = stringResource(R.string.devtools_playback_sabr_clients_description),
            options = sabrOptions,
            selectedClientId = selectedClientId,
            onSelect = { clientId ->
                selectedClientId = clientId
                Settings.shared.devtoolsPlaybackClient = clientId
            },
        )
        BenchmarkGroup(
            options = clientOptions,
            selectedClientIds = benchmarkClientIds,
            state = benchmarkState,
            onToggle = { clientId ->
                benchmarkClientIds =
                    benchmarkClientIds.toMutableSet().apply {
                        if (!add(clientId)) remove(clientId)
                    }
                Settings.shared.devtoolsBenchmarkClients =
                    serializePlaybackClientBenchmarkSelection(benchmarkClientIds)
            },
            onStart = { benchmark.start(benchmarkClientIds) },
            onCancel = benchmark::cancel,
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
private fun BenchmarkGroup(
    options: List<ClientRow>,
    selectedClientIds: Set<String>,
    state: com.metrolist.android.playback.PlaybackClientBenchmarkState,
    onToggle: (String) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
) {
    SettingsSubScreenGroup(
        title = stringResource(R.string.devtools_benchmark_title),
        description = stringResource(R.string.devtools_benchmark_description),
    ) {
        Text(
            text = stringResource(R.string.devtools_benchmark_direct_clients),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 8.dp),
        )
        BenchmarkClientRows(options.filterNot(ClientRow::isSabr), selectedClientIds, state.isRunning, onToggle)
        Text(
            text = stringResource(R.string.devtools_benchmark_sabr_clients),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 8.dp),
        )
        BenchmarkClientRows(options.filter(ClientRow::isSabr), selectedClientIds, state.isRunning, onToggle)

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isRunning) {
                val progress = if (state.totalCases == 0) 0f else state.completedCases.toFloat() / state.totalCases
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    text =
                        stringResource(
                            R.string.devtools_benchmark_running,
                            state.completedCases + 1,
                            state.totalCases,
                            state.currentClientId.orEmpty(),
                            benchmarkStageLabel(state.stage),
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.devtools_benchmark_cancel))
                }
            } else {
                Button(
                    onClick = onStart,
                    enabled = selectedClientIds.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.devtools_benchmark_run))
                }
                if (selectedClientIds.isEmpty()) {
                    Text(
                        text = stringResource(R.string.devtools_benchmark_select_client),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.results.isNotEmpty()) {
                Text(
                    text =
                        stringResource(
                            R.string.devtools_benchmark_result_summary,
                            state.results.count(PlaybackClientBenchmarkResult::passed),
                            state.results.count { !it.passed },
                            state.notTestedCases,
                        ),
                    style = MaterialTheme.typography.titleMedium,
                )
                state.results.forEach { result -> BenchmarkResultRow(result) }
            }
        }
    }
}

@Composable
private fun BenchmarkClientRows(
    options: List<ClientRow>,
    selectedClientIds: Set<String>,
    benchmarkRunning: Boolean,
    onToggle: (String) -> Unit,
) {
    ClientRows(options) { option ->
        val enabled = option.enabled && !benchmarkRunning
        SettingsSubScreenItem(
            title = option.title,
            description = option.description,
            enabled = enabled,
            checked = option.id in selectedClientIds,
            trailingContent = {
                Checkbox(
                    checked = option.id in selectedClientIds,
                    enabled = enabled,
                    onCheckedChange = null,
                )
            },
            onClick = { onToggle(option.id) },
        )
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

@Composable
private fun BenchmarkResultRow(result: PlaybackClientBenchmarkResult) {
    val probeTitle =
        playbackClientBenchmarkProbes
            .firstOrNull { it.song.id == result.videoId }
            ?.song
            ?.title ?: result.videoId
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text =
                if (result.passed) {
                    stringResource(R.string.devtools_benchmark_pass)
                } else {
                    stringResource(R.string.devtools_benchmark_fail)
                },
            style = MaterialTheme.typography.labelLarge,
            color = if (result.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text("${result.clientId} · $probeTitle", style = MaterialTheme.typography.bodyMedium)
            Text(
                text =
                    stringResource(
                        R.string.devtools_benchmark_result_detail,
                        result.actualProfileId ?: stringResource(R.string.devtools_benchmark_none),
                        result.failures.size,
                        result.terminalFailure ?: stringResource(R.string.devtools_benchmark_none),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            result.sabrTelemetry?.let { telemetry ->
                Text(
                    text =
                        stringResource(
                            R.string.devtools_benchmark_sabr_telemetry,
                            telemetry.tokenSource.name,
                            telemetry.tokenRefreshCount,
                            telemetry.protectionStatus?.toString() ?: stringResource(R.string.devtools_benchmark_none),
                            telemetry.umpRequestCount,
                            telemetry.segmentCount,
                            telemetry.bytesTransferred,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text =
                        stringResource(
                            R.string.devtools_benchmark_seek_telemetry,
                            result.seekBackStartupMs ?: -1L,
                            result.seekForwardStartupMs ?: -1L,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun benchmarkStageLabel(stage: PlaybackClientBenchmarkStage?): String =
    when (stage) {
        PlaybackClientBenchmarkStage.RESOLVING -> stringResource(R.string.devtools_benchmark_stage_resolving)
        PlaybackClientBenchmarkStage.STARTING -> stringResource(R.string.devtools_benchmark_stage_starting)
        PlaybackClientBenchmarkStage.PLAYING -> stringResource(R.string.devtools_benchmark_stage_playing)
        PlaybackClientBenchmarkStage.SEEKING_BACK -> stringResource(R.string.devtools_benchmark_stage_seeking_back)
        PlaybackClientBenchmarkStage.SEEKING_FORWARD -> stringResource(R.string.devtools_benchmark_stage_seeking_forward)
        PlaybackClientBenchmarkStage.COMPLETE -> stringResource(R.string.devtools_benchmark_stage_complete)
        null -> stringResource(R.string.devtools_benchmark_stage_waiting)
    }

private data class ClientRow(
    val id: String,
    val title: String,
    val description: String,
    val isSabr: Boolean = false,
    val enabled: Boolean = true,
)
