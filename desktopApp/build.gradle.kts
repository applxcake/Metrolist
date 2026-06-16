import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.Properties
import java.nio.file.Files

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
    alias(libs.plugins.kotlin.multiplatform)
    id("org.jetbrains.compose")
    kotlin("plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
}

group = "com.metrolist"
version = "14.0.0-a1"



kotlin {
    jvm() {
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlin.RequiresOptIn")
            languageSettings.optIn("kotlin.ExperimentalStdlibApi")
        }

        val commonMain by getting {
            dependencies {
                implementation(libs.runtime)
                implementation(libs.foundation)
                implementation(libs.material3)
                implementation(libs.ui)
                implementation(libs.components.resources)
            }
        }

        val jvmMain by getting {
            dependencies {
                implementation(project(":shared"))
                implementation(compose.desktop.currentOs)
                api("io.github.kdroidfilter:composewebview:1.0.0-beta-02")

                implementation(libs.materialKolor)

                implementation(libs.compose.reorderable)
                implementation(libs.sqlite.jdbc)
                implementation(libs.jna)
                implementation(libs.jna.platform)
                implementation(libs.discord.rpc)
                implementation(libs.gson)
                implementation("org.slf4j:slf4j-simple:2.0.16")

                implementation(libs.dbusJavaCore)
                implementation(libs.dbusJavaTransportNativeUnix)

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

                // System theme detection
                implementation("org.openani.jsystemthemedetector:jSystemThemeDetector:3.9")

                // Better Linux system tray support with ComposeNativeTray
                implementation("io.github.kdroidfilter:composenativetray:1.3.0")

                // Add proto bytecode for compilation
                implementation(files(layout.buildDirectory.dir("generated/proto-bytecode")))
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

val protocConfiguration = configurations.detachedConfiguration(
    dependencies.create("com.google.protobuf:protoc:${libs.versions.protobufJava.get()}:" +
        org.gradle.internal.os.OperatingSystem.current().let { os ->
            val arch = System.getProperty("os.arch").lowercase()
            when {
                os.isWindows -> "windows-x86_64"
                os.isMacOsX -> "osx-" + if (arch.contains("aarch64") || arch.contains("arm64")) "aarch_64" else "x86_64"
                else -> "linux-" + if (arch.contains("aarch64") || arch.contains("arm64")) "aarch_64" else "x86_64"
            }
        } + "@exe")
)

val generateProtobufClasses by tasks.registering(Exec::class) {
    val protoSourceDir = rootProject.file("metroproto")
    val outputDir = layout.buildDirectory.dir("generated/proto").get().asFile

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

// Compile generated proto Java files to bytecode
val compileProtobufClasses by tasks.registering(JavaCompile::class) {
    dependsOn(generateProtobufClasses)

    val protoSourceDir = layout.buildDirectory.dir("generated/proto").get().asFile
    val protoBytecodeDir = layout.buildDirectory.dir("generated/proto-bytecode").get().asFile

    source(
        fileTree(protoSourceDir) {
            include("**/*.java")
        },
    )
    classpath = files(configurations.getByName("jvmRuntimeClasspath"))
    destinationDirectory.set(protoBytecodeDir)

    doFirst {
        protoBytecodeDir.mkdirs()
    }
}

// Copy compiled proto classes into Kotlin output so they're packaged in the JAR
val copyProtoClasses by tasks.registering(Copy::class) {
    dependsOn(compileProtobufClasses)
    dependsOn("compileKotlinJvm")

    val protoBytecodeDir = layout.buildDirectory.dir("generated/proto-bytecode").get().asFile
    val kotlinOutputDir = layout.buildDirectory.dir("classes/kotlin/jvm/main").get().asFile

    from(protoBytecodeDir)
    into(kotlinOutputDir)
}

tasks.getByName("jvmJar") {
    dependsOn(copyProtoClasses)
}

tasks.getByName("jvmMainClasses") {
    dependsOn(copyProtoClasses)
}

tasks.getByName("compileKotlinJvm") {
    dependsOn(compileProtobufClasses)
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
    jvmArgs("--add-opens", "jdk.security.auth/com.sun.security.auth.module=ALL-UNNAMED")

    if (System.getProperty("os.name").contains("Mac")) {
        jvmArgs("--add-opens", "java.desktop/sun.awt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt.macosx=ALL-UNNAMED")
    }
}

compose.resources {
    packageOfResClass = "com.metrolist.desktop.generated.resources"
}

compose.desktop {
    application {
        // im feeling magical
        buildTypes.release.proguard.isEnabled.set(false)

        mainClass = "com.metrolist.desktop.MainKt"
        jvmArgs += "--enable-native-access=ALL-UNNAMED"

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
                "jdk.security.auth",
            )

            jvmArgs +=
                listOf(
                    "--add-opens=java.base/java.lang=ALL-UNNAMED",
                    "--add-opens=java.desktop/sun.awt=ALL-UNNAMED",
                    "--add-opens=java.desktop/java.awt=ALL-UNNAMED",
                    "--add-opens=java.desktop/sun.swing=ALL-UNNAMED",
                    "--add-opens=jdk.security.auth/com.sun.security.auth.module=ALL-UNNAMED",
                )

            appResourcesRootDir.set(
                syncExternalResources.map {
                    project.layout.projectDirectory.dir(it.destinationDir.absolutePath)
                },
            )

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

tasks.register<Sync>("copyKotlinToDesktop") {
    from("src/commonMain/kotlin") {
        include("**/*.kt")
    }
    into("src/jvmMain/kotlin")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}


// Helper task: create a reproducible AppImage locally using appimagetool
tasks.register("createAppImageLocal") {
    group = "distribution"
    description = "Creates an AppImage using local appimagetool (downloads it if missing)."
    notCompatibleWithConfigurationCache("This task launches appimagetool directly and is intentionally untracked for local packaging runs.")
    dependsOn("packageAppImage")

    val toolsDir = rootProject.file("tools")
    val appImageTool = rootProject.file("tools/appimagetool.AppImage")
    val appDir = file("${layout.buildDirectory.get()}/compose/binaries/main/app/Metrolist")
    val outFile = rootProject.file("dist/Metrolist.AppImage")

    doFirst {
        toolsDir.mkdirs()

        if (!appImageTool.exists()) {
            throw GradleException("tools/appimagetool.AppImage not found. Run ./scripts/build_appimage.sh to download it, or place appimagetool.AppImage in tools/")
        }

        // ensure minimal desktop file (always overwrite to avoid Compose-generated variants that lack AudioVideo)
        val desktopFile = file("${appDir.absolutePath}/Metrolist.desktop")
        desktopFile.parentFile.mkdirs()
        desktopFile.writeText(
            """
[Desktop Entry]
Type=Application
Name=Metrolist
Exec=bin/Metrolist
Icon=Metrolist
Comment=Metrolist music client
Categories=AudioVideo;Player;
Terminal=false
""".trimIndent(),
        )

        val appRunFile = file("${appDir.absolutePath}/AppRun")
        appRunFile.writeText(
            """#!/bin/sh
    exec "${'$'}APPDIR/bin/Metrolist" "${'$'}@"
""".trimIndent(),
        )
        appRunFile.setExecutable(true, false)

        val appIconFile = file("${appDir.absolutePath}/Metrolist.png")
        val sourceIcon = file("src/jvmMain/resources/logo.png")
        if (!sourceIcon.exists()) {
            throw GradleException("Missing AppImage icon source at ${sourceIcon.absolutePath}")
        }
        sourceIcon.copyTo(appIconFile, overwrite = true)

        // Create symlink so that $APPDIR/resources points to lib/app/resources (fixes playback timing)
        val resourcesLink = file("${appDir.absolutePath}/resources")
        if (!resourcesLink.exists()) {
            Files.createSymbolicLink(
                resourcesLink.toPath(),
                file("${appDir.absolutePath}/lib/app/resources").toPath()
            )
        }
        // ensure output directory exists so appimagetool can create the AppImage
        outFile.parentFile.mkdirs()
    }

    doLast {
        val processBuilder = ProcessBuilder(appImageTool.absolutePath, "--appimage-extract-and-run", appDir.absolutePath, outFile.absolutePath)
        processBuilder.environment().remove("SOURCE_DATE_EPOCH")
        val process = processBuilder.inheritIO().start()

        val exitCode = process.waitFor()
        if (exitCode != 0) {
            throw GradleException("appimagetool failed with exit code $exitCode")
        }

        outFile.setExecutable(true, false)
    }
}

// Helper task: create a portable Windows zip package
tasks.register("createWindowsPortable") {
    group = "distribution"
    description = "Creates a portable Windows zip package."
    notCompatibleWithConfigurationCache("This task creates a zip file and is intentionally untracked for local packaging runs.")
    dependsOn("packageMsi", "packageExe")

    val appDir = file("${layout.buildDirectory.get()}/compose/binaries/main/app/Metrolist")
    val outFile = rootProject.file("dist/Metrolist-Windows-Portable.zip")

    doFirst {
        if (!appDir.exists()) {
            throw GradleException("App directory not found at $appDir. Make sure the distribution was built successfully.")
        }
        outFile.parentFile.mkdirs()
    }

    doLast {
        ant.withGroovyBuilder {
            "zip"(
                "destfile" to outFile.absolutePath,
                "basedir" to appDir.absolutePath
            )
        }
    }
}
