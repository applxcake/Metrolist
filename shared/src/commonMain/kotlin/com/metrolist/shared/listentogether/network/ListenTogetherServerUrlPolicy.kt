package com.metrolist.shared.listentogether.network

private val WEB_SOCKET_URL =
    Regex(
        pattern = "^(wss?)://(\\[[^]]+]|[^/:?#]+)(?::([0-9]{1,5}))?(?:[/?#].*)?$",
        option = RegexOption.IGNORE_CASE,
    )

fun isAllowedListenTogetherServerUrl(url: String): Boolean {
    val match = WEB_SOCKET_URL.matchEntire(url.trim()) ?: return false
    val scheme = match.groupValues[1].lowercase()
    if (match.groupValues[3].toIntOrNull()?.let { it !in 1..65535 } == true) return false
    if (scheme == "wss") return true

    val host =
        match.groupValues[2]
            .removePrefix("[")
            .removeSuffix("]")
            .lowercase()
    if (host == "localhost" || host == "::1") return true
    val octets = host.split('.').map { it.toIntOrNull() ?: return false }
    if (octets.size != 4 || octets.any { it !in 0..255 }) return false
    return octets[0] == 10 ||
        octets[0] == 127 ||
        (octets[0] == 169 && octets[1] == 254) ||
        (octets[0] == 172 && octets[1] in 16..31) ||
        (octets[0] == 192 && octets[1] == 168)
}
