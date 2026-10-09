package com.metrolist.android.ui.screens.settings

import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.viewmodels.PlaybackBenchmarkViewModel
import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.innertubex.extraction.strategy.PlaybackClientOption
import com.metrolist.innertubex.extraction.strategy.PlaybackTransport
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_active
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_anonymous_session
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_anonymous_session_description
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_advanced
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_duration
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_final
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_media
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_nonce
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_one_player
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_profile
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_seek
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_usable
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_view_start
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_assert_watchtime
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_cancel
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_case_explicit
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_case_kids
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_case_normal
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_clear_selection
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_direct_profiles
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_failed_assertions
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_metrics
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_passed
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_profile_count
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_profile_group_description
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_profiles
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_profiles_description
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_results
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_results_summary
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_results_summary_anonymous
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_run
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_run_description
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_select_all
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_select_automatic
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_select_direct
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_select_sabr
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_start
import com.metrolist.shared.generated.resources.devtools_playback_benchmark_title
import com.metrolist.shared.generated.resources.devtools_playback_sabr_clients
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.benchmark.PlaybackBenchmarkAssertions
import com.metrolist.shared.youtube.benchmark.PlaybackBenchmarkCase
import com.metrolist.shared.youtube.benchmark.PlaybackBenchmarkConfig
import com.metrolist.shared.youtube.benchmark.PlaybackBenchmarkRunner
import com.metrolist.shared.youtube.benchmark.PlaybackBenchmarkSample
import com.metrolist.shared.youtube.benchmark.PlaybackBenchmarkStatus
import com.metrolist.shared.youtube.strategy.compactCapabilitySummary
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun PlaybackBenchmarkSettingsScreen(onNavigateBack: () -> Unit) {
    val runner: PlaybackBenchmarkRunner = koinInject()
    val context = LocalContext.current.applicationContext
    val playerConnection = LocalPlayerConnection.current
    val options = remember { PlaybackClientCatalog.benchmarkOptions }
    val directOptions = remember { options.filter { PlaybackTransport.SABR !in it.manifest.transports } }
    val sabrOptions = remember { options.filter { PlaybackTransport.SABR in it.manifest.transports } }
    val automaticOptions = remember { options.filter { it.manifest.isAutomatic } }
    val storedSelection =
        remember {
            Settings.shared.devtoolsBenchmarkClients
                .split(',')
                .filter(String::isNotBlank)
                .toSet()
        }
    val validStoredSelection =
        remember {
            storedSelection.filterTo(linkedSetOf()) { stored -> options.any { it.id == stored } }
        }
    var selectedIds by remember {
        mutableStateOf<Set<String>>(
            validStoredSelection.takeIf(Set<String>::isNotEmpty)
                ?: automaticOptions.mapTo(linkedSetOf()) { it.id },
        )
    }
    var anonymousSession by remember { mutableStateOf(false) }
    val viewModel =
        viewModel<PlaybackBenchmarkViewModel>(
            factory =
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = PlaybackBenchmarkViewModel(runner, context) as T
                },
        )
    val progress by viewModel.progress.collectAsState()
    val report by viewModel.report.collectAsState()
    val benchmarkCaseCount = (selectedIds.size + 1) * BENCHMARK_SAMPLES.size
    val updateSelection: (Set<String>) -> Unit = { selection ->
        val orderedSelection = options.filter { it.id in selection }.mapTo(linkedSetOf()) { it.id }
        selectedIds = orderedSelection
        Settings.shared.devtoolsBenchmarkClients = orderedSelection.joinToString(",")
    }

    SettingsSubScreen(
        title = stringResource(Res.string.devtools_playback_benchmark_title),
        onNavigateBack = onNavigateBack,
    ) {
        ClientCapabilityLegend()
        SettingsSubScreenGroup(
            title = stringResource(Res.string.devtools_playback_benchmark_profiles),
            description =
                stringResource(
                    Res.string.devtools_playback_benchmark_profiles_description,
                    selectedIds.size,
                    options.size,
                    benchmarkCaseCount,
                ),
        ) {
            SettingsSubScreenItemRow(
                item =
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.devtools_playback_benchmark_select_automatic),
                        description = stringResource(Res.string.devtools_playback_benchmark_profile_count, automaticOptions.size),
                        enabled = !progress.running,
                        onClick = { updateSelection(automaticOptions.mapTo(linkedSetOf()) { it.id }) },
                    ),
                isFirst = true,
            )
            SettingsSubScreenItemRow(
                item =
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.devtools_playback_benchmark_select_direct),
                        description = stringResource(Res.string.devtools_playback_benchmark_profile_count, directOptions.size),
                        enabled = !progress.running,
                        onClick = { updateSelection(directOptions.mapTo(linkedSetOf()) { it.id }) },
                    ),
            )
            SettingsSubScreenItemRow(
                item =
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.devtools_playback_benchmark_select_sabr),
                        description = stringResource(Res.string.devtools_playback_benchmark_profile_count, sabrOptions.size),
                        enabled = !progress.running,
                        onClick = { updateSelection(sabrOptions.mapTo(linkedSetOf()) { it.id }) },
                    ),
            )
            SettingsSubScreenItemRow(
                item =
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.devtools_playback_benchmark_select_all),
                        description = stringResource(Res.string.devtools_playback_benchmark_profile_count, options.size),
                        enabled = !progress.running,
                        onClick = { updateSelection(options.mapTo(linkedSetOf()) { it.id }) },
                    ),
            )
            SettingsSubScreenItemRow(
                item =
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.devtools_playback_benchmark_clear_selection),
                        enabled = !progress.running && selectedIds.isNotEmpty(),
                        onClick = { updateSelection(emptySet()) },
                    ),
                isLast = true,
            )
        }

        BenchmarkClientGroup(
            title = stringResource(Res.string.devtools_playback_benchmark_direct_profiles),
            options = directOptions,
            selectedIds = selectedIds,
            enabled = !progress.running,
            onSelectionChange = updateSelection,
        )

        BenchmarkClientGroup(
            title = stringResource(Res.string.devtools_playback_sabr_clients),
            options = sabrOptions,
            selectedIds = selectedIds,
            enabled = !progress.running,
            onSelectionChange = updateSelection,
        )

        SettingsSubScreenGroup(
            title = stringResource(Res.string.devtools_playback_benchmark_run),
            description =
                stringResource(
                    Res.string.devtools_playback_benchmark_run_description,
                    benchmarkCaseCount,
                    (benchmarkCaseCount * BENCHMARK_CASE_MINIMUM_SECONDS + 59) / 60,
                ),
        ) {
            SettingsSubScreenItemRow(
                item =
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.devtools_playback_benchmark_anonymous_session),
                        description = stringResource(Res.string.devtools_playback_benchmark_anonymous_session_description),
                        trailingContent = {
                            Checkbox(
                                checked = anonymousSession,
                                enabled = !progress.running,
                                onCheckedChange = null,
                            )
                        },
                        checked = anonymousSession,
                        enabled = !progress.running,
                        onClick = { anonymousSession = !anonymousSession },
                    ),
                isFirst = true,
            )
            if (progress.running) {
                LinearProgressIndicator(
                    progress = {
                        if (progress.totalCases == 0) 0f else progress.completedCases.toFloat() / progress.totalCases
                    },
                )
            }
            SettingsSubScreenItemRow(
                item =
                    SettingsSubScreenItem(
                        title =
                            if (progress.running) {
                                stringResource(Res.string.devtools_playback_benchmark_cancel)
                            } else {
                                stringResource(Res.string.devtools_playback_benchmark_start)
                            },
                        description =
                            progress.activeProfileId?.let { profileId ->
                                val case = progress.activeCase?.displayName().orEmpty()
                                stringResource(
                                    Res.string.devtools_playback_benchmark_active,
                                    profileId,
                                    case,
                                    (progress.completedCases + 1).coerceAtMost(progress.totalCases),
                                    progress.totalCases,
                                )
                            },
                        onClick = {
                            if (progress.running) {
                                viewModel.cancel()
                            } else {
                                playerConnection?.takeIf { it.isPlaying.value }?.togglePlayPause()
                                val selectedProfiles = options.filter { it.id in selectedIds }
                                viewModel.run(
                                    PlaybackBenchmarkConfig(
                                        samples = BENCHMARK_SAMPLES,
                                        selectedProfiles = selectedProfiles,
                                        anonymousSession = anonymousSession,
                                    ),
                                )
                            }
                        },
                    ),
                isFirst = false,
                isLast = true,
            )
        }

        report?.let { benchmarkReport ->
            SettingsSubScreenGroup(
                title = stringResource(Res.string.devtools_playback_benchmark_results),
                description =
                    stringResource(
                        if (benchmarkReport.anonymousSession) {
                            Res.string.devtools_playback_benchmark_results_summary_anonymous
                        } else {
                            Res.string.devtools_playback_benchmark_results_summary
                        },
                        benchmarkReport.results.count { it.status == PlaybackBenchmarkStatus.PASSED },
                        benchmarkReport.results.size,
                    ),
            ) {
                benchmarkReport.results.forEachIndexed { index, result ->
                    val failedAssertions = result.assertions.failedLabels()
                    val metrics =
                        stringResource(
                            Res.string.devtools_playback_benchmark_metrics,
                            result.resolutionMs.formatMilliseconds(),
                            result.firstMediaResponseMs.formatMilliseconds(),
                            result.preparationMs.formatMilliseconds(),
                            result.timeToPlaybackStartMs.formatMilliseconds(),
                            result.selectedClientName ?: "n/a",
                            result.selectedProfileId ?: "n/a",
                            result.transport ?: "n/a",
                            result.usedPoToken,
                            result.usedAuthenticatedWatchPage,
                            result.playerResponseAttempts,
                            result.fallbackHops,
                        )
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = "${result.profileId} · ${result.case.displayName()} · ${result.sampleId}",
                                description =
                                    buildString {
                                        append(metrics).append('\n')
                                        if (failedAssertions.isEmpty()) {
                                            append(stringResource(Res.string.devtools_playback_benchmark_passed))
                                        } else {
                                            append(
                                                stringResource(
                                                    Res.string.devtools_playback_benchmark_failed_assertions,
                                                    failedAssertions.joinToString(),
                                                ),
                                            )
                                            result.failureCategory?.let { append(" · ").append(it) }
                                            result.failureType?.let { append(" · ").append(it) }
                                        }
                                    },
                                onClick = {},
                            ),
                        isFirst = index == 0,
                        isLast = index == benchmarkReport.results.lastIndex,
                    )
                }
            }
        }
    }
}

