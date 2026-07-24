package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.WordTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object LyricsRomanizer {
    private val kana =
        mapOf(
            "あ" to "a",
            "い" to "i",
            "う" to "u",
            "え" to "e",
            "お" to "o",
            "か" to "ka",
            "き" to "ki",
            "く" to "ku",
            "け" to "ke",
            "こ" to "ko",
            "さ" to "sa",
            "し" to "shi",
            "す" to "su",
            "せ" to "se",
            "そ" to "so",
            "た" to "ta",
            "ち" to "chi",
            "つ" to "tsu",
            "て" to "te",
            "と" to "to",
            "な" to "na",
            "に" to "ni",
            "ぬ" to "nu",
            "ね" to "ne",
            "の" to "no",
            "は" to "ha",
            "ひ" to "hi",
            "ふ" to "fu",
            "へ" to "he",
            "ほ" to "ho",
            "ま" to "ma",
            "み" to "mi",
            "む" to "mu",
            "め" to "me",
            "も" to "mo",
            "や" to "ya",
            "ゆ" to "yu",
            "よ" to "yo",
            "ら" to "ra",
            "り" to "ri",
            "る" to "ru",
            "れ" to "re",
            "ろ" to "ro",
            "わ" to "wa",
            "を" to "wo",
            "ん" to "n",
            "が" to "ga",
            "ぎ" to "gi",
            "ぐ" to "gu",
            "げ" to "ge",
            "ご" to "go",
            "ざ" to "za",
            "じ" to "ji",
            "ず" to "zu",
            "ぜ" to "ze",
            "ぞ" to "zo",
            "だ" to "da",
            "ぢ" to "ji",
            "づ" to "zu",
            "で" to "de",
            "ど" to "do",
            "ば" to "ba",
            "び" to "bi",
            "ぶ" to "bu",
            "べ" to "be",
            "ぼ" to "bo",
            "ぱ" to "pa",
            "ぴ" to "pi",
            "ぷ" to "pu",
            "ぺ" to "pe",
            "ぽ" to "po",
            "きゃ" to "kya",
            "きゅ" to "kyu",
            "きょ" to "kyo",
            "しゃ" to "sha",
            "しゅ" to "shu",
            "しょ" to "sho",
            "ちゃ" to "cha",
            "ちゅ" to "chu",
            "ちょ" to "cho",
            "にゃ" to "nya",
            "にゅ" to "nyu",
            "にょ" to "nyo",
            "ひゃ" to "hya",
            "ひゅ" to "hyu",
            "ひょ" to "hyo",
            "みゃ" to "mya",
            "みゅ" to "myu",
            "みょ" to "myo",
            "りゃ" to "rya",
            "りゅ" to "ryu",
            "りょ" to "ryo",
        )

    private val cyrillic =
        mapOf(
            'А' to "A",
            'а' to "a",
            'Б' to "B",
            'б' to "b",
            'В' to "V",
            'в' to "v",
            'Г' to "G",
            'г' to "g",
            'Д' to "D",
            'д' to "d",
            'Е' to "E",
            'е' to "e",
            'Ё' to "Yo",
            'ё' to "yo",
            'Ж' to "Zh",
            'ж' to "zh",
            'З' to "Z",
            'з' to "z",
            'И' to "I",
            'и' to "i",
            'Й' to "Y",
            'й' to "y",
            'К' to "K",
            'к' to "k",
            'Л' to "L",
            'л' to "l",
            'М' to "M",
            'м' to "m",
            'Н' to "N",
            'н' to "n",
            'О' to "O",
            'о' to "o",
            'П' to "P",
            'п' to "p",
            'Р' to "R",
            'р' to "r",
            'С' to "S",
            'с' to "s",
            'Т' to "T",
            'т' to "t",
            'У' to "U",
            'у' to "u",
            'Ф' to "F",
            'ф' to "f",
            'Х' to "Kh",
            'х' to "kh",
            'Ц' to "Ts",
            'ц' to "ts",
            'Ч' to "Ch",
            'ч' to "ch",
            'Ш' to "Sh",
            'ш' to "sh",
            'Щ' to "Shch",
            'щ' to "shch",
            'Ы' to "Y",
            'ы' to "y",
            'Э' to "E",
            'э' to "e",
            'Ю' to "Yu",
            'ю' to "yu",
            'Я' to "Ya",
            'я' to "ya",
            'Є' to "Ye",
            'є' to "ye",
            'І' to "I",
            'і' to "i",
            'Ї' to "Yi",
            'ї' to "yi",
            'Ґ' to "G",
            'ґ' to "g",
            'Љ' to "Lj",
            'љ' to "lj",
            'Њ' to "Nj",
            'њ' to "nj",
            'Ћ' to "C",
            'ћ' to "c",
            'Џ' to "Dz",
            'џ' to "dz",
            'Ђ' to "Dj",
            'ђ' to "dj",
        )

    private val devanagari =
        mapOf(
            'अ' to "a",
            'आ' to "aa",
            'इ' to "i",
            'ई' to "ii",
            'उ' to "u",
            'ऊ' to "uu",
            'ए' to "e",
            'ऐ' to "ai",
            'ओ' to "o",
            'औ' to "au",
            'क' to "ka",
            'ख' to "kha",
            'ग' to "ga",
            'घ' to "gha",
            'च' to "cha",
            'छ' to "chha",
            'ज' to "ja",
            'झ' to "jha",
            'ट' to "ta",
            'ठ' to "tha",
            'ड' to "da",
            'ढ' to "dha",
            'त' to "ta",
            'थ' to "tha",
            'द' to "da",
            'ध' to "dha",
            'न' to "na",
            'प' to "pa",
            'फ' to "pha",
            'ब' to "ba",
            'भ' to "bha",
            'म' to "ma",
            'य' to "ya",
            'र' to "ra",
            'ल' to "la",
            'व' to "va",
            'श' to "sha",
            'ष' to "sha",
            'स' to "sa",
            'ह' to "ha",
            'ा' to "a",
            'ि' to "i",
            'ी' to "ii",
            'ु' to "u",
            'ू' to "uu",
            'े' to "e",
            'ै' to "ai",
            'ो' to "o",
            'ौ' to "au",
            'ं' to "n",
            'ः' to "h",
            'ँ' to "n",
            '्' to "",
        )

    private val gurmukhi =
        mapOf(
            'ਅ' to "a",
            'ਆ' to "aa",
            'ਇ' to "i",
            'ਈ' to "ii",
            'ਉ' to "u",
            'ਊ' to "uu",
            'ਏ' to "e",
            'ਐ' to "ai",
            'ਓ' to "o",
            'ਔ' to "au",
            'ਕ' to "ka",
            'ਖ' to "kha",
            'ਗ' to "ga",
            'ਘ' to "gha",
            'ਚ' to "cha",
            'ਛ' to "chha",
            'ਜ' to "ja",
            'ਝ' to "jha",
            'ਟ' to "ta",
            'ਠ' to "tha",
            'ਡ' to "da",
            'ਢ' to "dha",
            'ਤ' to "ta",
            'ਥ' to "tha",
            'ਦ' to "da",
            'ਧ' to "dha",
            'ਨ' to "na",
            'ਪ' to "pa",
            'ਫ' to "pha",
            'ਬ' to "ba",
            'ਭ' to "bha",
            'ਮ' to "ma",
            'ਯ' to "ya",
            'ਰ' to "ra",
            'ਲ' to "la",
            'ਵ' to "va",
            'ਸ' to "sa",
            'ਹ' to "ha",
            'ਾ' to "a",
            'ਿ' to "i",
            'ੀ' to "ii",
            'ੁ' to "u",
            'ੂ' to "uu",
            'ੇ' to "e",
            'ੈ' to "ai",
            'ੋ' to "o",
            'ੌ' to "au",
            'ੰ' to "n",
            'ਂ' to "n",
            '੍' to "",
        )

    suspend fun romanize(
        fullText: String,
        line: String,
        enabledLanguages: Set<String>,
        cyrillicByLine: Boolean,
    ): String? =
        withContext(Dispatchers.Default) {
            val detectionText = if (cyrillicByLine) line else fullText
            when {
                "Japanese" in enabledLanguages && line.any { it in '\u3040'..'\u30ff' } -> {
                    romanizeKana(line)
                }

                "Chinese" in enabledLanguages && line.any { it in '\u3400'..'\u9fff' } -> {
                    romanizeMandarin(line)
                }

                "Korean" in enabledLanguages && line.any { it in '\uac00'..'\ud7a3' } -> {
                    romanizeHangul(line)
                }

                "Hindi" in enabledLanguages && line.any { it in '\u0900'..'\u097f' } -> {
                    transliterate(line, devanagari)
                }

                "Punjabi" in enabledLanguages && line.any { it in '\u0a00'..'\u0a7f' } -> {
                    transliterate(line, gurmukhi)
                }

                enabledLanguages.any { it in cyrillicLanguages } && detectionText.any { it in '\u0400'..'\u04ff' } -> {
                    transliterate(
                        line,
                        cyrillic,
                    )
                }

                else -> {
                    null
                }
            }?.takeIf { it.isNotBlank() && it != line }
        }

    suspend fun romanizeWords(
        fullText: String,
        line: String,
        words: List<WordTimestamp>,
        enabledLanguages: Set<String>,
        cyrillicByLine: Boolean,
    ): Pair<String, List<WordTimestamp>>? =
        withContext(Dispatchers.Default) {
            if (words.isEmpty()) return@withContext null
            val detectionText = if (cyrillicByLine) line else fullText
            val lineRoman = romanize(fullText, line, enabledLanguages, cyrillicByLine) ?: return@withContext null

            val isJapanese = "Japanese" in enabledLanguages && line.any { it in '\u3040'..'\u30ff' }
            val isChinese = !isJapanese && "Chinese" in enabledLanguages && line.any { it in '\u3400'..'\u9fff' }
            val isKorean = "Korean" in enabledLanguages && line.any { it in '\uac00'..'\ud7a3' }
            val isHindi = "Hindi" in enabledLanguages && line.any { it in '\u0900'..'\u097f' }
            val isPunjabi = "Punjabi" in enabledLanguages && line.any { it in '\u0a00'..'\u0a7f' }
            val isCyrillic = enabledLanguages.any { it in cyrillicLanguages } && detectionText.any { it in '\u0400'..'\u04ff' }

            val romanWords =
                words.map { word ->
                    val romanText =
                        when {
                            isJapanese -> romanizeKana(word.text)
                            isChinese -> romanizeMandarin(word.text)
                            isKorean -> romanizeHangul(word.text)
                            isHindi -> transliterate(word.text, devanagari)
                            isPunjabi -> transliterate(word.text, gurmukhi)
                            isCyrillic -> transliterate(word.text, cyrillic)
                            else -> word.text
                        }.ifBlank { word.text }

                    word.copy(text = romanText)
                }

            val mainRomanWords = romanWords.filter { !it.isBackground }
            val wordJoinedText = mainRomanWords.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }.trim()
            val finalRomanText = if (wordJoinedText.isNotBlank()) wordJoinedText else lineRoman

            Pair(finalRomanText, romanWords)
        }

    private val cyrillicLanguages = setOf("Russian", "Ukrainian", "Serbian", "Bulgarian", "Belarusian", "Kyrgyz", "Macedonian")

    private fun transliterate(
        text: String,
        map: Map<Char, String>,
    ): String =
        buildString(text.length) {
            for (char in text) append(map[char] ?: char)
        }.replace(Regex("\\s+([,.!?;:])"), "$1")

    private fun romanizeKana(text: String): String {
        val normalized =
            text
                .map { char ->
                    if (char in 'ァ'..'ン') (char.code - 0x60).toChar() else char
                }.joinToString("")
        return buildString(normalized.length * 2) {
            var index = 0
            while (index < normalized.length) {
                if (normalized[index] == 'っ') {
                    val next =
                        normalized
                            .getOrNull(index + 1)
                            ?.toString()
                            ?.let { kana[it] }
                            ?.firstOrNull()
                    if (next != null) append(next)
                    index++
                    continue
                }
                val two = normalized.substring(index, (index + 2).coerceAtMost(normalized.length))
                val mappedTwo = kana[two]
                if (mappedTwo != null) {
                    append(mappedTwo)
                    index += 2
                } else {
                    append(kana[normalized[index].toString()] ?: normalized[index])
                    index++
                }
            }
        }
    }

    private fun romanizeHangul(text: String): String {
        val initial = arrayOf("g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h")
        val medial =
            arrayOf(
                "a",
                "ae",
                "ya",
                "yae",
                "eo",
                "e",
                "yeo",
                "ye",
                "o",
                "wa",
                "wae",
                "oe",
                "yo",
                "u",
                "wo",
                "we",
                "wi",
                "yu",
                "eu",
                "ui",
                "i",
            )
        val final =
            arrayOf(
                "",
                "k",
                "k",
                "ks",
                "n",
                "nj",
                "nh",
                "t",
                "l",
                "lk",
                "lm",
                "lb",
                "ls",
                "lt",
                "lp",
                "lh",
                "m",
                "p",
                "ps",
                "t",
                "t",
                "ng",
                "t",
                "t",
                "k",
                "t",
                "p",
                "h",
            )
        return buildString(text.length * 2) {
            for (char in text) {
                if (char in '\uac00'..'\ud7a3') {
                    val code = char.code - 0xac00
                    append(initial[code / (21 * 28)])
                    append(medial[(code % (21 * 28)) / 28])
                    append(final[code % 28])
                } else {
                    append(char)
                }
            }
        }
    }
}
