import com.metrolist.buildlogic.GenerateSidecarChecksums
import com.metrolist.buildlogic.SetupGStreamerPlugins
import com.metrolist.buildlogic.SetupMacGStreamer
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.nio.file.Files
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
    alias(libs.plugins.kotlin.multiplatform)
    id("org.jetbrains.compose")
    kotlin("plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
    alias(libs.plugins.sentry.jvm)
}

val sentryAuthToken = providers.environmentVariable("SENTRY_AUTH_TOKEN")

sentry {
    includeSourceContext.set(true)
    autoUploadSourceContext.set(sentryAuthToken.isPresent)
    org.set("metrolistgroup")
    projectName.set("metrolist-kmp")
    authToken.set(sentryAuthToken)
}

group = "com.metrolist"
val appVersion = providers.gradleProperty("appVersion").get()
version = appVersion

kotlin {
    jvm {
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlin.RequiresOptIn")
            languageSettings.optIn("kotlin.ExperimentalStdlibApi")
        }

        getByName("commonMain") {
            dependencies {
                implementation(libs.runtime)
                implementation(libs.foundation)
                implementation(libs.material3)
                implementation(libs.material3.adaptive)
                implementation(libs.ui)
                implementation(libs.components.resources)
            }
        }

        getByName("jvmMain") {
            dependencies {
                implementation(project(":shared"))
                implementation(compose.desktop.currentOs)
                implementation("io.coil-kt.coil3:coil-compose:${libs.versions.coil.get()}") {
                    exclude(group = "org.jetbrains.skiko", module = "skiko")
                }
                implementation("io.coil-kt.coil3:coil-network-okhttp:${libs.versions.coil.get()}") {
                    exclude(group = "org.jetbrains.skiko", module = "skiko")
                }
                implementation(libs.okhttp)
                implementation(libs.room.runtime)
                implementation(libs.materialKolor)

                implementation(libs.compose.reorderable)
                implementation(libs.sqlite.jdbc)
                implementation(libs.datastore)
                implementation(libs.jna)
                implementation(libs.jna.platform)
                implementation("io.github.kdroidfilter:composewebview:1.0.0-beta-02")
                implementation(libs.discord.rpc)
                implementation(libs.gson)
                implementation(libs.slf4j.simple)
                implementation(libs.sentry)

                implementation(libs.dbusJavaCore)
                implementation(libs.dbusJavaTransportNativeUnix)

                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.cio)
                implementation(libs.ktor.client.websockets)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.json)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.datetime)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.filekit.dialogs)
                implementation(libs.koin.core)
                implementation(libs.koin.compose)

                implementation(libs.protobuf.java)

                // System theme detection
                implementation(libs.jsystemthemedetector)

                // Better Linux system tray support with ComposeNativeTray
                implementation(libs.composenativetray)

                // Add proto bytecode for compilation
                implementation(files(layout.buildDirectory.dir("generated/proto-bytecode")))
            }
        }

        getByName("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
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

val generateProtobufClasses =
    tasks.register<Exec>("generateProtobufClasses") {
        val protoSourceDir = rootProject.file("metroproto")
        val outputDir =
            layout.buildDirectory
                .dir("generated/proto")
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

// Compile generated proto Java files to bytecode
val compileProtobufClasses =
    tasks.register<JavaCompile>("compileProtobufClasses") {
        dependsOn(generateProtobufClasses)

        val protoSourceDir =
            layout.buildDirectory
                .dir("generated/proto")
                .get()
                .asFile
        val protoBytecodeDir =
            layout.buildDirectory
                .dir("generated/proto-bytecode")
                .get()
                .asFile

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
val copyProtoClasses =
    tasks.register<Copy>("copyProtoClasses") {
        dependsOn(compileProtobufClasses)
        dependsOn("compileKotlinJvm")

        val protoBytecodeDir =
            layout.buildDirectory
                .dir("generated/proto-bytecode")
                .get()
                .asFile
        val kotlinOutputDir =
            layout.buildDirectory
                .dir("classes/kotlin/jvm/main")
                .get()
                .asFile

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

// GStreamer resources bundled only into the portable Linux AppImage.
val gstreamerResourcesDir = layout.buildDirectory.dir("gstreamer-resources")
val macGStreamerResourcesDir = layout.buildDirectory.dir("gstreamer-macos-resources")
val windowsGStreamerResourcesDir = layout.buildDirectory.dir("gstreamer-windows-resources")
val sidecarChecksumResourcesDir = layout.buildDirectory.dir("sidecar-checksum-resources")
val nativeResourcesDir = layout.buildDirectory.dir("native-resources")

val gstreamerCandidatePluginDirectories =
    listOf(
        "/usr/lib64/gstreamer-1.0",
        "/usr/lib/x86_64-linux-gnu/gstreamer-1.0",
        "/usr/lib/gstreamer-1.0",
        "/usr/lib/i386-linux-gnu/gstreamer-1.0",
    )
val gstreamerCandidateLibraryDirectories = listOf("/usr/lib64", "/usr/lib/x86_64-linux-gnu", "/usr/lib")
val gstreamerCandidateGioModuleDirectories =
    listOf("/usr/lib64/gio/modules", "/usr/lib/x86_64-linux-gnu/gio/modules", "/usr/lib/gio/modules")
val gstreamerCandidateScannerDirectories =
    listOf(
        "/usr/libexec/gstreamer-1.0",
        "/usr/lib/gstreamer-1.0",
        "/usr/lib/x86_64-linux-gnu/gstreamer-1.0",
        "/usr/lib/x86_64-linux-gnu/gstreamer1.0",
        "/usr/lib/x86_64-linux-gnu/gstreamer1.0/gstreamer-1.0",
    )
val setupGStreamerPlugins =
    tasks.register<SetupGStreamerPlugins>("setupGStreamerPlugins") {
        group = "build"
        description =
            "Bundles GStreamer plugins, shared libraries, and GIO TLS modules into build/gstreamer-resources/ for self-contained Linux execution."
        enabled = platform == "linux"
        outputs.upToDateWhen { false }
        outputDirectory.set(gstreamerResourcesDir)
        candidatePluginDirectories.set(gstreamerCandidatePluginDirectories)
        candidateLibraryDirectories.set(gstreamerCandidateLibraryDirectories)
        candidateGioModuleDirectories.set(gstreamerCandidateGioModuleDirectories)
        candidateScannerDirectories.set(gstreamerCandidateScannerDirectories)
        systemFiles.from(
            providers.provider {
                SetupGStreamerPlugins.collectSystemFiles(
                    gstreamerCandidatePluginDirectories,
                    gstreamerCandidateLibraryDirectories,
                    gstreamerCandidateGioModuleDirectories,
                    gstreamerCandidateScannerDirectories,
                )
            },
        )
    }

val macGStreamerRoot =
    providers
        .gradleProperty("macGStreamerRoot")
        .orElse("/Library/Frameworks/GStreamer.framework/Versions/1.0")
val setupMacGStreamer =
    tasks.register<SetupMacGStreamer>("setupMacGStreamer") {
        group = "build"
        description = "Stages the official GStreamer macOS runtime for a self-contained app bundle."
        val gstreamerDir = file(macGStreamerRoot.get())
        val isEnabled = platform == "mac" && gstreamerDir.exists()
        enabled = isEnabled
        if (isEnabled) {
            sourceDirectory.set(layout.dir(macGStreamerRoot.map(::file)))
        }
        outputDirectory.set(macGStreamerResourcesDir)
        targetArchitecture.set(if (platformClassifier == "mac-aarch64") "arm64" else "x86_64")
    }

val windowsGStreamerRoot =
    providers
        .gradleProperty("windowsGStreamerRoot")
        .orElse(providers.environmentVariable("GSTREAMER_ROOT_X86_64"))
val setupWindowsGStreamer =
    tasks.register<Sync>("setupWindowsGStreamer") {
        group = "build"
        description = "Stages the official GStreamer MSVC x64 runtime for Windows packages."
        enabled = platform == "win"
        into(windowsGStreamerResourcesDir)
        if (platform == "win") {
            doFirst {
                val source = windowsGStreamerRoot.orNull?.let(::file)
                if (source == null || !source.isDirectory) {
                    throw GradleException(
                        "Windows packaging requires the official x64 GStreamer runtime via GSTREAMER_ROOT_X86_64 or -PwindowsGStreamerRoot.",
                    )
                }
            }
            from(windowsGStreamerRoot.map(::file))
            doLast {
                val stagedRoot = windowsGStreamerResourcesDir.get().asFile
                val scanner = stagedRoot.resolve("libexec/gstreamer-1.0/gst-plugin-scanner.exe")
                val pluginDirectory = stagedRoot.resolve("lib/gstreamer-1.0")
                val dllDirectory = stagedRoot.resolve("bin")
                if (!scanner.isFile || !pluginDirectory.isDirectory ||
                    dllDirectory.listFiles { file -> file.extension == "dll" }.isNullOrEmpty()
                ) {
                    throw GradleException("The staged Windows GStreamer runtime is incomplete.")
                }
            }
        }
    }

val generateSidecarChecksums =
    tasks.register<GenerateSidecarChecksums>("generateSidecarChecksums") {
        val externalResourcesDirectory = rootProject.layout.projectDirectory.dir("external")
        externalDirectory.set(externalResourcesDirectory)
        sidecarFiles.from(
            rootProject.fileTree(externalResourcesDirectory) {
                include("bgutil-ytdlp-pot-provider-rs", "bgutil-ytdlp-pot-provider-rs.exe")
            },
        )
        outputDirectory.set(sidecarChecksumResourcesDir)
    }

val syncExternalResources =
    tasks.register<Sync>("syncExternalResources") {
        dependsOn(setupMacGStreamer, setupWindowsGStreamer, generateSidecarChecksums)
        into(nativeResourcesDir)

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

        // Include sidecar binary (no extension)
        from(rootProject.file("external")) {
            include("bgutil-ytdlp-pot-provider-rs")
            into("linux")
        }
        from(rootProject.file("external")) {
            include("bgutil-ytdlp-pot-provider-rs.exe")
            into("windows")
        }
        from(rootProject.file("external")) {
            include("bgutil-ytdlp-pot-provider-rs")
            into("macos")
        }

        // macOS and Windows do not provide GStreamer as an operating-system dependency.
        if (platform == "mac") {
            from(macGStreamerResourcesDir) {
                into("macos/gstreamer")
            }
        }
        if (platform == "win") {
            from(windowsGStreamerResourcesDir) {
                into("windows/gstreamer")
            }
        }
        from(sidecarChecksumResourcesDir)
    }

tasks.withType<JavaExec>().configureEach {
    workingDir = rootProject.projectDir
    // Limit glibc malloc arenas to reduce memory fragmentation from multi-threaded Skia/GStreamer allocations
    environment("MALLOC_ARENA_MAX", "4")
    if (platform == "linux") {
        environment("LC_NUMERIC", "C")
        environment("GDK_BACKEND", "wayland")
        environment("_JAVA_AWT_WM_NONREPARENTING", "1")
        // Use OpenGL rendering to fix lag in focused/expanded player
        environment("SKIKO_RENDER_API", "OPENGL")
        // Enable Wayland support in Skiko
        environment("SKIKO_WAYLAND", "1")

        // Detect cursor theme/size so Skiko (native code) picks them up from the
        // process environment at JVM startup — injecting later via libc.setenv or
        // Java reflection is too late because Skiko caches them during JNI_OnLoad.
        fun detectCursorTheme(): String? {
            // 1. Already set in the shell?
            System.getenv("XCURSOR_THEME")?.takeIf { it.isNotBlank() }?.let { return it }
            // 2. GNOME / gsettings
            try {
                val p =
                    ProcessBuilder("gsettings", "get", "org.gnome.desktop.interface", "cursor-theme")
                        .redirectErrorStream(true)
                        .start()
                val value =
                    p.inputStream
                        .bufferedReader()
                        .readText()
                        .trim()
                        .removePrefix("'")
                        .removeSuffix("'")
                p.waitFor()
                if (value.isNotBlank() && value != "''" && value != "''") return value
            } catch (_: Exception) {
            }
            // 3. Hyprland (hyprctl)
            try {
                val p =
                    ProcessBuilder("hyprctl", "getoption", "cursor:theme")
                        .redirectErrorStream(true)
                        .start()
                val text = p.inputStream.bufferedReader().readText()
                p.waitFor()
                Regex("""string:\s*(.+)""")
                    .find(text)
                    ?.groupValues
                    ?.get(1)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }
            } catch (_: Exception) {
            }
            return null
        }

        fun detectCursorSize(): String? {
            System.getenv("XCURSOR_SIZE")?.takeIf { it.isNotBlank() }?.let { return it }
            try {
                val p =
                    ProcessBuilder("gsettings", "get", "org.gnome.desktop.interface", "cursor-size")
                        .redirectErrorStream(true)
                        .start()
                val value =
                    p.inputStream
                        .bufferedReader()
                        .readText()
                        .trim()
                p.waitFor()
                value.toIntOrNull()?.let { return it.toString() }
            } catch (_: Exception) {
            }
            try {
                val p =
                    ProcessBuilder("hyprctl", "getoption", "cursor:size")
                        .redirectErrorStream(true)
                        .start()
                val text = p.inputStream.bufferedReader().readText()
                p.waitFor()
                Regex("""int:\s*(\d+)""")
                    .find(text)
                    ?.groupValues
                    ?.get(1)
                    ?.let { return it }
            } catch (_: Exception) {
            }
            return null
        }

        doFirst {
            detectCursorTheme()?.let { theme ->
                environment("XCURSOR_THEME", theme)
                environment("GDK_CURSOR_THEME", theme)
            }
            detectCursorSize()?.let { size ->
                environment("XCURSOR_SIZE", size)
            }
        }
    }

    if (System.getProperty("os.name").contains("Mac")) {
        jvmArgs("--add-opens", "java.desktop/sun.awt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt.macosx=ALL-UNNAMED")

        val brewPath = if (System.getProperty("os.arch").lowercase().contains("aarch64")) "/opt/homebrew/lib" else "/usr/local/lib"
        val gstFrameworkPath = "/Library/Frameworks/GStreamer.framework/Versions/1.0/lib"
        val macSearchPaths = "$gstFrameworkPath:$brewPath"
        val existing = System.getenv("DYLD_FALLBACK_LIBRARY_PATH") ?: ""
        environment("DYLD_FALLBACK_LIBRARY_PATH", if (existing.isEmpty()) macSearchPaths else "$existing:$macSearchPaths")
    }
}

compose.resources {
    packageOfResClass = "com.metrolist.desktop.generated.resources"
}

compose.desktop {
    application {
        buildTypes.release.proguard.isEnabled
            .set(false)

        mainClass = "com.metrolist.desktop.MainKt"
        jvmArgs +=
            listOf(
                "--enable-native-access=ALL-UNNAMED",
                "-XX:NativeMemoryTracking=summary",
                "-XX:MaxDirectMemorySize=256m",
                "-Xmx1g",
            )

        // -Xmx1g is to limit the maximum heap size to 1GB to avoid excessive memory usage.

        nativeDistributions {
            val formats =
                when (platform) {
                    "win" -> arrayOf(TargetFormat.Msi, TargetFormat.Exe)
                    "mac" -> arrayOf(TargetFormat.Dmg)
                    else -> arrayOf(TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.AppImage)
                }
            targetFormats(*formats)
            packageName = "Metrolist"
            // Native packagers require a numeric version, while runtime artifacts retain the prerelease suffix.
            val versionMatch =
                Regex("""^(\d+)\.(\d+)\.(\d+)(?:-a(\d+))?$""").matchEntire(appVersion)
                    ?: throw GradleException("appVersion must use MAJOR.MINOR.PATCH or MAJOR.MINOR.PATCH-aN: $appVersion")
            val versionComponents =
                versionMatch.groupValues.slice(1..3).map { component ->
                    component.toIntOrNull()
                        ?: throw GradleException("appVersion components must be integers between 0 and 65535: $appVersion")
                }
            if (versionComponents.any { it !in 0..65535 }) {
                throw GradleException("appVersion components must be between 0 and 65535: $appVersion")
            }
            packageVersion =
                if (platform == "win") {
                    val (major, minor, patch) = versionComponents
                    val build =
                        providers.gradleProperty("windowsPackageBuild").orNull?.toIntOrNull()
                            ?: patch
                    if (major !in 0..255 || minor !in 0..255 || build !in 0..65535) {
                        throw GradleException(
                            "Windows package version must fit MAJOR(0..255).MINOR(0..255).BUILD(0..65535): " +
                                "$major.$minor.$build",
                        )
                    }
                    "$major.$minor.$build"
                } else {
                    versionComponents.joinToString(".")
                }
            description = "Metrolist Music Player"
            copyright = "© 2026 Metrolist"
            vendor = "MetrolistGroup"

            appResourcesRootDir.set(nativeResourcesDir)

            modules(
                "java.instrument",
                "java.management",
                "java.prefs",
                "java.sql",
                "java.xml",
                "jdk.unsupported",
                "jdk.security.auth",
            )

            jvmArgs +=
                listOf(
                    "--add-opens=java.base/java.lang=ALL-UNNAMED",
                    "--add-opens=java.desktop/sun.awt=ALL-UNNAMED",
                    "--add-opens=java.desktop/java.awt=ALL-UNNAMED",
                    "--add-opens=java.desktop/sun.swing=ALL-UNNAMED",
                    "--add-opens=jdk.security.auth/com.sun.security.auth.module=ALL-UNNAMED",
                    "-XX:NativeMemoryTracking=summary",
                    "-XX:MaxDirectMemorySize=256m",
                    "-Xmx1g",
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

tasks.matching { it.name == "prepareAppResources" }.configureEach {
    dependsOn(syncExternalResources)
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
    dependsOn("patchLinuxLauncher", setupGStreamerPlugins)

    val toolsDir = rootProject.file("tools")
    val appImageTool = rootProject.file("tools/appimagetool.AppImage")
    val packageAppDir = file("${layout.buildDirectory.get()}/compose/binaries/main-release/app/Metrolist")
    val appDir = file("${layout.buildDirectory.get()}/appimage/Metrolist.AppDir")
    val outFile = rootProject.file("dist/Metrolist.AppImage")

    doFirst {
        toolsDir.mkdirs()

        if (!appImageTool.exists()) {
            throw GradleException(
                "tools/appimagetool.AppImage not found. Run ./scripts/build_appimage.sh to download it, or place appimagetool.AppImage in tools/",
            )
        }

        if (!packageAppDir.isDirectory) {
            throw GradleException("Release application directory not found at ${packageAppDir.absolutePath}")
        }
        file("${packageAppDir.absolutePath}/lib/app/resources/gstreamer").deleteRecursively()
        appDir.deleteRecursively()
        if (!packageAppDir.copyRecursively(appDir, overwrite = true)) {
            throw GradleException("Failed to create the AppImage staging directory")
        }
        packageAppDir
            .walkTopDown()
            .filter { it.isFile && it.canExecute() }
            .forEach { source -> File(appDir, source.relativeTo(packageAppDir).path).setExecutable(true, false) }

        val gstreamerDestination = file("${appDir.absolutePath}/lib/app/resources/gstreamer")
        if (!gstreamerResourcesDir.get().asFile.copyRecursively(gstreamerDestination, overwrite = true)) {
            throw GradleException("Failed to add GStreamer to the AppImage resources")
        }
        val stagedPluginScanner = file("${gstreamerDestination.absolutePath}/scanner/gst-plugin-scanner")
        if (!stagedPluginScanner.isFile || !stagedPluginScanner.setExecutable(true, false) || !stagedPluginScanner.canExecute()) {
            throw GradleException("The AppImage GStreamer plugin scanner is missing or not executable")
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
            "#!/bin/sh\n" +
                $$"""
export GST_PLUGIN_PATH="$APPDIR/lib/app/resources/gstreamer/plugins"
export GST_PLUGIN_SCANNER="$APPDIR/lib/app/resources/gstreamer/scanner/gst-plugin-scanner"
export GIO_EXTRA_MODULES="$APPDIR/lib/app/resources/gstreamer/gio-modules"
export LD_LIBRARY_PATH="$APPDIR/lib/app/resources/gstreamer/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
export GST_REGISTRY_FORK=no
export MALLOC_ARENA_MAX=4
exec "$APPDIR/bin/Metrolist" "$@"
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
                file("${appDir.absolutePath}/lib/app/resources").toPath(),
            )
        }
        // ensure output directory exists so appimagetool can create the AppImage
        outFile.parentFile.mkdirs()
    }

    doLast {
        val processBuilder =
            ProcessBuilder(appImageTool.absolutePath, "--appimage-extract-and-run", appDir.absolutePath, outFile.absolutePath)
        processBuilder.environment().remove("SOURCE_DATE_EPOCH")
        val process = processBuilder.inheritIO().start()

        val exitCode = process.waitFor()
        if (exitCode != 0) {
            throw GradleException("appimagetool failed with exit code $exitCode")
        }

        outFile.setExecutable(true, false)
    }
}

// Patch the packaged Linux app to use a shell wrapper that sets env vars (cursor, Skiko, etc.)
// before the JVM starts.  Skiko caches these during JNI_OnLoad, so setting them in Kotlin
// code via libc.setenv is too late.
tasks.register("patchLinuxLauncher") {
    group = "distribution"
    description = "Wraps the native launcher with a shell script that sets Wayland/cursor env vars."
    notCompatibleWithConfigurationCache("File operations are not cached.")
    dependsOn("packageReleaseAppImage")

    val packageAppDir = file("${layout.buildDirectory.get()}/compose/binaries/main-release/app/Metrolist")

    doLast {
        val binDir = packageAppDir.resolve("bin")
        val launcher = binDir.resolve("Metrolist")
        val realBinary = binDir.resolve("Metrolist.bin")
        val libAppDir = packageAppDir.resolve("lib/app")
        val cfgFile = libAppDir.resolve("Metrolist.cfg")
        val newCfgFile = binDir.resolve("Metrolist.bin.cfg")

        if (!launcher.exists()) {
            logger.warn("patchLinuxLauncher: ${launcher.absolutePath} not found, skipping.")
            return@doLast
        }
        if (realBinary.exists()) {
            logger.info("patchLinuxLauncher: already patched, skipping.")
            return@doLast
        }

        // Rename the real binary
        launcher.renameTo(realBinary)

        // Copy the config file next to the renamed binary AND in lib/app (launcher looks for <binary>.cfg)
        if (cfgFile.exists()) {
            cfgFile.copyTo(newCfgFile, overwrite = true)
            cfgFile.copyTo(libAppDir.resolve("Metrolist.bin.cfg"), overwrite = true)
        }

        // Write the wrapper script
        launcher.writeText(
            "#!/bin/sh\n" +
                $$"""
# ── Cursor / rendering env vars ──────────────────────────────────────────────
# Skiko caches these at JNI_OnLoad, so they MUST be set before the JVM starts.

# OpenGL rendering (fixes lag in focused/expanded player)
export SKIKO_RENDER_API="${SKIKO_RENDER_API:-OPENGL}"

# Wayland support in Skiko
export SKIKO_WAYLAND="${SKIKO_WAYLAND:-1}"

# Use Wayland backend for GTK/GDK components
export GDK_BACKEND="${GDK_BACKEND:-wayland}"

# Prevent AWT from reparenting (needed for some tiling WMs)
export _JAVA_AWT_WM_NONREPARENTING="${_JAVA_AWT_WM_NONREPARENTING:-1}"

# Limit glibc malloc arenas to reduce memory fragmentation
export MALLOC_ARENA_MAX="${MALLOC_ARENA_MAX:-4}"

# ── Cursor theme / size detection ────────────────────────────────────────────
if [ -z "$XCURSOR_THEME" ]; then
    # Try Hyprland
    CURSOR_THEME="$(hyprctl getoption cursor:theme 2>/dev/null | sed -n 's/.*string: *//p')"
    if [ -z "$CURSOR_THEME" ]; then
        # Try GNOME / gsettings
        CURSOR_THEME="$(gsettings get org.gnome.desktop.interface cursor-theme 2>/dev/null | tr -d "'")"
    fi
    if [ -n "$CURSOR_THEME" ]; then
        export XCURSOR_THEME="$CURSOR_THEME"
        export GDK_CURSOR_THEME="$CURSOR_THEME"
    fi
fi

if [ -z "$XCURSOR_SIZE" ]; then
    # Try Hyprland
    CURSOR_SIZE="$(hyprctl getoption cursor:size 2>/dev/null | sed -n 's/.*int: *//p')"
    if [ -z "$CURSOR_SIZE" ]; then
        # Try GNOME / gsettings
        CURSOR_SIZE="$(gsettings get org.gnome.desktop.interface cursor-size 2>/dev/null)"
    fi
    if [ -n "$CURSOR_SIZE" ] && [ "$CURSOR_SIZE" -eq "$CURSOR_SIZE" ] 2>/dev/null; then
        export XCURSOR_SIZE="$CURSOR_SIZE"
    fi
fi

# ── Launch ───────────────────────────────────────────────────────────────────
DIR="$(cd "$(dirname "$(readlink -f "$0")")" && pwd)"
exec "$DIR/Metrolist.bin" "$@"
                """.trimIndent(),
        )
        launcher.setExecutable(true, false)
        logger.lifecycle("patchLinuxLauncher: wrapped launcher with env-var setup.")
    }
}

// Automatically patch the launcher after the native packaging task
tasks.matching { it.name == "packageReleaseAppImage" }.configureEach {
    finalizedBy("patchLinuxLauncher")
}

// Helper task: create a portable Windows zip package
tasks.register("createWindowsPortable") {
    group = "distribution"
    description = "Creates a portable Windows zip package."
    notCompatibleWithConfigurationCache("This task creates a zip file and is intentionally untracked for local packaging runs.")
    dependsOn("packageReleaseMsi", "packageReleaseExe")

    val appDir = file("${layout.buildDirectory.get()}/compose/binaries/main-release/app/Metrolist")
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
                "basedir" to appDir.absolutePath,
            )
        }
    }
}
