package com.metrolist.desktop.utils

import com.metrolist.desktop.state.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.awt.Color
import java.awt.Font
import java.awt.Image
import java.awt.Point
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.Window
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import dorkbox.systemTray.SystemTray
import dorkbox.systemTray.MenuItem
import dorkbox.systemTray.Separator
import kotlin.math.roundToInt

private val logger = LoggerFactory.getLogger(TrayManager.javaClass)

private const val ICON_SIZE = 64
private val ACCENT_COLOR = Color(0x6200EA)
private val PLAY_INDICATOR_COLOR = Color(0x4CAF50)
private const val INDICATOR_SCALE = 0.3f

/**
 * Modern system tray manager for Metrolist Desktop
 * Uses the actual app icon with subtle state indicators
 */
object TrayManager {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var systemTray: SystemTray? = null
    private var window: Window? = null
    private var isMenuInitialized = false

    private var cachedAppIcon: Image? = null
    private var cachedPlayingIcon: Image? = null
    private var cachedPausedIcon: Image? = null
    private var cachedDarkTheme: Boolean? = null

    private var trackInfoItem: MenuItem? = null
    private var playPauseItem: MenuItem? = null
    private var prevTrackId: String? = null
    private var prevIsPlaying: Boolean? = null

    private val isDarkTheme: Boolean
        get() = cachedDarkTheme ?: false

    /**
     * Initialize the system tray
     */
    fun initialize(mainWindow: Window) {
        try {
            window = mainWindow

            val projectRoot = System.getProperty("user.dir")
            val libsDir = java.io.File(projectRoot, "libs").absolutePath
            System.setProperty("jna.library.path", libsDir)
            logger.debug("JNA library path set to: $libsDir")

            detectSystemTheme()
            loadAppIcon()

            val iconFile = saveIconToTempFile()

            logger.debug("Calling SystemTray.get()")
            systemTray = if (iconFile != null) {
                SystemTray.get(iconFile.absolutePath)
            } else {
                SystemTray.get()
            }
            
            if (systemTray == null) {
                logger.warn("Failed to get SystemTray instance - returned null. Trying Gtk fallback...")
                SystemTray.FORCE_TRAY_TYPE = SystemTray.TrayType.Gtk
                systemTray = SystemTray.get()
            }

            if (systemTray == null) {
                logger.warn("Failed to get SystemTray instance - returned null. Trying Swing fallback...")
                SystemTray.FORCE_TRAY_TYPE = SystemTray.TrayType.Swing
                systemTray = SystemTray.get()
            }
            
            if (systemTray == null) {
                logger.error("SystemTray still null after all fallbacks")
                return
            }

            logger.debug("Setting initial tooltip and state")
            systemTray?.setTooltip("Metrolist")

            createTrayIcon()

            logger.info("Dorkbox initialized successfully")
        } catch (e: Exception) {
            logger.error("Failed to initialize system tray: ${e.message}", e)
        }
    }

    /**
     * Save the cached app icon to a temporary file for dorkbox
     */
    private fun saveIconToTempFile(): java.io.File? {
        return try {
            val icon = cachedAppIcon ?: return null
            val tempFile = java.io.File.createTempFile("metrolist_tray", ".png")
            tempFile.deleteOnExit()
            val bufferedIcon = if (icon is BufferedImage) icon else {
                val b = BufferedImage(icon.getWidth(null), icon.getHeight(null), BufferedImage.TYPE_INT_ARGB)
                val g = b.createGraphics()
                g.drawImage(icon, 0, 0, null)
                g.dispose()
                b
            }
            ImageIO.write(bufferedIcon, "png", tempFile)
            logger.debug("Saved tray icon to temp file: ${tempFile.absolutePath}")
            tempFile
        } catch (e: Exception) {
            logger.warn("Failed to save icon to temp file: ${e.message}")
            null
        }
    }

