package com.metrolist.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlobalPlaybackStatusCoordinatorTest {
    @Test
    fun onlineTransitionsOfflineToTimedConnectedState() {
        val reducer = GlobalPlaybackStatusReducer(now = { 100L })

        reducer.offline()
        assertEquals(GlobalPlaybackStatusKind.Offline, reducer.state.value?.kind)

        reducer.online()
        assertEquals(GlobalPlaybackStatusKind.Connected, reducer.state.value?.kind)
        reducer.expire(checkNotNull(reducer.state.value).id)
        assertNull(reducer.state.value)
    }

    @Test
    fun activeRecoveryDoesNotReplaceOfflineState() {
        val reducer = GlobalPlaybackStatusReducer(now = { 100L })

        reducer.offline()
        reducer.active(GlobalPlaybackStatusKind.Recovering)

        assertEquals(GlobalPlaybackStatusKind.Offline, reducer.state.value?.kind)
    }

    @Test
    fun transientRecoveryDoesNotReplaceOfflineState() {
        val reducer = GlobalPlaybackStatusReducer(now = { 100L })

        reducer.offline()
        reducer.transient(GlobalPlaybackStatusKind.Recovered, progress = 1f)

        assertEquals(GlobalPlaybackStatusKind.Offline, reducer.state.value?.kind)
    }

    @Test
    fun expiryOnlyClearsTheMatchingTransientRequest() {
        val reducer = GlobalPlaybackStatusReducer(now = { 100L })
        val firstId = reducer.transient(GlobalPlaybackStatusKind.Recovering, progress = 0f)
        val secondId = reducer.transient(GlobalPlaybackStatusKind.Recovered, progress = 1f)

        reducer.expire(firstId)
        assertEquals(secondId, reducer.state.value?.id)

        reducer.expire(secondId)
        assertNull(reducer.state.value)
    }
}
