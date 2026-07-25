package com.metrolist.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject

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
        if (sysPluginsDir == null || sysLibDir == null) {
            throw GradleException(
                "setupGStreamerPlugins requires a distro GStreamer installation with the base and good plugin sets.",
            )
        }

        logger.lifecycle("GStreamer: using distro installation at $sysPluginsDir")
        copyFromDir(sysPluginsDir, pluginsDir, ESSENTIAL_PLUGINS)
        ESSENTIAL_LIBS.forEach { copyFromDir(sysLibDir, libDir, listOf(it), followSymlinks = true) }
        firstDirectory(candidateGioModuleDirectories.get())?.let {
            copyFromDir(it, gioModulesDir, GIO_MODULES)
        }
        candidateScannerDirectories
            .get()
            .asSequence()
            .map(::File)
            .firstOrNull { File(it, SCANNER_NAME).isFile }
            ?.let { copyScanner(scannerDir, it) }

        bundleMissingLinuxSystemLibraries(libDir, pluginsDir)

        val missingPlugins = ESSENTIAL_PLUGINS.filterNot { File(pluginsDir, it).isFile }
        if (missingPlugins.isNotEmpty()) {
            throw GradleException("The distro GStreamer installation is missing required plugins: $missingPlugins")
        }
        val runtimeRoots =
            pluginsDir.listFiles().orEmpty().toList() +
                libDir.listFiles().orEmpty().toList() +
                gioModulesDir.listFiles().orEmpty().toList()
        copyRuntimeDependencies(runtimeRoots, libDir)
        validateRuntimeDependencies(
            pluginsDir.listFiles().orEmpty().toList() +
                libDir.listFiles().orEmpty().toList() +
                gioModulesDir.listFiles().orEmpty().toList(),
            libDir,
        )
        logger.lifecycle("GStreamer: AppImage runtime ready - plugins:${pluginsDir.listFiles()?.size} libs:${libDir.listFiles()?.size}")
    }

    private fun firstDirectory(candidates: List<String>): File? = candidates.asSequence().map(::File).firstOrNull(File::isDirectory)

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
                canonical.copyTo(File(destinationDirectory, name), overwrite = true)
            } else {
                source.copyTo(File(destinationDirectory, name), overwrite = true)
            }
        }
    }

    private fun copyScanner(
        destinationDirectory: File,
        sourceDirectory: File,
    ): Boolean {
        val source = File(sourceDirectory, SCANNER_NAME)
        if (!source.exists()) return false
        val destination = source.copyTo(File(destinationDirectory, SCANNER_NAME), overwrite = true)
        destination.setExecutable(true, false)
        return true
    }

    private fun bundleMissingLinuxSystemLibraries(
        libraryDirectory: File,
        pluginDirectory: File,
    ) {
        val needed = mutableSetOf<String>()
        val searchFiles = (pluginDirectory.listFiles()?.toList().orEmpty() + libraryDirectory.listFiles()?.toList().orEmpty())
        for (file in searchFiles) {
            if (file.isFile) {
                for (libName in readElfNeededEntries(file)) {
                    if ((libName.startsWith("libxml2") || libName.startsWith("libbz2")) && libName !in needed) {
                        needed += libName
                    }
                }
            }
        }
        if (needed.isEmpty()) return
        logger.lifecycle("GStreamer: ensuring $needed are bundled")
        needed.forEach { libName ->
            val dest = File(libraryDirectory, libName)
            if (dest.exists()) return@forEach
            val candidates = mutableListOf<File>()
            candidates.addAll(candidateLibraryDirectories.get().map(::File))
            candidates.add(File("/usr/lib"))
            candidates.add(File("/usr/lib64"))
            for (candidate in candidates) {
                val libFile = File(candidate, libName)
                if (libFile.isFile) {
                    libFile.canonicalFile.copyTo(dest)
                    logger.debug("Bundled system library: $libName from ${libFile.parent}")
                    break
                }
            }
        }
    }

    private fun readElfNeededEntries(file: File): List<String> =
        runCatching {
            val process = ProcessBuilder("readelf", "-d", file.absolutePath).redirectErrorStream(true).start()
            val lines = process.inputStream.bufferedReader().use { it.readLines() }
            process.waitFor()
            lines.mapNotNull { line ->
                val match = Regex("""NEEDED\s+\[([^\]]+)\]""").find(line)
                match?.groupValues?.get(1)
            }
        }.getOrDefault(emptyList())

    private fun copyRuntimeDependencies(
        seeds: List<File>,
        destinationDirectory: File,
    ) {
        val seedKeys = seeds.mapTo(mutableSetOf()) { it.name to it.canonicalPath }
        resolveRuntimeDependencies(seeds).filterNot { (it.name to it.file.canonicalPath) in seedKeys }.forEach { dependency ->
            val destination = File(destinationDirectory, dependency.name)
            if (!destination.exists()) dependency.file.canonicalFile.copyTo(destination)
        }
    }

    private fun validateRuntimeDependencies(
        runtimeFiles: List<File>,
        libraryDirectory: File,
    ) {
        val missing =
            runtimeFiles
                .filter(File::isFile)
                .flatMap { file ->
                    inspectLinkedLibraries(file).mapNotNull { dependency ->
                        dependency.name
                            .takeIf(::shouldBundleRuntimeDependency)
                            ?.takeUnless { File(libraryDirectory, it).isFile }
                            ?.let { "${file.name} -> $it" }
                    }
                }.distinct()
        if (missing.isNotEmpty()) {
            throw GradleException("GStreamer AppImage runtime is missing linked libraries: $missing")
        }
    }

    companion object {
        val ESSENTIAL_PLUGINS =
            listOf(
                "libgstcoreelements.so",
                "libgstcoretracers.so",
                "libgstplayback.so",
                "libgsttypefindfunctions.so",
                "libgstapp.so",
                "libgstaudioconvert.so",
                "libgstaudioresample.so",
                "libgstvolume.so",
                "libgstopus.so",
                "libgstogg.so",
                "libgstpulseaudio.so",
                "libgstalsa.so",
                "libgstsoup.so",
                "libgstisomp4.so",
                "libgstautodetect.so",
                "libgstlibav.so",
                "libgstaudioparsers.so",
                "libgstrawparse.so",
                "libgstvideoconvertscale.so",
                "libgstvideorate.so",
                "libgstadder.so",
                "libgstgio.so",
                "libgstadaptivedemux2.so",
                "libgstmatroska.so",
                "libgstaudiomixer.so",
                "libgstaudiorate.so",
            )
        val ESSENTIAL_LIBS =
            listOf(
                "libgstreamer-1.0.so.0",
                "libgstbase-1.0.so.0",
                "libgstcontroller-1.0.so.0",
                "libgstnet-1.0.so.0",
                "libgsttag-1.0.so.0",
                "libgstvideo-1.0.so.0",
                "libgstaudio-1.0.so.0",
                "libgstpbutils-1.0.so.0",
                "libgstallocators-1.0.so.0",
                "libgstriff-1.0.so.0",
                "libgstrtp-1.0.so.0",
                "libsoup-3.0.so.0",
                "libopus.so.0",
                "libogg.so.0",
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

        private fun resolveRuntimeDependencies(seeds: List<File>): List<LinkedLibrary> {
            val resolved = mutableListOf<LinkedLibrary>()
            val visited = mutableSetOf<Pair<String, String>>()
            val pending = ArrayDeque(seeds.filter(File::isFile).map { LinkedLibrary(it.name, it) })
            while (pending.isNotEmpty()) {
                val library = pending.removeFirst()
                if (!visited.add(library.name to library.file.canonicalPath)) continue
                if (!shouldBundleRuntimeDependency(library.name)) continue
                resolved += library
                inspectLinkedLibraries(library.file).forEach { dependency ->
                    if (shouldBundleRuntimeDependency(dependency.name)) pending.add(dependency)
                }
            }
            return resolved
        }

        private fun inspectLinkedLibraries(file: File): List<LinkedLibrary> {
            val process =
                runCatching {
                    ProcessBuilder("ldd", file.absolutePath).redirectErrorStream(true).start()
                }.getOrElse { throw GradleException("Failed to inspect linked libraries for ${file.absolutePath}", it) }
            val lines = process.inputStream.bufferedReader().use { it.readLines() }
            if (process.waitFor() != 0) {
                throw GradleException("ldd failed for ${file.absolutePath}: ${lines.joinToString("; ")}")
            }
            lines.firstOrNull { "=> not found" in it }?.let { unresolved ->
                throw GradleException("Unresolved runtime dependency for ${file.absolutePath}: ${unresolved.trim()}")
            }
            return lines.mapNotNull { line ->
                val value = line.trim()
                val name = if ("=>" in value) value.substringBefore("=>").trim() else value.substringBefore(' ').substringAfterLast('/')
                val path = if ("=>" in value) value.substringAfter("=>").trim().substringBefore(' ') else value.substringBefore(' ')
                path.takeIf { it.startsWith('/') }?.let { LinkedLibrary(name, File(it)) }
            }
        }

        private fun shouldBundleRuntimeDependency(name: String): Boolean =
            name !in HOST_LIBRARIES && HOST_LIBRARY_PREFIXES.none(name::startsWith)

        private data class LinkedLibrary(
            val name: String,
            val file: File,
        )

        private val HOST_LIBRARIES =
            setOf(
                "ld-linux-x86-64.so.2",
                "ld-linux-aarch64.so.1",
                "libc.so.6",
                "libdl.so.2",
                "libm.so.6",
                "libpthread.so.0",
                "libresolv.so.2",
                "librt.so.1",
                "libutil.so.1",
            )

        // Keep the core GLib/GObject stack on the host so the AppImage does not load
        // a second copy alongside GTK/tray and GStreamer, which crashes on playback.
        private val HOST_LIBRARY_PREFIXES =
            setOf(
                "libglib-2.0.so",
                "libgobject-2.0.so",
                "libgio-2.0.so",
                "libgmodule-2.0.so",
                "libgthread-2.0.so",
                "libffi.so",
                "libpcre2-8.so",
            )
    }
}

