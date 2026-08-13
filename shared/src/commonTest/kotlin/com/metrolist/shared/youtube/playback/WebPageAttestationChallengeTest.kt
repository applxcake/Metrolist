package com.metrolist.shared.youtube.playback

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WebPageAttestationChallengeTest {
    @Test
    fun extractsObjectCallAfterQuotedCall() {
        val webPage =
            """
            <script>
            window.ytAtN('bootstrap');
            window . ytAtN({'R':'{\"bgChallenge\":{\"program\":\"test-program\"}}','T':'token',});
            </script>
            """.trimIndent()

        val challenge = requireNotNull(extractWebPageAttestationChallenge(webPage))

        assertEquals(
            "test-program",
            Json
                .parseToJsonElement(challenge)
                .jsonObject["bgChallenge"]
                ?.jsonObject
                ?.get("program")
                ?.jsonPrimitive
                ?.content,
        )
    }

    @Test
    fun extractsChallengeAndEventIdFromTheSamePage() {
        val webPage =
            """
            <script>
            ytcfg.set({"EVENT_ID":"page-event","OTHER_VALUE":"ignored"});
            window.ytAtN({R:'{"bgChallenge":{"program":"paired-program"}}',T:'token',});
            </script>
            """.trimIndent()

        val context = requireNotNull(extractWebPageAttestationContext(webPage))

        assertEquals("page-event", context.eventId)
        assertEquals(
            "paired-program",
            Json
                .parseToJsonElement(context.challenge)
                .jsonObject["bgChallenge"]
                ?.jsonObject
                ?.get("program")
                ?.jsonPrimitive
                ?.content,
        )
    }

    @Test
    fun rejectsUnpairedChallengeOrConfig() {
        assertNull(
            extractWebPageAttestationContext(
                "ytcfg.set({\"EVENT_ID\":\"event\"});",
            ),
        )
        assertNull(
            extractWebPageAttestationContext(
                "window.ytAtN({R:'{\"bgChallenge\":{\"program\":\"test\"}}'});",
            ),
        )
        assertNull(
            extractWebPageAttestationContext(
                "ytcfg.set({\"OTHER_VALUE\":true}); " +
                    "window.ytAtN({R:'{\"bgChallenge\":{\"program\":\"test\"}}'});",
            ),
        )
    }

    @Test
    fun extractsLegacyAssignment() {
        val webPage =
            """
            window.ytAtR = '{\"bgChallenge\":{\"globalName\":\"legacy\"}}';
            """.trimIndent()

        val challenge = requireNotNull(extractWebPageAttestationChallenge(webPage))

        assertEquals(
            "legacy",
            Json
                .parseToJsonElement(challenge)
                .jsonObject["bgChallenge"]
                ?.jsonObject
                ?.get("globalName")
                ?.jsonPrimitive
                ?.content,
        )
    }

    @Test
    fun rejectsPageWithoutChallenge() {
        assertNull(extractWebPageAttestationChallenge("<html></html>"))
    }
}
