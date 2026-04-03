import org.gradle.api.GradleException
import org.gradle.api.tasks.JavaExec
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.io.File
import java.nio.file.Files
import java.util.Properties

fun runCommand(
    command: List<String>,
    workingDir: File? = null,
): Int {
    val processBuilder = ProcessBuilder(command)
    if (workingDir != null) {
        processBuilder.directory(workingDir)
    }

    return processBuilder
        .redirectErrorStream(true)
        .inheritIO()
        .start()
        .waitFor()
}

fun File.isCompressibleDesktopBinary(appRoot: File): Boolean {
    val relativePath =
        appRoot
            .toPath()
            .relativize(toPath())
            .toString()
            .replace(File.separatorChar, '/')
    if (relativePath.startsWith("runtime/") || relativePath.startsWith("jre/")) {
        return false
    }

    val lowerName = name.lowercase()
    val excludedExtensions =
        setOf(
            "jar",
            "zip",
            "png",
            "jpg",
            "jpeg",
            "gif",
            "svg",
            "ico",
            "icns",
            "txt",
            "md",
            "properties",
            "xml",
            "json",
            "yml",
            "yaml",
            "bat",
            "cmd",
            "sh",
            "ps1",
        )
    val extension = lowerName.substringAfterLast('.', "")
    if (extension in excludedExtensions) {
        return false
    }

    return when {
        lowerName.endsWith(".exe") -> {
            true
        }

        lowerName.endsWith(".dll") -> {
            true
        }

        lowerName.contains(".so") -> {
            true
        }

        lowerName.contains(".dylib") -> {
            true
        }

        !lowerName.contains('.') && Files.isExecutable(toPath()) -> {
            if (relativePath.startsWith("bin/") || relativePath.contains("/bin/")) {
                false
            } else {
                true
            }
        }

        else -> {
            false
        }
    }
}

val javafxVersion = "21"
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
    id("com.google.protobuf") version "0.9.4"
}

group = "com.metrolist"
version = "1.0.1"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.materialIconsExtended)
    implementation(compose.material3)
    implementation(compose.ui)
    implementation(compose.foundation)
    implementation(compose.runtime)

    implementation("com.materialkolor:material-kolor:1.7.1")

    // Updated versions for March 2026/Kotlin 2.3.10 era
    implementation("sh.calvin.reorderable:reorderable:3.0.0")
    implementation("org.xerial:sqlite-jdbc:3.48.0.0")
    implementation("net.java.dev.jna:jna:5.18.1")
    implementation("net.java.dev.jna:jna-platform:5.18.1")
    implementation("dev.firstdark.discordrpc:discord-rpc:1.0.3")
    implementation("com.google.code.gson:gson:2.11.0")

    implementation("org.openjfx:javafx-base:$javafxVersion:$platform")
    implementation("org.openjfx:javafx-graphics:$javafxVersion:$platform")
    implementation("org.openjfx:javafx-controls:$javafxVersion:$platform")
    implementation("org.openjfx:javafx-swing:$javafxVersion:$platform")
    implementation("org.openjfx:javafx-web:$javafxVersion:$platform")
    implementation("org.openjfx:javafx-media:$javafxVersion:$platform")

    val ktorVersion = "3.4.1"
    implementation("io.ktor:ktor-client-core:$ktorVersion")
    implementation("io.ktor:ktor-client-cio:$ktorVersion")
    implementation("io.ktor:ktor-client-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.9.3")

    // Protobuf dependencies for Listen Together
    implementation("com.google.protobuf:protobuf-java:4.34.1")
}

protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:4.34.1"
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

// Compress the staged desktop payload before native installers are packaged.
val compressDesktopPayload by tasks.registering {
    dependsOn(tasks.named("createDistributable"))

    doLast {
        val binariesRoot =
            layout.buildDirectory
                .dir("compose/binaries/main")
                .get()
                .asFile
        if (!binariesRoot.exists()) {
            logger.lifecycle("Skipping UPX compression; no Compose binaries found")
            return@doLast
        }

        val appRoots =
            binariesRoot
                .walkTopDown()
                .filter { it.isDirectory && it.name == "app" }
                .toList()

        if (appRoots.isEmpty()) {
            logger.lifecycle("Skipping UPX compression; no app image found under ${binariesRoot.relativeTo(project.projectDir)}")
            return@doLast
        }

        val upxExecutable = providers.environmentVariable("UPX").orNull ?: "upx"
        val upxAvailable =
            try {
                runCommand(listOf(upxExecutable, "--version")) == 0
            } catch (_: Exception) {
                false
            }

        if (!upxAvailable) {
            logger.lifecycle("Skipping UPX compression; $upxExecutable is not available")
            return@doLast
        }

        appRoots.forEach { appRoot ->
            appRoot
                .walkTopDown()
                .filter(File::isFile)
                .filter { it.isCompressibleDesktopBinary(appRoot) }
                .forEach { binary ->
                    logger.lifecycle("UPX compressing ${binary.relativeTo(appRoot)}")
                    try {
                        val exitCode = runCommand(listOf(upxExecutable, "--best", "--lzma", binary.absolutePath))
                        if (exitCode != 0) {
                            throw GradleException("UPX exited with code $exitCode for ${binary.absolutePath}")
                        }
                    } catch (ex: Exception) {
                        throw GradleException("Failed to compress ${binary.absolutePath} with UPX", ex)
                    }
                }
        }
    }
}

tasks.matching { it.name.startsWith("package") }.configureEach {
    dependsOn(compressDesktopPayload)
}

tasks.withType<JavaExec>().configureEach {
    if (platform == "linux") {
        environment("LC_NUMERIC", "C")
        environment("GDK_BACKEND", "x11")
        environment("_JAVA_AWT_WM_NONREPARENTING", "1")
        environment("SKIKO_RENDER_API", "SOFTWARE")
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
            packageVersion = "1.0.1"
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
                "jdk.unsupported.desktop",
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
                upgradeUuid = "a2e1b3c4-5d6f-4789-8abc-0d1e2f3a4b5c"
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
        java.srcDirs("build/generated/source/proto/main/java")
        resources.srcDirs("src/jvmMain/resources")
        proto {
            srcDir("${rootProject.rootDir}/metroproto")
        }
    }
}
