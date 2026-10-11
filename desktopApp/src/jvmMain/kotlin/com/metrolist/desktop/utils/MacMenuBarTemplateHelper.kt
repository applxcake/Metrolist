/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.auth.AuthState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.user
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.OsUtil
import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.URI
import javax.imageio.ImageIO
import kotlin.time.Duration.Companion.milliseconds

/**
 * Enhances macOS Application Menu Bar items with native macOS SF Symbols,
 * real user profile avatars, and template image rendering for dynamic theme support.
 * Also hooks into NSMenuDelegate (menuWillOpen:) to dynamically re-apply icons
 * whenever menus are opened, preventing Compose recomposition from clearing them.
 */
object MacMenuBarTemplateHelper {
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private var syncJob: Job? = null

    // Cache of avatar PNG bytes to avoid re-fetching
    private var cachedAvatarUrl: String? = null
    private var cachedAvatarBytes: ByteArray? = null

    @Volatile
    private var cachedUserLabel: String? = null

    interface DispatchCallback : Callback {
        fun callback(context: Pointer?)
    }

    interface MenuWillOpenCallback : Callback {
        fun callback(
            self: Pointer?,
            _cmd: Pointer?,
            menu: Pointer?,
        )
    }

    @Suppress("FunctionName")
    interface LibDispatch : Library {
        fun dispatch_async_f(
            queue: Pointer?,
            context: Pointer?,
            work: DispatchCallback,
        )
    }

    @Suppress("FunctionName")
    interface LibObjC : Library {
        fun objc_getClass(className: String): Pointer?

        fun sel_registerName(selectorName: String): Pointer?

        fun objc_allocateClassPair(
            superclass: Pointer?,
            name: String,
            extraBytes: Int,
        ): Pointer?

        fun class_addMethod(
            cls: Pointer?,
            name: Pointer?,
            imp: Callback,
            types: String,
        ): Boolean

        fun objc_registerClassPair(cls: Pointer?)
    }

    private val libObjC: LibObjC? by lazy {
        if (!OsUtil.isMac) {
            null
        } else {
            runCatching { Native.load("objc", LibObjC::class.java) }.getOrNull()
        }
    }

    private val msgSendFunc by lazy {
        if (!OsUtil.isMac) {
            null
        } else {
            runCatching {
                NativeLibrary.getInstance("objc").getFunction("objc_msgSend")
            }.getOrNull()
        }
    }

    private fun invokeMsgSendLong(
        receiver: Pointer?,
        selector: Pointer?,
    ): Long {
        if (receiver == null || selector == null) return 0L
        return runCatching { msgSendFunc?.invokeLong(arrayOf(receiver, selector)) ?: 0L }.getOrDefault(0L)
    }

    private fun invokeMsgSendPointer(
        receiver: Pointer?,
        selector: Pointer?,
        vararg args: Any?,
    ): Pointer? {
        if (receiver == null || selector == null) return null
        val fullArgs = arrayOf(receiver, selector, *args)
        return runCatching { msgSendFunc?.invokePointer(fullArgs) }.getOrNull()
    }

    private val libDispatch: LibDispatch? by lazy {
        if (!OsUtil.isMac) {
            null
        } else {
            runCatching { Native.load("System", LibDispatch::class.java) }.getOrNull()
        }
    }

    private val mainQueue: Pointer? by lazy {
        if (!OsUtil.isMac) {
            null
        } else {
            runCatching {
                NativeLibrary.getInstance("System").getGlobalVariableAddress("_dispatch_main_q")
            }.getOrNull()
        }
    }

    // Keep references so JNA doesn't GC callback pointers
    private var activeCallback: DispatchCallback? = null
    private var menuDelegateInstance: Pointer? = null
    private var menuWillOpenCallbackHolder: MenuWillOpenCallback? = null