    /**
     * Detect system dark/light theme
     */
    private fun detectSystemTheme(): Boolean {
        if (cachedDarkTheme != null) return cachedDarkTheme!!

        cachedDarkTheme = try {
            val osName = System.getProperty("os.name").lowercase()
            when {
                osName.contains("windows") -> {
                    val process = Runtime.getRuntime()
                        .exec("reg query HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize /v AppsUseLightTheme")
                    process.inputStream.bufferedReader().use { reader ->
                        val result = reader.readText()
                        process.waitFor()
                        result.contains("0x0")
                    }
                }
                osName.contains("mac") -> {
                    val process = Runtime.getRuntime()
                        .exec("defaults read -g AppleInterfaceStyle")
                    process.inputStream.bufferedReader().use { reader ->
                        val result = reader.readText()
                        process.waitFor()
                        result.trim().equals("Dark", ignoreCase = true)
                    }
                }
                osName.contains("linux") -> {
                    val process = Runtime.getRuntime()
                        .exec("gsettings get org.gnome.desktop.interface color-scheme")
                    process.inputStream.bufferedReader().use { reader ->
                        val result = reader.readText()
                        process.waitFor()
                        result.contains("dark", ignoreCase = true)
                    }
                }
                else -> false
            }
        } catch (e: RuntimeException) {
            logger.warn("Failed to detect system theme", e)
            false
        }
    }

    /**
     * Load the app icon from resources
     */
    fun loadAppIcon() {
        try {
            val iconResource = javaClass.getResourceAsStream("/logo.png")
            if (iconResource != null) {
                cachedAppIcon = iconResource.use { ImageIO.read(it) }
                logger.debug("Loaded app icon successfully")
            } else {
                logger.debug("Could not find logo.png in resources, using fallback")
                cachedAppIcon = createFallbackIcon()
            }
        } catch (e: Exception) {
            logger.warn("Failed to load app icon: ${e.message}")
            cachedAppIcon = createFallbackIcon()
        }
    }

    /**
     * Create fallback icon if logo.png is not available
     */
    private fun createFallbackIcon(): BufferedImage {
        val image = BufferedImage(ICON_SIZE, ICON_SIZE, BufferedImage.TYPE_INT_ARGB)
        val g2d = image.createGraphics()

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)

        g2d.color = ACCENT_COLOR
        g2d.fillOval(4, 4, ICON_SIZE - 8, ICON_SIZE - 8)

        g2d.color = Color.WHITE
        g2d.font = Font(Font.SANS_SERIF, Font.BOLD, 36)
        val fm = g2d.fontMetrics
        val textWidth = fm.stringWidth("M")
        val textHeight = fm.height
        g2d.drawString("M", (ICON_SIZE - textWidth) / 2, (ICON_SIZE + textHeight / 3) / 2)

