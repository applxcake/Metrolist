/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

import com.metrolist.shared.constants.LyricsOpenRouterOAuthKey
import com.metrolist.shared.constants.LyricsOpenRouterOAuthSessionKey
import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.utils.XdgUtils
import com.sun.jna.platform.win32.Crypt32
import com.sun.jna.platform.win32.WinCrypt
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.AccessDeniedException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission
import java.security.SecureRandom
import java.util.Base64
import java.util.Properties
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.prefs.Preferences
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import com.russhwolf.settings.Settings as KmpSettings

private const val APP_DIR_NAME = "metrolist"
private const val SETTINGS_FILE_NAME = "settings.properties"
private const val SECRETS_FILE_NAME = "secrets.properties"
private const val WINDOWS_SECRET_ENTROPY = "MetrolistDesktopSecretsV1"
private const val MAC_KEYCHAIN_KEY_SERVICE = "com.metrolist.desktop.encryption-key-v1"
private const val MAC_KEYCHAIN_KEY_ACCOUNT = "desktop-secrets"
private const val MAC_LEGACY_KEYCHAIN_SERVICE = "com.metrolist.desktop"
private const val MAC_SECRET_KEY_BYTES = 32
private const val MAC_GCM_NONCE_BYTES = 12
private val MAC_ENCRYPTED_FILE_MAGIC = byteArrayOf(0x4d, 0x4c, 0x53, 0x4b, 0x31)
private const val LEGACY_PREFERENCES_MIGRATED = "desktopLegacyPreferencesMigrated"
private const val LEGACY_SECRET_CLEANUP_V2 = "desktopLegacySecretCleanupV2"
private const val AUTO_CACHE_DEFAULT_MIGRATION = "desktopAutoCacheDefaultDisabledV1"

private val secretKeys =
    setOf(
        "innerTubeCookie",
        "visitorData",
        "dataSyncId",
        "innerTubeAuthUser",
        "lastFmSession",
        "spotifySession",
        "listenBrainzToken",
        "lyricsAiApiKey",
        LyricsOpenRouterOAuthKey,
        LyricsOpenRouterOAuthSessionKey,
        "lyricsDeepLApiKey",
        "accountName",
        "accountEmail",
        "accountChannelHandle",
        "accountThumbnail",
        "discordAccessToken",
        "discordRefreshToken",
        "listenTogetherDesktopSession",
        "deviceConnectPairedDevices",
        // Retain routing until Settings deletes these removed feature values.
        "listenTogetherPairedRoomCode",
        "listenTogetherAutoJoinPairedRoom",
    )

private val settingsWriter =
    Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "DesktopSettingsWriter").apply { isDaemon = true }
    }

@Volatile
private var desktopSettings: DesktopFileSettings? = null

fun flushDesktopSettings() {
    desktopSettings?.flush()
}

internal actual fun defaultKmpSettings(): KmpSettings {
    val configDir =
        File(XdgUtils.getXdgConfigHome(), APP_DIR_NAME).apply {
            mkdirs()
            restrictToOwner(this, true)
        }
    val stateDir =
        File(XdgUtils.getXdgStateHome(), APP_DIR_NAME).apply {
            mkdirs()
            restrictToOwner(this, true)
        }

    val settingsFile = File(configDir, SETTINGS_FILE_NAME)
    val secretsFile = File(stateDir, SECRETS_FILE_NAME)

    ensureFileExists(settingsFile)

    val publicProperties = loadPublicProperties(settingsFile)
    val secretStore =
        when {
            OsUtil.isWindows -> {
                WindowsEncryptedSecretStore(secretsFile)
            }

            OsUtil.isLinux -> {
                runCatching { LinuxSecretServiceStore(secretsFile) }
                    .getOrElse { UnavailableSecretStore(secretsFile, it) }
            }

            OsUtil.isMac -> {
                runCatching { MacOsKeychainSecretStore(secretsFile) }
                    .getOrElse { UnavailableSecretStore(secretsFile, it) }
            }

            else -> {
                error("No secure desktop secret store is available on this platform")
            }
        }

    migratePublicSecrets(publicProperties, secretStore, settingsFile)

    migrateLegacyPreferences(publicProperties, secretStore, settingsFile)

    return DesktopFileSettings(
        settingsFile = settingsFile,
        publicProperties = publicProperties,
        secretStore = secretStore,
    ).also { settings ->
        desktopSettings = settings
        Runtime.getRuntime().addShutdownHook(Thread({ settings.flush() }, "DesktopSettingsFlush"))
    }
}

