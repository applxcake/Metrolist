@file:Suppress("UnstableApiUsage")

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.TaskAction
import java.util.Locale
import java.util.zip.ZipFile

abstract class VerifyComposeResourcesTask : DefaultTask() {
    @get:InputDirectory
    abstract val apkDirectory: DirectoryProperty

    @get:Input
    abstract val resourcePath: Property<String>

    @TaskAction
    fun verify() {
        val apks =
            apkDirectory
                .get()
                .asFile
                .listFiles { file -> file.extension == "apk" }
                .orEmpty()
        require(apks.size == 1) { "Expected one APK, found ${apks.size}" }
        ZipFile(apks.single()).use { apk ->
            require(apk.getEntry(resourcePath.get()) != null) {
                "Compose string resources are missing from ${apks.single().name}"
            }
        }
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.ksp)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sentry.android)
}

val sentryAuthToken = providers.environmentVariable("SENTRY_AUTH_TOKEN").filter(String::isNotBlank)
val appVersion = providers.gradleProperty("appVersion").get()
val androidCompat = providers.gradleProperty("androidCompat").map(String::toBoolean).getOrElse(false)
val bundledLanguageTags =
    rootProject
        .file("shared/src/commonMain/composeResources")
        .listFiles()
        .orEmpty()
        .asSequence()
        .filter { it.isDirectory && it.name.startsWith("values-") && it.name != "values-xml" }
        .map { directory ->
            val qualifier = directory.name.removePrefix("values-")
            val languageTag =
                if (qualifier.startsWith("b+")) {
                    qualifier.removePrefix("b+").replace('+', '-')
                } else {
                    qualifier.replace(Regex("-r(?=[A-Z]{2}(?:$|-))"), "-")
                }
            Locale.forLanguageTag(languageTag).toLanguageTag()
        }.filter { it.isNotBlank() && it != "und" }
        .distinct()
        .sorted()
        .toList()
        .also { require(it.isNotEmpty()) { "No bundled language resources were found" } }

sentry {
    includeProguardMapping.set(true)
    includeSourceContext.set(sentryAuthToken.isPresent)
    autoUploadSourceContext.set(sentryAuthToken.isPresent)
    autoUploadProguardMapping.set(sentryAuthToken.isPresent)
    uploadNativeSymbols.set(sentryAuthToken.isPresent)
    autoUploadNativeSymbols.set(sentryAuthToken.isPresent)
    additionalSourceDirsForSourceContext.set(
        setOf(
            rootProject.file("shared/src/commonMain/kotlin").absolutePath,
            rootProject.file("shared/src/androidMain/kotlin").absolutePath,
        ),
    )
    autoInstallation {
        enabled.set(false)
    }
    ignoredBuildTypes.set(setOf("debug"))
    tracingInstrumentation.enabled.set(false)
    org.set("metrolistgroup")
    projectName.set("metrolist-kmp")
    authToken.set(sentryAuthToken)
}

