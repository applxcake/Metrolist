import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.ksp)
}

kotlin {
    // Standard KMP configuration for Android
    android {
        namespace = "com.metrolist.shared"
        compileSdk = 37
        minSdk = 26
    }

    jvm("desktop")

    jvmToolchain(21)

    sourceSets {
        all {
            languageSettings.optIn("kotlin.RequiresOptIn")
            languageSettings.optIn("kotlin.ExperimentalStdlibApi")
        }
        val commonMain by getting {
            dependencies {
                // Explicit compose dependencies (replacing deprecated shorthand properties)
                implementation(libs.runtime)
                implementation(libs.foundation)
                implementation(libs.material)
                implementation(libs.material3)
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.json)

                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.datetime)

                implementation(libs.datastore)

                // Room KMP
                implementation(libs.room.runtime)
                implementation(libs.sqlite.bundled)

                // QuickJS for cipher deobfuscation
                implementation(libs.quickjs.kt)

                // Koin DI
                implementation(libs.koin.core)

                // Multiplatform Settings (KMP preferences)
                api(libs.multiplatform.settings)
                implementation(libs.multiplatform.settings.datastore)
                implementation(libs.multiplatform.settings.no.arg)

                // MaterialKolor for dynamic theming
                implementation(libs.materialKolor)

                implementation(libs.coil)
                implementation(libs.coil.network.ktor3)
            }
        }
        val androidMain by getting {
            dependencies {
                implementation(libs.multiplatform.settings.coroutines)
                api(libs.room.runtime)
                implementation(libs.appcompat)
                implementation(libs.activity)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.ktor.client.encoding)
                implementation(libs.koin.android)
                implementation(libs.timber)
            }
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.room.runtime)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.ktor.client.encoding)
                implementation(libs.jna)
                implementation(libs.jna.platform)
                implementation(libs.gstreamer)
                implementation(libs.dbusJavaCore)
                implementation(libs.dbusJavaTransportNativeUnix)
                implementation("de.swiesend:secret-service:2.0.1-alpha")

                // No-arg Settings for Desktop (uses java.util.prefs)
                implementation(libs.multiplatform.settings.no.arg)
            }
        }
    }

    targets.all {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    freeCompilerArgs.add("-Xexpect-actual-classes")
                }
            }
        }
    }
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

// Generate a Config file for Last.FM API keys
val generateBuildConfig by tasks.registering {
    val outputDir =
        layout.buildDirectory
            .dir("generated/source/config/main/kotlin")
            .get()
            .asFile

    val lastFmKeyProvider =
        providers
            .gradleProperty("LASTFM_API_KEY")
            .filter { it.isNotEmpty() }
            .orElse(providers.environmentVariable("LASTFM_API_KEY").filter { it.isNotEmpty() })
            .orElse(localProperties.getProperty("LASTFM_API_KEY").orEmpty())
    val lastFmSecretProvider =
        providers
            .gradleProperty("LASTFM_SECRET")
            .filter { it.isNotEmpty() }
            .orElse(providers.environmentVariable("LASTFM_SECRET").filter { it.isNotEmpty() })
            .orElse(localProperties.getProperty("LASTFM_SECRET").orEmpty())
    inputs.property("lastFmKey", lastFmKeyProvider)
    inputs.property("lastFmSecret", lastFmSecretProvider)
    outputs.dir(outputDir)
    outputs.cacheIf { false }

    doLast {
        val lastFmKey = lastFmKeyProvider.get().trim()
        val lastFmSecret = lastFmSecretProvider.get().trim()

        val configFile = outputDir.resolve("com/metrolist/shared/BuildConfig.kt")
        configFile.parentFile.mkdirs()
        configFile.writeText(
            """
            package com.metrolist.shared

            object BuildConfig {
                const val LASTFM_API_KEY = "$lastFmKey"
                const val LASTFM_SECRET = "$lastFmSecret"
                const val APP_VERSION = "14.0.0-a1"
            }
            """.trimIndent(),
        )
    }
}

kotlin {
    sourceSets {
        val commonMain by getting {
            kotlin.srcDir(generateBuildConfig)
        }
    }
}

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspDesktop", libs.room.compiler)
    add("kspCommonMainMetadata", libs.room.compiler)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