internal fun migratePublicSecrets(
    publicProperties: Properties,
    secretStore: SecretStore,
    settingsFile: File,
) {
    val keysToMigrate = secretKeys.filter { publicProperties.containsKey(it) }
    if (keysToMigrate.isEmpty()) return

    var changed = false
    for (key in keysToMigrate) {
        val value = publicProperties.getProperty(key) ?: continue
        if (!secretStore.hasKey(key)) {
            secretStore.put(key, value)
            changed = true
        }
    }
    if (changed) secretStore.flush()

    var removedPublic = false
    for (key in keysToMigrate) {
        val value = publicProperties.getProperty(key)
        if (value != null) {
            check(secretStore.hasKey(key)) {
                "Secret key '$key' was removed from public settings but is absent from the secure store after migration"
            }
        }
        publicProperties.remove(key)
        removedPublic = true
    }
    if (removedPublic) atomicStore(settingsFile, publicProperties, "Metrolist desktop settings")
}

internal class DesktopFileSettings(
    private val settingsFile: File,
    private val publicProperties: Properties,
    private val secretStore: SecretStore,
) : KmpSettings {
    private var pendingWrite: ScheduledFuture<*>? = null

    @get:Synchronized
    override val keys: Set<String>
        get() = (publicProperties.stringPropertyNames() + secretStore.keys()).toSet()

    @get:Synchronized
    override val size: Int
        get() = keys.size

    @Synchronized override fun clear() {
        publicProperties.clear()
        secretStore.clear()
        secretStore.flush()
        flushPublic()
    }

    @Synchronized override fun remove(key: String) {
        targetProperties(key).remove(key)
        flush(key)
    }

    @Synchronized override fun hasKey(key: String): Boolean = targetProperties(key).containsKey(key)

    override fun putInt(
        key: String,
        value: Int,
    ) = putString(key, value.toString())

    override fun getInt(
        key: String,
        defaultValue: Int,
    ): Int = getString(key, defaultValue.toString()).toIntOrNull() ?: defaultValue

    override fun getIntOrNull(key: String): Int? = getStringOrNull(key)?.toIntOrNull()

    override fun putLong(
        key: String,
        value: Long,
    ) = putString(key, value.toString())

    override fun getLong(
        key: String,
        defaultValue: Long,
    ): Long = getString(key, defaultValue.toString()).toLongOrNull() ?: defaultValue

    override fun getLongOrNull(key: String): Long? = getStringOrNull(key)?.toLongOrNull()

    @Synchronized override fun putString(
        key: String,
        value: String,
    ) {
        val target = targetProperties(key)
        val previous = target[key]
        target[key] = value
        try {
            flush(key)
        } catch (e: Throwable) {
            if (previous != null) {
                target[key] = previous
            } else {
                target.remove(key)
            }
            throw e
        }
    }

    override fun getString(
        key: String,
        defaultValue: String,
    ): String = getStringOrNull(key) ?: defaultValue

    @Synchronized override fun getStringOrNull(key: String): String? = targetProperties(key)[key]

    override fun putFloat(
        key: String,
        value: Float,
    ) = putString(key, value.toString())

    override fun getFloat(
        key: String,
        defaultValue: Float,
    ): Float = getString(key, defaultValue.toString()).toFloatOrNull() ?: defaultValue

    override fun getFloatOrNull(key: String): Float? = getStringOrNull(key)?.toFloatOrNull()

    override fun putDouble(
        key: String,
        value: Double,
    ) = putString(key, value.toString())

    override fun getDouble(
        key: String,
        defaultValue: Double,
    ): Double = getString(key, defaultValue.toString()).toDoubleOrNull() ?: defaultValue

    override fun getDoubleOrNull(key: String): Double? = getStringOrNull(key)?.toDoubleOrNull()

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) = putString(key, value.toString())

    override fun getBoolean(
        key: String,
        defaultValue: Boolean,
    ): Boolean = getString(key, defaultValue.toString()).toBooleanStrictOrNull() ?: defaultValue

    override fun getBooleanOrNull(key: String): Boolean? = getStringOrNull(key)?.toBooleanStrictOrNull()

    private fun flush(key: String) {
        if (key in secretKeys) {
            secretStore.flush()
        } else {
            flushPublic()
        }
    }

    private fun flushPublic() {
        if (pendingWrite != null) return
        pendingWrite =
            settingsWriter.schedule({
                val snapshot =
                    synchronized(this) {
                        pendingWrite = null
                        publicProperties.clone() as Properties
                    }
                try {
                    storePublic(snapshot)
                } catch (e: Exception) {
                    System.err.println("Failed to persist desktop settings: ${e.message}")
                }
            }, 250, TimeUnit.MILLISECONDS)
    }

    fun flush() {
        val write =
            synchronized(this) {
                // Nothing pending: only wait for an in-flight write, so an exiting JVM never rewrites a stale snapshot.
                val pending = pendingWrite ?: return@synchronized settingsWriter.submit {}
                pending.cancel(false)
                pendingWrite = null
                val snapshot = publicProperties.clone() as Properties
                settingsWriter.submit { storePublic(snapshot) }
            }
        write.get()
    }

    private fun storePublic(snapshot: Properties) {
        atomicStore(settingsFile, snapshot, "Metrolist desktop settings", deferAccessDenied = true)
    }

    private fun targetProperties(key: String): MutableMap<String, String> =
        if (key in secretKeys) {
            secretStore.asMutableMap()
        } else {
            publicProperties.asMutableStringMap()
        }
}

