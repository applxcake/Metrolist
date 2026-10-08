package com.metrolist.desktop.utils

import com.metrolist.shared.utils.OsUtil
import com.sun.jna.WString
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.COM.COMUtils
import com.sun.jna.platform.win32.Shell32
import com.sun.jna.platform.win32.WinReg
import java.io.File

internal object WindowsAppIdentity {
    private const val APP_ID = "Metrolist.Desktop"

    fun initialize(displayName: String) {
        if (!OsUtil.isWindows) return
        runCatching {
            COMUtils.checkRC(Shell32.INSTANCE.SetCurrentProcessExplicitAppUserModelID(WString(APP_ID)))
            val resources = System.getProperty("compose.application.resources.dir")?.let(::File) ?: return@runCatching
            val icon = resolveWindowsIdentityIcon(resources) ?: error("Packaged Windows identity icon is missing")
            val key = "Software\\Classes\\AppUserModelId\\$APP_ID"
            Advapi32Util.registryCreateKey(WinReg.HKEY_CURRENT_USER, key)
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, key, "DisplayName", displayName)
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, key, "IconUri", icon.absolutePath)
        }.onFailure { AppLogger.warning("WindowsAppIdentity", "Unable to register Windows app identity", it) }
    }
}

internal fun resolveWindowsIdentityIcon(resources: File): File? =
    sequenceOf(File(resources, "windows/logo.png"), File(resources, "logo.png")).firstOrNull(File::isFile)
