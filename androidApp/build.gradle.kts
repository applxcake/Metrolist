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
        require(apks.isNotEmpty()) { "No APKs found" }
        apks.forEach { file ->
            ZipFile(file).use { apk ->
                require(apk.getEntry(resourcePath.get()) != null) {
                    "Compose string resources are missing from ${file.name}"
                }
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

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
        vendor.set(JvmVendorSpec.ADOPTIUM)
    }
}

val sentryAuthToken = providers.environmentVariable("SENTRY_AUTH_TOKEN").filter(String::isNotBlank)
val appVersion = providers.gradleProperty("appVersion").get()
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
    ignoredBuildTypes.set(setOf("debug", "benchmark"))
    tracingInstrumentation.enabled.set(false)
    org.set("metrolistgroup")
    projectName.set("metrolist-kmp")
    authToken.set(sentryAuthToken)
}

android {
    namespace = "com.metrolist.android"
    compileSdk = 37
    ndkVersion = libs.versions.androidNdk.get()

    bundle {
        language {
            enableSplit = false
        }
    }

    splits.abi {
        isEnable = providers.gradleProperty("androidAbiSplits").map(String::toBoolean).getOrElse(false)
        reset()
        include("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
        isUniversalApk = true
    }

    defaultConfig {
        applicationId = "com.metrolist.music"
        minSdk = 28
        targetSdk = 37
        versionCode = 200 // high version code, since legacy android operates on <200 version codes
        versionName = appVersion

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        buildConfigField("Long", "DISCORD_APP_ID", "1447278780795064401L")
        buildConfigField("String", "BUNDLED_LANGUAGE_TAGS", "\"${bundledLanguageTags.joinToString(",")}\"")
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
            ndk.debugSymbolLevel = "FULL"
            // MaterialKolor's Kotlin APIs are called directly; no reflective entry points.
            optimization.keepRules { ignoreFrom("com.materialkolor:material-kolor-android:5.0.1") }
            applicationIdSuffix = ".kmp"
            manifestPlaceholders["appLabel"] = "Metrolist KMP"
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (hasReleaseSigning) signingConfigs["release"] else null
        }
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            isDebuggable = false
            isProfileable = true
            matchingFallbacks += "release"
        }
        debug {
            // required for debugging, DO NOT CHANGE
            applicationIdSuffix = ".debug"
            manifestPlaceholders["appLabel"] = "Metrolist KMP Debug"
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
        getByName("benchmark") {
            kotlin.srcDir("src/release/kotlin")
            manifest.srcFile("src/release/AndroidManifest.xml")
        }
    }

    packaging {
        // Smaller downloadable APKs, at the cost of ART extracting DEX on installation.
        dex.useLegacyPackaging = true
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/io.netty.versions.properties"
            excludes += "META-INF/CONTRIBUTORS.md"
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/*kuromoji*"
            excludes += "lib/**"
            excludes += "google/protobuf/*.proto"
        }

        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols +=
                setOf(
                    "**/libandroidx.graphics.path.so",
                    "**/libdatastore_shared_counter.so",
                    "**/libsentry-android.so",
                    "**/libsentry.so",
                )
        }
    }

    lint {
        baseline = file("lint-baseline.xml")
        // Android lint cannot resolve Compose Multiplatform variants or generated resource accessors from :shared.
        disable += "MissingTranslation"
        disable += "MissingQuantity"
        disable += "PluralsCandidate"
        disable += "UnusedResources"
    }
}

val composeStringsResource =
    "assets/composeResources/com.metrolist.shared.generated.resources/values/strings.commonMain.cvr"

listOf("debug", "release", "benchmark").forEach { variant ->
    val verification =
        tasks.register<VerifyComposeResourcesTask>("verify${variant.replaceFirstChar(Char::uppercaseChar)}ComposeResources") {
            apkDirectory.set(layout.buildDirectory.dir("outputs/apk/$variant"))
            resourcePath.set(composeStringsResource)
        }
    tasks.configureEach {
        if (name == "assemble${variant.replaceFirstChar(Char::uppercaseChar)}") finalizedBy(verification)
    }
}

// BuildType.initWith does not inherit variant-specific dependencies.
configurations["benchmarkImplementation"].extendsFrom(configurations["releaseImplementation"])

// The embedded server uses lambda modules with reload disabled, never reflective modules.
configurations
    .matching {
        it.name in setOf("debugRuntimeClasspath", "releaseRuntimeClasspath", "benchmarkRuntimeClasspath")
    }.configureEach {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-reflect")
    }

dependencies {
    implementation(project(":shared"))

    // Core Android / Compose
    implementation(libs.activity)
    implementation(libs.lifecycle.process)
    implementation(libs.material3)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)

    // Dependency Injection
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)

    // Media Playback
    implementation(libs.media3.common)
    implementation(libs.media3.exoplayer)
    implementation(project(":opusDecoder"))
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource)
    implementation(libs.media3.ui)

    // Image Loading
    implementation(libs.coil)
    implementation(libs.coil.network.okhttp)

    // Database & Storage
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.datastore)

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
    implementation(libs.okhttp)
    implementation(libs.markdown.renderer)
    implementation(libs.markdown.renderer.m3)
    implementation(libs.markdown.renderer.coil3)
    implementation(libs.splashscreen)

    releaseImplementation(libs.sentry.android.ndk)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.junit4)
    testImplementation(libs.junit4)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:${libs.versions.kotlinxCoroutines.get()}")
    debugImplementation(libs.chucker)
    releaseImplementation(libs.chucker.no.op)

    coreLibraryDesugaring(libs.desugaring)
}