    // Comprehensive mapping of menu item titles to native macOS SF Symbols (Apple Music style)
    private val sfSymbolMap =
        mapOf(
            // Controls
            "Play" to "play.fill",
            "Pause" to "pause.fill",
            "Stop" to "stop.fill",
            "Next" to "forward.end.fill",
            "Previous" to "backward.end.fill",
            "Go to Current Song" to "music.note",
            "Set Volume to Maximum" to "speaker.wave.3.fill",
            "Set Volume to Minimum" to "speaker.wave.1.fill",
            "Increase Volume" to "speaker.wave.3",
            "Decrease Volume" to "speaker.wave.1",
            "Mute" to "speaker.slash.fill",
            "Unmute" to "speaker.wave.2.fill",
            "Shuffle" to "shuffle",
            "Repeat" to "repeat",
            "Back" to "chevron.left",
            "Forward" to "chevron.right",
            // Song
            "New Playlist" to "music.badge.plus",
            "Create playlist" to "music.badge.plus",
            "Add to Playlist" to "plus.circle",
            "Share" to "square.and.arrow.up",
            "Copy Link" to "link",
            "Play Next" to "text.line.first.and.arrowtriangle.forward",
            "Add to Queue" to "text.badge.plus",
            "Create Station" to "dot.radiowaves.left.and.right",
            "Show Artist in Library" to "person",
            "Show Album in Library" to "opticaldisc",
            "Show in YouTube Music" to "music.note",
            "Add to Liked Songs" to "heart",
            "Remove from Liked Songs" to "heart.fill",
            "Download" to "arrow.down.circle",
            "Remove Download" to "checkmark.circle.fill",
            // View
            "Show Lyrics" to "quote.bubble",
            "Hide Lyrics" to "quote.bubble.fill",
            "Show Playing Next" to "list.bullet",
            "Hide Playing Next" to "list.bullet",
            "Fullscreen Player" to "arrow.up.left.and.arrow.down.right",
            "Home" to "house",
            "Library" to "books.vertical",
            "History" to "clock",
            "Stats" to "chart.bar",
            "Enter Full Screen" to "arrow.up.left.and.arrow.down.right",
            "Exit Full Screen" to "arrow.down.right.and.arrow.up.left",
            // File & Edit & Window & Account & Help
            "Search" to "magnifyingglass",
            "Reload" to "arrow.clockwise",
            "Settings" to "gearshape",
            "Settings…" to "gearshape",
            "Close Window" to "xmark",
            "Undo" to "arrow.uturn.backward",
            "Redo" to "arrow.uturn.forward",
            "Cut" to "scissors",
            "Copy" to "doc.on.doc",
            "Paste" to "doc.on.clipboard",
            "Select All" to "selection.pin.in.out",
            "Minimize" to "minus",
            "Zoom" to "arrow.up.left.and.arrow.down.right",
            "MiniPlayer" to "pip",
            "Switch Account…" to "arrow.triangle.2.circlepath",
            "Switch Account" to "arrow.triangle.2.circlepath",
            "Sign Out" to "rectangle.portrait.and.arrow.right",
            "Sign In…" to "person.crop.circle.badge.plus",
            "Sign In" to "person.crop.circle.badge.plus",
            "Keyboard Shortcuts" to "command",
            "Application Logs" to "doc.text",
            "Report an Issue…" to "ladybug",
            "Report an Issue" to "ladybug",
            "About Metrolist" to "info.circle",
        )

    fun applyNativeIconsAndTemplates() {
        if (!OsUtil.isMac) return
        syncJob?.cancel()
        syncJob =
            scope.launch {
                // Fetch avatar image if user is signed in
                val avatarUrl = AuthState.profilePicUrl ?: Settings.shared.accountThumbnail.takeIf { it.isNotBlank() }
                if (!avatarUrl.isNullOrBlank()) {
                    if (cachedAvatarUrl != avatarUrl || cachedAvatarBytes == null) {
                        try {
                            val img = ImageIO.read(URI(avatarUrl).toURL())
                            if (img != null) {
                                val size = 36
                                val rounded = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
                                val g = rounded.createGraphics()
                                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                                g.clip = Ellipse2D.Float(0f, 0f, size.toFloat(), size.toFloat())
                                g.drawImage(img, 0, 0, size, size, null)
                                g.dispose()

                                val baos = ByteArrayOutputStream()
                                ImageIO.write(rounded, "PNG", baos)
                                cachedAvatarBytes = baos.toByteArray()
                                cachedAvatarUrl = avatarUrl
                            }
                        } catch (_: Throwable) {
                        }
                    }
                } else {
                    cachedAvatarBytes = null
                    cachedAvatarUrl = null
                }

                // Yield briefly for AWT / Compose to populate NSApp mainMenu
                delay(50.milliseconds)
                val dispatch = libDispatch
                val queue = mainQueue
                if (dispatch != null && queue != null) {
                    val cb =
                        object : DispatchCallback {
                            override fun callback(context: Pointer?) {
                                executeApply(cachedAvatarBytes)
                            }
                        }
                    activeCallback = cb
                    dispatch.dispatch_async_f(queue, null, cb)
                }
            }
    }

