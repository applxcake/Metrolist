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

# Keep Media3 classes - required for reflection-based instantiation
-keep class androidx.media3.** { *; }

# Keep Compose runtime classes - required for reflection and composition
-keep class androidx.compose.runtime.** { *; }
-keep class androidx.compose.ui.platform.** { *; }

# Keep Kotlin coroutines internals
-keep class kotlinx.coroutines.internal.** { *; }
-keep class kotlinx.coroutines.android.** { *; }

# Keep Koin DI classes
-keep class org.koin.** { *; }

# Keep Room entities and DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep serialization classes
-keep class * implements kotlinx.serialization.Serializable { *; }

# Keep Ktor client internals
-keep class io.ktor.client.** { *; }

# Keep QuickJS classes
-keep class io.github.dokar3.quickjs.** { *; }

# Keep Timber
-keep class timber.log.Timber { *; }
