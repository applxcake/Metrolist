package com.metrolist.android.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicVideoSurfaceTest {
    @Test
    fun containerUsesWidescreenFallbackBeforeFirstFrame() {
        assertEquals(16f / 9f, musicVideoContainerAspectRatio(null), 0.0001f)
    }

    @Test
    fun containerUsesRenderedVideoAspectRatio() {
        assertEquals(4f / 3f, musicVideoContainerAspectRatio(4f / 3f), 0.0001f)
    }

    @Test
    fun qualityReplacementResetsFrameForNewSourceIdentity() {
        assertEquals(
            true,
            musicVideoSourceChanged(
                "metrolist://resource/resource-1?video=1&itag=160",
                "metrolist://resource/resource-2?video=1&itag=248",
            ),
        )
    }

    @Test
    fun timelineUpdateKeepsFrameForSameSourceIdentity() {
        assertEquals(false, musicVideoSourceChanged("metrolist://resource/resource-1", "metrolist://resource/resource-1"))
    }
}
