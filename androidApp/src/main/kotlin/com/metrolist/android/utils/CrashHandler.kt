/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.content.Context
import android.content.Intent
import android.os.Build
import com.metrolist.android.BuildConfig
import com.metrolist.android.ui.screens.CrashActivity
import com.metrolist.shared.crash.CrashReport
import com.metrolist.shared.crash.FatalCrashHandler
import com.metrolist.shared.crash.FileCrashStore
import com.metrolist.shared.settings.Settings
import java.io.File

object CrashHandler {
    const val EXTRA_CRASH_ID = "crash_id"
    const val ACTION_LOGS = "com.metrolist.music.action.CRASH_LOGS"

    fun store(context: Context) = FileCrashStore(File(context.filesDir, "crashes"))

    fun showPending(context: Context): Boolean {
        val id = store(context).pendingReportId() ?: return false
        launch(context, id)
        return true
    }

    private fun launch(
        context: Context,
        id: String,
    ) {
        context.startActivity(
            Intent(context, CrashActivity::class.java).apply {
                putExtra(EXTRA_CRASH_ID, id)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            },
        )
    }

    fun install(context: Context) {
        val fallback = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(
            FatalCrashHandler(fallback) { thread, throwable ->
                val report =
                    CrashReport.create(
                        "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        "Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}) / ${Build.MANUFACTURER} ${Build.MODEL} / ${thread.name}",
                        throwable,
                    )
                store(context).save(report)
                launch(context, report.id)
                // Recovery is already visible; a broken settings writer must not hold the crashed process alive.
                Thread({ runCatching { Settings.shared.flush() } }, "CrashSettingsFlush").apply {
                    isDaemon = true
                    start()
                    join(500)
                }
                fallback?.uncaughtException(thread, throwable)
            },
        )
    }
}