private fun migrateLegacyPreferences(
    publicProperties: Properties,
    secretStore: SecretStore,
    settingsFile: File,
) {
    val root = Preferences.userRoot()
    val legacyNodes =
        listOf(
            root,
            root.node("/com/metrolist/composeApp/state"),
            root.node("/com/metrolist/desktop/state"),
        )
    val legacySecretAliases =
        mapOf(
            "innerTubeCookie" to listOf("innerTubeCookie", "COOKIES"),
            "visitorData" to listOf("visitorData", "VISITOR_DATA"),
            "dataSyncId" to listOf("dataSyncId", "DATASYNC_ID"),
            "innerTubeAuthUser" to listOf("innerTubeAuthUser"),
            "lastFmSession" to listOf("lastFmSession", "LASTFM_SESSION"),
            "accountName" to listOf("accountName"),
            "accountEmail" to listOf("accountEmail"),
            "accountChannelHandle" to listOf("accountChannelHandle"),
            "accountThumbnail" to listOf("accountThumbnail", "PFP_URL"),
        )

    if (!publicProperties.getProperty(LEGACY_SECRET_CLEANUP_V2).toBoolean()) {
        var migratedSecret = false
        for ((targetKey, aliases) in legacySecretAliases) {
            if (!secretStore.hasKey(targetKey)) {
                val value =
                    legacyNodes.firstNotNullOfOrNull { node ->
                        aliases.firstNotNullOfOrNull { alias -> runCatching { node.get(alias, null) }.getOrNull() }
                    }
                if (!value.isNullOrEmpty()) {
                    secretStore.put(targetKey, value)
                    migratedSecret = true
                }
            }
        }
        if (migratedSecret) secretStore.flush()

        for (node in legacyNodes) {
            for (alias in legacySecretAliases.values.flatten()) {
                runCatching { node.remove(alias) }
            }
            run { node.flush() }
        }
        publicProperties.setProperty(LEGACY_SECRET_CLEANUP_V2, true.toString())
    }

    if (!publicProperties.getProperty(LEGACY_PREFERENCES_MIGRATED).toBoolean()) {
        val publicKeys = listOf("themeMode", "appLayout", "enableSystemWindowFrame", "enableHapticFeedback")
        for (key in publicKeys) {
            if (publicProperties.containsKey(key)) continue
            val value = legacyNodes.firstNotNullOfOrNull { node -> runCatching { node.get(key, null) }.getOrNull() }
            if (!value.isNullOrEmpty()) publicProperties.setProperty(key, value)
        }
        publicProperties.setProperty(LEGACY_PREFERENCES_MIGRATED, true.toString())
    }

    if (!publicProperties.getProperty(AUTO_CACHE_DEFAULT_MIGRATION).toBoolean()) {
        publicProperties.setProperty("songCacheEnabled", false.toString())
        publicProperties.setProperty(AUTO_CACHE_DEFAULT_MIGRATION, true.toString())
    }

    atomicStore(settingsFile, publicProperties, "Metrolist desktop settings", deferAccessDenied = true)
}

internal interface SecretStore {
    fun get(key: String): String?

