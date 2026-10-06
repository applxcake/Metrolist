package com.metrolist.shared.listentogether

import com.metrolist.shared.listentogether.network.TrackInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ListenTogetherApprovalNotificationTest {
    private val joins = listOf(ListenTogetherJoinRequest("same-id", "Guest"))
    private val suggestions =
        listOf(ListenTogetherSuggestion("same-id", "guest", "Guest", TrackInfo("track", "Song", "Artist", duration = 100L)))

    @Test
    fun onlyHostsOutsideTheRoomScreenReceivePendingApprovals() {
        assertEquals(2, requests().size)
        assertTrue(requests(visible = true).isEmpty())
        assertTrue(requests(role = ListenTogetherRoomRole.GUEST).isEmpty())
        assertTrue(requests(role = ListenTogetherRoomRole.NONE).isEmpty())
        assertTrue(requests(room = null).isEmpty())
        assertEquals("Song", requests()[1].trackTitle)
        assertNotEquals(requests()[0], requests()[1])
    }

    @Test
    fun roomChangesAndResolvedRequestsInvalidateOldNotifications() {
        val previous = requests()
        val nextRoom = requests(room = "NEXT")
        assertTrue(previous.none { it in nextRoom })
        val afterJoinApproval = listenTogetherApprovalNotifications(ListenTogetherRoomRole.HOST, "ROOM", false, emptyList(), suggestions)
        assertEquals(listOf(previous[1]), afterJoinApproval)
        val afterSuggestionRejection = listenTogetherApprovalNotifications(ListenTogetherRoomRole.HOST, "ROOM", false, joins, emptyList())
        assertEquals(listOf(previous[0]), afterSuggestionRejection)
        assertTrue(listenTogetherApprovalNotifications(ListenTogetherRoomRole.HOST, "ROOM", false, emptyList(), emptyList()).isEmpty())
    }

    private fun requests(
        role: ListenTogetherRoomRole = ListenTogetherRoomRole.HOST,
        room: String? = "ROOM",
        visible: Boolean = false,
    ) = listenTogetherApprovalNotifications(role, room, visible, joins, suggestions)
}
