package com.metrolist.desktop.utils

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLoggerTest {
    @Test
    fun redactsSignedUrlCredentialsAndAddresses() {
        val raw =
            "GET https://user:pass@media.example/file?pot=secret&sig=signed&n=nonce&ns=namespace&spc=proof from 192.0.2.1"
        val sanitized = AppLogger.sanitize(raw)

        listOf("secret", "signed", "nonce", "namespace", "proof", "192.0.2.1", "user:pass").forEach {
            assertFalse(it in sanitized)
        }
        assertTrue("<redacted>" in sanitized)
        assertTrue("<redacted-ip>" in sanitized)
    }
}
