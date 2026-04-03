package com.metrolist.music.constants

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import com.metrolist.music.utils.rememberPreference
import com.metrolist.shared.constants.useGoogleSans

data class Preferences(
    val contentLanguage: MutableState<String>,
    val contentCountry: MutableState<String>,
    val hideExplicit: MutableState<Boolean>,
    val hideVideoSongs: MutableState<Boolean>,
    val showArtistDescription: MutableState<Boolean>,
    val showArtistSubscriberCount: MutableState<Boolean>,
    val showMonthlyListeners: MutableState<Boolean>,
    val randomizeHomeOrder: MutableState<Boolean>,
    val enableHighRefreshRate: MutableState<Boolean>,
    val dynamicTheme: MutableState<Boolean>,
    val pureBlack: MutableState<Boolean>,
    val pureBlackMiniPlayer: MutableState<Boolean>,
    val hidePlayerThumbnail: MutableState<Boolean>,
    val cropAlbumArt: MutableState<Boolean>,
    val sliderStyle: MutableState<String>,
    val useGoogleSans: MutableState<Boolean>,
    val pauseListenHistory: MutableState<Boolean>,
    val pauseSearchHistory: MutableState<Boolean>,
    val disableScreenshot: MutableState<Boolean>,
    val developerMode: MutableState<Boolean>,
    val proxyEnabled: MutableState<Boolean>,
    val enableSongCache: MutableState<Boolean>,
    val maxSongCacheSize: MutableState<Int>,
    val maxImageCacheSize: MutableState<Int>,
    val audioQuality: MutableState<String>,
    val audioOffload: MutableState<Boolean>,
    val persistentQueue: MutableState<Boolean>,
    val persistentShuffleAcrossQueues: MutableState<Boolean>,
    val rememberShuffleAndRepeat: MutableState<Boolean>,
    val showLyrics: MutableState<Boolean>,
    val seekExtraSeconds: MutableState<Boolean>,
    val pauseOnMute: MutableState<Boolean>,
)

/* TODO: some of the options here including the screens that use it don't really work */
@Composable
fun getPreferences(): Preferences = Preferences(
    rememberPreference(ContentLanguageKey, "en"),
    rememberPreference(ContentCountryKey, "US"),
    rememberPreference(HideExplicitKey, false),
    rememberPreference(HideVideoSongsKey, false),
    rememberPreference(ShowArtistDescriptionKey, true),
    rememberPreference(ShowArtistSubscriberCountKey, true),
    rememberPreference(ShowMonthlyListenersKey, true),
    rememberPreference(RandomizeHomeOrderKey, false),
    rememberPreference(EnableHighRefreshRateKey, false),
    rememberPreference(DynamicThemeKey, true),
    rememberPreference(PureBlackKey, false),
    rememberPreference(PureBlackMiniPlayerKey, false),
    rememberPreference(HidePlayerThumbnailKey, false),
    rememberPreference(CropAlbumArtKey, false),
    rememberPreference(SliderStyleKey, "DEFAULT"),
    rememberPreference(useGoogleSans, false),
    rememberPreference(PauseListenHistoryKey, false),
    rememberPreference(PauseSearchHistoryKey, false),
    rememberPreference(DisableScreenshotKey, false),
    rememberPreference(DeveloperModeKey, false),
    rememberPreference(ProxyEnabledKey, false),
    rememberPreference(EnableSongCacheKey, true),
    rememberPreference(MaxSongCacheSizeKey, 1024),
    rememberPreference(MaxImageCacheSizeKey, 512),
    rememberPreference(AudioQualityKey, "AUTO"),
    rememberPreference(AudioOffload, false),
    rememberPreference(PersistentQueueKey, true),
    rememberPreference(PersistentShuffleAcrossQueuesKey, false),
    rememberPreference(RememberShuffleAndRepeatKey, true),
    rememberPreference(ShowLyricsKey, true),
    rememberPreference(SeekExtraSeconds, false),
    rememberPreference(PauseOnMute, false)
)