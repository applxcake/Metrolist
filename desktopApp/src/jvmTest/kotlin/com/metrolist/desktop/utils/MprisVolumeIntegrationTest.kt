package com.metrolist.desktop.utils

import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.PropertiesSettings
import com.sun.jna.Platform
import org.junit.Assume.assumeTrue
import java.io.File
import java.net.URLClassLoader
import java.util.Properties
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MprisVolumeIntegrationTest {
    @Test
    fun playerctlSetterUpdatesPlayerStateAndEmitsPropertiesChangedOnAnIsolatedBus() {
        assumeTrue(Platform.isLinux())
        assumeTrue(listOf("dbus-run-session", "playerctl", "gdbus").all { File("/usr/bin/$it").canExecute() })
        val classpath =
            generateSequence(javaClass.classLoader) { it.parent }
                .filterIsInstance<URLClassLoader>()
                .flatMap { it.urLs.asSequence() }
                .map { File(it.toURI()).path }
                .plus(System.getProperty("java.class.path").split(File.pathSeparator))
                .distinct()
                .joinToString(File.pathSeparator)
        val output = File.createTempFile("mpris-volume", ".log")
        val process =
            ProcessBuilder(
                "dbus-run-session",
                "--",
                "${System.getProperty("java.home")}/bin/java",
                "--enable-native-access=ALL-UNNAMED",
                "-cp",
                classpath,
                MprisVolumeProbe::class.java.name,
            ).redirectErrorStream(true).redirectOutput(output).start()
        try {
            assertTrue(process.waitFor(25, TimeUnit.SECONDS), "MPRIS probe timed out")
            assertEquals(0, process.exitValue(), output.readText())
            assertTrue(output.readText().contains("MPRIS volume round trip passed"))
        } finally {
            process.destroyForcibly()
            output.delete()
        }
    }
}

object MprisVolumeProbe {
    @JvmStatic
    fun main(args: Array<String>) {
        Settings.replaceSharedForTest(Settings(PropertiesSettings(Properties())))
        PlayerState.setVolumeLevel(0.15f)
        SystemMediaManager.initialize()
        awaitVolume(0.15)
        val ready = CountDownLatch(1)
        val changed = CountDownLatch(1)
        val monitor =
            ProcessBuilder(
                "gdbus",
                "monitor",
                "--session",
                "--dest",
                "org.mpris.MediaPlayer2.metrolist",
                "--object-path",
                "/org/mpris/MediaPlayer2",
            ).redirectErrorStream(true).start()
        val reader =
            thread(isDaemon = true) {
                monitor.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach {
                        if (it.contains("is owned by")) ready.countDown()
                        if (it.contains("PropertiesChanged") && it.contains("Volume") && it.contains("0.5")) changed.countDown()
                    }
                }
            }
        try {
            check(ready.await(5, TimeUnit.SECONDS)) { "Signal monitor never became ready" }
            command("playerctl", "-p", "metrolist", "volume", "0.5")
            check(changed.await(5, TimeUnit.SECONDS)) { "Volume PropertiesChanged signal missing" }
            awaitVolume(0.5)
            for ((requested, expected) in listOf(-0.5 to 0f, 1.5 to 1f)) {
                command(
                    "gdbus",
                    "call",
                    "--session",
                    "--dest",
                    "org.mpris.MediaPlayer2.metrolist",
                    "--object-path",
                    "/org/mpris/MediaPlayer2",
                    "--method",
                    "org.freedesktop.DBus.Properties.Set",
                    "org.mpris.MediaPlayer2.Player",
                    "Volume",
                    "<double $requested>",
                )
                awaitVolume(expected.toDouble())
            }
            println("MPRIS volume round trip passed")
        } finally {
            monitor.destroyForcibly()
            reader.join(1000)
            SystemMediaManager.shutdown()
            Settings.replaceSharedForTest(null)
        }
    }

    private fun awaitVolume(expected: Double) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (System.nanoTime() < deadline) {
            if (PlayerState.volume == expected.toFloat() &&
                runCatching { command("playerctl", "-p", "metrolist", "volume").trim().toDouble() }.getOrNull() == expected
            ) {
                return
            }
            Thread.sleep(50)
        }
        error("Volume never reached $expected: app=${PlayerState.volume}")
    }

    private fun command(vararg args: String): String {
        val process = ProcessBuilder(*args).redirectErrorStream(true).start()
        try {
            check(process.waitFor(3, TimeUnit.SECONDS)) { "Command timed out" }
            val output = process.inputStream.bufferedReader().readText()
            check(process.exitValue() == 0) { output }
            return output
        } finally {
            process.destroyForcibly()
        }
    }
}