@Composable
private fun BenchmarkClientGroup(
    title: String,
    options: List<PlaybackClientOption>,
    selectedIds: Set<String>,
    enabled: Boolean,
    onSelectionChange: (Set<String>) -> Unit,
) {
    val selectedCount = options.count { it.id in selectedIds }
    SettingsSubScreenGroup(
        title = title,
        description =
            stringResource(
                Res.string.devtools_playback_benchmark_profile_group_description,
                selectedCount,
                options.size,
            ),
    ) {
        options.forEachIndexed { index, option ->
            val selected = option.id in selectedIds
            SettingsSubScreenItemRow(
                item =
                    SettingsSubScreenItem(
                        title = option.displayName,
                        description =
                            "${option.client.clientName} · ${option.client.clientVersion}\n" +
                                option.manifest.compactCapabilitySummary,
                        trailingContent = {
                            Checkbox(
                                checked = selected,
                                enabled = enabled,
                                onCheckedChange = null,
                            )
                        },
                        checked = selected,
                        enabled = enabled,
                        onClick = {
                            onSelectionChange(
                                if (selected) selectedIds - option.id else selectedIds + option.id,
                            )
                        },
                    ),
                isFirst = index == 0,
                isLast = index == options.lastIndex,
            )
        }
    }
}

@Composable
private fun PlaybackBenchmarkCase.displayName(): String =
    stringResource(
        when (this) {
            PlaybackBenchmarkCase.NORMAL -> Res.string.devtools_playback_benchmark_case_normal
            PlaybackBenchmarkCase.EXPLICIT -> Res.string.devtools_playback_benchmark_case_explicit
            PlaybackBenchmarkCase.KIDS -> Res.string.devtools_playback_benchmark_case_kids
        },
    )

