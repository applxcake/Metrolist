/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.auth.supportedYouTubeAuthCredential
import com.metrolist.shared.deviceconnect.DeviceCrypto
import com.metrolist.shared.deviceconnect.toBase64
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

object SongLikeState {
    private const val TAG = "SongLikeState"
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val _newLikes = MutableSharedFlow<SongItem>(extraBufferCapacity = 16)
    private val _likedSongsFlow = MutableStateFlow(loadLikedSongs())
    private val remoteSyncMutex = Mutex()
    private val remoteSyncGate = LatestCallGate()
    val newLikes = _newLikes.asSharedFlow()
    val likedSongsFlow: StateFlow<List<SongItem>> = _likedSongsFlow.asStateFlow()

    var likedSongs by mutableStateOf(_likedSongsFlow.value)
        private set

    var dislikedSongIds by mutableStateOf(loadDislikedSongIds())
        private set

    /** Creates the snapshot-backed state before UI snapshots and background services can race to access it. */
    fun initialize() = Unit

    fun refreshFromSettings() =
        synchronized(remoteSyncGate) {
            remoteSyncGate.begin()
            updateLikedSongs(loadLikedSongs())
            dislikedSongIds = loadDislikedSongIds()
        }

    private fun loadLikedSongs(): List<SongItem> {
        val jsonString = Settings.shared.likedSongsJson
        return try {
            Json.decodeFromString<List<SongItem>>(jsonString)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadCustomOrders(): MutableMap<String, List<String>> =
        runCatching {
            Json.decodeFromString<Map<String, List<String>>>(Settings.shared.likedSongsCustomOrdersJson).toMutableMap()
        }.getOrDefault(mutableMapOf())

    private fun currentOrderAccount(): String {
        val authUser = Settings.shared.innerTubeAuthUser
        val dataSyncId = Settings.shared.dataSyncId
        if (dataSyncId.isNotBlank()) return "$dataSyncId|$authUser"
        val credential = supportedYouTubeAuthCredential(Settings.shared.innerTubeCookie)
        val identity =
            credential?.let {
                DeviceCrypto
                    .hmacSha256(it.encodeToByteArray(), LIKED_ORDER_ACCOUNT_LABEL.encodeToByteArray())
                    .toBase64()
            } ?: "signed-out"
        return "$identity|$authUser"
    }

    fun activateCurrentAccount() =
        synchronized(remoteSyncGate) {
            activateOrderAccount()
            Unit
        }

    private fun activateOrderAccount(): Pair<Boolean, List<String>?> {
        val current = currentOrderAccount()
        val previous = Settings.shared.likedSongsOrderAccount
        val orders = loadCustomOrders()
        val migrateLegacyOrder =
            Settings.shared.hasUnmigratedLikedSongsOrder() && _likedSongsFlow.value.isNotEmpty()
        if (previous.isBlank()) {
            Settings.shared.likedSongsOrderAccount = current
            if ((Settings.shared.likedSongsOrderCustomized || migrateLegacyOrder) && current !in orders) {
                Settings.shared.likedSongsOrderCustomized = true
                orders[current] = _likedSongsFlow.value.map(SongItem::id)
                Settings.shared.likedSongsCustomOrdersJson = Json.encodeToString(orders)
            }
            return false to orders[current].takeIf { Settings.shared.likedSongsOrderCustomized }
        }
        if (previous == current) return false to orders[current].takeIf { Settings.shared.likedSongsOrderCustomized }

        remoteSyncGate.begin()
        // The order is persisted on every mutation; an empty pre-refresh snapshot must not overwrite it.
        Settings.shared.likedSongsOrderAccount = current
        val savedOrder = orders[current]
        Settings.shared.likedSongsOrderCustomized = savedOrder != null
        Settings.shared.likedSongsCustomOrdersJson = Json.encodeToString(orders)
        updateLikedSongs(emptyList())
        saveLikedSongsSnapshot(emptyList())
        return true to savedOrder
    }

    private fun persistCurrentCustomOrder() {
        val account = Settings.shared.likedSongsOrderAccount.takeIf(String::isNotBlank) ?: return
        val orders = loadCustomOrders()
        if (Settings.shared.likedSongsOrderCustomized) {
            orders[account] = _likedSongsFlow.value.map(SongItem::id)
        } else {
            orders.remove(account)
        }
        Settings.shared.likedSongsCustomOrdersJson = Json.encodeToString(orders)
    }

    private fun saveLikedSongs() {
        try {
            saveLikedSongsSnapshot(_likedSongsFlow.value)
            persistCurrentCustomOrder()
        } catch (_: Exception) {
        }
    }

    private fun saveLikedSongsSnapshot(songs: List<SongItem>) {
        Settings.shared.likedSongsJson = Json.encodeToString(songs)
        Settings.shared.likedSongIds = songs.joinToString(",") { it.id }
    }

    private fun updateLikedSongs(songs: List<SongItem>) {
        _likedSongsFlow.value = songs
        likedSongs = songs
    }

    private fun loadDislikedSongIds(): Set<String> =
        Settings.shared.dislikedSongIds
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    private fun saveDislikedSongIds() {
        Settings.shared.dislikedSongIds = dislikedSongIds.joinToString(",")
    }

    fun isLiked(songId: String): Boolean = songId.isNotBlank() && likedSongs.any { it.id == songId }

    fun isDisliked(songId: String): Boolean = songId.isNotBlank() && songId in dislikedSongIds

    internal fun replaceLikesFromRemote(
        songs: List<SongItem>,
        localSnapshot: List<SongItem> = _likedSongsFlow.value,
    ) = synchronized(remoteSyncGate) {
        val (accountChanged, activatedOrder) = activateOrderAccount()
        val savedOrder =
            activatedOrder
                ?: loadCustomOrders()[Settings.shared.likedSongsOrderAccount]
                    ?.takeIf { Settings.shared.likedSongsOrderCustomized }
        if (songs.isEmpty()) {
            Settings.shared.likedSongsOrderCustomized = false
            updateLikedSongs(emptyList())
        } else {
            updateLikedSongs(
                when {
                    accountChanged -> {
                        songs.applyCustomOrder(savedOrder)
                    }

                    Settings.shared.likedSongsOrderCustomized -> {
                        reconcileLikedSongsAfterRefresh(
                            localSnapshot,
                            _likedSongsFlow.value,
                            songs.applyCustomOrder(savedOrder),
                            preserveLocalOrder = true,
                        )
                    }

                    else -> {
                        reconcileLikedSongsAfterRefresh(localSnapshot, _likedSongsFlow.value, songs)
                    }
                },
            )
        }
        saveLikedSongs()
    }

    fun replaceLikesLocally(
        songs: List<SongItem>,
        orderCustomized: Boolean? = null,
    ) = synchronized(remoteSyncGate) {
        activateOrderAccount()
        Settings.shared.likedSongsOrderCustomized = orderCustomized ?: Settings.shared.likedSongsOrderCustomized
        updateLikedSongs(songs.distinctBy(SongItem::id))
        saveLikedSongs()
    }

    fun moveLike(
        songId: String,
        targetSongId: String,
    ) = synchronized(remoteSyncGate) {
        activateOrderAccount()
        val reordered = moveLikedSong(_likedSongsFlow.value, songId, targetSongId)
        if (reordered != _likedSongsFlow.value) {
            Settings.shared.likedSongsOrderCustomized = true
            updateLikedSongs(reordered)
            saveLikedSongs()
        }
    }

    internal fun beginRemoteRefresh(): Pair<Long, List<SongItem>> =
        synchronized(remoteSyncGate) {
            activateOrderAccount()
            remoteSyncGate.begin() to _likedSongsFlow.value
        }

    internal fun applyRemoteRefresh(
        generation: Long,
        songs: List<SongItem>,
        localSnapshot: List<SongItem>,
    ): Boolean =
        synchronized(remoteSyncGate) {
            activateOrderAccount()
            if (!remoteSyncGate.isCurrent(generation)) return false
            replaceLikesFromRemote(songs, localSnapshot)
            true
        }

    suspend fun refreshLikesFromRemote(
        loadSongs: suspend () -> List<SongItem>? = {
            if (GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()) {
                GlobalYouTubeRepository.instance
                    .getPlaylist("VLLM")
                    .takeIf { it.isNotEmpty() }
                    ?.playlistSongs()
            } else {
                null
            }
        },
    ): Boolean {
        val (generation, localSnapshot) = beginRemoteRefresh()
        val requestSession = GlobalInnerTube.instance.sessionSnapshot()
        return remoteSyncMutex.withLock {
            if (!remoteSyncGate.isCurrent(generation)) return@withLock false
            try {
                val remoteSongs = withContext(Dispatchers.Default) { loadSongs() } ?: return@withLock false
                synchronized(remoteSyncGate) {
                    GlobalInnerTube.instance.sessionSnapshot() == requestSession &&
                        applyRemoteRefresh(generation, remoteSongs, localSnapshot)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                YtLogger.w(TAG, "Unable to refresh liked songs")
                false
            }
        }
    }

    fun refreshLikesFromRemoteAsync() {
        scope.launch { refreshLikesFromRemote() }
    }

    fun toggleLike(song: SongItem): Boolean =
        synchronized(remoteSyncGate) {
            activateOrderAccount()
            val currentList = _likedSongsFlow.value.toMutableList()
            val index = currentList.indexOfFirst { it.id == song.id }
            val liked = index == -1

            if (liked) {
                currentList.add(0, song)
                removeDislike(song.id, sync = false)
            } else {
                currentList.removeAt(index)
            }

            updateLikedSongs(currentList)
            saveLikedSongs()
            syncLike(song.id, liked)
            if (liked) _newLikes.tryEmit(song)
            return liked
        }

    fun addLike(song: SongItem): Boolean =
        synchronized(remoteSyncGate) {
            activateOrderAccount()
            if (!isLiked(song.id)) {
                val currentList = _likedSongsFlow.value.toMutableList()
                currentList.add(0, song)
                updateLikedSongs(currentList)
                removeDislike(song.id, sync = false)
                saveLikedSongs()
                syncLike(song.id, liked = true)
                _newLikes.tryEmit(song)
                return true
            }
            return false
        }

    fun addLikes(songs: List<SongItem>) =
        synchronized(remoteSyncGate) {
            activateOrderAccount()
            val currentList = _likedSongsFlow.value.toMutableList()
            val existingIds = currentList.mapTo(HashSet()) { it.id }
            val toAdd = songs.filter { existingIds.add(it.id) }
            if (toAdd.isNotEmpty()) {
                currentList.addAll(0, toAdd)
                updateLikedSongs(currentList)
                saveLikedSongs()
            }
        }

    fun appendLikes(songs: List<SongItem>) =
        synchronized(remoteSyncGate) {
            activateOrderAccount()
            val currentList = _likedSongsFlow.value.toMutableList()
            val existingIds = currentList.mapTo(HashSet()) { it.id }
            val toAdd = songs.filter { existingIds.add(it.id) }
            if (toAdd.isNotEmpty()) {
                currentList.addAll(toAdd)
                updateLikedSongs(currentList)
                saveLikedSongs()
            }
        }

    fun removeLike(songId: String): Boolean =
        synchronized(remoteSyncGate) {
            activateOrderAccount()
            val currentList = _likedSongsFlow.value.toMutableList()
            val removed = currentList.removeAll { it.id == songId }
            if (removed) {
                updateLikedSongs(currentList)
                saveLikedSongs()
                syncLike(songId, liked = false)
            }
            return removed
        }

    fun dislike(song: SongItem): Boolean =
        synchronized(remoteSyncGate) {
            activateOrderAccount()
            if (song.id.isBlank()) return false
            if (isDisliked(song.id)) return false

            updateLikedSongs(_likedSongsFlow.value.filterNot { it.id == song.id })
            saveLikedSongs()

            dislikedSongIds = dislikedSongIds + song.id
            saveDislikedSongIds()
            BlockedContent.rememberDislikedSong(song)
            syncDislike(song.id, disliked = true)
            return true
        }

    fun toggleDislike(song: SongItem): Boolean {
        if (isDisliked(song.id)) {
            removeDislike(song.id)
            return false
        }
        return dislike(song)
    }

    fun removeDislike(
        songId: String,
        sync: Boolean = true,
    ): Boolean {
        if (songId.isBlank() || !isDisliked(songId)) return false
        dislikedSongIds = dislikedSongIds - songId
        saveDislikedSongIds()
        BlockedContent.unblockSong(songId)
        if (sync) syncDislike(songId, disliked = false)
        return true
    }

    private fun syncLike(
        songId: String,
        liked: Boolean,
    ) {
        syncVote {
            if (liked) {
                GlobalYouTubeRepository.instance.likeVideo(songId)
            } else {
                GlobalYouTubeRepository.instance.unlikeVideo(songId)
            }
        }
    }

    private fun syncDislike(
        songId: String,
        disliked: Boolean,
    ) {
        syncVote {
            if (disliked) {
                GlobalYouTubeRepository.instance.dislikeVideo(songId)
            } else {
                GlobalYouTubeRepository.instance.unlikeVideo(songId)
            }
        }
    }

    private fun syncVote(request: suspend () -> Unit) {
        scope.launch {
            val isAvailable =
                runCatching {
                    GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()
                }.getOrDefault(false)
            if (!isAvailable) return@launch
            try {
                request()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                YtLogger.w(TAG, "Unable to sync song vote")
            }
        }
    }
}

internal class LatestCallGate : SynchronizedObject() {
    private val generation = atomic(0L)

    fun begin(): Long = generation.incrementAndGet()

    fun isCurrent(candidate: Long): Boolean = generation.value == candidate
}

private const val LIKED_ORDER_ACCOUNT_LABEL = "metrolist-liked-order-v1/account"

private fun List<SongItem>.applyCustomOrder(order: List<String>?): List<SongItem> {
    if (order == null) return distinctBy(SongItem::id)
    val remote = distinctBy(SongItem::id)
    val byId = remote.associateBy(SongItem::id)
    val ordered = order.mapNotNull(byId::get)
    val orderedIds = ordered.mapTo(mutableSetOf(), SongItem::id)
    return remote.filterNot { it.id in orderedIds } + ordered
}

fun reconcileLikedSongs(
    localSongs: List<SongItem>,
    remoteSongs: List<SongItem>,
): List<SongItem> {
    val remote = remoteSongs.distinctBy { it.id }
    val remoteById = remote.associateBy { it.id }
    val retained = localSongs.mapNotNull { remoteById[it.id] }.distinctBy { it.id }
    val retainedIds = retained.mapTo(mutableSetOf()) { it.id }
    return remote.filterNot { it.id in retainedIds } + retained
}

fun reconcileLikedSongsAfterRefresh(
    localSnapshot: List<SongItem>,
    currentLocalSongs: List<SongItem>,
    remoteSongs: List<SongItem>,
    preserveLocalOrder: Boolean = false,
): List<SongItem> {
    val snapshotIds = localSnapshot.mapTo(mutableSetOf(), SongItem::id)
    val currentIds = currentLocalSongs.mapTo(mutableSetOf(), SongItem::id)
    val locallyRemovedIds = snapshotIds - currentIds
    val locallyAdded = currentLocalSongs.filter { it.id !in snapshotIds }
    val currentRemote = remoteSongs.filterNot { it.id in locallyRemovedIds } + locallyAdded
    return if (preserveLocalOrder) {
        reconcileLikedSongs(currentLocalSongs, currentRemote)
    } else {
        (locallyAdded + currentRemote).distinctBy(SongItem::id)
    }
}

fun moveLikedSong(
    songs: List<SongItem>,
    songId: String,
    targetSongId: String,
): List<SongItem> {
    val fromIndex = songs.indexOfFirst { it.id == songId }
    val toIndex = songs.indexOfFirst { it.id == targetSongId }
    if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return songs
    return songs.toMutableList().apply {
        add(toIndex, removeAt(fromIndex))
    }
}
