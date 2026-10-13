package com.metrolist.desktop.utils

import com.sun.jna.Platform
import dev.nucleusframework.media.control.MediaControlEvent
import dev.nucleusframework.media.control.MediaControlService
import org.junit.Assume.assumeTrue
import java.io.File
import java.net.URLClassLoader
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MprisVolumeIntegrationTest {
    @Test
    fun playerctlSetterUpdatesAppVolumeAndEmitsPropertiesChangedOnAnIsolatedBus() {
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
        check(MediaControlService.isAvailable())
        val appVolume = AtomicReference(0.15f)
        MediaControlService.configure(dbusName = "org.mpris.MediaPlayer2.metrolist", displayName = "Metrolist")
        MediaControlService.attach { event ->
            if (event is MediaControlEvent.SetVolume) {
                applySystemVolume(event.volume) { volume ->
                    appVolume.set(volume)
                    MediaControlService.setVolume(volume.toDouble())
                }
            }
        }
        MediaControlService.setVolume(appVolume.get().toDouble())
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (runCatching { command("playerctl", "-p", "metrolist", "volume") }.isFailure) {
            check(System.nanoTime() < deadline) { "MPRIS service never appeared" }
            Thread.sleep(50)
        }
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
            check(appVolume.get() == 0.5f)
            check(command("playerctl", "-p", "metrolist", "volume").trim().toDouble() == 0.5)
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
                check(appVolume.get() == expected)
                check(command("playerctl", "-p", "metrolist", "volume").trim().toDouble() == expected.toDouble())
            }
            println("MPRIS volume round trip passed")
        } finally {
            monitor.destroyForcibly()
            reader.join(1000)
            MediaControlService.detach()
        }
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
