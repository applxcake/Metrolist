package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.innertube.InnerTube
import kotlin.test.Test
import kotlin.test.assertNotEquals

class HomeSessionIdentityTest {
    @Test
    fun browseIdentityChangesTriggerAHomeReload() {
        val initial = InnerTube.SessionSnapshot(cookie = "cookie", visitorData = "visitor")

        assertNotEquals(initial.homeSessionIdentity(), initial.copy(dataSyncId = "sync").homeSessionIdentity())
        assertNotEquals(initial.homeSessionIdentity(), initial.copy(authUser = "1").homeSessionIdentity())
        assertNotEquals(initial.homeSessionIdentity(), initial.copy(useLoginForBrowse = true).homeSessionIdentity())
    }
}