@CacheableTask
abstract class SetupMacGStreamer
    @Inject
    constructor(
        private val fileSystemOperations: FileSystemOperations,
    ) : DefaultTask() {
        @get:InputDirectory
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val sourceDirectory: DirectoryProperty

        @get:OutputDirectory
        abstract val outputDirectory: DirectoryProperty

        @get:Input
        abstract val targetArchitecture: Property<String>

        @TaskAction
        fun prepare() {
            fileSystemOperations.sync {
                from(sourceDirectory) {
                    // Exclude headers, documentation, static libs, and duplicate symlinked folders
                    exclude("include/**", "share/doc/**", "share/gtk-doc/**", "share/man/**")
                    exclude("Libraries/**", "Commands/**") // Duplicate symlinks to lib/ and bin/
                    exclude("**/*.a", "**/*.la", "**/*.prl")

                    // Exclude unneeded standalone binaries & tools except gst-plugin-scanner
                    exclude("bin/**", "etc/**", "share/gstreamer/**", "share/gstreamer-1.0/**")

                    // Exclude heavy non-audio libraries (GTK4, SVG, WebRTC, FFmpeg video/codecs, MoltenVK, Python, etc.)
                    exclude("lib/libgtk-4*.dylib", "lib/librsvg-*.dylib", "lib/libMoltenVK*.dylib")
                    exclude("lib/libx265*.dylib", "lib/libx264*.dylib", "lib/libSvtAv1Enc*.dylib", "lib/libvpx*.dylib")
                    exclude("lib/libaccesskit*.dylib", "lib/frei0r-1/**", "lib/girepository-1.0/**", "lib/python3*/**")
                    exclude("lib/libavfilter*.dylib", "lib/libavdevice*.dylib", "lib/libswscale*.dylib")
                    exclude("lib/libavcodec*.dylib", "lib/libavformat*.dylib", "lib/libavutil*.dylib")
                    exclude("lib/libvvdec*.dylib", "lib/libepoxy*.dylib", "lib/libgraphene-1.0*.dylib")

                    // Exclude heavy/unused GStreamer plugins (video, webRTC, AWS, AI, streaming sinks, encoders, Rust plugins)
                    exclude("lib/gstreamer-1.0/libgstrswebrtc.dylib", "lib/gstreamer-1.0/libgstaws.dylib")
                    exclude("lib/gstreamer-1.0/libgstburn.dylib", "lib/gstreamer-1.0/libgstquinn.dylib")
                    exclude("lib/gstreamer-1.0/libgstwebrtchttp.dylib", "lib/gstreamer-1.0/libgstelevenlabs.dylib")
                    exclude("lib/gstreamer-1.0/libgstreqwest.dylib", "lib/gstreamer-1.0/libgstrstracers.dylib")
                    exclude("lib/gstreamer-1.0/libgstrsrtsp.dylib", "lib/gstreamer-1.0/libgstrsrtp.dylib")
                    exclude("lib/gstreamer-1.0/libgstspeechmatics.dylib", "lib/gstreamer-1.0/libgstthreadshare.dylib")
                    exclude("lib/gstreamer-1.0/libgstdemucs.dylib", "lib/gstreamer-1.0/libgstrsclosedcaption.dylib")
                    exclude("lib/gstreamer-1.0/libgstrsvideofx.dylib", "lib/gstreamer-1.0/libgstndi.dylib")
                    exclude("lib/gstreamer-1.0/libgstrsonvif.dylib", "lib/gstreamer-1.0/libgstgtk*.dylib")
                    exclude(
                        "lib/gstreamer-1.0/libgstvpx.dylib",
                        "lib/gstreamer-1.0/libgstvulkan.dylib",
                        "lib/gstreamer-1.0/libgstx265.dylib",
                    )
                    exclude(
                        "lib/gstreamer-1.0/libgstx264.dylib",
                        "lib/gstreamer-1.0/libgstrav1e.dylib",
                        "lib/gstreamer-1.0/libgstsvtav1.dylib",
                    )
                    exclude(
                        "lib/gstreamer-1.0/libgstwebrtc.dylib",
                        "lib/gstreamer-1.0/libgstraptorq.dylib",
                        "lib/gstreamer-1.0/libgstpython.dylib",
                    )
                    exclude("lib/gstreamer-1.0/libgsticecast.dylib", "lib/gstreamer-1.0/libgstrsaudiofx.dylib")
                }
                into(outputDirectory)
            }

            // Post-sync cleanup of heavy non-audio libraries and plugins
            val output = outputDirectory.get().asFile
            listOf(
                "lib/libavcodec.dylib",
                "lib/libavcodec.61.dylib",
                "lib/libavformat.dylib",
                "lib/libavformat.61.dylib",
                "lib/libavutil.dylib",
                "lib/libavutil.59.dylib",
                "lib/libvvdec.dylib",
                "lib/libvvdec.3.dylib",
                "lib/libvvdec.3.1.0.dylib",
                "lib/python3.9",
                "lib/gstreamer-1.0/libgsticecast.dylib",
                "lib/gstreamer-1.0/libgstrsaudiofx.dylib",
            ).forEach { relativePath ->
                File(output, relativePath).deleteRecursively()
            }

            val architecture = targetArchitecture.get()
            output
                .walkTopDown()
                .filter { file -> file.isFile && (file.extension in setOf("dylib", "so") || file.canExecute()) }
                .forEach { file ->
                    thinMachO(file, architecture)
                    makeFrameworkDependenciesRelative(file, output)
                }

            val scanner = outputDirectory.file("libexec/gstreamer-1.0/gst-plugin-scanner").get().asFile
            if (!scanner.isFile) {
                throw GradleException("The staged GStreamer runtime does not contain gst-plugin-scanner.")
            }
            scanner.setExecutable(true, false)
        }

        private fun thinMachO(
            file: File,
            architecture: String,
        ) {
            val inspect = ProcessBuilder("/usr/bin/lipo", "-archs", file.absolutePath).redirectErrorStream(true).start()
            val architectures =
                inspect.inputStream
                    .bufferedReader()
                    .use { it.readText() }
                    .trim()
                    .split(Regex("\\s+"))
            if (inspect.waitFor() != 0 || architectures.size < 2) return
            if (architecture !in architectures) {
                throw GradleException("${file.absolutePath} does not contain the required $architecture architecture")
            }

            val temporary = File(file.parentFile, ".${file.name}.thin")
            val executable = file.canExecute()
            val thin =
                ProcessBuilder(
                    "/usr/bin/lipo",
                    file.absolutePath,
                    "-thin",
                    architecture,
                    "-output",
                    temporary.absolutePath,
                ).inheritIO().start()
            if (thin.waitFor() != 0) {
                temporary.delete()
                throw GradleException("Failed to thin ${file.absolutePath} to $architecture")
            }
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
            if (executable) file.setExecutable(true, false)
        }

        private fun makeFrameworkDependenciesRelative(
            file: File,
            runtimeRoot: File,
        ) {
            val dependencies = inspectDependencies(file) ?: return
            val installName = inspectInstallName(file)
            dependencies.filter { it.contains(FRAMEWORK_PATH_MARKER) }.forEach { dependency ->
                val relativeTarget = dependency.substringAfter(FRAMEWORK_PATH_MARKER)
                val target = File(runtimeRoot, relativeTarget)
                if (!target.exists()) {
                    throw GradleException("Missing bundled dependency $relativeTarget required by ${file.absolutePath}")
                }
                val relativeFromLoader =
                    file.parentFile
                        .toPath()
                        .relativize(target.toPath())
                        .toString()
                        .replace(File.separatorChar, '/')
                val replacement = "@loader_path/$relativeFromLoader"
                val arguments =
                    if (dependency == installName) {
                        listOf("/usr/bin/install_name_tool", "-id", replacement, file.absolutePath)
                    } else {
                        listOf("/usr/bin/install_name_tool", "-change", dependency, replacement, file.absolutePath)
                    }
                val patch =
                    ProcessBuilder(arguments)
                        .inheritIO()
                        .start()
                if (patch.waitFor() != 0) {
                    throw GradleException("Failed to rewrite $dependency in ${file.absolutePath}")
                }
            }

            val remaining = inspectDependencies(file).orEmpty().filter { it.contains(FRAMEWORK_PATH_MARKER) }
            if (remaining.isNotEmpty()) {
                throw GradleException("Absolute GStreamer dependencies remain in ${file.absolutePath}: $remaining")
            }
        }

        private fun inspectDependencies(file: File): List<String>? {
            val inspect = ProcessBuilder("/usr/bin/otool", "-L", file.absolutePath).redirectErrorStream(true).start()
            val output = inspect.inputStream.bufferedReader().use { it.readLines() }
            if (inspect.waitFor() != 0) return null
            return output.drop(1).mapNotNull { line -> line.trim().substringBefore(" (").takeIf(String::isNotEmpty) }
        }

        private fun inspectInstallName(file: File): String? {
            val inspect = ProcessBuilder("/usr/bin/otool", "-D", file.absolutePath).redirectErrorStream(true).start()
            val output = inspect.inputStream.bufferedReader().use { it.readLines() }
            if (inspect.waitFor() != 0) return null
            return output.getOrNull(1)?.trim()?.takeIf(String::isNotEmpty)
        }

        private companion object {
            const val FRAMEWORK_PATH_MARKER = "/GStreamer.framework/Versions/1.0/"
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
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(source.readBytes())
                    .joinToString("") { "%02x".format(it) }
            File(output, "$platform/$checksumName").also {
                it.parentFile.mkdirs()
                it.writeText(checksum)
            }
        }
    }
}

