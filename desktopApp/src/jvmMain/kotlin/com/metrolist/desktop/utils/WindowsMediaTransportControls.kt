/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.AppState
import java.awt.Frame
import java.awt.Window
import javax.swing.SwingUtilities


object WindowsMediaTransportControls {
    private var window: Window? = null
    private var isInitialized = false
    private val isWindows = System.getProperty("os.name").contains("Windows", ignoreCase = true)

    
    fun initialize(mainWindow: Window) {
        if (!isWindows) {
            println("Windows Media Transport Controls not supported on this platform")
            return
        }

        try {
            window = mainWindow

            
            System.setProperty("java.awt.appname", "Metrolist")

            
            try {
                setAppUserModelIdViaNative()
            } catch (e: Exception) {
                println("Could not set native App User Model ID: ${e.message}")
                
            }

            isInitialized = true
            println("Windows Media Transport Controls initialized successfully")

            
            updateMediaState()
        } catch (e: Exception) {
            e.printStackTrace()
            println("Failed to initialize Windows Media Transport Controls: ${e.message}")
        }
    }

    
    private fun setAppUserModelIdViaNative() {
        
        
        val appId = "com.metrolist.desktop"
        System.setProperty("windows.appusermodel.id", appId)
        println("Set App User Model ID (via system property): $appId")
    }

    
    fun updateMediaState() {
        if (!isWindows || !isInitialized) return

        SwingUtilities.invokeLater {
            try {
                updateWindowTitle()
            } catch (e: Exception) {
                println("Error updating media state: ${e.message}")
            }
        }
    }

    
    private fun updateWindowTitle() {
        window?.let { win ->
            if (win is Frame) {
                val currentTrack = AppState.currentTrack
                val isPlaying = AppState.isPlaying

                val title = when {
                    currentTrack != null && isPlaying -> {
                        val artist = currentTrack.artists.joinToString { it.name }
                        "${currentTrack.title} - $artist - Metrolist"
                    }

                    currentTrack != null -> {
                        val artist = currentTrack.artists.joinToString { it.name }
                        "⏸ ${currentTrack.title} - $artist - Metrolist"
                    }

                    else -> "Metrolist"
                }

                win.title = title

                
                if (currentTrack != null) {
                    System.setProperty("media.title", currentTrack.title)
                    System.setProperty("media.artist", currentTrack.artists.joinToString { it.name })
                    System.setProperty("media.album", currentTrack.album?.name ?: "")
                    System.setProperty("media.status", if (isPlaying) "Playing" else "Paused")
                } else {
                    System.clearProperty("media.title")
                    System.clearProperty("media.artist")
                    System.clearProperty("media.album")
                    System.clearProperty("media.status")
                }
            }
        }
    }

    
    fun cleanup() {
        try {
            
            System.clearProperty("media.title")
            System.clearProperty("media.artist")
            System.clearProperty("media.album")
            System.clearProperty("media.status")

            
            SwingUtilities.invokeLater {
                window?.let { win ->
                    if (win is Frame) {
                        win.title = "Metrolist"
                    }
                }
            }

            isInitialized = false
            window = null
            println("Windows Media Transport Controls cleaned up")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}