    private fun getOrCreateMenuDelegate(): Pointer? {
        if (menuDelegateInstance != null) return menuDelegateInstance
        val objc = libObjC ?: return null
        val nsObjectClass = objc.objc_getClass("NSObject") ?: return null

        val className = "MetrolistMenuDelegate"
        var cls = objc.objc_getClass(className)
        if (cls == null) {
            cls = objc.objc_allocateClassPair(nsObjectClass, className, 0)
            if (cls != null) {
                val menuWillOpenSel = objc.sel_registerName("menuWillOpen:")
                val cb =
                    object : MenuWillOpenCallback {
                        override fun callback(
                            self: Pointer?,
                            _cmd: Pointer?,
                            menu: Pointer?,
                        ) {
                            if (menu != null) {
                                executeApplySingleMenu(menu, cachedAvatarBytes)
                            }
                        }
                    }
                menuWillOpenCallbackHolder = cb
                objc.class_addMethod(cls, menuWillOpenSel, cb, "v@:@")
                objc.objc_registerClassPair(cls)
            }
        }

        if (cls != null) {
            val allocSel = objc.sel_registerName("alloc")
            val initSel = objc.sel_registerName("init")
            val uninit = invokeMsgSendPointer(cls, allocSel)
            menuDelegateInstance = invokeMsgSendPointer(uninit, initSel)
        }
        return menuDelegateInstance
    }

    private fun executeApply(avatarBytes: ByteArray?) {
        val objc = libObjC ?: return

        try {
            val nsAppClass = objc.objc_getClass("NSApplication") ?: return
            val sharedAppSel = objc.sel_registerName("sharedApplication") ?: return
            val app = invokeMsgSendPointer(nsAppClass, sharedAppSel) ?: return

            val mainMenuSel = objc.sel_registerName("mainMenu") ?: return
            val mainMenu = invokeMsgSendPointer(app, mainMenuSel) ?: return

            val delegate = getOrCreateMenuDelegate()
            val setDelegateSel = objc.sel_registerName("setDelegate:")

            fun processTree(menu: Pointer?) {
                if (menu == null) return
                if (delegate != null && setDelegateSel != null) {
                    invokeMsgSendPointer(menu, setDelegateSel, delegate)
                }
                executeApplySingleMenu(menu, avatarBytes)

                val itemArraySel = objc.sel_registerName("itemArray") ?: return
                val countSel = objc.sel_registerName("count") ?: return
                val objectAtIndexSel = objc.sel_registerName("objectAtIndex:") ?: return
                val submenuSel = objc.sel_registerName("submenu") ?: return

                val items = invokeMsgSendPointer(menu, itemArraySel) ?: return
                val count = invokeMsgSendLong(items, countSel)
                for (i in 0 until count) {
                    val item = invokeMsgSendPointer(items, objectAtIndexSel, i) ?: continue
                    val sub = invokeMsgSendPointer(item, submenuSel)
                    if (sub != null) {
                        processTree(sub)
                    }
                }
            }

            processTree(mainMenu)
        } catch (e: Throwable) {
            AppLogger.warning("MacMenuBar", "Failed to apply native symbols/templates: ${e.message}")
        }
    }

