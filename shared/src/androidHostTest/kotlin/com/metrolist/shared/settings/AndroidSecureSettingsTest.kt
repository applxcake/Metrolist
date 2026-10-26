package com.metrolist.shared.settings

import android.content.Context
import android.security.keystore.KeyPermanentlyInvalidatedException
import com.russhwolf.settings.MapSettings
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.security.InvalidKeyException
import java.security.SecureRandom
import javax.crypto.SecretKey
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class AndroidSecureSettingsTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Before
    fun clearPreferences() {
        context
            .getSharedPreferences("secure_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun invalidatedKeyOnWriteIsReplacedAndOnlyUnreadableSecretsAreRemoved() {
        val keyAccess = TestKeyAccess()
        val settings = AndroidSecureSettings(context, MapSettings(), keyAccess)
        settings.putString("innerTubeCookie", "old cookie")
        settings.putString("dataSyncId", "old sync")
        settings.putString("ordinary", "retained")

        keyAccess.invalidate()
        settings.putString("visitorData", "new visitor")

        assertEquals(1, keyAccess.deletions)
        assertFalse(settings.hasKey("innerTubeCookie"))
        assertNull(settings.getStringOrNull("innerTubeCookie"))
        assertNull(settings.getStringOrNull("dataSyncId"))
        assertEquals("new visitor", settings.getStringOrNull("visitorData"))
        assertEquals("retained", settings.getStringOrNull("ordinary"))
    }

    @Test
    fun invalidatedKeyOnReadIsReplacedBeforeLaterSecureWrites() {
        val keyAccess = TestKeyAccess()
        val settings = AndroidSecureSettings(context, MapSettings(), keyAccess)
        settings.putString("innerTubeCookie", "old cookie")

        keyAccess.invalidate()
        assertNull(settings.getStringOrNull("innerTubeCookie"))
        assertFalse(settings.hasKey("innerTubeCookie"))
        assertEquals(1, keyAccess.deletions)

        settings.applyBatch(listOf(PortableSetting("visitorData", SettingType.STRING, "fresh visitor")), emptySet())
        assertEquals("fresh visitor", settings.getStringOrNull("visitorData"))
    }

    @Test
    fun temporaryKeyFailureDoesNotDeleteDecryptableSecret() {
        val keyAccess = TestKeyAccess()
        val settings = AndroidSecureSettings(context, MapSettings(), keyAccess)
        settings.putString("innerTubeCookie", "retained cookie")

        keyAccess.current.unavailable = true
        assertFalse(settings.hasKey("innerTubeCookie"))
        assertNull(settings.getStringOrNull("innerTubeCookie"))
        assertEquals(0, keyAccess.deletions)

        keyAccess.current.unavailable = false
        assertEquals("retained cookie", settings.getStringOrNull("innerTubeCookie"))
    }

    private class TestKeyAccess : SecureSettingsKeyAccess {
        var current = TestKey()
            private set
        var deletions = 0
            private set

        override fun loadOrCreate(): SecretKey = current

        override fun delete() {
            deletions++
            current = TestKey()
        }

        fun invalidate() {
            current.invalidated = true
        }
    }

    private class TestKey : SecretKey {
        private val bytes = ByteArray(16).also(SecureRandom()::nextBytes)
        var invalidated = false
        var unavailable = false

        override fun getAlgorithm(): String = "AES"

        override fun getFormat(): String = "RAW"

        override fun getEncoded(): ByteArray {
            if (invalidated) throw KeyPermanentlyInvalidatedException()
            if (unavailable) throw InvalidKeyException("temporarily unavailable")
            return bytes
        }
    }
}
