package com.metrolist.music.discord

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
private val X_SUPER_PROPERTIES: String by lazy {
    val props = """{"os":"Windows","browser":"Chrome","device":"","system_locale":"en-US","browser_user_agent":"$USER_AGENT","browser_version":"131.0.0.0","os_version":"10","referrer":"https://discord.com/","referring_domain":"discord.com","release_channel":"stable","client_build_number":356481,"client_event_source":null}"""
    Base64.encodeToString(props.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
}

class DiscordTokenManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private val verifyClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    init {
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            keyGenerator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            keyGenerator.generateKey()
        }
    }

    fun getToken(): String? {
        val encryptedBase64 = prefs.getString(KEY_TOKEN, null) ?: return null
        return try {
            val encrypted = Base64.decode(encryptedBase64, Base64.DEFAULT)
            decrypt(encrypted)
        } catch (e: Exception) {
            android.util.Log.e("DiscordTokenManager", "Failed to decrypt token: ${e::class.simpleName}", e)
            null
        }
    }

    fun saveToken(token: String): Boolean {
        if (!hasBasicTokenStructure(token)) return false
        return try {
            val encrypted = encrypt(token)
            val encryptedBase64 = Base64.encodeToString(encrypted, Base64.DEFAULT)
            prefs.edit().putString(KEY_TOKEN, encryptedBase64).apply()
            true
        } catch (e: Exception) {
            android.util.Log.e("DiscordTokenManager", "Failed to save token: ${e::class.simpleName}", e)
            false
        }
    }

    fun clearToken() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_CACHED_USER)
            .apply()
    }

    fun hasToken(): Boolean {
        return getToken() != null
    }

    fun getCachedUser(): DiscordUser? {
        val json = prefs.getString(KEY_CACHED_USER, null) ?: return null
        val timestamp = prefs.getLong(KEY_CACHED_TIMESTAMP, 0)
        
        // Check if cache is expired
        if (System.currentTimeMillis() - timestamp > CACHE_EXPIRY_MS) {
            return null
        }
        
        return try {
            kotlinx.serialization.json.Json.decodeFromString<DiscordUser>(json)
        } catch (e: Exception) {
            null
        }
    }

    fun saveCachedUser(user: DiscordUser) {
        val json = kotlinx.serialization.json.Json.encodeToString(user)
        prefs.edit()
            .putString(KEY_CACHED_USER, json)
            .putLong(KEY_CACHED_TIMESTAMP, System.currentTimeMillis())
            .apply()
    }

    fun cleanup() {
        verifyClient.dispatcher.executorService.shutdown()
    }

    suspend fun verifyToken(token: String): TokenValidationResult {
        if (!hasBasicTokenStructure(token)) return TokenValidationResult.InvalidFormat
        return try {
            val masked = maskToken(token)
            android.util.Log.d(TAG, "Verifying token: $masked")
            val request = Request.Builder()
                .url("https://discord.com/api/v10/users/@me")
                .header("Authorization", token)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "*/*")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Content-Type", "application/json")
                .header("X-Discord-Locale", "en-US")
                .header("X-Super-Properties", X_SUPER_PROPERTIES)
                .header("Origin", "https://discord.com")
                .header("Sec-Fetch-Dest", "empty")
                .header("Sec-Fetch-Mode", "cors")
                .header("Sec-Fetch-Site", "same-origin")
                .build()

            android.util.Log.d("DiscordTokenManager", "Executing verify request...")
            verifyClient.newCall(request).execute().use { response ->
                val body = response.body?.string()
                android.util.Log.d("DiscordTokenManager", "Verify response: ${response.code} body=${body?.take(200)}")
                when (response.code) {
                    200 -> TokenValidationResult.Valid
                    401 -> TokenValidationResult.Invalid
                    403 -> TokenValidationResult.Invalid
                    429 -> TokenValidationResult.RateLimited
                    else -> TokenValidationResult.UnknownError(response.code, response.message)
                }
            }
        } catch (e: java.io.IOException) {
            android.util.Log.e("DiscordTokenManager", "Network error during token verification", e)
            TokenValidationResult.NoInternet
        } catch (e: Exception) {
            android.util.Log.e("DiscordTokenManager", "Unexpected error during token verification: ${e::class.simpleName}", e)
            TokenValidationResult.UnknownError(0, e.message)
        }
    }

    private fun getSecretKey(): SecretKey {
        return keyStore.getKey(KEY_ALIAS, null) as SecretKey
    }

    private fun encrypt(plaintext: String): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return iv + ciphertext
    }

    private fun decrypt(encrypted: ByteArray): String {
        val iv = encrypted.copyOfRange(0, IV_SIZE)
        val ciphertext = encrypted.copyOfRange(IV_SIZE, encrypted.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), GCMParameterSpec(TAG_SIZE, iv))
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }

    suspend fun getUserInfo(): DiscordUser? {
        val token = getToken() ?: return null
        return try {
            val request = Request.Builder()
                .url("https://discord.com/api/v10/users/@me")
                .header("Authorization", token)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "*/*")
                .header("Content-Type", "application/json")
                .build()

            verifyClient.newCall(request).execute().use { response ->
                if (response.code == 200) {
                    val body = response.body?.string() ?: return null
                    val json = Json { ignoreUnknownKeys = true; isLenient = true }
                    val parsed = json.parseToJsonElement(body).jsonObject
                    
                    val id = parsed["id"]?.jsonPrimitive?.content
                    val username = parsed["username"]?.jsonPrimitive?.content
                    
                    // Validate required fields
                    if (id.isNullOrBlank() || username.isNullOrBlank()) {
                        return null
                    }
                    
                    DiscordUser(
                        id = id,
                        username = username,
                        globalName = parsed["global_name"]?.jsonPrimitive?.content,
                        avatar = parsed["avatar"]?.jsonPrimitive?.content,
                        discriminator = parsed["discriminator"]?.jsonPrimitive?.content
                    )
                } else null
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to get user info", e)
            null
        }
    }

    companion object {
        private const val TAG = "DiscordTokenManager"
        private const val PREFS_NAME = "discord_token_prefs"
        private const val KEY_TOKEN = "discord_token_encrypted"
        private const val KEY_CACHED_USER = "discord_cached_user"
        private const val KEY_CACHED_TIMESTAMP = "discord_cached_timestamp"
        private const val CACHE_EXPIRY_MS = 24 * 60 * 60 * 1000L // 24 hours
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "discord_token_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val TAG_SIZE = 128

        private val TOKEN_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9_-]{20,}\\.[a-zA-Z0-9_-]{6,}\\.[a-zA-Z0-9_-]{20,}$|^mfa\\.[a-zA-Z0-9_-]{20,}$"
        )

        fun hasBasicTokenStructure(token: String): Boolean {
            return TOKEN_PATTERN.matcher(token).matches()
        }

        fun maskToken(token: String): String {
            return if (token.length > 12) {
                "${token.take(4)}...${token.takeLast(4)}"
            } else {
                "****"
            }
        }
    }
}

sealed class TokenValidationResult {
    object Valid : TokenValidationResult()
    object Invalid : TokenValidationResult()
    object InvalidFormat : TokenValidationResult()
    object RateLimited : TokenValidationResult()
    object NoInternet : TokenValidationResult()
    data class UnknownError(val code: Int, val message: String? = null) : TokenValidationResult()
}

@kotlinx.serialization.Serializable
data class DiscordUser(
    val id: String,
    val username: String,
    val globalName: String?,
    val avatar: String?,
    val discriminator: String?
) {
    fun getDisplayName(): String = globalName ?: username

    fun getAvatarUrl(size: Int = 128): String? {
        val avatar = avatar ?: return null
        val format = if (avatar.startsWith("a_")) "gif" else "png"
        return "https://cdn.discordapp.com/avatars/$id/$avatar.$format?size=$size"
    }
}