        g2d.dispose()
        return image
    }

    /**
     * Create or update tray icon with state indicator
     */
    private fun createTrayIcon(forceRefresh: Boolean = false) {
        val currentIsPlaying = AppState.isPlaying

        val needsIconRefresh = forceRefresh ||
            cachedPlayingIcon == null ||
            cachedPausedIcon == null ||
            currentIsPlaying != prevIsPlaying

        if (needsIconRefresh) {
            cachedPlayingIcon = createStateIcon(ICON_SIZE, isPlaying = true)
            cachedPausedIcon = createStateIcon(ICON_SIZE, isPlaying = false)
            prevIsPlaying = currentIsPlaying
        }

        val icon = if (currentIsPlaying) cachedPlayingIcon else cachedPausedIcon

        systemTray?.let { tray ->
            tray.setImage(icon)
            updateTooltip()

            if (!isMenuInitialized) {
                tray.setTooltip("Metrolist")
                buildNativeMenu(tray)
                isMenuInitialized = true
            }
        }
    }

    private fun buildNativeMenu(tray: SystemTray) {
        val menu = tray.menu
        val currentTrack = AppState.currentTrack

        val trackText = if (currentTrack != null) {
            "${currentTrack.title} - ${currentTrack.artists.joinToString { it.name }}"
        } else {
            "No track playing"
        }
        trackInfoItem = MenuItem(trackText)
        trackInfoItem?.setEnabled(false)
        menu.add(trackInfoItem)
        menu.add(Separator())
        prevTrackId = currentTrack?.id

        val playPauseText = if (AppState.isPlaying) "Pause" else "Play"
        playPauseItem = MenuItem(playPauseText) {
            SwingUtilities.invokeLater { AppState.togglePlay() }
        }
        menu.add(playPauseItem)
        prevIsPlaying = AppState.isPlaying
        menu.add(MenuItem("Next Track") {
            SwingUtilities.invokeLater { AppState.skipNext() }
        })
        menu.add(MenuItem("Previous Track") {
            SwingUtilities.invokeLater { AppState.skipPrevious() }
        })

        menu.add(Separator())

        menu.add(MenuItem("Show/Hide Window") {
            SwingUtilities.invokeLater { toggleWindowVisibility() }
        })
        menu.add(MenuItem("Show Miniplayer") {
            SwingUtilities.invokeLater { AppState.showMiniplayer = true }
        })

        menu.add(Separator())

        menu.add(MenuItem("Settings") {
            SwingUtilities.invokeLater {
                AppState.showSettings = true
                window?.let { win ->
                    if (!win.isVisible) {
                        win.isVisible = true
                        win.toFront()
                    }
                }
            }
        })

        menu.add(Separator())

        menu.add(MenuItem("Quit Metrolist") {
            SwingUtilities.invokeLater { quitApplication() }
        })
    }

    private fun refreshMenu() {
        try {
            val currentIsPlaying = AppState.isPlaying
            val currentTrack = AppState.currentTrack

            if (currentIsPlaying != prevIsPlaying) {
                val newText = if (currentIsPlaying) "Pause" else "Play"
                try {
                    playPauseItem?.setText(newText)
                } catch (e: Exception) {
                    logger.warn("Failed to update play/pause text: ${e.message}")
                }
                prevIsPlaying = currentIsPlaying
            }

            val trackChanged = currentTrack?.id != prevTrackId
            if (trackChanged) {
                val newText = if (currentTrack != null) {
                    "${currentTrack.title} - ${currentTrack.artists.joinToString { it.name }}"
                } else {
                    "No track playing"
                }
                try {
                    trackInfoItem?.setText(newText)
                } catch (e: Exception) {
                    logger.warn("Failed to update track info: ${e.message}")
                }
                prevTrackId = currentTrack?.id
            }
        } catch (e: Exception) {
            logger.warn("Error refreshing menu: ${e.message}")
        }
    }

    /**
     * Create state icon with subtle indicators on the app icon
     */
    private fun createStateIcon(size: Int, isPlaying: Boolean): BufferedImage {
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g2d = image.createGraphics()

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)

        if (cachedAppIcon != null) {
            g2d.drawImage(cachedAppIcon, 0, 0, size, size, null)
        }

        val indicatorSize = (size * INDICATOR_SCALE).roundToInt()
        val indicatorX = size - indicatorSize
        val indicatorY = size - indicatorSize

        if (isPlaying) {
            g2d.color = Color.BLACK
            g2d.fillOval(indicatorX - 1, indicatorY - 1, indicatorSize + 2, indicatorSize + 2)
            g2d.color = PLAY_INDICATOR_COLOR
            g2d.fillOval(indicatorX, indicatorY, indicatorSize, indicatorSize)
        } else {
            if (AppState.currentTrack != null) {
                g2d.color = Color.BLACK
                g2d.fillOval(indicatorX - 1, indicatorY - 1, indicatorSize + 2, indicatorSize + 2)
                g2d.color = Color.GRAY
                g2d.fillOval(indicatorX, indicatorY, indicatorSize, indicatorSize)
            }
        }

        g2d.dispose()
        return image
    }

    /**
     * Update tray icon when playback state changes
     */
    fun updateTrayIcon() {
        SwingUtilities.invokeLater {
            createTrayIcon(forceRefresh = true)
            refreshMenu()
        }
    }

    /**
     * Update tooltip with current track info
     */
    private fun updateTooltip() {
        systemTray?.let { tray ->
            val tooltip = if (AppState.currentTrack == null) {
                "Metrolist"
            } else {
                val track = AppState.currentTrack!!
                val state = if (AppState.isPlaying) "Playing" else "Paused"
                "$state: ${track.title}\nby ${track.artists.joinToString { it.name }}\n\nMetrolist"
            }
            tray.setTooltip(tooltip)
        }
    }

    /**
     * Toggle main window visibility
     */
    private fun toggleWindowVisibility() {
        window?.let { win ->
            scope.launch {
                if (win.isVisible) {
                    win.isVisible = false
                } else {
                    win.isVisible = true
                    win.toFront()
                    win.requestFocus()
                }
            }
        }
    }

    /**
     * Quit application
     */
    private fun quitApplication() {
        SwingUtilities.invokeLater {
            System.exit(0)
        }
    }

    /**
     * Clean up system tray resources
     */
    fun cleanup() {
        try {
            systemTray?.shutdown()
            systemTray = null
            cachedAppIcon = null
            cachedPlayingIcon = null
            cachedPausedIcon = null
            logger.info("System tray cleaned up")
        } catch (e: Exception) {
            logger.warn("Error cleaning up system tray: ${e.message}")
        }
    }
}