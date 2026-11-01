package com.metrolist.shared.ui.settings

// Groups titled "Misc" always sink to the bottom of their page.
private val miscGroupIds = setOf("misc", "device")

internal fun List<SettingsGroupRegistration>.prioritized(page: SettingsPageId): List<SettingsGroupRegistration> {
    val groupOrder =
        when (page) {
            SettingsPageId.APPEARANCE -> {
                listOf(
                    "theme",
                    "playerAppearance",
                    "desktopPlayerAppearance",
                    "tabs",
                    "desktopLayouts",
                    "gestures",
                    "displayDensity",
                )
            }

            SettingsPageId.PLAYER -> {
                listOf("audio", "queue", "video", "cast", "crossfade", "device")
            }

            SettingsPageId.LYRICS -> {
                listOf("behavior", "display", "accessibility", "lyricsAdvanced", "alignment")
            }

            SettingsPageId.CONTENT -> {
                listOf("localization", "filtering", "homeSections", "autoPlaylists", "artistDisplay", "artistSources")
            }

            SettingsPageId.PRIVACY -> {
                listOf("history", "blocklists", "diagnostics")
            }

            SettingsPageId.PLAYER_STYLE -> {
                listOf("layout", "background", "progress")
            }

            SettingsPageId.PLAYER_ARTWORK -> {
                listOf("animatedCovers", "sources", "youtubeCanvas", "artistArtwork")
            }

            else -> {
                emptyList()
            }
        }
    return sortedWith(
        compareBy(
            { it.id in miscGroupIds },
            { groupOrder.indexOf(it.id).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE },
        ),
    ).map { group ->
        val itemOrder =
            when (page to group.id) {
                SettingsPageId.APPEARANCE to "theme" -> {
                    listOf(
                        "themeMode",
                        "autoPureBlack",
                        "materialYou",
                        "dynamicTheme",
                        "themeColor",
                        "paletteStyle",
                        "fonts",
                        "appIcon",
                    )
                }

                SettingsPageId.APPEARANCE to "tabs" -> {
                    listOf(
                        "defaultOpenTab",
                        "showHomeTab",
                        "showSearchTab",
                        "showLibraryTab",
                        "slimNavigation",
                        "forceBottomNavBar",
                        "voiceSearch",
                    )
                }

                SettingsPageId.APPEARANCE to "desktopPlayerAppearance" -> {
                    listOf(
                        "playerType",
                        "roundedPlayButton",
                        "showPlayerCastButton",
                        "musicVideoPlaybackEnabled",
                        "showPlayerVideoButton",
                        "musicVideoQuality",
                        "playerArtwork",
                        "cropAlbumArt",
                        "sliderStyle",
                        "sliderThickness",
                        "playerBackground",
                        "swapPlayerControls",
                    )
                }

                SettingsPageId.PLAYER to "audio" -> {
                    listOf(
                        "audioQuality",
                        "audioNormalization",
                        "loudnessLevel",
                        "seekDuration",
                        "playbackSpeed",
                        "sponsorBlockEnabled",
                        "skipSilence",
                        "skipSilenceInstant",
                        "autoSkipOnError",
                        "playbackPitch",
                        "varispeed",
                        "audioTrackPlaybackParams",
                    )
                }

                SettingsPageId.PLAYER to "queue" -> {
                    listOf(
                        "autoLoadMore",
                        "autoDownloadOnLike",
                        "persistentQueue",
                        "promptContinuePlayback",
                        "rememberShuffleRepeat",
                        "persistentShuffle",
                        "preventDuplicates",
                    )
                }

                SettingsPageId.CONTENT to "localization" -> {
                    listOf("appLanguage", "contentLanguage", "contentCountry")
                }

                SettingsPageId.CONTENT to "filtering" -> {
                    listOf(
                        "hideExplicit",
                        "hideVideoSongs",
                        "hideNonMusicalVideos",
                        "hidePodcasts",
                        "blockAiArtists",
                        "hideShortSongs",
                        "minimumDuration",
                        "explicitOnly",
                    )
                }

                SettingsPageId.LYRICS to "behavior" -> {
                    listOf("showLyricsOnPlayer", "lyricsAutoScroll", "lyricsClickToSeek", "hideStatusBar")
                }

                SettingsPageId.LYRICS to "display" -> {
                    listOf("lyricsTextSize", "lyricsAnimation", "lyricsLineSpacing", "subtitleTextSize")
                }

                SettingsPageId.LYRICS to "accessibility" -> {
                    listOf("lyricsPlusLighter")
                }

                SettingsPageId.PRIVACY to "history" -> {
                    listOf(
                        "pauseListenHistory",
                        "pauseSearchHistory",
                        "hideRecentSearches",
                        "clearSearchHistory",
                        "hiddenItems",
                        "blockScreenshots",
                        "historyPlaylists",
                        "historyDuration",
                        "queueOfflineHistory",
                    )
                }

                SettingsPageId.FONTS to "fonts" -> {
                    listOf("importFont", "resetFont")
                }

                SettingsPageId.PLAYER_STYLE to "layout" -> {
                    listOf(
                        "playerType",
                        "playerThumbnailStyle",
                        "roundedPlayButton",
                        "immersivePlayer",
                        "showPlayerCastButton",
                        // Keep the video toggle next to the setting it depends on.
                        "musicVideoPlaybackEnabled",
                        "showPlayerVideoButton",
                        "musicVideoQuality",
                    )
                }

                SettingsPageId.LYRICS_AI_TRANSLATION to "runtime" -> {
                    listOf(
                        "translationEnabled",
                        "targetLanguage",
                        "activationMode",
                        "translationMode",
                    )
                }

                else -> {
                    emptyList()
                }
            }
        group.copy(items = group.items.sortedBy { itemOrder.indexOf(it.id).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE })
    }
}
