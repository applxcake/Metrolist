package com.metrolist.android.playlistimport

import android.content.Context
import android.net.Uri
import com.metrolist.shared.playlistimport.PlaylistImportManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun PlaylistImportManager.readCsv(
    context: Context,
    uri: Uri,
): Result<List<PlaylistImportManager.CsvTrack>> =
    withContext(Dispatchers.IO) {
        runCatching {
            val text =
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    val result = StringBuilder()
                    val buffer = CharArray(8_192)
                    while (true) {
                        val read = reader.read(buffer)
                        if (read < 0) break
                        check(result.length + read <= MAX_CSV_CHARACTERS) { "CSV file is too large" }
                        result.append(buffer, 0, read)
                    }
                    result.toString()
                } ?: error("Could not open CSV file")
            PlaylistImportManager.parseCsv(text)
        }
    }

private const val MAX_CSV_CHARACTERS = 2 * 1024 * 1024