    fun put(
        key: String,
        value: String,
    )

    fun remove(key: String)

    fun hasKey(key: String): Boolean

    fun clear()

    fun keys(): Set<String>

    fun flush()

    fun asMutableMap(): MutableMap<String, String>
}

internal class UnavailableSecretStore(
    private val legacyFile: File,
    cause: Throwable,
) : SecretStore {
    private val encryptedFilePresent =
        legacyFile.exists() &&
            legacyFile.length() > 0L &&
            legacyFile.inputStream().use { input ->
                val prefix = ByteArray(MAC_ENCRYPTED_FILE_MAGIC.size)
                input.read(prefix) == prefix.size && prefix.contentEquals(MAC_ENCRYPTED_FILE_MAGIC)
            }
    private val properties = if (encryptedFilePresent) Properties() else loadProperties(legacyFile)

    init {
        System.err.println("Metrolist secure credential storage is unavailable; using an owner-only local fallback: ${cause.message}")
    }

    override fun get(key: String): String? = properties.getProperty(key)

    override fun put(
        key: String,
        value: String,
    ) {
        properties.setProperty(key, value)
    }

    override fun remove(key: String) {
        properties.remove(key)
    }

    override fun hasKey(key: String): Boolean = properties.containsKey(key)

    override fun clear() {
        properties.clear()
    }

    override fun keys(): Set<String> = properties.stringPropertyNames()

    override fun flush() {
        if (encryptedFilePresent) {
            val recoveredStore =
                runCatching { MacOsKeychainSecretStore(legacyFile) }
                    .getOrElse {
                        throw IllegalStateException(
                            "Metrolist could not persist credentials while macOS Keychain is unavailable",
                            it,
                        )
                    }
            properties.forEach { (key, value) -> recoveredStore.put(key.toString(), value.toString()) }
            recoveredStore.flush()
            return
        }
        ensureFileExists(legacyFile)
        restrictToOwner(legacyFile, false)
        atomicStore(legacyFile, properties, "Metrolist desktop secrets")
        restrictToOwner(legacyFile, false)
    }

    override fun asMutableMap(): MutableMap<String, String> = properties.asMutableStringMap()
}

private class LinuxSecretServiceStore(
    legacyFile: File,
) : SecretStore {
    private val properties = Properties()
    private val secretToolPath =
        findExecutable("secret-tool")
            ?: error("Secret Service is unavailable: install secret-tool; refusing to store secrets in plaintext")

    init {
        loadFromSecretService()
        if (legacyFile.exists() && legacyFile.length() > 0L) {
            mergeFallbackSecrets(properties, loadProperties(legacyFile))
            flush()
            legacyFile.delete()
        }
    }

    override fun get(key: String): String? = properties.getProperty(key)

    override fun put(
        key: String,
        value: String,
    ) {
        properties.setProperty(key, value)
    }

    override fun remove(key: String) {
        properties.remove(key)
    }

    override fun hasKey(key: String): Boolean = properties.containsKey(key)

    override fun clear() {
        properties.clear()
    }

    override fun keys(): Set<String> = properties.stringPropertyNames()

    override fun flush() {
        val payload =
            ByteArrayOutputStream().use { output ->
                properties.store(output, "Metrolist desktop secrets")
                output.toByteArray().decodeToString()
            }

        check(storeToSecretService(payload)) { "Failed to store secrets in Secret Service" }
    }

    override fun asMutableMap(): MutableMap<String, String> = properties.asMutableStringMap()

    private fun loadFromSecretService() {
        val tool = secretToolPath
        val text =
            try {
                val process =
                    ProcessBuilder(
                        tool,
                        "lookup",
                        "service",
                        "com.metrolist.desktop",
                        "schema",
                        "metrolist-settings",
                        "account",
                        "desktop-secrets",
                    ).start()
                val output = process.inputStream.bufferedReader().readText()
                val error = process.errorStream.bufferedReader().readText()
                when (val exit = process.waitFor()) {
                    0 -> output
                    1 -> if (error.isBlank()) "" else throw IllegalStateException("Secret Service lookup failed: ${error.trim()}")
                    else -> throw IllegalStateException("Secret Service lookup failed ($exit): ${(error.ifBlank { output }).trim()}")
                }
            } catch (e: IllegalStateException) {
                throw e
            } catch (e: Exception) {
                throw IllegalStateException("Secret Service lookup failed", e)
            }

        if (text.isBlank()) return

        runCatching {
            properties.clear()
            text.byteInputStream().use { properties.load(it) }
        }.getOrElse { throw IllegalStateException("Secret Service returned invalid Metrolist secrets", it) }
    }

    private fun storeToSecretService(payload: String): Boolean {
        val tool = secretToolPath
        return runCatching {
            val process =
                ProcessBuilder(
                    tool,
                    "store",
                    "--label=Metrolist Desktop Secrets",
                    "service",
                    "com.metrolist.desktop",
                    "schema",
                    "metrolist-settings",
                    "account",
                    "desktop-secrets",
                ).redirectErrorStream(true)
                    .start()
            process.outputStream.bufferedWriter().use {
                it.write(payload)
                it.flush()
            }
            process.waitFor()
            process.exitValue() == 0
        }.getOrDefault(false)
    }
}

