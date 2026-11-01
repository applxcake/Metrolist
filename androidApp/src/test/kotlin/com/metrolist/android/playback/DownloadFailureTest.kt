package com.metrolist.android.playback

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.UnknownHostException

class DownloadFailureTest {
    @Test
    fun wrappedTransferFailuresKeepActionableCategoriesWithoutLeakingMessages() {
        assertEquals(DownloadFailureCode.STORAGE_FULL, downloadFailureCode(DownloadTransferException(InsufficientAudioStorageException())))
        assertEquals(DownloadFailureCode.STORAGE_ACCESS, downloadFailureCode(DownloadTransferException(SecurityException("private URI"))))
        assertEquals(DownloadFailureCode.NETWORK, downloadFailureCode(DownloadTransferException(UnknownHostException("private host"))))
        assertEquals(DownloadFailureCode.OTHER, downloadFailureCode(IllegalStateException("private URL")))
    }
}
