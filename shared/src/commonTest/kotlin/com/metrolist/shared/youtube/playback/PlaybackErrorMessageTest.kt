package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.playback_error_explicit_sign_in
import com.metrolist.shared.generated.resources.playback_error_explicit_signed_in
import com.metrolist.shared.generated.resources.playback_error_network
import com.metrolist.shared.generated.resources.playback_error_unknown
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackErrorMessageTest {
    @Test
    fun typedErrorsUseResourcesEvenWithWrappedEnglishMessages() {
        val network = StreamResolveException(StreamResolveException.Reason.NETWORK, "English diagnostic")
        assertEquals(Res.string.playback_error_network, IllegalStateException(network).playbackErrorResource(false))
        val explicit = StreamResolveException(StreamResolveException.Reason.EXPLICIT_UNSUPPORTED, "English diagnostic")
        assertEquals(Res.string.playback_error_explicit_sign_in, explicit.playbackErrorResource(false))
        assertEquals(Res.string.playback_error_explicit_signed_in, explicit.playbackErrorResource(true))
        assertEquals(Res.string.playback_error_unknown, IllegalStateException("Private diagnostic").playbackErrorResource(false))
    }
}
