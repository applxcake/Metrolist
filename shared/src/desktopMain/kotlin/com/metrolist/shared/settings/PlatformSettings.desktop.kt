/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.utils.XdgUtils
import com.russhwolf.settings.Settings as KmpSettings
import com.sun.jna.platform.win32.Crypt32
import com.sun.jna.platform.win32.WinCrypt
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Properties
import java.util.prefs.Preferences

private const val APP_DIR_NAME = "metrolist"
private const val SETTINGS_FILE_NAME = "settings.properties"
private const val SECRETS_FILE_NAME = "secrets.properties"
private const val WINDOWS_SECRET_ENTROPY = "MetrolistDesktopSecretsV1"

private val secretKeys =
    setOf(
        "innerTubeCookie",
        "visitorData",
        "dataSyncId",
        "innerTubeAuthUser",
        "lastFmSession",
        "accountName",
        "accountEmail",
        "accountChannelHandle",
        "accountThumbnail",
        "listenTogetherDesktopSession",
        "listenTogetherPairedRoomCode",
        "listenTogetherAutoJoinPairedRoom",
    )

internal actual fun defaultKmpSettings(): KmpSettings {
    val configDir = File(XdgUtils.getXdgConfigHome(), APP_DIR_NAME).apply { mkdirs() }
    val stateDir = File(XdgUtils.getXdgStateHome(), APP_DIR_NAME).apply { mkdirs() }

    val settingsFile = File(configDir, SETTINGS_FILE_NAME)
    val secretsFile = File(stateDir, SECRETS_FILE_NAME)

    ensureFileExists(settingsFile)
    ensureFileExists(secretsFile)

    val publicProperties = loadProperties(settingsFile)
    val secretStore =
        when {
            OsUtil.isWindows -> WindowsEncryptedSecretStore(secretsFile)
            OsUtil.isLinux -> LinuxSecretServiceStore(secretsFile)
            else -> PropertiesSecretStore(secretsFile)
        }

    migrateLegacyPreferences(publicProperties, secretStore, settingsFile)

    return DesktopFileSettings(
        settingsFile = settingsFile,
        publicProperties = publicProperties,
        secretStore = secretStore,
    )
}

private class DesktopFileSettings(
    private val settingsFile: File,
    private val publicProperties: Properties,
    private val secretStore: SecretStore,
) : KmpSettings {
    override val keys: Set<String>
        get() = (publicProperties.stringPropertyNames() + secretStore.keys()).toSet()

    override val size: Int
        get() = keys.size

    override fun clear() {
        publicProperties.clear()
        secretStore.clear()
        flushPublic()
    }

    override fun remove(key: String) {
        targetProperties(key).remove(key)
        flush(key)
    }

    override fun hasKey(key: String): Boolean = targetProperties(key).containsKey(key)

    override fun putInt(key: String, value: Int) = putString(key, value.toString())

    override fun getInt(key: String, defaultValue: Int): Int = getString(key, defaultValue.toString()).toIntOrNull() ?: defaultValue

    override fun getIntOrNull(key: String): Int? = getStringOrNull(key)?.toIntOrNull()

    override fun putLong(key: String, value: Long) = putString(key, value.toString())

    override fun getLong(key: String, defaultValue: Long): Long = getString(key, defaultValue.toString()).toLongOrNull() ?: defaultValue

    override fun getLongOrNull(key: String): Long? = getStringOrNull(key)?.toLongOrNull()

    override fun putString(key: String, value: String) {
        targetProperties(key)[key] = value
        flush(key)
    }

    override fun getString(key: String, defaultValue: String): String = getStringOrNull(key) ?: defaultValue

    override fun getStringOrNull(key: String): String? = targetProperties(key)[key]

    override fun putFloat(key: String, value: Float) = putString(key, value.toString())

    override fun getFloat(key: String, defaultValue: Float): Float = getString(key, defaultValue.toString()).toFloatOrNull() ?: defaultValue

    override fun getFloatOrNull(key: String): Float? = getStringOrNull(key)?.toFloatOrNull()

    override fun putDouble(key: String, value: Double) = putString(key, value.toString())

    override fun getDouble(key: String, defaultValue: Double): Double = getString(key, defaultValue.toString()).toDoubleOrNull() ?: defaultValue

    override fun getDoubleOrNull(key: String): Double? = getStringOrNull(key)?.toDoubleOrNull()

    override fun putBoolean(key: String, value: Boolean) = putString(key, value.toString())

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = getString(key, defaultValue.toString()).toBooleanStrictOrNull() ?: defaultValue

    override fun getBooleanOrNull(key: String): Boolean? = getStringOrNull(key)?.toBooleanStrictOrNull()

    private fun flush(key: String) {
        if (key in secretKeys) {
            secretStore.flush()
        } else {
            flushPublic()
        }
    }

    private fun flushPublic() {
        settingsFile.outputStream().use { publicProperties.store(it, "Metrolist desktop settings") }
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
    val legacyPrefs = Preferences.userRoot()
    val legacyKeys =
        listOf(
            "innerTubeCookie",
            "visitorData",
            "dataSyncId",
            "innerTubeAuthUser",
            "lastFmSession",
            "accountName",
            "accountEmail",
            "accountChannelHandle",
            "accountThumbnail",
            "themeMode",
            "appLayout",
            "windowPlacement",
            "windowX",
            "windowY",
            "savedWidth",
            "savedHeight",
            "enableSystemWindowFrame",
            "enableHapticFeedback",
        )

    var migrated = false
    for (key in legacyKeys) {
        val alreadyPresent = if (key in secretKeys) secretStore.hasKey(key) else publicProperties.containsKey(key)
        if (alreadyPresent) continue

        val legacyValue = runCatching { legacyPrefs.get(key, null) }.getOrNull()
        if (!legacyValue.isNullOrEmpty()) {
            if (key in secretKeys) {
                secretStore.put(key, legacyValue)
            } else {
                publicProperties.setProperty(key, legacyValue)
            }
            migrated = true
        }
    }

    if (migrated) {
        settingsFile.outputStream().use { publicProperties.store(it, "Metrolist desktop settings") }
        secretStore.flush()
    }
}

private interface SecretStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
    fun hasKey(key: String): Boolean
    fun clear()
    fun keys(): Set<String>
    fun flush()
    fun asMutableMap(): MutableMap<String, String>
}

