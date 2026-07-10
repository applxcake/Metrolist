import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.net.URI
import java.nio.file.Files
import java.security.MessageDigest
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
}

group = "com.metrolist"
version = "14.0.0-a1"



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
                implementation(libs.ui)
                implementation(libs.components.resources)
            }
        }

        getByName("jvmMain") {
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
                implementation(libs.slf4j.simple)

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
                implementation(libs.jsystemthemedetector)

                // Better Linux system tray support with ComposeNativeTray
                implementation(libs.composenativetray)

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

val generateProtobufClasses = tasks.register<Exec>("generateProtobufClasses") {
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
val compileProtobufClasses = tasks.register<JavaCompile>("compileProtobufClasses") {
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
val copyProtoClasses = tasks.register<Copy>("copyProtoClasses") {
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

// GStreamer resources extracted from system for self-contained Linux distribution
val gstreamerResourcesDir = layout.buildDirectory.dir("gstreamer-resources")

val setupGStreamerPlugins = tasks.register("setupGStreamerPlugins") {
    notCompatibleWithConfigurationCache("Downloads native GStreamer .so files at build time — relies on koji.mageia.org mirrors")
    group = "build"
    description = "Bundles GStreamer plugins, shared libraries, and GIO TLS modules into build/gstreamer-resources/ for self-contained Linux execution."
    enabled = platform == "linux"
    outputs.dir(gstreamerResourcesDir)

    doLast {
        val out = gstreamerResourcesDir.get().asFile
        val pluginsDir = File(out, "plugins").also { it.mkdirs() }
        val libDir = File(out, "lib").also { it.mkdirs() }
        val gioModulesDir = File(out, "gio-modules").also { it.mkdirs() }
        val scannerDir = File(out, "scanner").also { it.mkdirs() }

        val essentialPlugins = listOf(
            "libgstcoreelements.so", "libgstcoretracers.so",
            "libgstplayback.so", "libgsttypefindfunctions.so", "libgstapp.so",
            "libgstaudioconvert.so", "libgstaudioresample.so", "libgstvolume.so",
            "libgstsoup.so", "libgstisomp4.so", "libgstautodetect.so",
            "libgstaudioparsers.so", "libgstrawparse.so",
            "libgstvideoconvertscale.so", "libgstvideorate.so",
            "libgstadder.so", "libgstgio.so", "libgstadaptivedemux2.so",
            "libgstmatroska.so", "libgstaudiomixer.so", "libgstaudiorate.so",
        )
        val essentialLibs = listOf(
            "libgstreamer-1.0.so.0", "libgstbase-1.0.so.0",
            "libgstcontroller-1.0.so.0", "libgstnet-1.0.so.0",
            "libgsttag-1.0.so.0", "libgstvideo-1.0.so.0", "libgstaudio-1.0.so.0",
            "libgstpbutils-1.0.so.0", "libgstallocators-1.0.so.0",
            "libgstriff-1.0.so.0", "libgstrtp-1.0.so.0", "libsoup-3.0.so.0",
        )
        val gioModules = listOf("libgiognutls.so", "libgiognomeproxy.so", "libgiolibproxy.so")
        val scannerName = "gst-plugin-scanner"

        fun copyFromDir(srcDir: File, dstDir: File, names: List<String>, followSymlinks: Boolean = false) {
            for (name in names) {
                val src = File(srcDir, name)
                if (!src.exists()) continue
                if (followSymlinks) {
                    val real = src.canonicalFile
                    if (real != src) real.copyTo(File(dstDir, real.name), overwrite = true)
                }
                src.copyTo(File(dstDir, name), overwrite = true)
            }
        }
        fun copyScanner(scannerDir: File, srcDir: File): Boolean {
            val s = File(srcDir, scannerName)
            if (!s.exists()) return false
            s.copyTo(File(scannerDir, scannerName), overwrite = true)
            File(scannerDir, scannerName).setExecutable(true, false)
            return true
        }

        val candidatePluginDirs = listOf(
            "/usr/lib64/gstreamer-1.0", "/usr/lib/x86_64-linux-gnu/gstreamer-1.0",
            "/usr/lib/gstreamer-1.0", "/usr/lib/i386-linux-gnu/gstreamer-1.0",
        )
        val candidateLibDirs = listOf("/usr/lib64", "/usr/lib/x86_64-linux-gnu", "/usr/lib")
        val candidateGioModuleDirs = listOf(
            "/usr/lib64/gio/modules", "/usr/lib/x86_64-linux-gnu/gio/modules", "/usr/lib/gio/modules",
        )
        val candidateScannerDirs = listOf(
            "/usr/libexec/gstreamer-1.0", "/usr/lib/gstreamer-1.0",
            "/usr/lib/x86_64-linux-gnu/gstreamer-1.0",
        )

        val sysPluginsDir = candidatePluginDirs.firstOrNull { File(it).isDirectory }
        val sysLibDir = candidateLibDirs.firstOrNull { File(it).isDirectory }

        if (sysPluginsDir != null && sysLibDir != null) {
            logger.lifecycle("GStreamer: using system installation at $sysPluginsDir")
            copyFromDir(File(sysPluginsDir), pluginsDir, essentialPlugins)
            for (lib in essentialLibs) { copyFromDir(File(sysLibDir), libDir, listOf(lib), followSymlinks = true) }

            val sysGioDir = candidateGioModuleDirs.firstOrNull { File(it).isDirectory }
            if (sysGioDir != null) copyFromDir(File(sysGioDir), gioModulesDir, gioModules)

            val sysScannerDir = candidateScannerDirs.firstOrNull { File(it).isDirectory }
            if (sysScannerDir != null) copyScanner(scannerDir, File(sysScannerDir))

            logger.lifecycle("GStreamer: system copy done — plugins:${pluginsDir.listFiles()?.size} libs:${libDir.listFiles()?.size}")
            return@doLast
        }

        logger.lifecycle("GStreamer: no system installation found, downloading from Fedora Koji…")

        val arch = providers.gradleProperty("fedoraArch").orElse("x86_64").get()
        val release = providers.gradleProperty("fedoraRelease").orElse("44").get()
        val prefix = "1.fc$release"

        // Package definitions (name → version), customisable via -PfedoraPkgVer=name=ver,…
        val pkgVerDefaults = mapOf(
            "gstreamer1" to "1.28.4",
            "gstreamer1-plugins-base" to "1.28.4",
            "gstreamer1-plugins-good" to "1.28.4",
            "libsoup3" to "3.6.6",
            "glib-networking" to "2.80.1",
        )
        val pkgVerOverride = providers.gradleProperty("fedoraPkgVer").orElse("").get()
            .split(",").filter { it.contains("=") }
            .associate { kv -> kv.split("=").let { it[0].trim() to it[1].trim() } }
        val pkgVer = pkgVerDefaults + pkgVerOverride

        data class Pkg(val name: String, val version: String, val release: String, val arch: String)
        val pkgs = listOf(
            Pkg("gstreamer1", pkgVer["gstreamer1"]!!, prefix, arch),
            Pkg("gstreamer1-plugins-base", pkgVer["gstreamer1-plugins-base"]!!, prefix, arch),
            Pkg("gstreamer1-plugins-good", pkgVer["gstreamer1-plugins-good"]!!, prefix, arch),
            Pkg("libsoup3", pkgVer["libsoup3"]!!, prefix, arch),
            Pkg("glib-networking", pkgVer["glib-networking"]!!, prefix, arch),
        )

        val tmp = File(out, "rpm-extract").also { it.mkdirs() }
        val downloadDir = File(tmp, "downloads").also { it.mkdirs() }

        fun extractRpm(rpm: File, into: File) {
            into.mkdirs()
            var ok = false
            for (cmd in listOf(
                listOf("bsdtar", "xf", rpm.absolutePath, "-C", into.absolutePath),
                listOf("tar", "--zstd", "-xf", rpm.absolutePath, "-C", into.absolutePath),
            )) {
                ok = ProcessBuilder(cmd).redirectErrorStream(true).start().let { it.waitFor(); it.exitValue() == 0 }
                if (ok) break
            }
            if (!ok) {
                val rp = ProcessBuilder("rpm2cpio", rpm.absolutePath).redirectErrorStream(true).start()
                val cp = ProcessBuilder("cpio", "-idmv").directory(into).redirectErrorStream(true).start()
                rp.inputStream.copyTo(cp.outputStream); rp.waitFor(); cp.waitFor()
                ok = cp.exitValue() == 0
            }
            if (!ok) throw GradleException("Cannot extract RPM — install bsdtar, tar (zstd), or rpm2cpio+cpio")
        }

        for (pkg in pkgs) {
            val url = "https://kojipkgs.fedoraproject.org/packages/${pkg.name}/${pkg.version}/${pkg.release}/${pkg.arch}/${pkg.name}-${pkg.version}-${pkg.release}.${pkg.arch}.rpm"
            val rpmFile = File(downloadDir, "${pkg.name}.rpm")
            if (!rpmFile.exists()) {
                logger.lifecycle("  downloading ${pkg.name}…")
                URI(url).toURL().openStream().use { inp: java.io.InputStream ->
                    rpmFile.outputStream().use { out: java.io.OutputStream ->
                        inp.copyTo(out)
                    }
                }
            }
            logger.lifecycle("  extracting ${pkg.name}…")
            val extractDir = File(tmp, pkg.name)
            extractRpm(rpmFile, extractDir)

            val libRelPath = listOf("usr/lib64", "usr/lib").firstOrNull { File(extractDir, it).isDirectory } ?: continue

            val pdir = File(extractDir, "$libRelPath/gstreamer-1.0")
            if (pdir.isDirectory) copyFromDir(pdir, pluginsDir, essentialPlugins)

            val gdir = File(extractDir, "$libRelPath/gio/modules")
            if (gdir.isDirectory) copyFromDir(gdir, gioModulesDir, gioModules)

            for (srel in listOf("usr/libexec/gstreamer-1.0", "$libRelPath/gstreamer-1.0")) {
                val sdir = File(extractDir, srel)
                if (sdir.isDirectory) copyScanner(scannerDir, sdir)
            }

            val ldir = File(extractDir, libRelPath)
            if (ldir.isDirectory) {
                for (lib in essentialLibs) copyFromDir(ldir, libDir, listOf(lib), followSymlinks = true)
            }
        }

        if (pluginsDir.listFiles().isNullOrEmpty()) {
            throw GradleException("setupGStreamerPlugins: failed to obtain any GStreamer plugins. " +
                "Either install GStreamer on this system, or check -PfedoraRelease / -PfedoraPkgVer settings.")
        }

        logger.lifecycle("GStreamer: download complete — plugins:${pluginsDir.listFiles()?.size} libs:${libDir.listFiles()?.size}")
    }
}

val syncExternalResources = tasks.register<Sync>("syncExternalResources") {
    dependsOn(setupGStreamerPlugins)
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

    // Include GStreamer bundled plugins/libs/modules for self-contained distribution
    if (platform == "linux") {
        from(gstreamerResourcesDir) {
            into("gstreamer")
        }
    }

    doLast {
        val binaries =
            listOf(
                file("$destinationDir/linux/bgutil-ytdlp-pot-provider-rs"),
                file("$destinationDir/macos/bgutil-ytdlp-pot-provider-rs"),
                file("$destinationDir/windows/bgutil-ytdlp-pot-provider-rs.exe"),
            )
        binaries
            .filter { it.isFile }
            .forEach { binary ->
                val digest = MessageDigest.getInstance("SHA-256").digest(binary.readBytes())
                val hex = digest.joinToString("") { "%02x".format(it) }
                file("${binary.absolutePath}.sha256").writeText(hex)
            }
    }
}

tasks.withType<JavaExec>().configureEach {
    dependsOn(setupGStreamerPlugins)
    workingDir = rootProject.projectDir
    if (platform == "linux") {
        val gstreamerRes = gstreamerResourcesDir.get().asFile.absolutePath
        environment("LC_NUMERIC", "C")
        environment("GDK_BACKEND", "wayland")
        environment("_JAVA_AWT_WM_NONREPARENTING", "1")
        // Use OpenGL rendering to fix lag in focused/expanded player
        environment("SKIKO_RENDER_API", "OPENGL")
        // Enable Wayland support in Skiko
        environment("SKIKO_WAYLAND", "1")
        // Point GStreamer to our bundled plugins first (system compiled-in dirs still searched)
        environment("GST_PLUGIN_PATH", "$gstreamerRes/plugins")
        // GIO TLS module path (replaces hardcoded /usr/lib64/gio/modules)
        environment("GIO_EXTRA_MODULES", "$gstreamerRes/gio-modules")
        // Plugin scanner (GStreamer falls back to internal scan if missing)
        val scannerFile = File("$gstreamerRes/scanner/gst-plugin-scanner")
        if (scannerFile.exists()) {
            environment("GST_PLUGIN_SCANNER", scannerFile.absolutePath)
        }
        // Make bundled shared libs discoverable so plugins can find libsoup etc.
        environment("LD_LIBRARY_PATH", "$gstreamerRes/lib")
    }

    if (System.getProperty("os.name").contains("Mac")) {
        jvmArgs("--add-opens", "java.desktop/sun.awt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt=ALL-UNNAMED")
        jvmArgs("--add-opens", "java.desktop/sun.lwawt.macosx=ALL-UNNAMED")
        
        val brewPath = if (System.getProperty("os.arch").lowercase().contains("aarch64")) "/opt/homebrew/lib" else "/usr/local/lib"
        val existing = System.getenv("DYLD_FALLBACK_LIBRARY_PATH") ?: ""
        environment("DYLD_FALLBACK_LIBRARY_PATH", if (existing.isEmpty()) brewPath else "$existing:$brewPath")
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
export GST_PLUGIN_PATH="${'$'}APPDIR/resources/gstreamer/plugins"
export GIO_EXTRA_MODULES="${'$'}APPDIR/resources/gstreamer/gio-modules"
export LD_LIBRARY_PATH="${'$'}APPDIR/resources/gstreamer/lib${'$'}{LD_LIBRARY_PATH:+:${'$'}LD_LIBRARY_PATH}"
GST_SCANNER="${'$'}APPDIR/resources/gstreamer/scanner/gst-plugin-scanner"
if [ -x "${'$'}GST_SCANNER" ]; then
    export GST_PLUGIN_SCANNER="${'$'}GST_SCANNER"
fi
exec "${'$'}APPDIR/bin/Metrolist" "$@"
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
