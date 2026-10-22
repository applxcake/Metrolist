package com.metrolist.android.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34, 35])
class SystemDynamicColorSchemeTest {
    private val primary = 0xFF198577.toInt()
    private val secondary = 0xFF727D6C.toInt()
    private val tertiary = 0xFFB66D4C.toInt()
    private val neutral = 0xFF777873.toInt()
    private val neutralVariant = 0xFF737971.toInt()
    private val context: Context
        get() =
            paletteContext(
                mapOf(
                    android.R.color.system_accent1_500 to primary,
                    android.R.color.system_accent2_500 to secondary,
                    android.R.color.system_accent3_500 to tertiary,
                    android.R.color.system_neutral1_500 to neutral,
                    android.R.color.system_neutral2_500 to neutralVariant,
                ),
            )

    @Test
    fun samsungUsesAllWallpaperPalettesInsteadOfSemanticRoles() {
        ShadowBuild.setManufacturer("samsung")
        listOf(false, true).forEach { dark ->
            val scheme = systemDynamicColorScheme(context, dark)
            val expected =
                dynamicColorScheme(
                    primary = Color(primary),
                    secondary = Color(secondary),
                    tertiary = Color(tertiary),
                    neutral = Color(neutral),
                    neutralVariant = Color(neutralVariant),
                    isDark = dark,
                    specVersion = ColorSpec.SpecVersion.SPEC_2025,
                )
            assertEquals(expected.primary, scheme.primary)
            assertEquals(expected.secondary, scheme.secondary)
            assertEquals(expected.tertiary, scheme.tertiary)
            assertEquals(expected.surface, scheme.surface)
            assertEquals(expected.surfaceContainerHighest, scheme.surfaceContainerHighest)
            assertEquals(expected.surfaceVariant, scheme.surfaceVariant)
            assertEquals(scheme.primary, scheme.surfaceTint)
            assertEquals(expected.primaryFixed, scheme.primaryFixed)
            assertTrue(contrast(scheme.primary, scheme.onPrimary) >= 4.5)
            assertTrue(contrast(scheme.surface, scheme.onSurface) >= 4.5)
        }
    }

    @Test
    fun samsungPaletteChangesAreNotReplacedWithAStaticSeed() {
        ShadowBuild.setManufacturer("SAMSUNG")
        val first = systemDynamicColorScheme(context, false)
        val changed = systemDynamicColorScheme(paletteContext(mapOf(android.R.color.system_accent1_500 to tertiary)), false)
        assertNotEquals(first.primary, changed.primary)
    }

    @Test
    fun otherManufacturersKeepExactSystemRoles() {
        ShadowBuild.setManufacturer("Google")
        listOf(false, true).forEach { dark ->
            val scheme = systemDynamicColorScheme(context, dark)
            val resources = context.resources
            val suffix = if (dark) "dark" else "light"
            assertEquals(
                Color(resources.getColor(resources.getIdentifier("system_primary_$suffix", "color", "android"), null)),
                scheme.primary,
            )
            assertEquals(
                Color(resources.getColor(resources.getIdentifier("system_surface_container_high_$suffix", "color", "android"), null)),
                scheme.surfaceContainerHigh,
            )
        }
    }

    @Test
    fun samsungRespectsAccessibilityContrast() {
        ShadowBuild.setManufacturer("samsung")
        val modeManager = context.getSystemService(UiModeManager::class.java)
        listOf(false, true).forEach { dark ->
            shadowOf(modeManager).setContrast(0f)
            val normal = systemDynamicColorScheme(context, dark)
            shadowOf(modeManager).setContrast(1f)
            val high = systemDynamicColorScheme(context, dark)
            assertTrue(contrast(high.primary, high.onPrimary) > contrast(normal.primary, normal.onPrimary))
            assertTrue(contrast(high.primary, high.onPrimary) >= 7.0)
        }
    }

    @Test
    @Config(sdk = [31, 33])
    fun olderSamsungVersionsKeepComposeDynamicColors() {
        ShadowBuild.setManufacturer("samsung")
        assertEquals(dynamicLightColorScheme(context).primary, systemDynamicColorScheme(context, false).primary)
        assertEquals(dynamicDarkColorScheme(context).surfaceContainer, systemDynamicColorScheme(context, true).surfaceContainer)
    }

    private fun contrast(
        first: Color,
        second: Color,
    ): Double {
        val a = first.luminance().toDouble()
        val b = second.luminance().toDouble()
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    @Suppress("DEPRECATION")
    private fun paletteContext(colors: Map<Int, Int>): Context {
        val application = RuntimeEnvironment.getApplication()
        val resources =
            object : Resources(application.assets, application.resources.displayMetrics, application.resources.configuration) {
                override fun getColor(
                    id: Int,
                    theme: Theme?,
                ): Int = colors[id] ?: super.getColor(id, theme)
            }
        return object : ContextWrapper(application) {
            override fun getResources(): Resources = resources
        }
    }
}
