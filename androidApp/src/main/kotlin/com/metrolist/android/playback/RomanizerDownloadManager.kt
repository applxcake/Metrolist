package com.metrolist.android.playback

import android.content.Context
import com.google.android.play.core.splitcompat.SplitCompat
import com.google.android.play.core.splitinstall.SplitInstallManager
import com.google.android.play.core.splitinstall.SplitInstallManagerFactory
import com.google.android.play.core.splitinstall.SplitInstallRequest
import com.google.android.play.core.splitinstall.SplitInstallSessionState
import com.google.android.play.core.splitinstall.SplitInstallStateUpdatedListener
import com.google.android.play.core.splitinstall.model.SplitInstallSessionStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import timber.log.Timber

class RomanizerDownloadManager(
    private val context: Context,
) {
    private val splitInstallManager: SplitInstallManager = SplitInstallManagerFactory.create(context)
    private val moduleName = "romanizer"

    fun isInstalled(): Boolean =
        splitInstallManager.installedModules.contains(moduleName) ||
            runCatching {
                Class.forName("com.metrolist.romanizer.RomanizerInitializer")
                true
            }.getOrDefault(false)

    fun download(): Flow<DownloadStatus> =
        callbackFlow {
            val request =
                SplitInstallRequest
                    .newBuilder()
                    .addModule(moduleName)
                    .build()

            val listener =
                SplitInstallStateUpdatedListener { state: SplitInstallSessionState ->
                    if (state.moduleNames().contains(moduleName)) {
                        when (state.status()) {
                            SplitInstallSessionStatus.DOWNLOADING -> {
                                val progress =
                                    if (state.totalBytesToDownload() > 0) {
                                        (state.bytesDownloaded() * 100 / state.totalBytesToDownload()).toInt()
                                    } else {
                                        0
                                    }
                                trySend(DownloadStatus.Downloading(progress))
                            }

                            SplitInstallSessionStatus.INSTALLED -> {
                                try {
                                    SplitCompat.install(context)
                                    val clazz = Class.forName("com.metrolist.romanizer.RomanizerInitializer")
                                    clazz.getMethod("init").invoke(null)
                                } catch (e: Exception) {
                                    Timber.e(e, "Failed to initialize romanizer module")
                                }
                                trySend(DownloadStatus.Installed)
                                close()
                            }

                            SplitInstallSessionStatus.FAILED -> {
                                trySend(DownloadStatus.Failed(state.errorCode()))
                                close()
                            }

                            SplitInstallSessionStatus.CANCELED,
                            SplitInstallSessionStatus.CANCELING,
                            SplitInstallSessionStatus.DOWNLOADED,
                            SplitInstallSessionStatus.INSTALLING,
                            SplitInstallSessionStatus.PENDING,
                            SplitInstallSessionStatus.REQUIRES_USER_CONFIRMATION,
                            SplitInstallSessionStatus.UNKNOWN,
                            -> {}
                        }
                    }
                }

            splitInstallManager.registerListener(listener)
            splitInstallManager
                .startInstall(request)
                .addOnFailureListener { e ->
                    trySend(DownloadStatus.Failed(-1))
                    close()
                }

            awaitClose { splitInstallManager.unregisterListener(listener) }
        }

    fun initIfInstalled() {
        try {
            SplitCompat.install(context)
        } catch (_: Throwable) {
        }
        try {
            val clazz = Class.forName("com.metrolist.romanizer.RomanizerInitializer")
            clazz.getMethod("init").invoke(null)
        } catch (e: Exception) {
            // Not installed or error
        }
    }

    sealed class DownloadStatus {
        data class Downloading(
            val progress: Int,
        ) : DownloadStatus()

        object Installed : DownloadStatus()

        data class Failed(
            val errorCode: Int,
        ) : DownloadStatus()
    }
}
