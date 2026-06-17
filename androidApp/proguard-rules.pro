# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Koin DI / Compose integration
-keep class org.koin.core.annotation.** { *; }
-keep class org.koin.mp.KoinPlatformTools { *; }
-keep class org.koin.core.context.** { *; }
-keep class org.koin.android.ext.koin.** { *; }
-keep class org.koin.compose.** { *; }
-keep class org.koin.androidx.compose.** { *; }
-keepclassmembers class * {
    @org.koin.core.annotation.Single <init>(...);
    @org.koin.core.annotation.Factory <init>(...);
}

# Keep app entry points and service/session surfaces that may be referenced indirectly
-keep class com.metrolist.android.viewmodels.** { *; }
-keep class com.metrolist.android.playback.MusicService { *; }
-keep class com.metrolist.android.utils.CrashHandler { *; }

# Keep classes used with enumEntries() reflection
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Ktor client - keep engine selection and platform-specific classes
-keep class io.ktor.client.engine.** { *; }
-dontwarn io.ktor.client.plugins.websocket.**

# Ktor debug detection references JVM-only classes unavailable on Android
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean

# Kotlin serialization payloads used by ListenTogether and API models
-keepclassmembers class kotlinx.serialization.** { *; }
-keep @kotlinx.serialization.Serializable class * { *; }

# Protobuf classes for ListenTogether
-keep class com.metrolist.music.listentogether.proto.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.protobuf.**

# Discord RPC
-keep class com.metrolist.android.discord.DiscordRpcManager { *; }
-keep class com.metrolist.android.discord.DiscordTokenStore { *; }
-keep class com.metrolist.android.discord.DiscordTokenStore$AesKeystore { *; }
