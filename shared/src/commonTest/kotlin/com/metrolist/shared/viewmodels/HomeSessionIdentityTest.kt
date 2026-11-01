package com.metrolist.shared.viewmodels

import com.metrolist.innertubex.InnerTube
import kotlin.test.Test
import kotlin.test.assertNotEquals

class HomeSessionIdentityTest {
    @Test
    fun persistedHomeKeySeparatesAccountsAndBrowseModesWithoutStoringCookies() {
        val session = InnerTube.SessionSnapshot(cookie = "account-one", dataSyncId = "channel-one")
        assertNotEquals(session.homeCacheSessionKey(), session.copy(cookie = "account-two").homeCacheSessionKey())
        assertNotEquals(session.homeCacheSessionKey(), session.copy(dataSyncId = "channel-two").homeCacheSessionKey())
        assertNotEquals(session.homeCacheSessionKey(), session.copy(useLoginForBrowse = true).homeCacheSessionKey())
    }

    @Test
    fun browseIdentityChangesTriggerAHomeReload() {
        val initial = InnerTube.SessionSnapshot(cookie = "cookie", visitorData = "visitor")

        assertNotEquals(initial.homeSessionIdentity(), initial.copy(dataSyncId = "sync").homeSessionIdentity())
        assertNotEquals(initial.homeSessionIdentity(), initial.copy(authUser = "1").homeSessionIdentity())
        assertNotEquals(initial.homeSessionIdentity(), initial.copy(useLoginForBrowse = true).homeSessionIdentity())
    }
}
