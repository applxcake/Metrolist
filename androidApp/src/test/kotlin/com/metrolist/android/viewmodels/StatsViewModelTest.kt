package com.metrolist.android.viewmodels

import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.HistoryTotals
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {
    @Test
    fun dateSelectionAndRefreshKeepBoundsUntilAPresetIsSelected() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                var bounds: Pair<Long, Long>? = null
                val model =
                    StatsViewModel({ start, end ->
                        bounds = start to end
                        snapshot(2)
                    }, { emptyList() })
                advanceUntilIdle()
                val dates = StatisticsDateRange(LocalDate(2024, 2, 1), LocalDate(2024, 2, 29))
                model.setPeriod(StatsPeriod.WEEK, dates)
                advanceUntilIdle()
                assertEquals(dates.epochRange(), bounds)
                assertEquals(dates, model.uiState.value.dateRange)
                model.refreshStats()
                advanceUntilIdle()
                assertEquals(dates.epochRange(), bounds)
                model.setPeriod(StatsPeriod.ALL)
                advanceUntilIdle()
                assertEquals(null, model.uiState.value.dateRange)
                assertEquals(0L, bounds?.first)
            } finally {
                Dispatchers.resetMain()
            }
        }

    @Test
    fun refreshKeepsTheSnapshotOnFailureAndCanRecover() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                var snapshot = snapshot(4)
                var pending: CompletableDeferred<Unit>? = null
                var fail = false
                val model =
                    StatsViewModel(
                        loadSnapshot = { _, _ ->
                            pending?.await()
                            if (fail) error("Database unavailable")
                            snapshot
                        },
                        loadRecent = { emptyList() },
                    )
                advanceUntilIdle()
                assertEquals(4, model.uiState.value.totalScrobbles)
                assertTrue(model.uiState.value.hasLoaded)

                pending = CompletableDeferred()
                fail = true
                model.refreshStats()
                runCurrent()
                assertTrue(model.uiState.value.isLoading)
                assertEquals(4, model.uiState.value.totalScrobbles)
                pending.complete(Unit)
                advanceUntilIdle()
                assertFalse(model.uiState.value.isLoading)
                assertTrue(model.uiState.value.loadFailed)
                assertEquals(4, model.uiState.value.totalScrobbles)

                fail = false
                snapshot = snapshot(5)
                model.refreshStats()
                advanceUntilIdle()
                assertFalse(model.uiState.value.loadFailed)
                assertFalse(model.uiState.value.isLoading)
                assertEquals(5, model.uiState.value.totalScrobbles)
            } finally {
                Dispatchers.resetMain()
            }
        }

    @Test
    fun initialFailureEndsLoadingAndTheNextPeriodCanLoad() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                var fail = true
                val model = StatsViewModel({ _, _ -> if (fail) error("Database unavailable") else snapshot(2) }, { emptyList() })
                advanceUntilIdle()
                assertFalse(model.uiState.value.isLoading)
                assertFalse(model.uiState.value.hasLoaded)
                assertTrue(model.uiState.value.loadFailed)
                fail = false
                model.setPeriod(StatsPeriod.MONTH)
                advanceUntilIdle()
                assertTrue(model.uiState.value.hasLoaded)
                assertFalse(model.uiState.value.loadFailed)
                assertEquals(StatsPeriod.MONTH, model.uiState.value.period)
            } finally {
                Dispatchers.resetMain()
            }
        }

    @Test
    fun periodChangeMarksTheOldSnapshotLoadingBeforeTheNextQueryStarts() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                var result = snapshot(4)
                val model = StatsViewModel({ _, _ -> result }, { emptyList() })
                advanceUntilIdle()
                assertFalse(model.uiState.value.isLoading)
                result = snapshot(8)
                model.setPeriod(StatsPeriod.YEAR)
                assertEquals(StatsPeriod.YEAR, model.uiState.value.period)
                assertTrue(model.uiState.value.isLoading)
                assertEquals(4, model.uiState.value.totalScrobbles)
                advanceUntilIdle()
                assertFalse(model.uiState.value.isLoading)
                assertEquals(8, model.uiState.value.totalScrobbles)
            } finally {
                Dispatchers.resetMain()
            }
        }

    private fun snapshot(count: Int) =
        HistoryStatisticsSnapshot(
            songs = emptyList(),
            artists = emptyList(),
            albums = emptyList(),
            totals = HistoryTotals(count, count * 1000L),
            daily = emptyList(),
            hourly = emptyList(),
        )
}
