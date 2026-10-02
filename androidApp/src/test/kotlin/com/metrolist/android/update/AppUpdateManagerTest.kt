package com.metrolist.android.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {
    @Test
    fun apkSelectionFollowsDeviceAbiOrderAndFallsBackToUniversal() {
        val release =
            releaseWithAssets(
                "Metrolist-KMP.apk",
                "metrolist-android-14.0.0-arm64-v8a.apk",
                "metrolist-android-14.0.0-armeabi-v7a.apk",
                "metrolist-android-14.0.0-x86_64.apk",
                "metrolist-android-14.0.0-x86.apk",
            )
        for (abi in listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")) {
            assertEquals("metrolist-android-14.0.0-$abi.apk", release.apkForAbis(listOf(abi))?.name)
        }
        assertEquals(
            "metrolist-android-14.0.0-arm64-v8a.apk",
            release.apkForAbis(listOf("arm64-v8a", "armeabi-v7a"))?.name,
        )
        assertEquals("Metrolist-KMP.apk", release.apkForAbis(listOf("riscv64"))?.name)
        assertEquals("Metrolist-KMP.apk", release.apkForAbis(emptyList())?.name)
        assertEquals(
            "metrolist-android-14.0.0.apk",
            releaseWithAssets("metrolist-android-14.0.0.apk").apkForAbis(listOf("arm64-v8a"))?.name,
        )
    }

    @Test
    fun apkSelectionRejectsIncompatibleIncompleteAndAmbiguousAssets() {
        assertNull(releaseWithAssets("metrolist-android-14.0.0-x86.apk").apkForAbis(listOf("arm64-v8a")))
        assertNull(releaseWithAssets("metrolist-android-14.0.0-arm64-v8a-debug.apk").apkForAbis(listOf("arm64-v8a")))
        assertNull(releaseWithAssets("metrolist-android-13.0.0-arm64-v8a.apk").apkForAbis(listOf("arm64-v8a")))
        assertNull(releaseWithAssets("unknown.apk").apkForAbis(listOf("arm64-v8a")))
        val incomplete = releaseWithAssets("metrolist-android-14.0.0-arm64-v8a.apk")
        assertNull(incomplete.copy(assets = incomplete.assets.map { it.copy(state = "new") }).apkForAbis(listOf("arm64-v8a")))
        assertNull(
            releaseWithAssets("metrolist-android-14.0.0-arm64-v8a.apk", "METROLIST-ANDROID-14.0.0-ARM64-V8A.APK")
                .apkForAbis(listOf("arm64-v8a")),
        )
    }

    private fun releaseWithAssets(vararg names: String) =
        GitHubRelease(
            tagName = "v14.0.0",
            htmlUrl = "https://github.com/MetrolistGroup/Metrolist-KMP/releases/tag/v14.0.0",
            assets = names.map { GitHubReleaseAsset(it, "uploaded", 100, downloadUrl = "https://example.com/$it") },
        )

    @Test
    fun apkSignerMustMatchCurrentSignerOrProveForwardRotation() {
        val old = "old".encodeToByteArray()
        val current = "current".encodeToByteArray()
        val next = "next".encodeToByteArray()

        assertTrue(AppUpdateManager.signerDigestsMatch(listOf(current), listOf(current), listOf(old, current)))
        assertTrue(AppUpdateManager.signerDigestsMatch(listOf(current), listOf(next), listOf(old, current, next)))
        assertFalse(AppUpdateManager.signerDigestsMatch(listOf(current), listOf(old), listOf(old)))
        assertFalse(AppUpdateManager.signerDigestsMatch(listOf(current), listOf(next), listOf(next)))
        assertTrue(AppUpdateManager.signerDigestsMatch(listOf(old, current), listOf(current, old), emptyList()))
        assertFalse(AppUpdateManager.signerDigestsMatch(listOf(old, current), listOf(current), listOf(old, current)))
        assertFalse(AppUpdateManager.signerDigestsMatch(emptyList(), listOf(current), listOf(current)))
        // A rotation history cannot replace missing APK contents signers in SigningInfo.
        assertFalse(AppUpdateManager.signerDigestsMatch(listOf(current), emptyList(), listOf(current)))
        assertFalse(AppUpdateManager.signerDigestsMatch(emptyList(), emptyList(), listOf(current)))
    }
}
