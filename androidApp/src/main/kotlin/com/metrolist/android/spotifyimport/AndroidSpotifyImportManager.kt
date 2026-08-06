package com.metrolist.android.spotifyimport

import com.metrolist.shared.network.AndroidNetworkInspector
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import dev.nyx.spotlib.LogLevel
import dev.nyx.spotlib.SpotifyClient
import dev.nyx.spotlib.SpotifyConfig
import io.ktor.client.engine.okhttp.OkHttp
import java.util.concurrent.TimeUnit

internal fun createAndroidSpotifyImportManager(): SpotifyImportManager =
    SpotifyImportManager {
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
                logLevel = LogLevel.NONE,
            ),
        )
    }
