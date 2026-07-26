package com.metrolist.android.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniPlayerLayoutTest {
    @Test
    fun anchoredModeDoesNotDependOnBottomNavigationVisibility() {
        assertTrue(shouldUseAnchoredMiniPlayer(anchorToNavBar = true, useNavigationRail = false))
        assertFalse(shouldUseAnchoredMiniPlayer(anchorToNavBar = false, useNavigationRail = false))
        assertFalse(shouldUseAnchoredMiniPlayer(anchorToNavBar = true, useNavigationRail = true))
    }

    @Test
    fun anchoredPlayerSitsFlushAgainstVisibleNavigationBar() {
        val offset =
            calculateMiniPlayerBottomOffset(
                useAnchoredMiniPlayer = true,
                isAndroidTv = false,
                useNavigationRail = false,
                navigationBarBottomPadding = 24.dp,
                navPadding = 80.dp,
            )

        assertEquals(104.dp, offset)
    }

    @Test
    fun anchoredPlayerUsesSystemBarWhenBottomNavigationIsHidden() {
        val offset =
            calculateMiniPlayerBottomOffset(
                useAnchoredMiniPlayer = true,
                isAndroidTv = false,
                useNavigationRail = false,
                navigationBarBottomPadding = 24.dp,
                navPadding = 0.dp,
            )

        assertEquals(24.dp, offset)
    }

    @Test
    fun floatingPlayerKeepsDismissGestureClearanceWithoutNavigationBar() {
        val offset =
            calculateMiniPlayerBottomOffset(
                useAnchoredMiniPlayer = false,
                isAndroidTv = false,
                useNavigationRail = false,
                navigationBarBottomPadding = 24.dp,
                navPadding = 0.dp,
            )

        assertEquals(56.dp, offset)
    }

    @Test
    fun floatingPlayerClearsVisibleNavigationBar() {
        val offset =
            calculateMiniPlayerBottomOffset(
                useAnchoredMiniPlayer = false,
                isAndroidTv = false,
                useNavigationRail = false,
                navigationBarBottomPadding = 24.dp,
                navPadding = 80.dp,
            )

        assertEquals(112.dp, offset)
    }
}
