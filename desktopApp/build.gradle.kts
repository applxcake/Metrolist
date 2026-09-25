import groovy.json.JsonOutput
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.WriteProperties
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.bundling.Zip
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.jvm.toolchain.JvmVendorSpec
import org.gradle.language.jvm.tasks.ProcessResources
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.io.OutputStream
import java.net.URLClassLoader
import java.nio.file.Files
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.Properties
import java.util.UUID
import java.util.zip.ZipFile

val currentOperatingSystem =
    org.gradle.internal.os.OperatingSystem
        .current()
val currentArchitecture = System.getProperty("os.arch").lowercase()
val isArm64 = currentArchitecture.contains("aarch64") || currentArchitecture.contains("arm64")
val platformClassifier =
    when {
        currentOperatingSystem.isWindows -> "win"
        currentOperatingSystem.isMacOsX -> if (isArm64) "mac-aarch64" else "mac"
        currentOperatingSystem.isLinux -> if (isArm64) "linux-aarch64" else "linux"
        else -> error("Unknown OS")
    }
val sqliteNativePath =
    when {
        currentOperatingSystem.isWindows -> "Windows/${if (isArm64) "aarch64" else "x86_64"}"
        currentOperatingSystem.isMacOsX -> "Mac/${if (isArm64) "aarch64" else "x86_64"}"
        currentOperatingSystem.isLinux -> "Linux/${if (isArm64) "aarch64" else "x86_64"}"
        else -> error("Unknown OS")
    }