@Composable
private fun PlaybackBenchmarkAssertions.failedLabels(): List<String> =
    buildList {
        if (!exactlyOneProfileAttempt) add(stringResource(Res.string.devtools_playback_benchmark_assert_one_player))
        if (!requestedProfileUsed) add(stringResource(Res.string.devtools_playback_benchmark_assert_profile))
        if (!playerResponseUsable) add(stringResource(Res.string.devtools_playback_benchmark_assert_usable))
        if (!noHttp4xxOrMediaFailure) add(stringResource(Res.string.devtools_playback_benchmark_assert_media))
        if (!stableDuration) add(stringResource(Res.string.devtools_playback_benchmark_assert_duration))
        if (!playbackAdvanced) add(stringResource(Res.string.devtools_playback_benchmark_assert_advanced))
        if (!seekSettled) add(stringResource(Res.string.devtools_playback_benchmark_assert_seek))
        if (!singleViewStart) add(stringResource(Res.string.devtools_playback_benchmark_assert_view_start))
        if (!oneLogicalNonce) add(stringResource(Res.string.devtools_playback_benchmark_assert_nonce))
        if (!nonOverlappingWatchtime) add(stringResource(Res.string.devtools_playback_benchmark_assert_watchtime))
        if (!finalRecorded) add(stringResource(Res.string.devtools_playback_benchmark_assert_final))
    }

private val BENCHMARK_SAMPLES =
    listOf(
        PlaybackBenchmarkSample("6LEs1yKXnb8", PlaybackBenchmarkCase.NORMAL),
        PlaybackBenchmarkSample("dQw4w9WgXcQ", PlaybackBenchmarkCase.NORMAL),
        PlaybackBenchmarkSample("5QBLlknVo7E", PlaybackBenchmarkCase.EXPLICIT),
        PlaybackBenchmarkSample("iVaqQe3V498", PlaybackBenchmarkCase.EXPLICIT),
        PlaybackBenchmarkSample("1-iKwZKc7Ok", PlaybackBenchmarkCase.KIDS),
        PlaybackBenchmarkSample("XqZsoesa55w", PlaybackBenchmarkCase.KIDS),
    )

private fun Long?.formatMilliseconds(): String = this?.let { "${it}ms" } ?: "n/a"

private const val BENCHMARK_CASE_MINIMUM_SECONDS = 96
