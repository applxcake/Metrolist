package com.metrolist.shared.listentogether

/** Everything needed to rejoin an authenticated room after the transport that held it was torn down. */
data class ListenTogetherResumeBundle(
    val sessionToken: String,
    val roomCode: String,
    val username: String,
    val serverUrl: String,
    val sessionAgeMs: Long,
    val roleHint: ListenTogetherRoomRole,
)