private class MacOsKeychainSecretStore(
    private val file: File,
) : SecretStore {
    private val properties = Properties()
    private val encryptionKey = loadOrCreateEncryptionKey()

    init {
        var shouldMigrate = false
        if (file.exists() && file.length() > 0L) {
            val bytes = file.readBytes()
            if (bytes.startsWith(MAC_ENCRYPTED_FILE_MAGIC)) {
                decrypt(bytes).inputStream().use { properties.load(it) }
            } else {
                bytes.inputStream().use { properties.load(it) }
                shouldMigrate = true
            }
        }

        val legacyPayload =
            runSecurity(
                "find-generic-password",
                "-a",
                "desktop-secrets",
                "-s",
                MAC_LEGACY_KEYCHAIN_SERVICE,
                "-w",
                allowMissing = true,
            )
        if (!legacyPayload.isNullOrBlank()) {
            val legacy = Properties()
            parseKeychainPayload(legacyPayload).byteInputStream().use { legacy.load(it) }
            legacy.forEach { (key, value) -> if (!properties.containsKey(key)) properties[key] = value }
            shouldMigrate = true
        }

        if (shouldMigrate) {
            flush()
            runSecurity(
                "delete-generic-password",
                "-a",
                "desktop-secrets",
                "-s",
                MAC_LEGACY_KEYCHAIN_SERVICE,
                allowMissing = true,
            )
        }
    }

    override fun get(key: String): String? = properties.getProperty(key)

    override fun put(
        key: String,
        value: String,
    ) {
        properties.setProperty(key, value)
    }

    override fun remove(key: String) {
        properties.remove(key)
    }

    override fun hasKey(key: String): Boolean = properties.containsKey(key)

    override fun clear() {
        properties.clear()
    }

    override fun keys(): Set<String> = properties.stringPropertyNames()

    override fun asMutableMap(): MutableMap<String, String> = properties.asMutableStringMap()

    override fun flush() {
        val payload =
            ByteArrayOutputStream().use { output ->
                properties.store(output, "Metrolist desktop secrets")
                output.toString(StandardCharsets.UTF_8)
            }
        atomicWrite(file, encrypt(payload.toByteArray(StandardCharsets.UTF_8)))
    }

    private fun loadOrCreateEncryptionKey(): ByteArray {
        val stored =
            runSecurity(
                "find-generic-password",
                "-a",
                MAC_KEYCHAIN_KEY_ACCOUNT,
                "-s",
                MAC_KEYCHAIN_KEY_SERVICE,
                "-w",
                allowMissing = true,
            )
        if (!stored.isNullOrBlank()) {
            return Base64.getDecoder().decode(stored).also {
                check(it.size == MAC_SECRET_KEY_BYTES) { "Invalid macOS secrets encryption key" }
            }
        }

        val generated = ByteArray(MAC_SECRET_KEY_BYTES).also(SecureRandom()::nextBytes)
        runSecurity(
            "add-generic-password",
            "-U",
            "-a",
            MAC_KEYCHAIN_KEY_ACCOUNT,
            "-s",
            MAC_KEYCHAIN_KEY_SERVICE,
            "-w",
            Base64.getEncoder().encodeToString(generated),
        )
        return generated
    }

    private fun encrypt(input: ByteArray): ByteArray {
        val nonce = ByteArray(MAC_GCM_NONCE_BYTES).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(encryptionKey, "AES"), GCMParameterSpec(128, nonce))
        return MAC_ENCRYPTED_FILE_MAGIC + nonce + cipher.doFinal(input)
    }

    private fun decrypt(input: ByteArray): ByteArray {
        check(input.startsWith(MAC_ENCRYPTED_FILE_MAGIC)) { "Invalid macOS secrets file" }
        val nonceStart = MAC_ENCRYPTED_FILE_MAGIC.size
        val payloadStart = nonceStart + MAC_GCM_NONCE_BYTES
        check(input.size > payloadStart) { "Truncated macOS secrets file" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(encryptionKey, "AES"),
            GCMParameterSpec(128, input.copyOfRange(nonceStart, payloadStart)),
        )
        return cipher.doFinal(input.copyOfRange(payloadStart, input.size))
    }

    private fun parseKeychainPayload(output: String): String {
        val trimmed = output.trim()
        // If security CLI outputs hex-encoded string (only hex characters), convert hex to UTF-8 string
        return if (trimmed.matches(Regex("^[0-9a-fA-F]+$")) && trimmed.length % 2 == 0) {
            try {
                val bytes = ByteArray(trimmed.length / 2)
                for (i in bytes.indices) {
                    bytes[i] = trimmed.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
                String(bytes, StandardCharsets.UTF_8)
            } catch (_: Exception) {
                trimmed
            }
        } else {
            trimmed
        }
    }

    private fun runSecurity(
        vararg args: String,
        allowMissing: Boolean = false,
    ): String? {
        val process = ProcessBuilder(listOf("security") + args).start()
        val output = process.inputStream.bufferedReader().readText()
        val error = process.errorStream.bufferedReader().readText()
        val exit = process.waitFor()
        if (exit == 0) return output.trimEnd()
        if (allowMissing && exit == 44) return null
        throw IllegalStateException("macOS Keychain command failed ($exit): ${error.trim()}")
    }
}

