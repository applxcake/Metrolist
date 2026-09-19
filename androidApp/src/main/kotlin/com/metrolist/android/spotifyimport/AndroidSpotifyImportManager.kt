package com.metrolist.android.spotifyimport

import com.metrolist.shared.network.AndroidNetworkInspector
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import io.ktor.client.engine.okhttp.OkHttp
import meow.nyx.spotlib.LogLevel
import meow.nyx.spotlib.SpotifyClient
import meow.nyx.spotlib.SpotifyConfig
import meow.nyx.spotlib.SpotifyLogger
import timber.log.Timber
import java.util.concurrent.TimeUnit

internal val androidSpotifyImportManager: SpotifyImportManager by lazy(::createAndroidSpotifyImportManager)

private fun createAndroidSpotifyImportManager(): SpotifyImportManager =
    SpotifyImportManager(
        clientFactory = {
            SpotifyClient.create(
                SpotifyConfig(
                    engine =
                        OkHttp.create {
                            config {
                                retryOnConnectionFailure(true)
                                connectTimeout(30, TimeUnit.SECONDS)
                                readTimeout(60, TimeUnit.SECONDS)
                                AndroidNetworkInspector.configure(this)
                            }
                        },
                    logLevel = LogLevel.SUMMARY,
                    logger = SpotifyLogger { _, message -> Timber.tag("SpotifyApi").d(message) },
                ),
            )
        },
        loadStoredSession = { Settings.shared.spotifySession },
        saveStoredSession = { Settings.shared.spotifySession = it },
    )
