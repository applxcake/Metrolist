/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.content.Context
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

object GoogleSansManager {
    private const val FONT_DIRECTORY = "fonts/google_sans"
    private const val REGULAR_FILENAME = "GoogleSans-Regular.ttf"
    private const val BOLD_FILENAME = "GoogleSans-Bold.ttf"
    private const val WEIGHT_REGULAR = 400
    private const val WEIGHT_BOLD = 700

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun isDownloaded(context: Context): Boolean {
        val dir = fontDirectory(context)
        return File(dir, REGULAR_FILENAME).isFile && File(dir, BOLD_FILENAME).isFile
    }

    suspend fun downloadFonts(context: Context): Result<Unit> =
        withContext(Dispatchers.IO) {
            val dir = fontDirectory(context)
            dir.mkdirs()

            runCatching {
                val regularUrl = resolveFontDownloadUrl(WEIGHT_REGULAR)
                val boldUrl = resolveFontDownloadUrl(WEIGHT_BOLD)

                downloadToFile(regularUrl, File(dir, REGULAR_FILENAME))
                downloadToFile(boldUrl, File(dir, BOLD_FILENAME))
            }.onFailure {
                dir.deleteRecursively()
            }
        }

    fun loadFontFamily(context: Context): FontFamily {
        val dir = fontDirectory(context)
        val regularFile = File(dir, REGULAR_FILENAME)
        val boldFile = File(dir, BOLD_FILENAME)

        if (!regularFile.isFile || !boldFile.isFile) return FontFamily.Default

        return runCatching {
            FontFamily(
                Font(regularFile, FontWeight.Normal, FontStyle.Normal),
                Font(boldFile, FontWeight.Bold, FontStyle.Normal),
            )
        }.getOrDefault(FontFamily.Default)
    }

    fun deleteDownloadedFonts(context: Context) {
        fontDirectory(context).deleteRecursively()
    }

    private fun fontDirectory(context: Context) = File(context.filesDir, FONT_DIRECTORY)

    private fun resolveFontDownloadUrl(weight: Int): String {
        val cssUrl = "https://fonts.googleapis.com/css2?family=Google+Sans:wght@$weight"
        val request = Request.Builder().url(cssUrl).build()
        val response = httpClient.newCall(request).execute()

        response.use { res ->
            require(res.isSuccessful) { "Google Fonts API returned ${res.code} for weight $weight" }
            val css = res.body.string()

            val url = css.lines()
                .firstOrNull { it.contains("url(") }
                ?.substringAfter("url(")
                ?.substringBefore(")")
                ?.trim()
                ?.trim('\'', '"')
                ?: error("Could not resolve Google Sans download URL for weight $weight")

            return url
        }
    }

    private fun downloadToFile(
        url: String,
        destination: File,
    ) {
        val request = Request.Builder().url(url).build()
        val response = httpClient.newCall(request).execute()

        response.use { res ->
            require(res.isSuccessful) { "Font download returned ${res.code} from $url" }
            destination.outputStream().use { output ->
                res.body.byteStream().use { input ->
                    input.copyTo(output)
                }
            }
        }
    }
}
