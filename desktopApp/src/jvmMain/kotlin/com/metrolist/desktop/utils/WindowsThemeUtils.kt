package com.metrolist.desktop.utils

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode
import com.sun.jna.platform.win32.Advapi32
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.platform.win32.WinReg
import com.sun.jna.platform.win32.WinReg.HKEY
import com.sun.jna.platform.win32.WinReg.HKEYByReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

object WindowsThemeUtils {
    var isDark = false

    init {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            watchRegistryKey(
                "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                "AppsUseLightTheme",
            ).onStart {
                emit(
                    Advapi32Util.registryGetIntValue(
                        WinReg.HKEY_CURRENT_USER,
                        "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                        "AppsUseLightTheme",
                    ),
                )
            }.collect { appsUseLightTheme ->
                isDark = !(appsUseLightTheme == 1)
                Settings.shared.systemInDarkTheme = isDark
            }
        }
    }

    fun getCurrentThemeIsDark(): Boolean =
        when (Settings.shared.themeMode) {
            ThemeMode.LIGHT -> {
                false
            }

            ThemeMode.DARK -> {
                true
            }

            ThemeMode.PURE_BLACK -> {
                true
            }

            ThemeMode.AUTO -> {
                try {
                    Settings.shared.systemInDarkTheme = isDark
                    isDark
                } catch (_: Exception) {
                    false // Default to light theme on error
                }
            }
        }

    fun watchRegistryKey(
        keyPath: String,
        valueName: String,
    ): Flow<Int> =
        callbackFlow {
            val hKey = WinReg.HKEY_CURRENT_USER
            val subKey = keyPath

            val phkResult: WinReg.HKEYByReference = HKEYByReference()
            val resultCode =
                Advapi32.INSTANCE.RegOpenKeyEx(
                    hKey,
                    subKey,
                    0,
                    WinNT.KEY_NOTIFY or WinNT.KEY_READ,
                    phkResult,
                )

            if (resultCode != 0) {
                close(IllegalStateException("Failed to open registry key: $resultCode"))
                return@callbackFlow
            }

            val hKeyHandle = phkResult
            val watcherJob =
                CoroutineScope(Dispatchers.IO).launch {
                    while (true) {
                        val event = Kernel32.INSTANCE.CreateEvent(null, true, false, null)
                        try {
                            val notifyResult =
                                Advapi32.INSTANCE.RegNotifyChangeKeyValue(
                                    hKeyHandle.getValue(),
                                    false,
                                    // REG_NOTIFY_CHANGE_LAST_SET
                                    4,
                                    event,
                                    true,
                                )
                            if (notifyResult != 0) {
                                break
                            }
                            Kernel32.INSTANCE.WaitForSingleObject(event, WinNT.INFINITE)
                            val value = Advapi32Util.registryGetIntValue(hKey, subKey, valueName)
                            trySend(value)
                        } finally {
                            Kernel32.INSTANCE.CloseHandle(event)
                        }
                    }
                }

            awaitClose {
                watcherJob.cancel()
                Advapi32.INSTANCE.RegCloseKey(hKeyHandle.getValue())
            }
        }
}
