import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.Properties

val platform =
    org.gradle.internal.os.OperatingSystem.current().let {
        when {
            it.isWindows -> "win"
            it.isMacOsX -> "mac"
            it.isLinux -> "linux"
            else -> error("Unknown OS")
        }
    }

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

group = "com.metrolist"
version = "14.0.0-a1"

kotlin {
    jvm()

    sourceSets {
        val jvmMain by getting {
            dependencies {
                implementation(project(":shared"))
                implementation(compose.desktop.currentOs)
                api("io.github.kdroidfilter:composewebview:1.0.0-beta-02")
                implementation(libs.material.icons.extended.desktop)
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
                implementation(libs.koin.compose)
                implementation(libs.protobuf.java)
                implementation("org.openani.jsystemthemedetector:jSystemThemeDetector:3.9")
                implementation("io.github.kdroidfilter:composenativetray:1.3.0")
            }
        }
    }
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
            packageVersion = "14.0.0"
        }
    }
}
