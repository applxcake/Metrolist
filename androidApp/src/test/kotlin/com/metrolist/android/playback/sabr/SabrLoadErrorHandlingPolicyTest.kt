package com.metrolist.android.playback.sabr

import android.net.TestUri
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.Loader
import com.metrolist.shared.api.innertube.sabr.SabrProtocolException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.IOException

class SabrLoadErrorHandlingPolicyTest {
    @Test
    fun terminalSabrFailureIsNotRetried() {
        val error = IOException("SABR stream failed", SabrProtocolException("terminal"))

        assertEquals(C.TIME_UNSET, SabrLoadErrorHandlingPolicy().getRetryDelayMsFor(loadErrorInfo(error)))
    }

    @Test
    fun ordinaryIoFailureUsesDefaultRetryPolicy() {
        assertNotEquals(C.TIME_UNSET, SabrLoadErrorHandlingPolicy().getRetryDelayMsFor(loadErrorInfo(IOException("network"))))
    }

    private fun loadErrorInfo(error: IOException) =
        LoadErrorHandlingPolicy.LoadErrorInfo(
            LoadEventInfo(
                1,
                DataSpec.Builder().setUri(TestUri.create()).build(),
                TestUri.create(),
                emptyMap(),
                0,
                0,
                0,
            ),
            MediaLoadData(C.DATA_TYPE_MEDIA),
            error,
            1,
        )
}
