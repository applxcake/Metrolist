package com.metrolist.shared.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.russhwolf.settings.Settings
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class AndroidSecureSettings(
    private val context: Context,
    private val delegate: Settings,
) : Settings by delegate {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val key = runCatching(::loadOrCreateKey).getOrNull()

    init {
        migratePlaintextSecrets()
    }

    override val keys: Set<String>
        get() = delegate.keys + preferences.all.keys

    override val size: Int
        get() = keys.size

    override fun clear() {
        delegate.clear()
        preferences.edit().clear().commit()
    }

    override fun remove(key: String) {
        delegate.remove(key)
        if (key in SECRET_KEYS) preferences.edit().remove(key).commit()
    }

    override fun hasKey(key: String): Boolean = if (key in SECRET_KEYS) preferences.contains(key) else delegate.hasKey(key)

    override fun putString(
        key: String,
        value: String,
    ) {
        if (key !in SECRET_KEYS) {
            delegate.putString(key, value)
            return
        }
        try {
            putSecret(key, value)
        } finally {
            delegate.remove(key)
        }
    }

    override fun getString(
        key: String,
        defaultValue: String,
    ): String = getStringOrNull(key) ?: defaultValue

    override fun getStringOrNull(key: String): String? =
        if (key in SECRET_KEYS) {
            preferences.getString(key, null)?.let { decrypt(key, it) }
        } else {
            delegate.getStringOrNull(key)
        }

    private fun migratePlaintextSecrets() {
        for (secretKey in SECRET_KEYS) {
            try {
                if (!preferences.contains(secretKey)) {
                    delegate.getStringOrNull(secretKey)?.let { putSecret(secretKey, it) }
                }
            } finally {
                delegate.remove(secretKey)
            }
        }
    }

    private fun putSecret(
        name: String,
        value: String,
    ) {
        val encrypted = key?.let { runCatching { encrypt(name, value, it) }.getOrNull() }
        if (encrypted == null) {
            preferences.edit().remove(name).commit()
        } else {
            check(preferences.edit().putString(name, encrypted).commit()) { "Could not persist encrypted setting" }
        }
    }

    private fun encrypt(
        name: String,
        value: String,
        secretKey: SecretKey,
    ): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        cipher.updateAAD(name.encodeToByteArray())
        val encrypted = cipher.doFinal(value.encodeToByteArray())
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(
        name: String,
        value: String,
    ): String? =
        runCatching {
            val secretKey = checkNotNull(key)
            val payload = Base64.decode(value, Base64.NO_WRAP)
            require(payload.size > GCM_NONCE_BYTES)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, payload, 0, GCM_NONCE_BYTES))
            cipher.updateAAD(name.encodeToByteArray())
            cipher.doFinal(payload, GCM_NONCE_BYTES, payload.size - GCM_NONCE_BYTES).decodeToString()
        }.getOrElse {
            preferences.edit().remove(name).commit()
            null
        }

    private fun loadOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            .apply {
                init(
                    KeyGenParameterSpec
                        .Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build(),
                )
            }.generateKey()
    }

    private companion object {
        const val PREFERENCES_NAME = "secure_settings"
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "metrolist.settings.secrets.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_NONCE_BYTES = 12
        const val GCM_TAG_BITS = 128

        val SECRET_KEYS =
            setOf(
                "innerTubeCookie",
                "visitorData",
                "dataSyncId",
                "innerTubeAuthUser",
                "lastFmSession",
                "listenBrainzToken",
                "lyricsAiApiKey",
                "lyricsDeepLApiKey",
                "accountName",
                "accountEmail",
                "accountChannelHandle",
                "accountThumbnail",
                "discordAccessToken",
                "discordRefreshToken",
                "dingalingSessionToken",
                "listenTogetherDesktopSession",
                // Retain routing until Settings deletes this removed feature's legacy secret.
                "listenTogetherPairedRoomCode",
            )
    }
}
