package com.metrolist.shared.api.lyrics

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PaxsenixLyricsProviderParserTest {
    @Test
    fun savedHouseTourPayloadKeepsBackingVocalsOutOfForegroundText() {
        val payload = File("ccd3d380-b448-4f57-8042-d3e8b0fe60e4.json")
        if (!payload.exists()) return

        val mlx = assertNotNull(paxsenixLyricsJsonToMlx(payload.readText(), "House Tour", "Sabrina Carpenter"))
        val parsed = LyricsUtils.parseLyrics(mlx)

        val line = assertNotNull(parsed.firstOrNull { it.time == 80_223L })
        assertEquals("I could take you to the first, second, third floor", line.text)
        assertFalse(line.text.contains("I could take you to the—"))
    }

    @Test
    fun ttmlBackgroundSpansStayOutOfForegroundText() {
        val mlx = assertNotNull(paxsenixLyricsJsonToMlx(houseTourTtmlJson, "House Tour", "Sabrina Carpenter"))
        val parsed = LyricsUtils.parseLyrics(mlx)
        val line = assertNotNull(parsed.firstOrNull { it.time == 80_223L })

        assertEquals("I could take you to the first, second, third floor", line.text)
        assertFalse(line.text.contains("I could take you to the—"))

        val mainText = line.words.orEmpty()
            .filterNot { it.isBackground }
            .joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }
            .trim()
        val backgroundText = line.words.orEmpty()
            .filter { it.isBackground }
            .joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }
            .trim()

        assertEquals(line.text, mainText)
        assertEquals("I could take you to the—", backgroundText)
        assertTrue(line.words.orEmpty().any { it.isBackground })
    }

    private companion object {
        private val houseTourTtmlJson = """
            {
              "ttmlContent": "<tt xmlns=\"http://www.w3.org/ns/ttml\" xmlns:ttm=\"http://www.w3.org/ns/ttml#metadata\"><body><div><p begin=\"80.223\" end=\"85.016\" itunes:key=\"L17\" ttm:agent=\"v1\"><span begin=\"80.223\" end=\"80.468\">I</span> <span begin=\"80.468\" end=\"80.727\">could</span> <span begin=\"80.727\" end=\"80.985\">take</span> <span begin=\"80.985\" end=\"81.236\">you</span> <span begin=\"81.236\" end=\"81.487\">to</span> <span begin=\"81.487\" end=\"81.768\">the</span> <span begin=\"81.768\" end=\"82.197\">first,</span> <span begin=\"82.197\" end=\"82.796\">second,</span> <span begin=\"82.796\" end=\"83.246\">third</span> <span begin=\"83.246\" end=\"84.195\">floor</span> <span ttm:role=\"x-bg\"><span begin=\"83.280\" end=\"83.515\">I</span> <span begin=\"83.515\" end=\"83.782\">could</span> <span begin=\"83.782\" end=\"84.056\">take</span> <span begin=\"84.056\" end=\"84.316\">you</span> <span begin=\"84.316\" end=\"84.567\">to</span> <span begin=\"84.567\" end=\"85.016\">the—</span></span></p></div></body></tt>"
            }
        """.trimIndent()
    }
}
