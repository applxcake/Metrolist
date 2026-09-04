package com.metrolist.android.playback

import androidx.media3.common.Player
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomotiveCommandPolicyTest {
    @Test
    fun automotiveControlsIncludeShuffleAndRepeat() {
        assertTrue(automotiveExtraPlayerCommands.contains(Player.COMMAND_SET_SHUFFLE_MODE))
        assertTrue(automotiveExtraPlayerCommands.contains(Player.COMMAND_SET_REPEAT_MODE))
    }
}
