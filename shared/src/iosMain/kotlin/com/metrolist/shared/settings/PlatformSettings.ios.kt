package com.metrolist.shared.settings

import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings as KmpSettings
import platform.Foundation.NSUserDefaults

internal actual fun defaultKmpSettings(): KmpSettings {
    val defaults = NSUserDefaults.standardUserDefaults
    return NSUserDefaultsSettings(defaults)
}
