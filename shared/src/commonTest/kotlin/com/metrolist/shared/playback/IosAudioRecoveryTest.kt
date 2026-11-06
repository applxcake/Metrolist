package com.metrolist.shared.playback

import com.metrolist.innertubex.sabr.SabrFailureKind
import com.metrolist.innertubex.sabr.SabrProtocolException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IosAudioRecoveryTest {
    @Test
    fun sabrFailuresExcludeEachProfileOnceAndDirectCaptureStillRetriesAacOnce() {
        val recovery = IosAudioRecovery()
        val sabr = sabrAudioResource()
        recovery.select(sabr.videoId)
        val failure = IosAudioCaptureFailure(sabr, false, SabrProtocolException("Rejected", SabrFailureKind.ATTESTATION_REQUIRED))
        assertEquals(PlaybackFailureCategory.SABR_ATTESTATION, failure.category)
        assertTrue(recovery.retry(failure))
        assertFalse(recovery.retry(failure))
        assertFalse(recovery.forceAac(sabr.videoId))
        assertEquals(setOf(sabr.profileId), recovery.excludedProfiles(sabr.videoId))
        assertTrue(recovery.retry(failure.copy(resource = sabr.copy(profileId = "WEB_SABR__po"))))
        val direct = failure.copy(resource = sabr.copy(sabrBootstrap = null))
        assertTrue(recovery.retry(direct))
        assertTrue(recovery.forceAac(sabr.videoId))
        assertFalse(recovery.retry(direct))
        recovery.select("next")
        assertFalse(recovery.forceAac("next"))
        assertTrue(recovery.excludedProfiles("next").isEmpty())
        assertFalse(recovery.retry(failure))
    }
}
