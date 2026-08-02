package com.metrolist.android.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinuePlaybackMigrationTest {
    @Test
    fun onlyFreshTvInstallsReceiveTheDefault() {
        assertTrue(
            shouldApplyTvContinuePlaybackDefault(
                isTv = true,
                hasLegacyInstallation = false,
                onboardingComplete = false,
                migrationApplied = false,
            ),
        )
        assertFalse(
            shouldApplyTvContinuePlaybackDefault(
                isTv = true,
                hasLegacyInstallation = true,
                onboardingComplete = false,
                migrationApplied = false,
            ),
        )
        assertFalse(
            shouldApplyTvContinuePlaybackDefault(
                isTv = false,
                hasLegacyInstallation = false,
                onboardingComplete = false,
                migrationApplied = false,
            ),
        )
        assertFalse(
            shouldApplyTvContinuePlaybackDefault(
                isTv = true,
                hasLegacyInstallation = false,
                onboardingComplete = true,
                migrationApplied = false,
            ),
        )
        assertFalse(
            shouldApplyTvContinuePlaybackDefault(
                isTv = true,
                hasLegacyInstallation = false,
                onboardingComplete = false,
                migrationApplied = true,
            ),
        )
    }
}