abstract class SetupWindowsGStreamer
    @Inject
    constructor(
        private val fileSystemOperations: FileSystemOperations,
    ) : DefaultTask() {
        @get:InputFiles
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val sourceDirectories: ConfigurableFileCollection

        @get:OutputDirectory
        abstract val outputDirectory: DirectoryProperty

        @TaskAction
        fun prepare() {
            val source = sourceDirectories.files.firstOrNull(File::isDirectory)
            if (source == null) {
                throw GradleException(
                    "Windows packaging requires the official x64 GStreamer runtime via " +
                        "GSTREAMER_ROOT_X86_64, -PwindowsGStreamerRoot, or a standard installation directory.",
                )
            }

            fileSystemOperations.sync {
                from(source)
                into(outputDirectory)
            }

            val stagedRoot = outputDirectory.get().asFile
            val scanner = File(stagedRoot, "libexec/gstreamer-1.0/gst-plugin-scanner.exe")
            val pluginDirectory = File(stagedRoot, "lib/gstreamer-1.0")
            val dllDirectory = File(stagedRoot, "bin")
            if (!scanner.isFile || !pluginDirectory.isDirectory ||
                dllDirectory.listFiles { file -> file.extension == "dll" }.isNullOrEmpty()
            ) {
                throw GradleException("The staged Windows GStreamer runtime is incomplete.")
            }
        }
    }
