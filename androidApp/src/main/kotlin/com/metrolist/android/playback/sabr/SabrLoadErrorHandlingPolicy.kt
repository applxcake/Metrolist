package com.metrolist.android.playback.sabr

import androidx.media3.common.C
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.metrolist.shared.api.innertube.sabr.findSabrProtocolException

class SabrLoadErrorHandlingPolicy(
    private val delegate: LoadErrorHandlingPolicy = DefaultLoadErrorHandlingPolicy(),
) : LoadErrorHandlingPolicy by delegate {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long =
        if (loadErrorInfo.exception.findSabrProtocolException() != null) {
            C.TIME_UNSET
        } else {
            delegate.getRetryDelayMsFor(loadErrorInfo)
        }
}
