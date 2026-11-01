package com.metrolist.desktop.utils

import com.sun.jna.NativeLong
import com.sun.jna.Platform
import com.sun.jna.Pointer
import com.sun.jna.platform.unix.X11
import com.sun.jna.ptr.IntByReference
import org.junit.Assume.assumeTrue
import org.junit.Before
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LinuxWindowMoveTest {
    @Before
    fun requireLinux() {
        assumeTrue(Platform.isLinux())
    }

    @Test
    fun nativeMoveUsesRootPixelsAndReleasesAwtGrabsBeforeSending() {
        val backend = Backend()

        assertTrue(startX11WindowMove(backend.x11, backend.display, backend.window))

        assertEquals(listOf("pointer", "keyboard", "send", "flush"), backend.operations)
        val event = requireNotNull(backend.sentEvent)
        assertEquals(X11.ClientMessage, event.xclient.type)
        assertSame(backend.display, event.xclient.display)
        assertEquals(backend.window, event.xclient.window)
        assertEquals(backend.atom, event.xclient.message_type)
        assertEquals(32, event.xclient.format)
        assertEquals(
            listOf(-1920L, 1440L, 8L, 1L, 1L),
            event.xclient.data.l
                .map { it.toLong() },
        )
        // Verify JNA's nested unions preserve the request when written to native memory.
        event.write()
        event.xclient.data.l
            .fill(NativeLong(0))
        event.read()
        event.xclient.data.setType(Array<NativeLong>::class.java)
        event.xclient.data.read()
        assertEquals(
            listOf(-1920L, 1440L, 8L, 1L, 1L),
            event.xclient.data.l
                .map { it.toLong() },
        )
    }

    @Test
    fun unavailableProtocolOrPointerKeepsTheManualDragAvailable() {
        for (backend in listOf(Backend(atomAvailable = false), Backend(pointerAvailable = false))) {
            assertFalse(startX11WindowMove(backend.x11, backend.display, backend.window))
            assertTrue(backend.operations.isEmpty())
        }
    }

    @Test
    fun failedSendIsFlushedAndReportedToTheCaller() {
        val backend = Backend(sendResult = 0)

        assertFalse(startX11WindowMove(backend.x11, backend.display, backend.window))

        assertEquals(listOf("pointer", "keyboard", "send", "flush"), backend.operations)
    }

    private class Backend(
        atomAvailable: Boolean = true,
        pointerAvailable: Boolean = true,
        sendResult: Int = 1,
    ) {
        val display = X11.Display().apply { pointer = Pointer(1) }
        val window = X11.Window(42)
        val atom = X11.Atom(99)
        private val root = X11.Window(7)
        val operations = mutableListOf<String>()
        var sentEvent: X11.XEvent? = null
        val x11 =
            Proxy.newProxyInstance(
                WindowMoveX11::class.java.classLoader,
                arrayOf(WindowMoveX11::class.java),
            ) { _, method, arguments ->
                val args = requireNotNull(arguments)
                assertSame(display, args[0])
                when (method.name) {
                    "XInternAtom" -> {
                        assertEquals("_NET_WM_MOVERESIZE", args[1])
                        assertEquals(true, args[2])
                        atom.takeIf { atomAvailable }
                    }

                    "XDefaultRootWindow" -> {
                        root
                    }

                    "XQueryPointer" -> {
                        assertEquals(root, args[1])
                        (args[4] as IntByReference).value = -1920
                        (args[5] as IntByReference).value = 1440
                        pointerAvailable
                    }

                    "XUngrabPointer", "XUngrabKeyboard" -> {
                        assertEquals(X11.CurrentTime.toLong(), (args[1] as NativeLong).toLong())
                        operations += if (method.name == "XUngrabPointer") "pointer" else "keyboard"
                        1
                    }

                    "XSendEvent" -> {
                        assertEquals(root, args[1])
                        assertEquals(0, args[2])
                        assertEquals(
                            (X11.SubstructureRedirectMask or X11.SubstructureNotifyMask).toLong(),
                            (args[3] as NativeLong).toLong(),
                        )
                        sentEvent = args[4] as X11.XEvent
                        operations += "send"
                        sendResult
                    }

                    "XFlush" -> {
                        operations += "flush"
                        1
                    }

                    else -> {
                        error("Unexpected X11 call: ${method.name}")
                    }
                }
            } as WindowMoveX11
    }
}
