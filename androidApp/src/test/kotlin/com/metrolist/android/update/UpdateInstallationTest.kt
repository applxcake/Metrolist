package com.metrolist.android.update

import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Looper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class UpdateInstallationTest {
    @Test
    fun packageVerificationRunsOffMainAfterPublishingInstallingStateAndFailureResetsIt() =
        runBlocking {
            val checked = AtomicBoolean(false)
            val context =
                object : ContextWrapper(RuntimeEnvironment.getApplication()) {
                    override fun getPackageManager(): PackageManager {
                        assertTrue(Looper.myLooper() != Looper.getMainLooper())
                        assertTrue((AppUpdateManager.state.value as AppUpdateState.Downloaded).installing)
                        checked.set(true)
                        return super.getPackageManager()
                    }
                }
            val file = File(context.cacheDir, "invalid-update.apk").apply { writeText("invalid APK") }
            val downloaded = AppUpdateState.Downloaded(GitHubRelease("test", htmlUrl = ""), file)
            try {
                assertFalse(AppUpdateManager.install(context, downloaded))
                assertTrue(checked.get())
                assertFalse((AppUpdateManager.state.value as AppUpdateState.Downloaded).installing)
                assertFalse(file.exists())
            } finally {
                file.delete()
            }
        }
}
