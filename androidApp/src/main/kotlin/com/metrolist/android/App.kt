/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.core.content.edit
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.chuckerteam.chucker.api.ChuckerCollector
import com.chuckerteam.chucker.api.ChuckerInterceptor
import com.chuckerteam.chucker.api.RetentionManager
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.di.appModule
import com.metrolist.android.locale.AppLocale
import com.metrolist.android.onboarding.LegacyInstallMigration
import com.metrolist.android.onboarding.OnboardingManager
import com.metrolist.android.onboarding.shouldApplyTvContinuePlaybackDefault
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.DownloadService
import com.metrolist.android.playback.MusicService
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.playlistimport.AndroidPlaylistImportNotifier
import com.metrolist.android.spotifyimport.androidSpotifyImportManager
import com.metrolist.android.update.AppUpdateManager
import com.metrolist.android.utils.AppIcon
import com.metrolist.android.utils.CrashHandler
import com.metrolist.android.utils.IconUtils
import com.metrolist.android.utils.SentryManager
import com.metrolist.android.utils.createAppImageLoader
import com.metrolist.android.utils.isAndroidTv
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.discord.DiscordTokenStore
import com.metrolist.shared.listentogether.network.isAllowedListenTogetherServerUrl
import com.metrolist.shared.network.AndroidNetworkInspector
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.state.coreModule
import com.metrolist.shared.youtube.di.sharedModule
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import com.metrolist.shared.youtube.playback.PreprocessedPlayerCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import timber.log.Timber

