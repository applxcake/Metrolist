package com.metrolist.android.playback

import android.content.ComponentName
import android.os.Bundle
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.SessionToken
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

@UnstableApi
class AutomotiveMediaLibraryTest {
    @Test
    fun browserReceivesBrowsableRootAndPagingErrorsComplete() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val browser =
            MediaBrowser
                .Builder(context, SessionToken(context, ComponentName(context, MusicService::class.java)))
                .buildAsync()
                .get(TIMEOUT_SECONDS, TimeUnit.SECONDS)

        fun <T> awaitBrowserCall(call: () -> ListenableFuture<T>): T {
            var future: ListenableFuture<T>? = null
            instrumentation.runOnMainSync { future = call() }
            return checkNotNull(future).get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        }

        try {
            val params =
                LibraryParams
                    .Builder()
                    .setExtras(
                        Bundle().apply {
                            putBoolean(MediaConstants.EXTRA_KEY_ROOT_CHILDREN_BROWSABLE_ONLY, true)
                        },
                    ).build()
            val root = awaitBrowserCall { browser.getLibraryRoot(params) }
            assertEquals(LibraryResult.RESULT_SUCCESS, root.resultCode)
            assertNotNull(root.value)

            val children = awaitBrowserCall { browser.getChildren(AutomotiveMediaIds.ROOT, 0, 100, params) }
            assertEquals(LibraryResult.RESULT_SUCCESS, children.resultCode)
            assertFalse(children.value.orEmpty().isEmpty())
            assertTrue(children.value.orEmpty().all { it.mediaMetadata.isBrowsable == true })
            assertTrue(children.value.orEmpty().none { it.mediaMetadata.isPlayable == true })

            val emptyPage = awaitBrowserCall { browser.getChildren(AutomotiveMediaIds.ROOT, Int.MAX_VALUE, 100, null) }
            assertEquals(LibraryResult.RESULT_SUCCESS, emptyPage.resultCode)
            assertTrue(emptyPage.value.orEmpty().isEmpty())
        } finally {
            instrumentation.runOnMainSync(browser::release)
        }
    }

    private companion object {
        const val TIMEOUT_SECONDS = 15L
    }
}
