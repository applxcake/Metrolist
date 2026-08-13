package com.metrolist.shared.api.innertube.sabr

import kotlin.test.Test
import kotlin.test.assertEquals

class SabrRecoveryTest {
    @Test
    fun attestationFailureRefreshesOnlyOnce() {
        assertEquals(
            SabrRecoveryAction.REFRESH_ATTESTATION,
            sabrRecoveryAction(SabrFailureKind.ATTESTATION_REQUIRED, attestationRefreshAttempted = false),
        )
        assertEquals(
            SabrRecoveryAction.EXCLUDE_PROFILE,
            sabrRecoveryAction(SabrFailureKind.ATTESTATION_REQUIRED, attestationRefreshAttempted = true),
        )
    }

    @Test
    fun otherTerminalFailuresImmediatelyExcludeProfile() {
        assertEquals(
            SabrRecoveryAction.EXCLUDE_PROFILE,
            sabrRecoveryAction(SabrFailureKind.PROTOCOL, attestationRefreshAttempted = false),
        )
        assertEquals(
            SabrRecoveryAction.EXCLUDE_PROFILE,
            sabrRecoveryAction(SabrFailureKind.RELOAD_PLAYER, attestationRefreshAttempted = false),
        )
        assertEquals(
            SabrRecoveryAction.EXCLUDE_PROFILE,
            sabrRecoveryAction(null, attestationRefreshAttempted = false),
        )
    }
}