android {
    namespace = "com.metrolist.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.metrolist.music"
        minSdk = 23
        targetSdk = 37
        versionCode = 200 // high version code, since legacy android operates on <200 version codes
        versionName = appVersion

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        buildConfigField("Long", "DISCORD_APP_ID", "1447278780795064401L")
        buildConfigField("String", "BUNDLED_LANGUAGE_TAGS", "\"${bundledLanguageTags.joinToString(",")}\"")
        buildConfigField("Boolean", "USE_NATIVE_AUDIO_ENGINE", (!androidCompat).toString())
    }

    val keystorePath = System.getenv("KEYSTORE_PATH") ?: ""
    val storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
    val keyAliasName = System.getenv("KEY_ALIAS") ?: ""
    val keyPasswordVal = System.getenv("KEY_PASSWORD") ?: ""

    val hasReleaseSigning =
        keystorePath.isNotBlank() &&
            storePassword.isNotBlank() &&
            keyAliasName.isNotBlank() &&
            keyPasswordVal.isNotBlank()

    if (hasReleaseSigning) {
        signingConfigs {
            create("release")
        }
        val releaseConfig = signingConfigs["release"]
        releaseConfig.storeFile = File(keystorePath)
        releaseConfig.storePassword = storePassword
        releaseConfig.keyAlias = keyAliasName
        releaseConfig.keyPassword = keyPasswordVal
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            applicationIdSuffix = ".kmp"
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (hasReleaseSigning) signingConfigs["release"] else null

            ndk {
                abiFilters.clear()
                if (!androidCompat) abiFilters.add("arm64-v8a")
            }
        }
        debug {
            // required for debugging, DO NOT CHANGE
            applicationIdSuffix = ".debug"

            ndk {
                abiFilters.clear()
                if (!androidCompat) abiFilters.add("arm64-v8a")
            }
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        getByName("main").res.directories.add(rootProject.file("shared/src/commonMain/composeResources").absolutePath)
    }

    dynamicFeatures += ":romanizer"

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/io.netty.versions.properties"
            excludes += "META-INF/CONTRIBUTORS.md"
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/*kuromoji*"
            excludes += "lib/**"
        }

        jniLibs {
            excludes += "**/libavdevice.so"
            excludes += "**/libavfilter.so"
            excludes += "**/libpostproc.so"

            excludes += "**/libjniavdevice.so"
            excludes += "**/libjniavfilter.so"
            excludes += "**/libjnipostproc.so"

            excludes += "**/lib/arm64-v8a/ffmpeg"
            excludes += "**/lib/arm64-v8a/ffprobe"
            excludes += "**/lib/x86_64/ffmpeg"
            excludes += "**/lib/x86_64/ffprobe"

            useLegacyPackaging = true
        }
    }

    lint {
        baseline = file("lint-baseline.xml")
        // Android lint cannot resolve the localized Compose Multiplatform resource variants from :shared.
        disable += "MissingTranslation"
    }
}

val composeStringsResource =
    "assets/composeResources/com.metrolist.shared.generated.resources/values/strings.commonMain.cvr"

listOf("debug", "release").forEach { variant ->
    val verification =
        tasks.register<VerifyComposeResourcesTask>("verify${variant.replaceFirstChar(Char::uppercaseChar)}ComposeResources") {
            apkDirectory.set(layout.buildDirectory.dir("outputs/apk/$variant"))
            resourcePath.set(composeStringsResource)
        }
    tasks.configureEach {
        if (name == "assemble${variant.replaceFirstChar(Char::uppercaseChar)}") finalizedBy(verification)
    }
}

dependencies {
    implementation(project(":shared"))

    // Core Android / Compose
    implementation(libs.activity)
    implementation(libs.appcompat)
    implementation(libs.material3)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)

    // Dependency Injection
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)

    // Media Playback
    implementation(libs.media3.common)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource)
    implementation(libs.media3.ui)

    // Image Loading
    implementation(libs.coil)
    implementation(libs.coil.svg)
    implementation(libs.coil.network.okhttp)

    // Database & Storage
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore)
    implementation(libs.sqlite.bundled)

    // UI Utilities
    implementation(libs.palette)
    implementation(libs.materialKolor)
    implementation(libs.shimmer)
    implementation(libs.compose.reorderable)

    implementation(libs.timber)
    implementation(libs.coroutines.guava)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.websockets)
    implementation(libs.ktor.server.cio)
    implementation(libs.okhttp)
    implementation(libs.browser)
    implementation(libs.markdown.renderer)
    implementation(libs.markdown.renderer.m3)
    implementation(libs.markdown.renderer.coil3)
    implementation(libs.splashscreen)
    implementation(libs.playDelivery)

    releaseImplementation(libs.sentry.android.ndk)

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.junit4)
    testImplementation(libs.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.chucker)
    releaseImplementation(libs.chucker.no.op)

    coreLibraryDesugaring(libs.desugaring)
}