private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
    size >= prefix.size && prefix.indices.all { index -> this[index] == prefix[index] }

private class WindowsEncryptedSecretStore(
    private val file: File,
) : SecretStore {
    private val properties = Properties()

    init {
        if (file.exists() && file.length() > 0L) {
            runCatching { decrypt(file.readBytes()) }
                .getOrNull()
                ?.inputStream()
                ?.use { properties.load(it) }
        }
    }

    override fun get(key: String): String? = properties.getProperty(key)

    override fun put(
        key: String,
        value: String,
    ) {
        properties.setProperty(key, value)
    }

    override fun remove(key: String) {
        properties.remove(key)
    }

    override fun hasKey(key: String): Boolean = properties.containsKey(key)

    override fun clear() {
        properties.clear()
    }

    override fun keys(): Set<String> = properties.stringPropertyNames()

    override fun flush() {
        val payload =
            ByteArrayOutputStream().use { output ->
                properties.store(output, "Metrolist desktop secrets")
                output.toByteArray()
            }
        atomicWrite(file, encrypt(payload))
    }

    override fun asMutableMap(): MutableMap<String, String> = properties.asMutableStringMap()

    private fun encrypt(input: ByteArray): ByteArray {
        val inputBlob = toDataBlob(input)
        val entropyBlob = toDataBlob(WINDOWS_SECRET_ENTROPY.toByteArray(StandardCharsets.UTF_8))
        val outputBlob = WinCrypt.DATA_BLOB()

        if (!Crypt32.INSTANCE.CryptProtectData(inputBlob, null, entropyBlob, null, null, 0, outputBlob)) {
            throw IllegalStateException("CryptProtectData failed")
        }

        return outputBlob.pbData.getByteArray(0, outputBlob.cbData)
    }

    private fun decrypt(input: ByteArray): ByteArray {
        val inputBlob = toDataBlob(input)
        val entropyBlob = toDataBlob(WINDOWS_SECRET_ENTROPY.toByteArray(StandardCharsets.UTF_8))
        val outputBlob = WinCrypt.DATA_BLOB()

        if (!Crypt32.INSTANCE.CryptUnprotectData(inputBlob, null, entropyBlob, null, null, 0, outputBlob)) {
            throw IllegalStateException("CryptUnprotectData failed")
        }

        return outputBlob.pbData.getByteArray(0, outputBlob.cbData)
    }

    private fun toDataBlob(bytes: ByteArray): WinCrypt.DATA_BLOB = WinCrypt.DATA_BLOB(bytes)
}

internal fun mergeFallbackSecrets(
    secure: Properties,
    fallback: Properties,
) {
    fallback.forEach { (key, value) -> secure[key] = value }
}

