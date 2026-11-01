package com.metrolist.desktop.crash

import com.metrolist.shared.crash.CrashReport
import com.metrolist.shared.crash.FileCrashStore
import java.awt.HeadlessException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopCrashPromptTest {
    @Test
    fun reloadAcknowledgesBeforeNormalRelaunchAndRetainsReport() {
        verifyHandoff(DesktopCrashChoice.RELOAD) { DesktopCrashChoice.RELOAD }
    }

    @Test
    fun letItCrashKeepsPendingReportAndLaunchesRecovery() {
        verifyHandoff(DesktopCrashChoice.LET_IT_CRASH) { DesktopCrashChoice.LET_IT_CRASH }
    }

    @Test
    fun promptFailureStillLaunchesRecoveryWithSavedReport() {
        verifyHandoff(DesktopCrashChoice.LET_IT_CRASH) { throw IllegalStateException("prompt failed") }
    }

    @Test
    fun headlessSkipsDispatchAndLaunchesRecovery() {
        var dispatched = false
        var shown = false
        verifyHandoff(DesktopCrashChoice.LET_IT_CRASH) {
            awaitDesktopCrashChoice(true, false, {
                dispatched = true
                it.run()
            }) {
                shown = true
                DesktopCrashChoice.RELOAD
            }
        }
        assertFalse(dispatched)
        assertFalse(shown)
    }

    @Test
    fun deadlockedDispatcherTimesOutAndDoesNotShowQueuedPromptLater() {
        lateinit var queued: Runnable
        var shown = false
        verifyHandoff(DesktopCrashChoice.LET_IT_CRASH) {
            awaitDesktopCrashChoice(false, false, { queued = it }, visibilityTimeoutMillis = 20) {
                shown = true
                DesktopCrashChoice.RELOAD
            }
        }
        queued.run()
        assertFalse(shown)
    }

    @Test
    fun showingOrDispatchingFailureLaunchesRecovery() {
        for (onEdt in listOf(true, false)) {
            verifyHandoff(DesktopCrashChoice.LET_IT_CRASH) {
                awaitDesktopCrashChoice(false, onEdt, Runnable::run) { throw HeadlessException() }
            }
        }
        verifyHandoff(DesktopCrashChoice.LET_IT_CRASH) {
            awaitDesktopCrashChoice(false, false, { throw IllegalStateException("dispatch failed") }) {
                error("must not show")
            }
        }
    }

    @Test
    fun edtCrashShowsDirectlyWithoutDispatching() {
        verifyHandoff(DesktopCrashChoice.RELOAD) {
            awaitDesktopCrashChoice(false, true, { error("must not dispatch") }) { onVisible ->
                assertTrue(onVisible())
                DesktopCrashChoice.RELOAD
            }
        }
    }

    @Test
    fun visibleDialogWaitsForChoiceBeyondVisibilityDeadline() {
        val visible = CountDownLatch(1)
        val choose = CountDownLatch(1)
        val result =
            FutureTask {
                awaitDesktopCrashChoice(
                    false,
                    false,
                    { thread(isDaemon = true) { it.run() } },
                    visibilityTimeoutMillis = 1_000,
                ) { onVisible ->
                    check(onVisible())
                    visible.countDown()
                    check(choose.await(5, TimeUnit.SECONDS))
                    DesktopCrashChoice.RELOAD
                }
            }
        thread(isDaemon = true) { result.run() }
        try {
            assertTrue(visible.await(5, TimeUnit.SECONDS))
            assertFailsWith<TimeoutException> { result.get(1_100, TimeUnit.MILLISECONDS) }
        } finally {
            choose.countDown()
        }
        assertEquals(DesktopCrashChoice.RELOAD, result.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun dialogThatBecomesVisibleAfterTimeoutIsRejected() {
        val allowVisible = CountDownLatch(1)
        val started = CountDownLatch(1)
        val accepted = CompletableFuture<Boolean>()
        try {
            verifyHandoff(DesktopCrashChoice.LET_IT_CRASH) {
                awaitDesktopCrashChoice(false, false, {
                    thread(isDaemon = true) { it.run() }
                    check(started.await(5, TimeUnit.SECONDS))
                }, visibilityTimeoutMillis = 20) { onVisible ->
                    started.countDown()
                    check(allowVisible.await(5, TimeUnit.SECONDS))
                    accepted.complete(onVisible())
                    DesktopCrashChoice.RELOAD
                }
            }
        } finally {
            allowVisible.countDown()
        }
        assertFalse(accepted.get(5, TimeUnit.SECONDS))
    }

    private fun verifyHandoff(
        expected: DesktopCrashChoice,
        choice: () -> DesktopCrashChoice,
    ) {
        val directory = createTempDirectory("desktop-crash-prompt").toFile()
        try {
            val report = CrashReport(1, "14", "test", "stack trace", "1-1")
            val store = FileCrashStore(directory)
            val restart = listOf("/opt/metrolist", "--profile", "test")
            val commands = mutableListOf<List<String>>()
            var savedBeforePrompt = false
            handoffDesktopCrash(
                report,
                store,
                choiceProvider = {
                    // Reopening proves the report and pending marker are persisted before any UI runs.
                    savedBeforePrompt = FileCrashStore(directory).list().single() == report &&
                        FileCrashStore(directory).pendingReportId() == report.id
                    choice()
                },
                restartCommand = { restart },
            ) { command ->
                assertEquals(if (expected == DesktopCrashChoice.RELOAD) null else report.id, store.pendingReportId())
                commands.add(command)
            }
            assertTrue(savedBeforePrompt)
            val arguments = if (expected == DesktopCrashChoice.RELOAD) emptyList() else listOf(DesktopCrashRecovery.ARGUMENT, report.id)
            assertEquals(listOf(restart + arguments), commands)
            assertEquals(report, FileCrashStore(directory).list().single())
        } finally {
            directory.deleteRecursively()
        }
    }
}
