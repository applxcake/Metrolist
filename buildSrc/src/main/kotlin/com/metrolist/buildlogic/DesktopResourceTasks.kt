package com.metrolist.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.security.MessageDigest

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
                Triple("linux/bgutil-ytdlp-pot-provider-rs", "linux", "bgutil-ytdlp-pot-provider-rs.sha256"),
                Triple("macos/bgutil-ytdlp-pot-provider-rs", "macos", "bgutil-ytdlp-pot-provider-rs.sha256"),
                Triple("windows/bgutil-ytdlp-pot-provider-rs.exe", "windows", "bgutil-ytdlp-pot-provider-rs.exe.sha256"),
                Triple("windows/metro-wv2-helper.exe", "windows", "metro-wv2-helper.exe.sha256"),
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
