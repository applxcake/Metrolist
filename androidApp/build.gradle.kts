@file:Suppress("UnstableApiUsage")

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.ksp)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sentry.android)
}

val sentryAuthToken = providers.environmentVariable("SENTRY_AUTH_TOKEN").filter(String::isNotBlank)
val appVersion = providers.gradleProperty("appVersion").get()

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

        androidResources.localeFilters += listOf("en")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        buildConfigField("Long", "DISCORD_APP_ID", "1447278780795064401L")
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
        }
        debug {
            // required for debugging, DO NOT CHANGE
            applicationIdSuffix = ".debug"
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/io.netty.versions.properties"
        }
    }

    lint {
        baseline = file("lint-baseline.xml")
    }
}

// Protobuf compilation: generate Java classes from listentogether.proto
val protocConfiguration =
    configurations.detachedConfiguration(
        dependencies.create(
            "com.google.protobuf:protoc:${libs.versions.protobufJava.get()}:" +
                org.gradle.internal.os.OperatingSystem.current().let { os ->
                    val arch = System.getProperty("os.arch").lowercase()
                    when {
                        os.isWindows -> "windows-x86_64"
                        os.isMacOsX -> "osx-" + if (arch.contains("aarch64") || arch.contains("arm64")) "aarch_64" else "x86_64"
                        else -> "linux-" + if (arch.contains("aarch64") || arch.contains("arm64")) "aarch_64" else "x86_64"
                    }
                } + "@exe",
        ),
    )

val generateProto =
    tasks.register<Exec>("generateProto") {
        val protoSourceDir = rootProject.file("metroproto")
        val outputDir =
            layout.buildDirectory
                .dir("generated/source/proto/main/java")
                .get()
                .asFile

        inputs.file(protoSourceDir.resolve("listentogether.proto"))
        outputs.dir(outputDir)

        val protocPath = protocConfiguration.singleFile.absolutePath
        File(protocPath).setExecutable(true)

        commandLine(
            protocPath,
            "--java_out=$outputDir",
            "--proto_path=$protoSourceDir",
            "$protoSourceDir/listentogether.proto",
        )

        doFirst {
            outputDir.mkdirs()
        }
    }

// Wire proto generation into the Android build
val protoOutputDir =
    layout.buildDirectory
        .dir("generated/source/proto/main/java")
        .get()
        .asFile
android.sourceSets.getByName("main") {
    java.directories.add(protoOutputDir.absolutePath)
}
// Ensure proto generation runs before any compilation task
// that may use the generated Java proto source files
tasks.named("preBuild") {
    dependsOn(generateProto)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.protobuf.java)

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
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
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
    implementation(libs.shimmer)
    implementation(libs.palette)
    implementation(libs.materialKolor)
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

    releaseImplementation(libs.sentry.android.ndk)

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.junit4)
    testImplementation(libs.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.chucker)
    releaseImplementation(libs.chucker.no.op)

    coreLibraryDesugaring(libs.desugaring)
}
