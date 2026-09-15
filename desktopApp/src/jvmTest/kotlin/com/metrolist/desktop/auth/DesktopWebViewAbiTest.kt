package com.metrolist.desktop.auth

import com.sun.jna.Platform
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DesktopWebViewAbiTest {
    @Test
    fun linuxArm64WebViewLoadsAndValidatesNativeBindings() {
        assumeTrue(Platform.isLinux() && Platform.ARCH == "aarch64")
        // Initialization loads the native library and verifies every UniFFI signature checksum.
        assertNotNull(Class.forName("io.github.kdroidfilter.webview.wry.UniffiLib"))
    }

    @Test
    fun composeWebViewSwingPanelSymbolExistsOnRuntimeClasspath() {
        assertNotNull(Class.forName("io.github.kdroidfilter.webview.web.WebViewDesktopKt"))

        val swingPanelClass = Class.forName("androidx.compose.ui.awt.SwingPanel_desktopKt")
        val compatibleMethod =
            swingPanelClass.declaredMethods.firstOrNull { method ->
                method.name == "SwingPanel-euL9pac" &&
                    method.parameterTypes.map(Class<*>::getName) ==
                    listOf(
                        "long",
                        "kotlin.jvm.functions.Function0",
                        "androidx.compose.ui.Modifier",
                        "kotlin.jvm.functions.Function1",
                        "androidx.compose.runtime.Composer",
                        "int",
                        "int",
                    )
            }

        assertTrue(compatibleMethod != null, "composewebview SwingPanel ABI is missing from the resolved Compose runtime")
    }
}
