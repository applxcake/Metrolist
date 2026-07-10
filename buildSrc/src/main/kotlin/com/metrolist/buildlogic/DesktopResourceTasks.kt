package com.metrolist.buildlogic

import java.io.File
import java.net.URI
import java.security.MessageDigest
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

@CacheableTask
abstract class SetupGStreamerPlugins : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:Input
    abstract val candidatePluginDirectories: ListProperty<String>

    @get:Input
    abstract val candidateLibraryDirectories: ListProperty<String>

    @get:Input
    abstract val candidateGioModuleDirectories: ListProperty<String>

    @get:Input
    abstract val candidateScannerDirectories: ListProperty<String>

    @get:Input
    abstract val fedoraArch: Property<String>

    @get:Input
    abstract val fedoraRelease: Property<String>

    @get:Input
    abstract val fedoraPackageVersions: MapProperty<String, String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val systemFiles: ConfigurableFileCollection

    @TaskAction
    fun prepare() {
        val out = outputDirectory.get().asFile
        out.deleteRecursively()
        val pluginsDir = File(out, "plugins").also { it.mkdirs() }
        val libDir = File(out, "lib").also { it.mkdirs() }
        val gioModulesDir = File(out, "gio-modules").also { it.mkdirs() }
        val scannerDir = File(out, "scanner").also { it.mkdirs() }

        val sysPluginsDir = firstDirectory(candidatePluginDirectories.get())
        val sysLibDir = firstDirectory(candidateLibraryDirectories.get())
        if (sysPluginsDir != null && sysLibDir != null) {
            logger.lifecycle("GStreamer: using system installation at $sysPluginsDir")
            copyFromDir(sysPluginsDir, pluginsDir, ESSENTIAL_PLUGINS)
            ESSENTIAL_LIBS.forEach { copyFromDir(sysLibDir, libDir, listOf(it), followSymlinks = true) }
            firstDirectory(candidateGioModuleDirectories.get())?.let {
                copyFromDir(it, gioModulesDir, GIO_MODULES)
            }
            firstDirectory(candidateScannerDirectories.get())?.let {
                copyScanner(scannerDir, it)
            }
            logger.lifecycle("GStreamer: system copy done - plugins:${pluginsDir.listFiles()?.size} libs:${libDir.listFiles()?.size}")
            return
        }

        logger.lifecycle("GStreamer: no system installation found, downloading from Fedora Koji")
        val arch = fedoraArch.get()
        val release = fedoraRelease.get()
        val packageVersions = fedoraPackageVersions.get()
        val releaseSuffix = "1.fc$release"
        val packages =
            listOf(
                Package("gstreamer1", packageVersions.getValue("gstreamer1"), releaseSuffix, arch),
                Package("gstreamer1-plugins-base", packageVersions.getValue("gstreamer1-plugins-base"), releaseSuffix, arch),
                Package("gstreamer1-plugins-good", packageVersions.getValue("gstreamer1-plugins-good"), releaseSuffix, arch),
                Package("libsoup3", packageVersions.getValue("libsoup3"), releaseSuffix, arch),
                Package("glib-networking", packageVersions.getValue("glib-networking"), releaseSuffix, arch),
            )

        val temporaryDir = File(out, "rpm-extract").also { it.mkdirs() }
        val downloadDir = File(temporaryDir, "downloads").also { it.mkdirs() }
        packages.forEach { pkg ->
            val url =
                "https://kojipkgs.fedoraproject.org/packages/${pkg.name}/${pkg.version}/${pkg.release}/${pkg.arch}/" +
                    "${pkg.name}-${pkg.version}-${pkg.release}.${pkg.arch}.rpm"
            val rpmFile = File(downloadDir, "${pkg.name}.rpm")
            if (!rpmFile.exists()) {
                logger.lifecycle("  downloading ${pkg.name}")
                URI(url).toURL().openStream().use { input ->
                    rpmFile.outputStream().use(input::copyTo)
                }
            }

            logger.lifecycle("  extracting ${pkg.name}")
            val extractDir = File(temporaryDir, pkg.name)
            extractRpm(rpmFile, extractDir)
            val libRelativePath =
                listOf("usr/lib64", "usr/lib").firstOrNull { File(extractDir, it).isDirectory }
                    ?: return@forEach
            val packagePluginDir = File(extractDir, "$libRelativePath/gstreamer-1.0")
            if (packagePluginDir.isDirectory) copyFromDir(packagePluginDir, pluginsDir, ESSENTIAL_PLUGINS)
            val packageGioDir = File(extractDir, "$libRelativePath/gio/modules")
            if (packageGioDir.isDirectory) copyFromDir(packageGioDir, gioModulesDir, GIO_MODULES)
            listOf("usr/libexec/gstreamer-1.0", "$libRelativePath/gstreamer-1.0").forEach { scannerPath ->
                File(extractDir, scannerPath).takeIf(File::isDirectory)?.let { copyScanner(scannerDir, it) }
            }
            File(extractDir, libRelativePath).takeIf(File::isDirectory)?.let { packageLibDir ->
                ESSENTIAL_LIBS.forEach { copyFromDir(packageLibDir, libDir, listOf(it), followSymlinks = true) }
            }
        }

        if (pluginsDir.listFiles().isNullOrEmpty()) {
            throw GradleException(
                "setupGStreamerPlugins: failed to obtain any GStreamer plugins. " +
                    "Either install GStreamer or check -PfedoraRelease / -PfedoraPkgVer.",
            )
        }
        logger.lifecycle("GStreamer: download complete - plugins:${pluginsDir.listFiles()?.size} libs:${libDir.listFiles()?.size}")
    }

    private fun firstDirectory(candidates: List<String>): File? =
        candidates.asSequence().map(::File).firstOrNull(File::isDirectory)

    private fun copyFromDir(
        sourceDirectory: File,
        destinationDirectory: File,
        names: List<String>,
        followSymlinks: Boolean = false,
    ) {
        names.forEach { name ->
            val source = File(sourceDirectory, name)
            if (!source.exists()) return@forEach
            if (followSymlinks) {
                val canonical = source.canonicalFile
                if (canonical != source) canonical.copyTo(File(destinationDirectory, canonical.name), overwrite = true)
            }
            source.copyTo(File(destinationDirectory, name), overwrite = true)
        }
    }

    private fun copyScanner(destinationDirectory: File, sourceDirectory: File): Boolean {
        val source = File(sourceDirectory, SCANNER_NAME)
        if (!source.exists()) return false
        val destination = source.copyTo(File(destinationDirectory, SCANNER_NAME), overwrite = true)
        destination.setExecutable(true, false)
        return true
    }

    private fun extractRpm(rpm: File, destination: File) {
        destination.mkdirs()
        val extracted =
            listOf(
                listOf("bsdtar", "xf", rpm.absolutePath, "-C", destination.absolutePath),
                listOf("tar", "--zstd", "-xf", rpm.absolutePath, "-C", destination.absolutePath),
            ).any { command ->
                runCatching {
                    ProcessBuilder(command).redirectErrorStream(true).start().let {
                        it.inputStream.transferTo(java.io.OutputStream.nullOutputStream())
                        it.waitFor() == 0
                    }
                }.getOrDefault(false)
            }
        if (extracted) return

        val rpmToCpio = ProcessBuilder("rpm2cpio", rpm.absolutePath).redirectErrorStream(true).start()
        val cpio = ProcessBuilder("cpio", "-idmv").directory(destination).redirectErrorStream(true).start()
        rpmToCpio.inputStream.use { input -> cpio.outputStream.use(input::copyTo) }
        rpmToCpio.waitFor()
        if (cpio.waitFor() != 0) {
            throw GradleException("Cannot extract RPM - install bsdtar, tar with zstd, or rpm2cpio and cpio")
        }
    }

    private data class Package(
        val name: String,
        val version: String,
        val release: String,
        val arch: String,
    )

    companion object {
        val ESSENTIAL_PLUGINS =
            listOf(
                "libgstcoreelements.so", "libgstcoretracers.so",
                "libgstplayback.so", "libgsttypefindfunctions.so", "libgstapp.so",
                "libgstaudioconvert.so", "libgstaudioresample.so", "libgstvolume.so",
                "libgstsoup.so", "libgstisomp4.so", "libgstautodetect.so",
                "libgstaudioparsers.so", "libgstrawparse.so",
                "libgstvideoconvertscale.so", "libgstvideorate.so",
                "libgstadder.so", "libgstgio.so", "libgstadaptivedemux2.so",
                "libgstmatroska.so", "libgstaudiomixer.so", "libgstaudiorate.so",
            )
        val ESSENTIAL_LIBS =
            listOf(
                "libgstreamer-1.0.so.0", "libgstbase-1.0.so.0",
                "libgstcontroller-1.0.so.0", "libgstnet-1.0.so.0",
                "libgsttag-1.0.so.0", "libgstvideo-1.0.so.0", "libgstaudio-1.0.so.0",
                "libgstpbutils-1.0.so.0", "libgstallocators-1.0.so.0",
                "libgstriff-1.0.so.0", "libgstrtp-1.0.so.0", "libsoup-3.0.so.0",
            )
        val GIO_MODULES = listOf("libgiognutls.so", "libgiognomeproxy.so", "libgiolibproxy.so")
        const val SCANNER_NAME = "gst-plugin-scanner"

        fun collectSystemFiles(
            pluginDirectories: List<String>,
            libraryDirectories: List<String>,
            gioDirectories: List<String>,
            scannerDirectories: List<String>,
        ): List<File> {
            val pluginDirectory = pluginDirectories.asSequence().map(::File).firstOrNull(File::isDirectory)
            val libraryDirectory = libraryDirectories.asSequence().map(::File).firstOrNull(File::isDirectory)
            if (pluginDirectory == null || libraryDirectory == null) return emptyList()

            val files = mutableListOf<File>()
            ESSENTIAL_PLUGINS.mapTo(files) { File(pluginDirectory, it) }
            ESSENTIAL_LIBS.forEach { name ->
                val file = File(libraryDirectory, name)
                files += file
                if (file.exists() && file.canonicalFile != file) files += file.canonicalFile
            }
            gioDirectories.asSequence().map(::File).firstOrNull(File::isDirectory)?.let { directory ->
                GIO_MODULES.mapTo(files) { File(directory, it) }
            }
            scannerDirectories.asSequence().map(::File).firstOrNull(File::isDirectory)?.let {
                files += File(it, SCANNER_NAME)
            }
            return files.filter(File::exists).distinctBy(File::getAbsolutePath)
        }
    }
}

@CacheableTask
abstract class GenerateSidecarChecksums : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sidecarFiles: ConfigurableFileCollection

    @get:Internal
    abstract val externalDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val output = outputDirectory.get().asFile
        output.deleteRecursively()
        output.mkdirs()
        val external = externalDirectory.get().asFile
        val sidecars =
            listOf(
                Triple("bgutil-ytdlp-pot-provider-rs", "linux", "bgutil-ytdlp-pot-provider-rs.sha256"),
                Triple("bgutil-ytdlp-pot-provider-rs", "macos", "bgutil-ytdlp-pot-provider-rs.sha256"),
                Triple("bgutil-ytdlp-pot-provider-rs.exe", "windows", "bgutil-ytdlp-pot-provider-rs.exe.sha256"),
            )
        sidecars.forEach { (sourceName, platform, checksumName) ->
            val source = File(external, sourceName)
            if (!source.isFile) return@forEach
            val checksum =
                MessageDigest.getInstance("SHA-256")
                    .digest(source.readBytes())
                    .joinToString("") { "%02x".format(it) }
            File(output, "$platform/$checksumName").also {
                it.parentFile.mkdirs()
                it.writeText(checksum)
            }
        }
    }
}
