package com.metrolist.shared.settings

object PinnedLibraryPlaylists {
    private fun read(): Set<String> =
        Settings.shared.pinnedLibraryPlaylistIds
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    private fun write(ids: Set<String>) {
        Settings.shared.pinnedLibraryPlaylistIds = ids.joinToString(",")
    }

    fun all(): Set<String> = read()

    fun isPinned(id: String): Boolean = id in read()

    fun pin(id: String) {
        val current = read().toMutableSet()
        current.add(id)
        write(current)
    }

    fun unpin(id: String) {
        val current = read().toMutableSet()
        current.remove(id)
        write(current)
    }

    fun toggle(id: String): Boolean {
        val current = read().toMutableSet()
        val pinned = if (id in current) {
            current.remove(id)
            false
        } else {
            current.add(id)
            true
        }
        write(current)
        return pinned
    }
}
