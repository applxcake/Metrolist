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

# Koin DI - uses reflection for bean definition lookup
-keep class org.koin.core.** { *; }
-keep class org.koin.android.** { *; }
-keep class org.koin.androidx.compose.** { *; }
-keepclassmembers class * {
    @org.koin.core.annotation.Single <init>(...);
    @org.koin.core.annotation.Factory <init>(...);
}

# Keep app classes registered with Koin DI
-keep class com.metrolist.android.viewmodels.** { *; }
-keep class com.metrolist.shared.repository.** { *; }
-keep class com.metrolist.shared.state.** { *; }
-keep class com.metrolist.shared.youtube.** { *; }
-keep class com.metrolist.android.playback.** { *; }
-keep class com.metrolist.android.utils.CrashHandler { *; }

# Keep classes used with enumEntries() reflection
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Ktor client - keep engine selection and platform-specific classes
-keep class io.ktor.client.engine.** { *; }
-dontwarn io.ktor.client.plugins.websocket.**