class App :
    Application(),
    SingletonImageLoader.Factory {
    lateinit var onboardingManager: OnboardingManager
        private set
    lateinit var legacyInstallMigration: LegacyInstallMigration
        private set

    var hadLegacyInstallationAtStartup: Boolean = false
        private set

    companion object {
        private const val TAG = "App"
        private const val CHUCKER_DATABASE_NAME = "chucker.db"
        private const val CHUCKER_STORAGE_PREFERENCES = "metrolist_chucker_storage"
        private const val CHUCKER_STORAGE_VERSION_KEY = "version"
        private const val CHUCKER_STORAGE_VERSION = 3
        lateinit var instance: App
            private set

        private var startupUpdateCheckClaimed = false

        @Synchronized
        fun claimStartupUpdateCheck(): Boolean {
            if (startupUpdateCheckClaimed) return false
            startupUpdateCheckClaimed = true
            return true
        }
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocale.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        val appStart = SystemClock.elapsedRealtime()
        instance = this
        AndroidContextProvider.applicationContext = applicationContext
        SongLikeState.initialize()
        AppLocale.sync(this)
        onboardingManager = OnboardingManager(this)
        legacyInstallMigration = LegacyInstallMigration(this)
        hadLegacyInstallationAtStartup = legacyInstallMigration.hasLegacyInstallation()
        applyTvContinuePlaybackDefault()
        if (hadLegacyInstallationAtStartup) Settings.shared.migrateLegacyV13AccountSettings()
        setPlaybackServicesEnabled(onboardingManager.isComplete)
        migrateTelemetryConsent()
        migrateCleartextIntegrations()

        // Install the local crash UI before Sentry so Sentry can wrap and flush the handler chain.
        CrashHandler.install(this)
        if (onboardingManager.isComplete) SentryManager.initialize(this)
        migrateChuckerStorage()
        val chuckerInterceptor =
            ChuckerInterceptor
                .Builder(this)
                .collector(
                    ChuckerCollector(
                        context = this,
                        retentionPeriod = RetentionManager.Period.ONE_HOUR,
                    ),
                ).maxContentLength(16L * 1024L)
                .redactHeaders("Authorization", "Cookie", "Set-Cookie", "Client-Token", "X-CSRF-Token")
                .build()
        AndroidNetworkInspector.install(NetworkInspectorBypassInterceptor(chuckerInterceptor))
        AuthManager().restorePersistedSession()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        DiscordTokenStore.init(this)
        DiscordRpcManager.init(GlobalYouTube.client)
        CoroutineScope(Dispatchers.IO).launch {
            androidSpotifyImportManager.restorePersistedSession()
        }

        val koinStart = SystemClock.elapsedRealtime()
        startKoin {
            androidContext(this@App)
            modules(coreModule, sharedModule, appModule)
        }
        Timber.tag(TAG).d("Koin init complete elapsed=%dms", SystemClock.elapsedRealtime() - koinStart)
        get<CoroutineScope>().launch(start = CoroutineStart.UNDISPATCHED) {
            val cache = PreprocessedPlayerCache(cacheDir.resolve("ejs"))
            get<YouTubeCipherService>().setPreprocessedPlayerCache(cache::read, cache::write)
        }

        IconUtils.setIcon(this, AppIcon.fromPreference(Settings.shared.appIcon))

        get<CoroutineScope>().launch {
            BlockedContent.refreshAiSlopBlocklist()
        }
        if (onboardingManager.isComplete) startDatabaseDependentServices()

        val channel =
            NotificationChannel(
                AppUpdateManager.CHANNEL_ID,
                getString(R.string.updates_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.updates_channel_description)
            }
        val downloadChannel =
            NotificationChannel(
                SongDownloadManager.CHANNEL_ID,
                getString(R.string.downloads),
                NotificationManager.IMPORTANCE_LOW,
            )
        val downloadCompletionChannel =
            NotificationChannel(
                SongDownloadManager.COMPLETION_CHANNEL_ID,
                getString(R.string.completed_downloads),
                NotificationManager.IMPORTANCE_DEFAULT,
            )

        val importChannel =
            NotificationChannel(
                AndroidPlaylistImportNotifier.CHANNEL_ID,
                getString(R.string.import_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.import_notification_channel_desc)
            }

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
        nm.createNotificationChannel(downloadChannel)
        nm.createNotificationChannel(downloadCompletionChannel)
        nm.createNotificationChannel(importChannel)

        Timber.tag(TAG).d("App onCreate complete elapsed=%dms", SystemClock.elapsedRealtime() - appStart)
    }

    private fun migrateCleartextIntegrations() {
        if (!isAllowedListenTogetherServerUrl(Settings.shared.listenTogetherServerUrl)) {
            Settings.shared.listenTogetherServerUrl = Settings.DEFAULT_LISTEN_TOGETHER_SERVER_URL
        }
        Settings.shared.listenTogetherCustomServers =
            Settings.shared.listenTogetherCustomServers
                .lineSequence()
                .filter(::isAllowedListenTogetherServerUrl)
                .joinToString("\n")
    }

    private fun migrateTelemetryConsent() {
        val preferences = getSharedPreferences("metrolist_security_migrations", MODE_PRIVATE)
        if (!preferences.getBoolean("telemetry_consent_v1", false)) {
            Settings.shared.sentryEnabled = false
            preferences.edit().putBoolean("telemetry_consent_v1", true).apply()
        }
    }

    private fun applyTvContinuePlaybackDefault() {
        val preferences = getSharedPreferences("metrolist_onboarding", MODE_PRIVATE)
        val applied = preferences.getBoolean("tv_continue_playback_default_v1", false)
        if (
            shouldApplyTvContinuePlaybackDefault(
                isTv = isAndroidTv(),
                hasLegacyInstallation = hadLegacyInstallationAtStartup,
                onboardingComplete = onboardingManager.isComplete,
                migrationApplied = applied,
            )
        ) {
            Settings.shared.promptContinuePlayback = true
            preferences.edit().putBoolean("tv_continue_playback_default_v1", true).apply()
        }
    }

    fun completeOnboarding(sendCrashReports: Boolean) {
        Settings.shared.sentryEnabled = sendCrashReports
        onboardingManager.complete()
        setPlaybackServicesEnabled(true)
        SentryManager.initialize(this)
        startDatabaseDependentServices()
    }

    private fun setPlaybackServicesEnabled(enabled: Boolean) {
        val state =
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        listOf(MusicService::class.java, DownloadService::class.java).forEach { service ->
            packageManager.setComponentEnabledSetting(
                ComponentName(this, service),
                state,
                PackageManager.DONT_KILL_APP,
            )
        }
    }

    internal fun restoreDeviceConnectIfEnabled() {
        val canUseLocalNetwork = AndroidDeviceConnect.canUseLocalNetwork(this)
        get<CoroutineScope>().launch {
            AndroidDeviceConnect.manager.restoreIfEnabled(applicationContext, canUseLocalNetwork)
        }
    }

    private fun startDatabaseDependentServices() {
        SongMetadataState.bind(get<MusicDatabase>(), get<CoroutineScope>())
        get<CoroutineScope>().launch { get<AudioCacheManager>().reconcileStorage() }
        get<CoroutineScope>().launch { get<SongDownloadManager>().syncTrackedPlaylists() }
        get<CoroutineScope>().launch {
            SongLikeState.newLikes.collect { song ->
                if (Settings.shared.autoDownloadOnLike) get<SongDownloadManager>().download(song)
            }
        }
        if (get<SongDownloadManager>().hasRunnableDownloads()) DownloadService.start(this)
    }

    private fun migrateChuckerStorage() {
        val preferences = getSharedPreferences(CHUCKER_STORAGE_PREFERENCES, MODE_PRIVATE)
        if (preferences.getInt(CHUCKER_STORAGE_VERSION_KEY, 0) >= CHUCKER_STORAGE_VERSION) return

        val databaseExists = getDatabasePath(CHUCKER_DATABASE_NAME).exists()
        if (!databaseExists || deleteDatabase(CHUCKER_DATABASE_NAME)) {
            preferences.edit { putInt(CHUCKER_STORAGE_VERSION_KEY, CHUCKER_STORAGE_VERSION) }
        }
    }

    override fun newImageLoader(context: Context): ImageLoader = createAppImageLoader(context)
}

private class NetworkInspectorBypassInterceptor(
    private val delegate: Interceptor,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val url = chain.request().url
        if (shouldBypassNetworkInspector(url.host, url.encodedPath)) {
            return chain.proceed(chain.request())
        }
        return delegate.intercept(chain)
    }
}

internal fun shouldBypassNetworkInspector(
    host: String,
    encodedPath: String,
): Boolean {
    val isYouTube = host == "youtube.com" || host.endsWith(".youtube.com") || host == "s.youtube.com"
    val isGoogleVideo = host == "googlevideo.com" || host.endsWith(".googlevideo.com")
    val containsSpotifyToken =
        host == "clienttoken.spotify.com" ||
            (host == "open.spotify.com" && encodedPath == "/api/token")
    return isYouTube || isGoogleVideo || containsSpotifyToken
}
