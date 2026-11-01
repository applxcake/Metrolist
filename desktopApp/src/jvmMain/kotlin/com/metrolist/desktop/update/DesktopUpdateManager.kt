/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.update

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.update_not_published_stable
import com.metrolist.shared.network.sharedOkHttpClient
import com.metrolist.shared.update.ReleaseVersion
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request
import org.jetbrains.compose.resources.getString
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

object DesktopUpdateManager {
    private const val API_BASE = "https://api.github.com/repos/MetrolistGroup/Metrolist"
    internal const val RELEASES_URL = "$API_BASE/releases?per_page=50"
    private const val REGISTRY_PATH = "Software\\Metrolist\\Desktop"
    private const val MAX_MANAGER_BYTES = 128L * 1024 * 1024

    private val client = sharedOkHttpClient
    private val json = Json { ignoreUnknownKeys = true }

    data class RecoveryRelease(
        val version: String,
        val url: String,
        val inApp: Boolean,
    )

    suspend fun checkForRecovery(): Result<RecoveryRelease?> =
        withContext(Dispatchers.IO) {
            runCatching {
                findUpdate(getReleaseJson(RELEASES_URL), BuildConfig.APP_VERSION)
                    ?.let {
                        RecoveryRelease(
                            it.version,
                            "https://github.com/MetrolistGroup/Metrolist/releases/tag/${it.tagName}",
                            !it.prerelease && installationRoot() != null,
                        )
                    }
            }
        }

