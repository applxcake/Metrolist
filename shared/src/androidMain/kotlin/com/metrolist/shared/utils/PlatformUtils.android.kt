package com.metrolist.shared.utils

import android.content.Intent
import android.os.Process
import com.metrolist.music.App

actual fun restartApp() {
    val context = App.instance
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
    intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(intent)
    Process.killProcess(Process.myPid())
}
