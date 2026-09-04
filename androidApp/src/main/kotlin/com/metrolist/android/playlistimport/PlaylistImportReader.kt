package com.metrolist.android.playlistimport

import android.content.Context
import android.net.Uri
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.UniversalPlaylistParser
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
                        check(result.length + read <= PlaylistImportManager.MAX_CSV_CHARACTERS) { "File is too large" }
                        result.append(buffer, 0, read)
                    }
                    result.toString()
                } ?: error("Could not open file")
            UniversalPlaylistParser.parse(text).ifEmpty {
                PlaylistImportManager.parseCsv(text)
            }
        }
    }
