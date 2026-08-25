package com.metrolist.android.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {
    @Test
    fun apkSignerMustMatchAnInstalledSigner() {
        val installed = listOf("current".encodeToByteArray(), "old".encodeToByteArray())

        assertTrue(AppUpdateManager.signerDigestsMatch(installed, listOf("current".encodeToByteArray())))
        assertTrue(AppUpdateManager.signerDigestsMatch(installed, listOf("old".encodeToByteArray())))
        assertFalse(AppUpdateManager.signerDigestsMatch(installed, listOf("attacker".encodeToByteArray())))
        assertFalse(AppUpdateManager.signerDigestsMatch(emptyList(), listOf("current".encodeToByteArray())))
    }
}
