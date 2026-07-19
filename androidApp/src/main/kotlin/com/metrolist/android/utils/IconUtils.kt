/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.metrolist.android.R

private const val MANIFEST_PACKAGE = "com.metrolist.android"

enum class AppIcon(
    val aliasName: String,
    @StringRes val labelRes: Int,
    @DrawableRes val previewRes: Int,
    val enabledByDefault: Boolean = false,
) {
    DEFAULT(
        aliasName = "MainActivityDefault",
        labelRes = R.string.app_icon_default,
        previewRes = R.drawable.app_icon_default_full,
        enabledByDefault = true,
    ),
    DYNAMIC(
        aliasName = "MainActivityDynamic",
        labelRes = R.string.app_icon_dynamic,
        previewRes = R.drawable.app_icon_dynamic_full,
    ),
    ARCTIC_HAZE(
        aliasName = "MainActivityArcticHaze",
        labelRes = R.string.app_icon_arctic_haze,
        previewRes = R.drawable.app_icon_arctic_haze_full,
    ),
    LAVENDER_LEAP(
        aliasName = "MainActivityLavenderLeap",
        labelRes = R.string.app_icon_lavender_leap,
        previewRes = R.drawable.app_icon_lavender_leap_full,
    ),
    METROMALLOW(
        aliasName = "MainActivityMetromallow",
        labelRes = R.string.app_icon_metromallow,
        previewRes = R.drawable.app_icon_metromallow_full,
    ),
    PRIDE_SPECIAL(
        aliasName = "MainActivityPrideSpecial",
        labelRes = R.string.app_icon_pride_special,
        previewRes = R.drawable.app_icon_pride_special_full,
    ),
    DYNAMIC_BG(
        aliasName = "MainActivityDynamicBg",
        labelRes = R.string.app_icon_dynamic_bg,
        previewRes = R.drawable.app_icon_dynamic_bg_full,
    ),
    STATIC(
        aliasName = "MainActivityKayeStatic",
        labelRes = R.string.app_icon_static,
        previewRes = R.drawable.app_icon_static_full,
    ),
    ZENITH_BLACK(
        aliasName = "MainActivityZenithBlack",
        labelRes = R.string.app_icon_zenith_black,
        previewRes = R.drawable.app_icon_zenith_black_full,
    ),
    ZENITH_WHITE(
        aliasName = "MainActivityZenithWhite",
        labelRes = R.string.app_icon_zenith_white,
        previewRes = R.drawable.app_icon_zenith_white_full,
    ),
    ;

    companion object {
        fun fromPreference(value: String): AppIcon = entries.firstOrNull { it.name == value } ?: DYNAMIC
    }
}

object IconUtils {
    fun setIcon(
        context: Context,
        icon: AppIcon,
    ) {
        val pm = context.packageManager
        val selectedComponent = icon.componentName(context)

        if (!pm.isEnabled(selectedComponent, icon.enabledByDefault)) {
            pm.setComponentEnabledSetting(
                selectedComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }

        AppIcon.entries.filterNot { it == icon }.forEach { other ->
            val component = other.componentName(context)
            if (pm.isEnabled(component, other.enabledByDefault)) {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }

    private fun AppIcon.componentName(context: Context) =
        ComponentName(context, "$MANIFEST_PACKAGE.$aliasName")

    private fun PackageManager.isEnabled(
        component: ComponentName,
        enabledByDefault: Boolean,
    ): Boolean =
        when (getComponentEnabledSetting(component)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> enabledByDefault
            else -> false
        }
}
