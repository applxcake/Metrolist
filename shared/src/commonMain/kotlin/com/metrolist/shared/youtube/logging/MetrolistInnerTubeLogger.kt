package com.metrolist.shared.youtube.logging

import com.metrolist.innertubex.InnerTubeLogEvent
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog

object MetrolistInnerTubeLogger : InnerTubeLogger {
    override fun log(event: InnerTubeLogEvent) {
        if (event.tag.contains("Sabr", ignoreCase = true)) {
            when (event.level) {
                InnerTubeLogLevel.DEBUG -> {
                    PlaybackEventLog.debug(
                        PlaybackEventKind.SABR,
                        event.message,
                        event.mediaId,
                        details = event.details,
                    )
                }

                InnerTubeLogLevel.INFO -> {
                    PlaybackEventLog.info(
                        PlaybackEventKind.SABR,
                        event.message,
                        event.mediaId,
                        details = event.details,
                    )
                }

                InnerTubeLogLevel.WARN -> {
                    PlaybackEventLog.warn(
                        PlaybackEventKind.SABR,
                        event.message,
                        event.mediaId,
                        details = event.details,
                    )
                }

                InnerTubeLogLevel.ERROR -> {
                    PlaybackEventLog.error(
                        PlaybackEventKind.SABR,
                        event.message,
                        event.mediaId,
                        details = event.details,
                    )
                }
            }
            return
        }

        when (event.level) {
            InnerTubeLogLevel.DEBUG, InnerTubeLogLevel.INFO -> {
                YtLogger.d(event.tag, event.message)
            }

            InnerTubeLogLevel.WARN -> {
                YtLogger.w(event.tag, event.message)
            }

            InnerTubeLogLevel.ERROR -> {
                YtLogger.e(event.tag, event.message)
            }
        }
    }
}