private fun Properties.asMutableStringMap(): MutableMap<String, String> =
    object : MutableMap<String, String> {
        override val entries: MutableSet<MutableMap.MutableEntry<String, String>>
            get() =
                stringPropertyNames().mapTo(mutableSetOf()) { key ->
                    object : MutableMap.MutableEntry<String, String> {
                        override val key: String = key
                        override val value: String = getProperty(key)

                        override fun setValue(newValue: String): String {
                            val oldValue = getProperty(key)
                            setProperty(key, newValue)
                            return oldValue
                        }
                    }
                }
        override val keys: MutableSet<String>
            get() = stringPropertyNames().toMutableSet()
        override val size: Int
            get() = stringPropertyNames().size
        override val values: MutableCollection<String>
            get() = stringPropertyNames().map { getProperty(it) }.toMutableList()

        override fun clear() = this@asMutableStringMap.clear()

        override fun isEmpty(): Boolean = stringPropertyNames().isEmpty()

        override fun remove(key: String): String? = this@asMutableStringMap.remove(key) as? String

        override fun putAll(from: Map<out String, String>) = from.forEach { (k, v) -> setProperty(k, v) }

        override fun put(
            key: String,
            value: String,
        ): String? = (setProperty(key, value) as? String)

        override fun get(key: String): String? = getProperty(key)

        override fun containsValue(value: String): Boolean = stringPropertyNames().any { getProperty(it) == value }

        override fun containsKey(key: String): Boolean = this@asMutableStringMap.containsKey(key)
    }

private fun loadProperties(file: File): Properties =
    Properties().apply {
        if (file.exists() && file.length() > 0L) {
            file.inputStream().use { load(it) }
        }
    }

internal fun loadPublicProperties(file: File): Properties = loadProperties(pendingFile(file).takeIf(File::exists) ?: file)

private fun pendingFile(file: File): File = File(file.parentFile, ".${file.name}.pending")

private fun ensureFileExists(file: File) {
    file.parentFile?.mkdirs()
    if (!file.exists()) {
        file.createNewFile()
    }
    restrictToOwner(file, false)
}

private fun atomicStore(
    file: File,
    properties: Properties,
    comment: String,
    deferAccessDenied: Boolean = false,
) {
    val bytes =
        ByteArrayOutputStream().use { output ->
            properties.store(output, comment)
            output.toByteArray()
        }
    atomicWrite(file, bytes, deferAccessDenied)
}

private fun atomicWrite(
    file: File,
    bytes: ByteArray,
    deferAccessDenied: Boolean = false,
) {
    file.parentFile?.mkdirs()
    val temp = Files.createTempFile(file.parentFile.toPath(), ".${file.name}.", ".tmp")
    try {
        restrictToOwner(temp.toFile(), false)
        Files.newOutputStream(temp).use { it.write(bytes) }
        // Stage a complete public snapshot so a denied replacement can be recovered on the next launch.
        val staged = if (deferAccessDenied) pendingFile(file).toPath() else file.toPath()
        moveReplacing(temp, staged)
        if (deferAccessDenied) {
            try {
                moveReplacing(staged, file.toPath())
            } catch (e: AccessDeniedException) {
                System.err.println("Metrolist desktop settings replacement deferred: ${e.message}")
            }
        } else {
            // A direct write supersedes any older staged snapshot, which could otherwise resurrect removed values.
            Files.deleteIfExists(pendingFile(file).toPath())
        }
        restrictToOwner(if (Files.exists(staged)) staged.toFile() else file, false)
    } finally {
        Files.deleteIfExists(temp)
    }
}

private fun moveReplacing(
    source: Path,
    target: Path,
) {
    try {
        Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
    }
}

private fun restrictToOwner(
    file: File,
    directory: Boolean,
) {
    if (Files.getFileStore(file.toPath()).supportsFileAttributeView("posix")) {
        val permissions =
            if (directory) {
                setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE)
            } else {
                setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
            }
        Files.setPosixFilePermissions(file.toPath(), permissions)
    }
}

private fun findExecutable(name: String): String? {
    val process = ProcessBuilder("sh", "-c", "command -v -- \"$name\"").start()
    val output =
        process.inputStream
            .bufferedReader()
            .readText()
            .trim()
    return if (process.waitFor() == 0) output.ifBlank { null } else null
}
