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
import com.metrolist.android.R
import com.metrolist.android.ui.screens.CrashActivity
import com.metrolist.shared.settings.Settings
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
            Timber.e(throwable, "App crashed")
            runCatching { Settings.shared.flush() }
                .onFailure { Timber.e(it, "Could not flush settings after crash") }

            // Launch crash activity
            val intent =
                Intent(applicationContext, CrashActivity::class.java).apply {
                    putExtra(EXTRA_CRASH_LOG, crashLog)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
            applicationContext.startActivity(intent)
        } catch (e: Exception) {
            Timber.e(e, "Error handling crash")
        } finally {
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
            appendLine(applicationContext.getString(R.string.crash_report_subject))
            appendLine("=".repeat(50))
            appendLine()
            appendLine(applicationContext.getString(R.string.crash_report_manufacturer, Build.MANUFACTURER))
            appendLine(applicationContext.getString(R.string.crash_report_device, Build.MODEL))
            appendLine(
                applicationContext.getString(
                    R.string.crash_report_android_version,
                    Build.VERSION.RELEASE,
                    Build.VERSION.SDK_INT,
                ),
            )
            appendLine(
                applicationContext.getString(
                    R.string.crash_report_app_version,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE,
                ),
            )
            appendLine()
            appendLine("=".repeat(50))
            appendLine(applicationContext.getString(R.string.crash_report_stacktrace))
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