    private fun executeApplySingleMenu(
        menu: Pointer?,
        avatarBytes: ByteArray?,
    ) {
        val objc = libObjC ?: return
        if (menu == null) return

        try {
            val itemArraySel = objc.sel_registerName("itemArray") ?: return
            val countSel = objc.sel_registerName("count") ?: return
            val objectAtIndexSel = objc.sel_registerName("objectAtIndex:") ?: return
            val titleSel = objc.sel_registerName("title") ?: return
            val utf8StringSel = objc.sel_registerName("UTF8String") ?: return
            val imageSel = objc.sel_registerName("image") ?: return
            val setImageSel = objc.sel_registerName("setImage:") ?: return
            val setTemplateSel = objc.sel_registerName("setTemplate:") ?: return

            val nsStringClass = objc.objc_getClass("NSString") ?: return
            val stringWithUTF8Sel = objc.sel_registerName("stringWithUTF8String:") ?: return

            val nsImageClass = objc.objc_getClass("NSImage") ?: return
            val symbolSel = objc.sel_registerName("imageWithSystemSymbolName:accessibilityDescription:")

            val nsDataClass = objc.objc_getClass("NSData")
            val dataWithBytesSel = objc.sel_registerName("dataWithBytes:length:")
            val allocSel = objc.sel_registerName("alloc")
            val initWithDataSel = objc.sel_registerName("initWithData:")

            fun toNSString(str: String): Pointer? {
                val bytes = str.toByteArray(Charsets.UTF_8)
                val mem = Memory(bytes.size.toLong() + 1)
                mem.write(0, bytes, 0, bytes.size)
                mem.setByte(bytes.size.toLong(), 0.toByte())
                return invokeMsgSendPointer(nsStringClass, stringWithUTF8Sel, mem)
            }

            fun getSystemSymbol(name: String): Pointer? {
                if (symbolSel == null) return null
                val nameNsStr = toNSString(name) ?: return null
                return invokeMsgSendPointer(nsImageClass, symbolSel, nameNsStr, null)
            }

            fun createAvatarImage(): Pointer? {
                if (avatarBytes == null || avatarBytes.isEmpty()) return null
                if (nsDataClass == null || dataWithBytesSel == null || allocSel == null || initWithDataSel == null) return null
                val mem = Memory(avatarBytes.size.toLong())
                mem.write(0, avatarBytes, 0, avatarBytes.size)
                val nsData = invokeMsgSendPointer(nsDataClass, dataWithBytesSel, mem, avatarBytes.size.toLong()) ?: return null
                val uninitImg = invokeMsgSendPointer(nsImageClass, allocSel) ?: return null
                return invokeMsgSendPointer(uninitImg, initWithDataSel, nsData)
            }

            val userAvatarNsImage = createAvatarImage()

            val items = invokeMsgSendPointer(menu, itemArraySel) ?: return
            val count = invokeMsgSendLong(items, countSel)

            for (i in 0 until count) {
                val item = invokeMsgSendPointer(items, objectAtIndexSel, i) ?: continue

                val titleNsStr = invokeMsgSendPointer(item, titleSel)
                val utf8Ptr =
                    if (titleNsStr != null) {
                        invokeMsgSendPointer(titleNsStr, utf8StringSel)
                    } else {
                        null
                    }
                val rawTitle = utf8Ptr?.getString(0, "UTF-8")

                var appliedSfSymbol = false
                if (!rawTitle.isNullOrBlank()) {
                    val cleanedTitle = rawTitle.replace("…", "").replace("...", "").trim()
                    val currentAccount = Settings.shared.accountName
                    val isUserAccountItem =
                        (currentAccount.isNotBlank() && rawTitle == currentAccount) ||
                            rawTitle == (cachedUserLabel ?: runBlocking { getString(Res.string.user) }.also { cachedUserLabel = it })

                    if (isUserAccountItem && userAvatarNsImage != null) {
                        invokeMsgSendPointer(userAvatarNsImage, setTemplateSel, false)
                        invokeMsgSendPointer(item, setImageSel, userAvatarNsImage)
                        appliedSfSymbol = true
                    } else {
                        val matchedSymbol =
                            sfSymbolMap.entries
                                .firstOrNull { entry ->
                                    val key = entry.key
                                    key.equals(rawTitle, ignoreCase = true) ||
                                        key.equals(cleanedTitle, ignoreCase = true)
                                }?.value
                        val symbolName =
                            sfSymbolMap[rawTitle]
                                ?: sfSymbolMap[cleanedTitle]
                                ?: matchedSymbol
                                ?: if (isUserAccountItem) "person.crop.circle" else null

                        if (symbolName != null) {
                            val symbolImg = getSystemSymbol(symbolName)
                            if (symbolImg != null) {
                                invokeMsgSendPointer(symbolImg, setTemplateSel, true)
                                invokeMsgSendPointer(item, setImageSel, symbolImg)
                                appliedSfSymbol = true
                            }
                        }
                    }
                }

                if (!appliedSfSymbol) {
                    val currentImg = invokeMsgSendPointer(item, imageSel)
                    if (currentImg != null) {
                        invokeMsgSendPointer(currentImg, setTemplateSel, true)
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }
}
