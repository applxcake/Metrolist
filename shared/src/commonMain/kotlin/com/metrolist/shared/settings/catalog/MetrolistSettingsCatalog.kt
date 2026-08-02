package com.metrolist.shared.settings.catalog

import com.metrolist.shared.settings.Settings

/** Shared registrations used by platform settings screens. Text is resolved by each platform. */
object MetrolistSettingsCatalog {
    val content: SettingsCatalog =
        settingsCatalog {
            page("content", "settings.content.title") {
                group("artistDisplay", "settings.content.artistDisplay") {
                    switch("showArtistSubscriberCount", "settings.content.showSubscriberCount") {
                        description("settings.content.showSubscriberCount.description")
                        keywords("artist", "subscriber", "display")
                        boundBoolean(
                            read = { Settings.shared.showArtistSubscriberCount },
                            write = { Settings.shared.showArtistSubscriberCount = it },
                        )
                    }
                    switch("showMonthlyListeners", "settings.content.showMonthlyListeners") {
                        description("settings.content.showMonthlyListeners.description")
                        keywords("artist", "monthly", "listeners", "display")
                        boundBoolean(
                            read = { Settings.shared.showMonthlyListeners },
                            write = { Settings.shared.showMonthlyListeners = it },
                        )
                    }
                }
            }
        }
}
