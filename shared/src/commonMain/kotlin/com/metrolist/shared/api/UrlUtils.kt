package com.metrolist.shared.api

/**
 * Sanitize a URL for safe logging — strips query parameters and truncates
 * path-based tokens so URLs cannot be reconstructed from logs.
 */
fun sanitizeUrl(url: String): String {
    return try {
        val uri = java.net.URI(url)
        val host = uri.host ?: return "<url>"
        val path =
            uri.path?.let {
                val segments = it.split("/").filter { s -> s.isNotEmpty() }
                if (segments.size > 2) {
                    "/${segments[0]}/${segments[1]}/***"
                } else {
                    it
                }
            } ?: ""
        "${uri.scheme}://$host$path"
    } catch (_: Exception) {
        "<url>"
    }
}
