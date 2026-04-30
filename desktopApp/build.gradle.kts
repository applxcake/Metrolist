import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.Properties

val platformClassifier =
    org.gradle.internal.os.OperatingSystem.current().let { os ->
        val arch = System.getProperty("os.arch").lowercase()
        val classifier =
            when {
                os.isWindows -> "win"
                os.isMacOsX -> if (arch.contains("aarch64") || arch.contains("arm64")) "mac-aarch64" else "mac"
                os.isLinux -> if (arch.contains("aarch64") || arch.contains("arm64")) "linux-aarch64" else "linux"
                else -> error("Unknown OS")
            }
        classifier
    }

val platform =
    org.gradle.internal.os.OperatingSystem.current().let {
        when {
            it.isWindows -> "win"
            it.isMacOsX -> "mac"
            it.isLinux -> "linux"
            else -> error("Unknown OS")
        }
    }

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    kotlin("plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
    alias(libs.plugins.protobuf)
}

group = "com.metrolist"
version = "1.0.2"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    api("io.github.kevinnzou:compose-webview-multiplatform:2.0.3")

    implementation(libs.material.icons.extended.desktop)
    implementation(libs.material3.desktop)
    implementation(libs.ui.desktop)
    implementation(libs.foundation.desktop)
    implementation(libs.runtime.desktop)

    implementation(libs.materialKolor)

    implementation(libs.compose.reorderable)
    implementation(libs.sqlite.jdbc)
    implementation(libs.jna)
    implementation(libs.jna.platform)
    implementation(libs.discord.rpc)
    implementation(libs.gson)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.websockets)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.koin.core)

    implementation(libs.protobuf.java)
}

protobuf {
    protoc {
        artifact = libs.protoc.get().toString()
    }
}

// Generate a Config file similar to Android's BuildConfig
val generateConfig by tasks.registering {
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

        val configFile = outputDir.resolve("com/metrolist/desktop/BuildConfig.kt")
        configFile.parentFile.mkdirs()
        configFile.writeText(
            """
            package com.metrolist.desktop

            object BuildConfig {
                const val LASTFM_API_KEY = "$lastFmKey"
                const val LASTFM_SECRET = "$lastFmSecret"
                const val APP_VERSION = "1.0.1"
            }
            """.trimIndent(),
        )
    }
}

val syncExternalResources by tasks.registering(Sync::class) {
    val destination = layout.buildDirectory.dir("native-resources")
    into(destination)

    from(rootProject.file("external")) {
        include("*.dll")
        into("windows")
    }
    from(rootProject.file("external")) {
        include("*.so")
        into("linux")
    }
    from(rootProject.file("external")) {
        include("*.dylib")
        into("macos")
    }
}

tasks.withType<JavaExec>().configureEach {
    if (platform == "linux") {
        environment("LC_NUMERIC", "C")
        environment("GDK_BACKEND", "wayland")
        environment("_JAVA_AWT_WM_NONREPARENTING", "1")
        // Use OpenGL rendering to fix lag in focused/expanded player
        environment("SKIKO_RENDER_API", "OPENGL")
        // Enable Wayland support in Skiko
        environment("SKIKO_WAYLAND", "1")
    }

    jvmArgs("--add-opens", "java.desktop/sun.awt=ALL-UNNAMED")
    jvmArgs("--add-opens", "java.desktop/java.awt.peer=ALL-UNNAMED")

    if (System.getProperty("os.name").contains("Mac")) {
        jvmArgs("--add-opens", "java.desktop/sun.awt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt.macosx=ALL-UNNAMED")
    }
}

val downloadKcef by tasks.registering(JavaExec::class) {
    group = "Compose desktop tasks"
    description = "Downloads the KCEF bundle used by the login webview."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.metrolist.desktop.tools.KcefDownloadMainKt")
    workingDir = rootProject.projectDir
    dependsOn(tasks.named("classes"))
}

compose.desktop {
    application {
        mainClass = "com.metrolist.desktop.MainKt"

        nativeDistributions {
            val formats =
                when (platform) {
                    "win" -> arrayOf(TargetFormat.Msi, TargetFormat.Exe)
                    "mac" -> arrayOf(TargetFormat.Dmg)
                    else -> arrayOf(TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.AppImage)
                }
            targetFormats(*formats)
            packageName = "Metrolist"
            packageVersion = "1.0.2"
            description = "Metrolist Music Player"
            copyright = "© 2026 Metrolist"
            vendor = "MetrolistGroup"

            modules(
                "java.base",
                "java.desktop",
                "java.logging",
                "java.management",
                "java.naming",
                "java.net.http",
                "java.prefs",
                "java.sql",
                "java.xml",
                "jdk.crypto.ec",
                "jdk.jsobject",
                "jdk.unsupported",
                "jdk.attach",
            )

            jvmArgs +=
                listOf(
                    "--add-opens=java.base/java.lang=ALL-UNNAMED",
                    "--add-opens=java.desktop/sun.awt=ALL-UNNAMED",
                    "--add-opens=java.desktop/java.awt=ALL-UNNAMED",
                    "--add-opens=java.desktop/sun.swing=ALL-UNNAMED",
                )

            appResourcesRootDir.set(syncExternalResources.map { project.layout.projectDirectory.dir(it.destinationDir.absolutePath) })

            windows {
                menu = true
                shortcut = true
                iconFile.set(project.file("src/jvmMain/resources/logo.ico"))
                upgradeUuid = "a2e1b3c4-5d6f-4789-8abc-0d1e2f3a4b5c" // unchanged
            }
            linux {
                iconFile.set(project.file("src/jvmMain/resources/logo.png"))
                jvmArgs += listOf("-Djava.locale.providers=COMPAT,SPI")
            }
            macOS {
                bundleID = "com.metrolist.desktop"
                iconFile.set(project.file("src/jvmMain/resources/logo.icns"))
            }
        }
    }
}

sourceSets {
    main {
        kotlin.srcDirs("src/jvmMain/kotlin", generateConfig)
        resources.srcDirs("src/jvmMain/resources")
        proto {
            srcDir("${rootProject.rootDir}/metroproto")
        }
    }
}