    suspend fun check(): Result<String?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val installation = checkNotNull(installationRoot()) { "Metrolist installation was not found" }
                findUpdate(getReleaseJson(RELEASES_URL), installation.version, includePrereleases = false)?.version
            }
        }

    internal fun findUpdate(
        releasesJson: String,
        currentVersion: String,
        includePrereleases: Boolean = true,
    ): GitHubDesktopRelease? =
        json
            .decodeFromString<List<GitHubDesktopRelease>>(releasesJson)
            .filter { !it.draft && (includePrereleases || !it.prerelease) && isNewerDesktopVersion(it.version, currentVersion) }
            .maxByOrNull { requireNotNull(ReleaseVersion.parse(it.version)) }

    suspend fun downloadAndLaunch(version: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = checkNotNull(installationRoot()) { "Metrolist installation was not found" }.root
                val release = getRelease("$API_BASE/releases/tags/v$version")
                val errorMsg = getString(Res.string.update_not_published_stable)
                check(release.tagName == "v$version" && !release.draft && !release.prerelease) { errorMsg }
                val expectedName = "metrolist-installer-windows-x64-$version.exe"
                val asset =
                    checkNotNull(release.assets.singleOrNull { it.name == expectedName }) {
                        "Release v$version does not contain $expectedName"
                    }
                check(asset.state == "uploaded") { "The update manager is not ready" }
                check(asset.size in 1..MAX_MANAGER_BYTES) { "The update manager has an invalid size" }
                val expectedDigest = parseGitHubSHA256(asset.digest)

                val managerDirectory = root.resolve("manager")
                Files.createDirectories(managerDirectory)
                val partial = managerDirectory.resolve("MetrolistManager.new.exe")
                val destination = managerDirectory.resolve("MetrolistManager.exe")
                Files.deleteIfExists(partial)
                try {
                    download(asset, partial, expectedDigest)
                    Files.move(
                        partial,
                        destination,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                } finally {
                    Files.deleteIfExists(partial)
                }

                ProcessBuilder(
                    destination.toString(),
                    "update",
                    "--pid",
                    ProcessHandle.current().pid().toString(),
                ).directory(managerDirectory.toFile()).start()
                Unit
            }
        }

    private fun getRelease(url: String): GitHubDesktopRelease = json.decodeFromString(getReleaseJson(url))

    private fun getReleaseJson(url: String): String {
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2026-03-10")
                .header("User-Agent", "Metrolist-Desktop/${BuildConfig.APP_VERSION}")
                .build()
        return client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "GitHub returned ${response.code}" }
            checkNotNull(response.body).string()
        }
    }

    private fun download(
        asset: GitHubDesktopAsset,
        destination: Path,
        expectedDigest: ByteArray,
    ) {
        val request =
            Request
                .Builder()
                .url(asset.downloadUrl)
                .header("User-Agent", "Metrolist-Desktop/${BuildConfig.APP_VERSION}")
                .build()
        val digest = MessageDigest.getInstance("SHA-256")
        var downloaded = 0L
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Manager download returned ${response.code}" }
            val body = checkNotNull(response.body)
            check(body.contentLength() < 0 || body.contentLength() == asset.size) { "Manager download size mismatch" }
            body.byteStream().buffered().use { input ->
                Files.newOutputStream(destination).buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        check(downloaded + count <= asset.size) { "Manager download exceeded its expected size" }
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        downloaded += count
                    }
                }
            }
        }
        check(downloaded == asset.size) { "Manager download was incomplete" }
        check(MessageDigest.isEqual(digest.digest(), expectedDigest)) { "Manager SHA-256 verification failed" }
    }

    private fun installationRoot(): DesktopInstallation? =
        runCatching {
            if (!Advapi32Util.registryKeyExists(WinReg.HKEY_CURRENT_USER, REGISTRY_PATH)) return null
            val root =
                Path.of(
                    Advapi32Util.registryGetStringValue(
                        WinReg.HKEY_CURRENT_USER,
                        REGISTRY_PATH,
                        "InstallLocation",
                    ),
                )
            val registeredVersion =
                Advapi32Util.registryGetStringValue(
                    WinReg.HKEY_CURRENT_USER,
                    REGISTRY_PATH,
                    "Version",
                )
            val marker = json.decodeFromString<DesktopInstallMarker>(Files.readString(root.resolve("manager/install.json")))
            check(marker.schema == 1 && marker.appId == "com.metrolist.desktop" && marker.version == registeredVersion) {
                "Metrolist installation metadata is invalid"
            }
            check(Files.isRegularFile(root.resolve("app/Metrolist.exe"))) { "Metrolist installation is incomplete" }
            check(
                isRunningRegisteredDesktop(
                    root,
                    ProcessHandle
                        .current()
                        .info()
                        .command()
                        .orElse(null),
                ),
            ) {
                "The running application is not the registered installation"
            }
            DesktopInstallation(root, registeredVersion)
        }.getOrNull()
}

@Serializable
private data class DesktopInstallMarker(
    val schema: Int,
    val appId: String,
    val version: String,
)

@Serializable
internal data class GitHubDesktopRelease(
    @SerialName("tag_name") val tagName: String,
    val draft: Boolean,
    val prerelease: Boolean,
    val assets: List<GitHubDesktopAsset>,
) {
    val version: String get() = tagName.removePrefix("v")
}

@Serializable
internal data class GitHubDesktopAsset(
    val name: String,
    val state: String,
    val size: Long,
    val digest: String?,
    @SerialName("browser_download_url") val downloadUrl: String,
)

internal fun parseGitHubSHA256(value: String?): ByteArray {
    val digest = value?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")
    require(digest != null && digest.length == 64 && digest.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
        "The GitHub asset is missing a valid SHA-256 digest"
    }
    return digest.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}

internal fun isNewerDesktopVersion(
    candidate: String,
    current: String,
): Boolean {
    val candidateVersion = ReleaseVersion.parse(candidate) ?: return false
    val currentVersion = ReleaseVersion.parse(current) ?: return false
    return candidateVersion > currentVersion
}

private data class DesktopInstallation(
    val root: Path,
    val version: String,
)

internal fun isRunningRegisteredDesktop(
    root: Path,
    command: String?,
): Boolean = command != null && runCatching { Files.isSameFile(root.resolve("app/Metrolist.exe"), Path.of(command)) }.getOrDefault(false)