val platform =
    when {
        currentOperatingSystem.isWindows -> "win"
        currentOperatingSystem.isMacOsX -> "mac"
        currentOperatingSystem.isLinux -> "linux"
        else -> error("Unknown OS")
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
val appVersion = providers.gradleProperty("appVersion").get()
version = appVersion

interface ArchiveOps {
    @get:Inject
    val archiveOperations: ArchiveOperations
}
val archiveOps = objects.newInstance<ArchiveOps>().archiveOperations

val sqliteJdbcSource = configurations.create("sqliteJdbcSource") { isTransitive = false }
dependencies.add(sqliteJdbcSource.name, libs.sqlite.jdbc)
val sqliteJdbcSourceJar = sqliteJdbcSource.elements.map { files -> files.single().asFile }
val platformSqliteJdbc =
    tasks.register<Jar>("platformSqliteJdbc") {
        archiveFileName.set("sqlite-jdbc-${libs.versions.sqliteJdbc.get()}-$platformClassifier.jar")
        destinationDirectory.set(layout.buildDirectory.dir("platform-libs"))
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
        manifest.attributes["Multi-Release"] = "true"
        from(sqliteJdbcSourceJar.map(archiveOps::zipTree)) {
            exclude("META-INF/MANIFEST.MF", "META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "org/sqlite/native/**")
        }
        from(sqliteJdbcSourceJar.map(archiveOps::zipTree)) {
            include("org/sqlite/native/$sqliteNativePath/**")
        }
    }

val linuxArm64WebViewJar =
    if (currentOperatingSystem.isLinux && isArm64) {
        val buildNativeWebView =
            tasks.register<Exec>("buildLinuxArm64WebView") {
                val script = rootProject.file("scripts/build_linux_webview.sh")
                val output = layout.buildDirectory.dir("generated/linux-arm64-webview")
                inputs.file(script)
                outputs.dir(output)
                commandLine("bash", script.absolutePath, output.get().asFile.absolutePath)
            }
        tasks.register<Jar>("linuxArm64WebViewJar") {
            archiveFileName.set("composewebview-linux-aarch64.jar")
            destinationDirectory.set(layout.buildDirectory.dir("platform-libs"))
            isPreserveFileTimestamps = false
            isReproducibleFileOrder = true
            from(buildNativeWebView)
        }
    } else {
        null
    }

kotlin {
    jvmToolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
        vendor.set(JvmVendorSpec.ADOPTIUM)
    }
    jvm {
        compilerOptions.jvmTarget.set(JvmTarget.JVM_21)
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
                implementation(project(":shared")) {
                    exclude(group = "org.xerial", module = "sqlite-jdbc")
                }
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
                implementation(files(platformSqliteJdbc))
                implementation(libs.datastore)
                implementation(libs.jna)
                implementation(libs.jna.platform)
                implementation("io.github.kdroidfilter:composewebview:1.0.0-beta-02") {
                    exclude(group = "org.jetbrains.skiko")
                }
                linuxArm64WebViewJar?.let { implementation(files(it)) }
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

                // System theme detection
                implementation(libs.jsystemthemedetector)

                // Better Linux system tray support with ComposeNativeTray
                implementation(libs.composenativetray)
                implementation("org.bytedeco:javacv:${libs.versions.javacv.get()}") {
                    isTransitive = false
                }
            }
        }

        getByName("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:${libs.versions.kotlinxCoroutines.get()}")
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

// Sidecar and native resources.
val sidecarChecksumResourcesDir = layout.buildDirectory.dir("sidecar-checksum-resources")
val nativeResourcesDir = layout.buildDirectory.dir("native-resources")

// Registered inline rather than as a buildSrc task type on purpose: buildSrc's intermediate
// outputs are configuration-cache inputs, and buildSrc/build is ephemeral on CI, so having a
// buildSrc at all invalidated the configuration cache on every run.
val generateSidecarChecksums =
    tasks.register("generateSidecarChecksums") {
        // source path relative to the resources root, output platform dir, output file name
        val sidecars =
            listOf(
                Triple("linux/bgutil-ytdlp-pot-provider-rs", "linux", "bgutil-ytdlp-pot-provider-rs.sha256"),
                Triple("macos/bgutil-ytdlp-pot-provider-rs", "macos", "bgutil-ytdlp-pot-provider-rs.sha256"),
                Triple("windows/bgutil-ytdlp-pot-provider-rs.exe", "windows", "bgutil-ytdlp-pot-provider-rs.exe.sha256"),
                Triple("windows/metro-wv2-helper.exe", "windows", "metro-wv2-helper.exe.sha256"),
                Triple("windows/metrolist-media-controls.dll", "windows", "metrolist-media-controls.dll.sha256"),
            )
        val resourcesDirectory = layout.projectDirectory.dir("src/desktopMain/resources")
        inputs
            .files(
                project.fileTree(resourcesDirectory) {
                    include(sidecars.map { (source, _, _) -> source })
                },
            ).withPropertyName("sidecarFiles")
            .withPathSensitivity(PathSensitivity.RELATIVE)
        outputs.dir(sidecarChecksumResourcesDir).withPropertyName("outputDirectory")

        // Captured as plain values so the action never reaches back into Project.
        val externalDir = resourcesDirectory.asFile
        val outputDir = sidecarChecksumResourcesDir
        doLast {
            val output = outputDir.get().asFile
            output.deleteRecursively()
            output.mkdirs()
            sidecars.forEach { (sourceName, platform, checksumName) ->
                val source = File(externalDir, sourceName)
                if (!source.isFile) return@forEach
                val digest = MessageDigest.getInstance("SHA-256")
                DigestInputStream(source.inputStream(), digest).use { it.transferTo(OutputStream.nullOutputStream()) }
                val checksum = digest.digest().joinToString("") { "%02x".format(it) }
                File(output, "$platform/$checksumName").also {
                    it.parentFile.mkdirs()
                    it.writeText(checksum)
                }
            }
        }
    }

val syncExternalResources =
    tasks.register<Sync>("syncExternalResources") {
        dependsOn(generateSidecarChecksums)
        into(nativeResourcesDir)

        // Only include the essential native binaries and libraries from src/desktopMain/resources
        from(project.file("src/desktopMain/resources")) {
            include("windows/*.dll", "windows/*.exe", "linux/*.so", "linux/bgutil*", "macos/*.dylib", "macos/bgutil*")
        }

        from(sidecarChecksumResourcesDir)
    }

val desktopJavaLauncher =
    extensions.getByType<JavaToolchainService>().launcherFor {
        languageVersion.set(JavaLanguageVersion.of(25))
        vendor.set(JvmVendorSpec.ADOPTIUM)
    }

tasks.withType<JavaExec>().configureEach {
    javaLauncher.set(desktopJavaLauncher)
    val rootProjectDir = layout.projectDirectory.asFile.parentFile ?: rootDir
    workingDir = rootProjectDir
    // Limit glibc malloc arenas to reduce memory fragmentation from multi-threaded Skia/GStreamer allocations
    environment("MALLOC_ARENA_MAX", "4")
    if (platform == "linux") {
        // Keep large freed native allocations from becoming retained malloc-arena pages.
        environment("MALLOC_MMAP_THRESHOLD_", providers.environmentVariable("MALLOC_MMAP_THRESHOLD_").orElse("131072").get())
        // Gradle daemons can outlive the terminal or graphical session that created them.
        // Track session-sensitive variables so :desktopApp:run does not inherit stale values.
        listOf(
            "LANG",
            "LC_ALL",
            "LC_CTYPE",
            "LC_MESSAGES",
            "DISPLAY",
            "XAUTHORITY",
            "WAYLAND_DISPLAY",
            "XDG_RUNTIME_DIR",
            "XDG_SESSION_TYPE",
            "DBUS_SESSION_BUS_ADDRESS",
        ).forEach { variable ->
            providers.environmentVariable(variable).orNull?.let { value ->
                environment(variable, value)
            }
        }

        fun detectTerminalLocale(): Locale? {
            val localeName =
                sequenceOf("LC_ALL", "LC_MESSAGES", "LANG")
                    .mapNotNull(System::getenv)
                    .map(String::trim)
                    .map { it.substringBefore('.').substringBefore('@') }
                    .firstOrNull {
                        it.isNotEmpty() &&
                            !it.equals("C", ignoreCase = true) &&
                            !it.equals("POSIX", ignoreCase = true)
                    }
                    ?: return null
            val languageTag = localeName.replace('_', '-')
            return Locale.forLanguageTag(languageTag).takeIf { it.language.isNotBlank() && it.language != "und" }
        }

        environment("LC_NUMERIC", "C")
        environment(
            "GDK_BACKEND",
            providers.environmentVariable("GDK_BACKEND").orNull ?: "wayland",
        )
        environment("_JAVA_AWT_WM_NONREPARENTING", "1")
        // Use OpenGL rendering by default, but allow user override (e.g. SOFTWARE)
        environment(
            "SKIKO_RENDER_API",
            providers.environmentVariable("SKIKO_RENDER_API").orNull ?: "OPENGL",
        )
        // Enable Wayland support in Skiko by default, but allow user override (e.g. SKIKO_WAYLAND=0)
        environment(
            "SKIKO_WAYLAND",
            providers.environmentVariable("SKIKO_WAYLAND").orNull ?: "1",
        )

        // WebView fix for black screen / GBM buffer errors on Linux (WebKitGTK)
        environment("WEBKIT_DISABLE_DMABUF_RENDERER", "1")
        environment("WEBKIT_DISABLE_COMPOSITING_MODE", "1")

        fun detectXAuthority(): String? {
            val runtimeDirectory = System.getenv("XDG_RUNTIME_DIR")?.let(::File)
            val currentMutterAuthority =
                runtimeDirectory
                    ?.listFiles { file -> file.isFile && file.name.startsWith(".mutter-Xwaylandauth.") }
                    ?.maxByOrNull(File::lastModified)
                    ?.absolutePath
            return currentMutterAuthority
                ?: System.getenv("XAUTHORITY")?.takeIf { File(it).isFile }
        }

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

        fun detectDisplay(): String {
            val envDisplay = System.getenv("DISPLAY")?.trim()
            if (!envDisplay.isNullOrEmpty()) return envDisplay

            val x11Dir = File("/tmp/.X11-unix")
            if (x11Dir.isDirectory) {
                val socket =
                    x11Dir
                        .listFiles()
                        ?.filter { it.name.startsWith("X") }
                        ?.mapNotNull { it.name.removePrefix("X").toIntOrNull() }
                        ?.minOrNull()
                if (socket != null) return ":$socket"
            }
            val runtimeDir = System.getenv("XDG_RUNTIME_DIR")?.let(::File)
            if (runtimeDir?.isDirectory == true) {
                val runtimeX11Dir = File(runtimeDir, "X11")
                if (runtimeX11Dir.isDirectory) {
                    val socket =
                        runtimeX11Dir
                            .listFiles()
                            ?.filter { it.name.startsWith("X") }
                            ?.mapNotNull { it.name.removePrefix("X").toIntOrNull() }
                            ?.minOrNull()
                    if (socket != null) return ":$socket"
                }
                val x11DisplayFile = File(runtimeDir, "x11-display")
                if (x11DisplayFile.isFile) {
                    val text = runCatching { x11DisplayFile.readText().trim() }.getOrNull()
                    if (!text.isNullOrBlank()) return text
                }
            }
            return ":0"
        }

        doFirst {
            val display = detectDisplay()
            environment("DISPLAY", display)
            systemProperty("DISPLAY", display)
            systemProperty("java.awt.headless", "false")
            detectTerminalLocale()?.let { locale ->
                systemProperty("user.language", locale.language)
                locale.country.takeIf(String::isNotBlank)?.let { country ->
                    systemProperty("user.country", country)
                }
            }
            detectXAuthority()?.let { authority ->
                environment("XAUTHORITY", authority)
            }
            detectCursorTheme()?.let { theme ->
                environment("XCURSOR_THEME", theme)
                environment("GDK_CURSOR_THEME", theme)
            }
            detectCursorSize()?.let { size ->
                environment("XCURSOR_SIZE", size)
            }
        }
    }

    jvmArgs(
        "-XX:MaxDirectMemorySize=128m",
        "-Xms32m",
        "-Xmx384m",
        "-XX:+UseG1GC",
        "-XX:MinHeapFreeRatio=10",
        "-XX:MaxHeapFreeRatio=20",
        // Skiko requests GC periodically; keep those collections concurrent rather than stop-the-world.
        "-XX:+ExplicitGCInvokesConcurrent",
        // G1 otherwise allocates worker buffers for the host's entire CPU count, even with this small heap.
        "-XX:ParallelGCThreads=2",
        "-XX:ConcGCThreads=1",
        // Avoid retaining the native allocation peak of many parallel JIT compiler workers.
        "-XX:CICompilerCount=2",
        // Bound retained artwork/video textures; Skiko's default GPU cache is 256 MiB.
        "-Dskiko.gpu.resourceCacheLimit=64m",
        "-Dorg.bytedeco.javacpp.maxPhysicalBytes=0",
        "-Dorg.bytedeco.javacpp.maxBytes=0",
    )
    if (System.getProperty("os.name").contains("Mac")) {
        jvmArgs("--add-opens", "java.desktop/sun.awt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt.macosx=ALL-UNNAMED")

        val brewPath = if (System.getProperty("os.arch").lowercase().contains("aarch64")) "/opt/homebrew/lib" else "/usr/local/lib"
        val existing = System.getenv("DYLD_FALLBACK_LIBRARY_PATH") ?: ""
        environment("DYLD_FALLBACK_LIBRARY_PATH", if (existing.isEmpty()) brewPath else "$existing:$brewPath")
    }
}

val sentryDebugMetaProperties = layout.buildDirectory.file("generated/sentry/sentry-debug-meta.properties")
val sentrySourceRevision =
    providers
        .environmentVariable("GITHUB_SHA")
        .map(String::trim)
        .filter { it.matches(Regex("[0-9a-fA-F]{40}")) }
        .orElse("local")
        .get()
val sentryBundleId = UUID.nameUUIDFromBytes("com.metrolist.desktop:$platform:$appVersion:$sentrySourceRevision".encodeToByteArray())
val generateSentryDebugMetaProperties =
    tasks.register<WriteProperties>("generateSentryDebugMetaProperties") {
        destinationFile.set(sentryDebugMetaProperties)
        encoding = "UTF-8"
        lineSeparator = "\n"
        property("io.sentry.build-tool", "gradle")
        property("io.sentry.bundle-ids", sentryBundleId)
    }

tasks.named<ProcessResources>("jvmProcessResources") {
    dependsOn(generateSentryDebugMetaProperties)
    from(sentryDebugMetaProperties)
    from(layout.projectDirectory.dir("src/desktopMain/resources")) {
        include("logo.svg", "logo.png", "logo_dark.png", "logo.ico", "logo.icns")
    }
}

compose.resources {
    packageOfResClass = "com.metrolist.desktop.generated.resources"
}

compose.desktop {
    application {
        buildTypes.release.proguard {
            version.set("7.10.0")
            isEnabled.set(true)
            obfuscate.set(false)
            optimize.set(false)
            configurationFiles.from(project.file("proguard-rules.pro"))

            // Temurin can link from lib/modules; Compose 1.11 only discovers JMOD libraries.
            val jdkHome =
                desktopJavaLauncher
                    .get()
                    .metadata.installationPath.asFile
            if (!jdkHome.resolve("jmods").isDirectory) {
                val moduleClasses =
                    layout.buildDirectory
                        .dir("proguard/jdk-classes")
                        .get()
                        .asFile
                val libraryConfiguration =
                    layout.buildDirectory
                        .file("proguard/jdk-libraries.pro")
                        .get()
                        .asFile
                val extractJdkClasses =
                    tasks.register<Exec>("extractProguardJdkClasses") {
                        inputs.file(jdkHome.resolve("lib/modules"))
                        outputs.dir(moduleClasses)
                        outputs.file(libraryConfiguration)
                        commandLine(
                            jdkHome.resolve("bin/jimage${if (platform == "win") ".exe" else ""}"),
                            "extract",
                            "--include=glob:**.class",
                            "--dir=$moduleClasses",
                            jdkHome.resolve("lib/modules"),
                        )
                        doFirst { moduleClasses.deleteRecursively() }
                        doLast {
                            check(moduleClasses.resolve("java.base/java/lang/Object.class").isFile) {
                                "JDK runtime image extraction did not produce java.base classes"
                            }
                            libraryConfiguration.writeText(
                                moduleClasses.listFiles().orEmpty().filter { it.isDirectory }.sortedBy { it.name }.joinToString("\n") {
                                    "-libraryjars 'jdk-classes/${it.name}'(!module-info.class)"
                                },
                            )
                        }
                    }
                configurationFiles.from(files(libraryConfiguration).builtBy(extractJdkClasses))
            }
        }

        mainClass = "com.metrolist.desktop.MainKt"
        javaHome =
            desktopJavaLauncher
                .get()
                .metadata.installationPath.asFile.absolutePath
        jvmArgs +=
            listOf(
                "--enable-native-access=ALL-UNNAMED",
                "-Dorg.slf4j.simpleLogger.log.org.freedesktop.dbus=warn",
                "-XX:MaxDirectMemorySize=128m",
                "-Xms32m",
                "-Xmx384m",
                "-XX:+UseG1GC",
                "-XX:MinHeapFreeRatio=10",
                "-XX:MaxHeapFreeRatio=20",
                "-XX:+ExplicitGCInvokesConcurrent",
                "-XX:ParallelGCThreads=2",
                "-XX:ConcGCThreads=1",
                "-XX:CICompilerCount=2",
                "-Dskiko.gpu.resourceCacheLimit=64m",
                "-Dorg.bytedeco.javacpp.maxPhysicalBytes=0",
                "-Dorg.bytedeco.javacpp.maxBytes=0",
            )

        // Keep enough headroom for Compose while bounding total process growth on memory-constrained systems.

        nativeDistributions {
            when (platform) {
                "win" -> Unit
                "mac" -> targetFormats(TargetFormat.Dmg)
                else -> targetFormats(TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.AppImage)
            }
            packageName = "Metrolist"
            // Native packagers require a numeric version, while runtime artifacts retain the prerelease suffix.
            val versionMatch =
                Regex("""^(\d+)\.(\d+)\.(\d+)(?:-[ab](\d+))?$""").matchEntire(appVersion)
                    ?: throw GradleException("appVersion must use MAJOR.MINOR.PATCH or MAJOR.MINOR.PATCH-[ab]N: $appVersion")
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
                    val alphaNumber = versionMatch.groupValues.getOrNull(4)?.toIntOrNull()
                    val build =
                        providers.gradleProperty("windowsPackageBuild").orNull?.toIntOrNull()
                            ?: alphaNumber ?: patch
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
                "java.naming",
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
                    "-XX:MaxDirectMemorySize=128m",
                    "-Xms32m",
                    "-Xmx384m",
                    "-XX:+UseG1GC",
                    "-XX:MinHeapFreeRatio=10",
                    "-XX:MaxHeapFreeRatio=20",
                    "-XX:+ExplicitGCInvokesConcurrent",
                    "-XX:ParallelGCThreads=2",
                    "-XX:ConcGCThreads=1",
                    "-XX:CICompilerCount=2",
                    "-Dskiko.gpu.resourceCacheLimit=64m",
                    "-Dorg.bytedeco.javacpp.maxPhysicalBytes=0",
                    "-Dorg.bytedeco.javacpp.maxBytes=0",
                )
            when (platform) {
                "linux" -> {
                    jvmArgs += "--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED"
                }

                "mac" -> {
                    jvmArgs +=
                        listOf(
                            "--add-opens=java.desktop/sun.lwawt=ALL-UNNAMED",
                            "--add-opens=java.desktop/sun.lwawt.macosx=ALL-UNNAMED",
                        )
                }
            }

            windows {
                iconFile.set(project.file("src/desktopMain/resources/logo.ico"))
            }
            linux {
                iconFile.set(project.file("src/desktopMain/resources/logo.png"))
                jvmArgs += listOf("-Djava.locale.providers=CLDR,SPI", "-Dwebkit.disable.dmabuf.renderer=1")
            }
            macOS {
                bundleID = "com.metrolist.desktop"
                infoPlist {
                    extraKeysRawXml =
                        """
                        <key>NSLocalNetworkUsageDescription</key>
                        <string>Metrolist uses the local network to find and control casting devices.</string>
                        <key>NSBonjourServices</key>
                        <array>
                            <string>_fcast._tcp</string>
                            <string>_googlecast._tcp</string>
                        </array>
                        """.trimIndent()
                }
                iconFile.set(project.file("src/desktopMain/resources/logo.icns"))
                dmgPackageVersion = packageVersion
                dockName = "Metrolist"
            }
        }
    }
}

abstract class PatchDmgVolumeIconTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val iconFile: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val dmgDirectory: DirectoryProperty

    @TaskAction
    fun patch() {
        val os =
            org.gradle.internal.os.OperatingSystem
                .current()
        if (!os.isMacOsX) return

        val icon = iconFile.get().asFile
        val dmgDir = dmgDirectory.get().asFile
        if (!icon.isFile || !dmgDir.isDirectory) return

        dmgDir
            .walkTopDown()
            .filter { it.isFile && it.extension.equals("dmg", ignoreCase = true) }
            .forEach { dmgFile ->
                patchDmg(dmgFile, icon)
            }
    }

    private fun patchDmg(
        dmgFile: File,
        iconFile: File,
    ) {
        val rwDmg = File(dmgFile.parentFile, "${dmgFile.nameWithoutExtension}-patch-rw.dmg")
        if (rwDmg.exists()) rwDmg.delete()

        val convertToRw =
            ProcessBuilder("hdiutil", "convert", dmgFile.absolutePath, "-format", "UDRW", "-o", rwDmg.absolutePath)
                .redirectErrorStream(true)
                .start()
        if (convertToRw.waitFor() != 0) return

        val mountDir = Files.createTempDirectory("metrolist-dmg-mount").toFile()
        val attach =
            ProcessBuilder("hdiutil", "attach", rwDmg.absolutePath, "-mountpoint", mountDir.absolutePath, "-nobrowse")
                .redirectErrorStream(true)
                .start()
        if (attach.waitFor() != 0) {
            rwDmg.delete()
            mountDir.delete()
            return
        }

        try {
            val volumeIcon = File(mountDir, ".VolumeIcon.icns")
            volumeIcon.setWritable(true)
            iconFile.copyTo(volumeIcon, overwrite = true)
            val setFileBin = if (File("/usr/bin/SetFile").exists()) "/usr/bin/SetFile" else "SetFile"
            ProcessBuilder(setFileBin, "-c", "icnC", volumeIcon.absolutePath).start().waitFor()
            ProcessBuilder(setFileBin, "-a", "C", mountDir.absolutePath).start().waitFor()
            volumeIcon.setWritable(false)
        } finally {
            for (attempt in 1..5) {
                val detach = ProcessBuilder("hdiutil", "detach", mountDir.absolutePath, "-force").start()
                if (detach.waitFor() == 0) break
                Thread.sleep(1000)
            }
            mountDir.delete()
        }

        val convertToRo =
            ProcessBuilder(
                "hdiutil",
                "convert",
                rwDmg.absolutePath,
                "-format",
                "ULMO",
                "-o",
                dmgFile.absolutePath,
                "-ov",
            ).redirectErrorStream(true).start()
        convertToRo.waitFor()
        rwDmg.delete()

        val script =
            """
            import Cocoa
            if let image = NSImage(contentsOfFile: "${iconFile.absolutePath}") {
                NSWorkspace.shared.setIcon(image, forFile: "${dmgFile.absolutePath}")
            }
            """.trimIndent()
        runCatching {
            ProcessBuilder("swift", "-e", script)
                .redirectErrorStream(true)
                .start()
                .waitFor()
        }
    }
}

if (platform == "mac") {
    val patchPackageDmgVolumeIcon =
        tasks.register<PatchDmgVolumeIconTask>("patchPackageDmgVolumeIcon") {
            iconFile.set(layout.projectDirectory.file("src/desktopMain/resources/logo.icns"))
            dmgDirectory.set(layout.buildDirectory.dir("compose/binaries/main/dmg"))
        }
    tasks.matching { it.name == "packageDmg" }.configureEach {
        finalizedBy(patchPackageDmgVolumeIcon)
    }

    val patchPackageReleaseDmgVolumeIcon =
        tasks.register<PatchDmgVolumeIconTask>("patchPackageReleaseDmgVolumeIcon") {
            iconFile.set(layout.projectDirectory.file("src/desktopMain/resources/logo.icns"))
            dmgDirectory.set(layout.buildDirectory.dir("compose/binaries/main-release/dmg"))
        }
    tasks.matching { it.name == "packageReleaseDmg" }.configureEach {
        finalizedBy(patchPackageReleaseDmgVolumeIcon)
    }
}

tasks.matching { it.name == "prepareAppResources" }.configureEach {
    dependsOn(syncExternalResources)
}

tasks
    .matching {
        it.name == "build" ||
            it.name == "createReleaseDistributable" ||
            it.name.startsWith("packageRelease")
    }.configureEach {
        dependsOn(":shared:verifyDesktopJarIntegrity")
    }

val verifyReleaseDistributableJars =
    tasks.register("verifyReleaseDistributableJars") {
        group = "verification"
        description = "Verifies the Java 25 runtime, packaged JAR entries, and compiled application classes."
        dependsOn("createReleaseDistributable")
        val appDirectory = layout.buildDirectory.dir("compose/binaries/main-release/app")
        val desktopClasses = layout.buildDirectory.dir("classes/kotlin/jvm/main")
        val sharedClasses = project(":shared").layout.buildDirectory.dir("classes/kotlin/desktop/main")
        inputs.dir(appDirectory)
        inputs.dir(desktopClasses)
        inputs.dir(sharedClasses)

        val expectedSqlitePrefix = "org/sqlite/native/$sqliteNativePath/"
        val requireLinuxArm64WebView = currentOperatingSystem.isLinux && isArm64

        doLast {
            val root = appDirectory.get().asFile
            val runtimeRelease =
                root.walkTopDown().single { it.name == "release" && it.parentFile.resolve("lib/modules").isFile }
            val runtimeProperties = Properties().apply { runtimeRelease.inputStream().use(::load) }
            check(Runtime.Version.parse(runtimeProperties.getProperty("JAVA_VERSION").trim('"')).feature() == 25) {
                "Release distributable must bundle Java 25"
            }
            val jars = root.walkTopDown().filter { it.isFile && it.extension.equals("jar", ignoreCase = true) }.toList()
            if (jars.isEmpty()) throw GradleException("Release distributable contains no JARs at ${root.absolutePath}")

            URLClassLoader(jars.map { it.toURI().toURL() }.toTypedArray(), ClassLoader.getPlatformClassLoader()).use { loader ->
                listOf(
                    "com.atilika.kuromoji.viterbi.ViterbiNode\$Type",
                    "javax.jmdns.ServiceInfo\$Fields",
                ).forEach { className ->
                    check(loader.loadClass(className).enumConstants?.isNotEmpty() == true) {
                        "Release enum $className must retain values() for EnumMap reflection"
                    }
                }
            }

            val packagedEntries = mutableSetOf<String>()
            jars.forEach { jar ->
                ZipFile(jar).use { archive ->
                    val entries = archive.entries().asSequence().toList()
                    entries.forEach { packagedEntries += it.name }
                    entries.filterNot { it.isDirectory }.forEach { entry ->
                        archive.getInputStream(entry).use { it.copyTo(OutputStream.nullOutputStream()) }
                    }
                }
            }
            if (requireLinuxArm64WebView && "linux-aarch64/libcomposewebview_wry.so" !in packagedEntries) {
                throw GradleException("Release distributable is missing the Linux ARM64 WebView native library")
            }
            val sqliteNatives = packagedEntries.filter { it.startsWith("org/sqlite/native/") && !it.endsWith('/') }
            if (sqliteNatives.isEmpty() || sqliteNatives.any { !it.startsWith(expectedSqlitePrefix) }) {
                throw GradleException("Release distributable must contain only $expectedSqlitePrefix SQLite natives")
            }
            val compiledClasses =
                listOf(desktopClasses.get().asFile, sharedClasses.get().asFile)
                    .flatMap { classesDirectory ->
                        classesDirectory
                            .walkTopDown()
                            .filter { it.isFile && it.extension == "class" }
                            .map { it.relativeTo(classesDirectory).invariantSeparatorsPath }
                            .toList()
                    }.toSet()
            if (compiledClasses.isEmpty()) throw GradleException("Desktop compilation produced no application classes")
            val missingClasses = compiledClasses - packagedEntries
            if (missingClasses.isNotEmpty()) {
                throw GradleException("Release distributable is missing ${missingClasses.size} compiled application classes")
            }
        }
    }

tasks
    .matching { it.name in setOf("assembleWindowsRelease", "packageReleaseDmg", "packageReleaseAppImage") }
    .configureEach { dependsOn(verifyReleaseDistributableJars) }

// Helper task: create a reproducible AppImage locally using appimagetool
tasks.register("createAppImageLocal") {
    group = "distribution"
    description = "Creates an AppImage using local appimagetool (downloads it if missing)."
    notCompatibleWithConfigurationCache("This task launches appimagetool directly and is intentionally untracked for local packaging runs.")
    dependsOn("patchLinuxLauncher")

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
        appDir.deleteRecursively()
        if (!packageAppDir.copyRecursively(appDir, overwrite = true)) {
            throw GradleException("Failed to create the AppImage staging directory")
        }
        packageAppDir
            .walkTopDown()
            .filter { it.isFile && it.canExecute() }
            .forEach { source -> File(appDir, source.relativeTo(packageAppDir).path).setExecutable(true, false) }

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
StartupWMClass=Metrolist
Comment=Metrolist music client
Categories=AudioVideo;Player;
Terminal=false
            """.trimIndent(),
        )

        val appRunFile = file("${appDir.absolutePath}/AppRun")
        appRunFile.writeText(
            "#!/bin/sh\n" +
                $$"""
export MALLOC_ARENA_MAX=4
export MALLOC_MMAP_THRESHOLD_="${MALLOC_MMAP_THRESHOLD_:-131072}"
exec "$APPDIR/bin/Metrolist" "$@"
                """.trimIndent(),
        )
        appRunFile.setExecutable(true, false)

        val appIconFile = file("${appDir.absolutePath}/Metrolist.png")
        val sourceIcon = file("src/desktopMain/resources/logo.png")
        if (!sourceIcon.exists()) {
            throw GradleException("Missing AppImage icon source at ${sourceIcon.absolutePath}")
        }
        sourceIcon.copyTo(appIconFile, overwrite = true)

        // Create symlink so that $APPDIR/resources points to lib/app/resources (fixes playback timing)
        val resourcesLink = file("${appDir.absolutePath}/resources")
        if (!resourcesLink.exists()) {
            Files.createSymbolicLink(
                resourcesLink.toPath(),
                File("lib/app/resources").toPath(),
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

        fun patchCfgFile(file: File) {
            if (!file.exists()) return
            val lines = file.readLines()
            var classpathReplaced = false
            val patchedLines = mutableListOf<String>()
            for (line in lines) {
                if (line.startsWith("app.classpath=")) {
                    if (!classpathReplaced) {
                        patchedLines.add($$"app.classpath=$APPDIR/*")
                        classpathReplaced = true
                    }
                } else {
                    patchedLines.add(line)
                }
            }
            file.writeText(patchedLines.joinToString("\n") + "\n")
        }

        if (!launcher.exists()) {
            logger.warn("patchLinuxLauncher: ${launcher.absolutePath} not found, skipping.")
            return@doLast
        }
        if (realBinary.exists()) {
            listOf(cfgFile, newCfgFile, libAppDir.resolve("Metrolist.bin.cfg")).forEach { patchCfgFile(it) }
            logger.info("patchLinuxLauncher: already patched, skipping.")
            return@doLast
        }

        // Rename the real binary
        launcher.renameTo(realBinary)

        // Patch config file to use wildcard classpath (JDK-8380085 fix) and copy for launcher
        if (cfgFile.exists()) {
            patchCfgFile(cfgFile)
            cfgFile.copyTo(newCfgFile, overwrite = true)
            cfgFile.copyTo(libAppDir.resolve("Metrolist.bin.cfg"), overwrite = true)
        } else {
            patchCfgFile(newCfgFile)
            patchCfgFile(libAppDir.resolve("Metrolist.bin.cfg"))
        }

        // Write the wrapper script
        launcher.writeText(
            "#!/bin/sh\n" +
                $$"""
# ── Display detection ────────────────────────────────────────────────────────
if [ -z "$DISPLAY" ]; then
    for sock in /tmp/.X11-unix/X* "$XDG_RUNTIME_DIR"/X11/X* "$XDG_RUNTIME_DIR"/x11-display; do
        if [ -e "$sock" ]; then
            num="${sock##*X}"
            if [ -n "$num" ] && [ "$num" -eq "$num" ] 2>/dev/null; then
                export DISPLAY=":$num"
                break
            fi
        fi
    done
    if [ -z "$DISPLAY" ]; then
        export DISPLAY=":0"
    fi
fi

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
# Return large freed native buffers to the OS rather than retaining them in malloc arenas.
export MALLOC_MMAP_THRESHOLD_="${MALLOC_MMAP_THRESHOLD_:-131072}"

# ── WebView compatibility (fix black screen / GBM errors) ────────────────────
# WebKitGTK (used by Wry) often fails with GBM errors on certain drivers/Wayland.
export WEBKIT_DISABLE_DMABUF_RENDERER=1
export WEBKIT_DISABLE_COMPOSITING_MODE=1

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

fun registerWindowsPortableArchive(
    taskName: String,
    buildType: String,
    distributableTask: String,
    appDirectory: String,
    archiveName: String,
) {
    val manifestFile = layout.buildDirectory.file("windows-portable/$buildType/install-manifest.json")
    val manifestVersion = appVersion
    val generateManifest =
        tasks.register("generate${buildType}WindowsInstallManifest") {
            outputs.file(manifestFile)
            doLast {
                val output = manifestFile.get().asFile
                output.parentFile.mkdirs()
                val manifest =
                    mapOf(
                        "schema" to 1,
                        "appId" to "com.metrolist.desktop",
                        "version" to manifestVersion,
                        "platform" to "windows",
                        "architecture" to "x86_64",
                        "launcher" to "Metrolist.exe",
                    )
                output.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(manifest)) + "\n")
            }
        }
    val appDir = layout.buildDirectory.dir("compose/binaries/$appDirectory/app/Metrolist")
    tasks.register<Zip>(taskName) {
        group = "distribution"
        description = "Assembles the $buildType portable Windows ZIP."
        notCompatibleWithConfigurationCache("This task validates the native Windows distribution at execution time.")
        dependsOn(generateManifest)
        if (org.gradle.internal.os.OperatingSystem
                .current()
                .isWindows
        ) {
            dependsOn(distributableTask)
        }
        destinationDirectory.set(rootProject.layout.projectDirectory.dir("dist"))
        archiveFileName.set(archiveName)
        isReproducibleFileOrder = true
        isPreserveFileTimestamps = false
        from(appDir) {
            exclude("install-manifest.json")
        }
        from(manifestFile)

        doFirst {
            if (!org.gradle.internal.os.OperatingSystem
                    .current()
                    .isWindows
            ) {
                throw GradleException("$taskName can only run on Windows")
            }
            val directory = appDir.get().asFile
            if (!directory.isDirectory || !directory.resolve("Metrolist.exe").isFile) {
                throw GradleException("Windows application directory is incomplete at ${directory.absolutePath}")
            }
            val requiredLoginHelperResources =
                setOf(
                    "metro-wv2-helper.exe",
                    "metro-wv2-helper.exe.sha256",
                    "metrolist-media-controls.dll",
                    "metrolist-media-controls.dll.sha256",
                )
            val packagedFiles =
                directory
                    .walkTopDown()
                    .filter(File::isFile)
                    .map { it.relativeTo(directory).invariantSeparatorsPath }
                    .toSet()
            requiredLoginHelperResources.forEach { requiredPath ->
                val resourceSuffixes = setOf("resources/$requiredPath", "resources/windows/$requiredPath")
                if (packagedFiles.none { packagedFile -> resourceSuffixes.any(packagedFile::endsWith) }) {
                    throw GradleException("Windows application directory is missing resources/$requiredPath")
                }
            }
        }
    }
}

registerWindowsPortableArchive(
    taskName = "assembleWindowsRelease",
    buildType = "Release",
    distributableTask = "createReleaseDistributable",
    appDirectory = "main-release",
    archiveName = "Metrolist-Desktop-Windows.zip",
)

registerWindowsPortableArchive(
    taskName = "assembleWindowsDebug",
    buildType = "Debug",
    distributableTask = "createDistributable",
    appDirectory = "main",
    archiveName = "Metrolist-Desktop-Windows-Debug.zip",
)
