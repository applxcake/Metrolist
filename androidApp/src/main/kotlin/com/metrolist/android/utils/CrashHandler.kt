/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

// import com.metrolist.android.ui.screens.CrashActivity // Need to port CrashActivity later
import android.content.Context
import android.content.Intent
import android.os.Build
import com.metrolist.android.BuildConfig
import com.metrolist.android.ui.screens.CrashActivity
import io.sentry.Sentry
import timber.log.Timber
import java.io.PrintWriter
import java.io.StringWriter

class CrashHandler private constructor(
    private val applicationContext: Context,
) : Thread.UncaughtExceptionHandler {
    private val defaultHandler: Thread.UncaughtExceptionHandler? =
        Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(
        thread: Thread,
        throwable: Throwable,
    ) {
        try {
            val crashLog = buildCrashLog(throwable)
            Sentry.captureException(throwable)
            Timber.e(throwable, "App crashed")

            // Launch crash activity
            val intent =
                Intent(applicationContext, CrashActivity::class.java).apply {
                    putExtra(EXTRA_CRASH_LOG, crashLog)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
            applicationContext.startActivity(intent)
        } catch (e: Exception) {
            // If we fail to handle the crash, fall back to default handler
            Timber.e(e, "Error handling crash")
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun buildCrashLog(throwable: Throwable): String {
        val stackTrace =
            StringWriter()
                .apply {
                    throwable.printStackTrace(PrintWriter(this))
                }.toString()

        return buildString {
            appendLine("Metrolist Crash Report")
            appendLine("=".repeat(50))
            appendLine()
            appendLine("Manufacturer: ${Build.MANUFACTURER}")
            appendLine("Device: ${Build.MODEL}")
            appendLine("Android version: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine()
            appendLine("=".repeat(50))
            appendLine("Stacktrace:")
            appendLine("=".repeat(50))
            appendLine()
            append(stackTrace)
        }
    }

    companion object {
        const val EXTRA_CRASH_LOG = "crash_log"

        fun install(context: Context) {
            val handler = CrashHandler(context.applicationContext)
            Thread.setDefaultUncaughtExceptionHandler(handler)
            Timber.d("CrashHandler installed")
        }
    }
}
