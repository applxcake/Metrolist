package com.metrolist.desktop.utils

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun saveLyricsImage(
    image: ImageBitmap,
    title: String,
    replaceMessage: String,
    filename: String,
): Boolean {
    val destination =
        suspendCancellableCoroutine<File?> { continuation ->
            SwingUtilities.invokeLater {
                if (!continuation.isActive) return@invokeLater
                try {
                    val chooser =
                        JFileChooser().apply {
                            dialogTitle = title
                            selectedFile = File(filename)
                            fileFilter = FileNameExtensionFilter(title, "png")
                            isAcceptAllFileFilterUsed = false
                        }
                    val file =
                        if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                            chooser.selectedFile.let {
                                if (it.extension.equals(
                                        "png",
                                        ignoreCase = true,
                                    )
                                ) {
                                    it
                                } else {
                                    File(it.parentFile, "${it.name}.png")
                                }
                            }
                        } else {
                            null
                        }
                    val confirmed =
                        file != null && (
                            !file.exists() || JOptionPane.showConfirmDialog(
                                null,
                                replaceMessage,
                                title,
                                JOptionPane.YES_NO_OPTION,
                            ) == JOptionPane.YES_OPTION
                        )
                    continuation.resume(file.takeIf { confirmed })
                } catch (e: Exception) {
                    continuation.resumeWithException(e)
                }
            }
        } ?: return false
    withContext(Dispatchers.IO) {
        val temporary = Files.createTempFile(destination.absoluteFile.parentFile.toPath(), ".lyrics-", ".png")
        try {
            check(ImageIO.write(image.toAwtImage(), "png", temporary.toFile()))
            Files.move(temporary, destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
    return true
}
