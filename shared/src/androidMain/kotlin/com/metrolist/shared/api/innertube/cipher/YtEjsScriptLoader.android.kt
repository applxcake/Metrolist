package com.metrolist.shared.api.innertube.cipher

import com.metrolist.shared.youtube.playback.AndroidContextProvider
import kotlin.text.Charsets

internal actual fun readYtEjsSolverScript(fileName: String): String {
    val path = "yt_ejs/$fileName"
    val stream =
        AndroidContextProvider.applicationContext.classLoader?.getResourceAsStream(path)
            ?: YtEjsScriptLoader::class.java.getResourceAsStream("/$path")
            ?: YtEjsScriptLoader::class.java.getResourceAsStream(path)
    requireNotNull(stream) { "Missing classpath resource: $path" }
    return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
}

private object YtEjsScriptLoader