private class PropertiesSecretStore(
    private val file: File,
) : SecretStore {
    private val properties = loadProperties(file)

    override fun get(key: String): String? = properties.getProperty(key)

    override fun put(key: String, value: String) {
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
        file.outputStream().use { properties.store(it, "Metrolist desktop secrets") }
    }

    override fun asMutableMap(): MutableMap<String, String> = properties.asMutableStringMap()
}

private class LinuxSecretServiceStore(
    private val fallbackFile: File,
) : SecretStore {
    private val properties = Properties()
    private val secretToolPath: String? by lazy {
        runCatching {
            val process = ProcessBuilder("sh", "-lc", "command -v secret-tool || true")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText().trim()
            process.waitFor()
            output.ifBlank { null }
        }.getOrNull()
    }

    init {
        val loaded = loadFromSecretService()
        if (!loaded) {
            if (fallbackFile.exists() && fallbackFile.length() > 0L) {
                runCatching { fallbackFile.inputStream().use { properties.load(it) } }
            }
        }
    }

    override fun get(key: String): String? = properties.getProperty(key)

    override fun put(key: String, value: String) {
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
        val payload = ByteArrayOutputStream().use { output ->
            properties.store(output, "Metrolist desktop secrets")
            output.toByteArray().decodeToString()
        }

        val stored = storeToSecretService(payload)
        if (!stored) {
            fallbackFile.outputStream().use { properties.store(it, "Metrolist desktop secrets") }
        } else if (fallbackFile.exists()) {
            fallbackFile.delete()
        }
    }

    override fun asMutableMap(): MutableMap<String, String> = properties.asMutableStringMap()

    private fun loadFromSecretService(): Boolean {
        val tool = secretToolPath ?: return false
        val text = runCatching {
            val process = ProcessBuilder(tool, "lookup", "service", "com.metrolist.desktop", "schema", "metrolist-settings", "account", "desktop-secrets")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor()
            if (process.exitValue() == 0) output else null
        }.getOrNull() ?: return false

        return runCatching {
            properties.clear()
            text.byteInputStream().use { properties.load(it) }
            true
        }.getOrDefault(false)
    }

    private fun storeToSecretService(payload: String): Boolean {
        val tool = secretToolPath ?: return false
        return runCatching {
            val process = ProcessBuilder(tool, "store", "--label=Metrolist Desktop Secrets", "service", "com.metrolist.desktop", "schema", "metrolist-settings", "account", "desktop-secrets")
                .redirectErrorStream(true)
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

    override fun put(key: String, value: String) {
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
        val payload = ByteArrayOutputStream().use { output ->
            properties.store(output, "Metrolist desktop secrets")
            output.toByteArray()
        }
        file.writeBytes(encrypt(payload))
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

private fun Properties.asMutableStringMap(): MutableMap<String, String> =
    object : MutableMap<String, String> {
        override val entries: MutableSet<MutableMap.MutableEntry<String, String>>
            get() = stringPropertyNames().mapTo(mutableSetOf()) { key ->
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
        override fun put(key: String, value: String): String? = (setProperty(key, value) as? String)
        override fun get(key: String): String? = getProperty(key)
        override fun containsValue(value: String): Boolean = stringPropertyNames().any { getProperty(it) == value }
        override fun containsKey(key: String): Boolean = this@asMutableStringMap.containsKey(key)
    }

private fun loadProperties(file: File): Properties = Properties().apply {
    if (file.exists() && file.length() > 0L) {
        file.inputStream().use { load(it) }
    }
}

private fun ensureFileExists(file: File) {
    file.parentFile?.mkdirs()
    if (!file.exists()) {
        file.createNewFile()
    }
}
