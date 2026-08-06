package com.metrolist.shared.api.lyrics

private val initialConsonant = mapOf(
    '\u0e01' to "k",
    '\u0e02' to "kh",
    '\u0e03' to "kh",
    '\u0e04' to "kh",
    '\u0e05' to "kh",
    '\u0e06' to "kh",
    '\u0e07' to "ng",

    '\u0e08' to "ch",
    '\u0e09' to "ch",
    '\u0e0a' to "ch",
    '\u0e0b' to "s",
    '\u0e0c' to "ch",
    '\u0e0d' to "y",

    '\u0e0e' to "d",
    '\u0e0f' to "t",
    '\u0e10' to "th",
    '\u0e11' to "th",
    '\u0e12' to "th",
    '\u0e13' to "n",
    '\u0e14' to "d",
    '\u0e15' to "t",
    '\u0e16' to "th",
    '\u0e17' to "th",
    '\u0e18' to "th",
    '\u0e19' to "n",

    '\u0e1a' to "b",
    '\u0e1b' to "p",
    '\u0e1c' to "ph",
    '\u0e1d' to "f",
    '\u0e1e' to "ph",
    '\u0e1f' to "f",
    '\u0e20' to "ph",
    '\u0e21' to "m",

    '\u0e22' to "y",
    '\u0e23' to "r",
    '\u0e24' to "rue",
    '\u0e25' to "l",
    '\u0e26' to "lue",
    '\u0e27' to "w",

    '\u0e28' to "s",
    '\u0e29' to "s",
    '\u0e2a' to "s",
    '\u0e2b' to "h",
    '\u0e2c' to "l",
    '\u0e2d' to "",
    '\u0e2e' to "h",
)

private val finalConsonant = mapOf(
    '\u0e01' to "k",
    '\u0e02' to "k",
    '\u0e03' to "k",
    '\u0e04' to "k",
    '\u0e05' to "k",
    '\u0e06' to "k",
    '\u0e07' to "ng",

    '\u0e08' to "t",
    '\u0e0a' to "t",
    '\u0e0d' to "n",
    '\u0e0e' to "t",
    '\u0e0f' to "t",
    '\u0e13' to "n",
    '\u0e14' to "t",
    '\u0e15' to "t",
    '\u0e16' to "t",
    '\u0e17' to "t",
    '\u0e18' to "t",
    '\u0e19' to "n",

    '\u0e1a' to "p",
    '\u0e1b' to "p",
    '\u0e1e' to "p",
    '\u0e1f' to "p",
    '\u0e20' to "p",
    '\u0e21' to "m",

    '\u0e22' to "i",
    '\u0e23' to "n",
    '\u0e25' to "n",
    '\u0e27' to "o",
    '\u0e2c' to "n",
)

private val vowelSign = mapOf(
    '\u0e30' to "a",   // ะ (sara a)
    '\u0e31' to "a",
    '\u0e32' to "a",
    '\u0e33' to "am",

    '\u0e34' to "i",
    '\u0e35' to "i",
    '\u0e36' to "ue",
    '\u0e37' to "ue",
    '\u0e38' to "u",
    '\u0e39' to "u",

    '\u0e40' to "e",
    '\u0e41' to "ae",
    '\u0e42' to "o",
    '\u0e43' to "ai",
    '\u0e44' to "ai",
    '\u0e47' to "ia",
    '\u0e4d' to "m",
)

private val leadingVowels = setOf('\u0e40', '\u0e41', '\u0e42', '\u0e43', '\u0e44')
private val skipChars = setOf('\u0e48', '\u0e49', '\u0e4a', '\u0e4b', '\u0e4c', '\u0e4e')

private fun StringBuilder.addSpace() {
    if (isNotEmpty() && last() != ' ') append(' ')
}

internal fun romanizeThai(text: String): String {
    val result = StringBuilder(text.length * 2)
    var i = 0

    while (i < text.length) {
        val ch = text[i]
        when {
            ch !in '\u0e00'..'\u0e7f' -> {
                result.append(ch)
                i++
            }

            ch in '\u0e50'..'\u0e59' -> {
                result.append('0' + (ch - '\u0e50'))
                i++
            }

            ch == '\u0e2f' || ch == '\u0e46' -> {
                result.append(ch)
                i++
            }

            ch in leadingVowels -> {
                result.addSpace()
                val vowelRom = vowelSign[ch] ?: ""
                i++
                if (i < text.length && text[i] in initialConsonant) {
                    val onset = initialConsonant[text[i]] ?: ""
                    i++
                    val trailing = StringBuilder()
                    while (i < text.length) {
                        val next = text[i]
                        if (next in skipChars) { i++; continue }
                        if (next == '\u0e32') { trailing.append("a"); i++; break }
                        if (next in vowelSign && next !in leadingVowels) {
                            trailing.append(vowelSign[next] ?: ""); i++; break
                        }
                        if (next in finalConsonant) {
                            if (i + 1 < text.length && text[i + 1] == '\u0e4c') {
                                i += 2
                            } else {
                                trailing.append(finalConsonant[next] ?: ""); i++
                            }
                        }
                        break
                    }
                    result.append(onset).append(vowelRom).append(trailing)
                } else {
                    result.append(vowelRom)
                }
            }

            ch in initialConsonant -> {
                result.addSpace()
                val onset = initialConsonant[ch] ?: ""
                i++
                if (i < text.length && text[i] == '\u0e4c') { i++; continue }

                val vowelPart = StringBuilder()
                val codaPart = StringBuilder()
                var hasVowel = false

                inner@ while (i < text.length) {
                    val next = text[i]
                    when {
                        next in skipChars -> i++

                        next == '\u0e30' -> {
                            vowelPart.append("a"); hasVowel = true; i++
                        }

                        next == '\u0e31' || next in '\u0e34'..'\u0e39' || next == '\u0e33' || next == '\u0e47' || next == '\u0e4d' -> {
                            vowelPart.append(vowelSign[next] ?: ""); hasVowel = true; i++
                        }

                        next == '\u0e32' -> {
                            vowelPart.append("a"); hasVowel = true; i++
                            if (i < text.length && text[i] == '\u0e27') { vowelPart.append("o"); i++ }
                        }

                        next in leadingVowels -> break@inner

                        next in finalConsonant -> {
                            val isCoda = (i + 1 >= text.length) ||
                                text[i + 1] in leadingVowels ||
                                text[i + 1] == ' ' ||
                                text[i + 1] == '\n' ||
                                text[i + 1] == '\u0e4c'
                            if (isCoda) {
                                if (i + 1 < text.length && text[i + 1] == '\u0e4c') {
                                    i += 2
                                } else {
                                    codaPart.append(finalConsonant[next] ?: ""); i++
                                }
                            }
                            break@inner
                        }

                        else -> break@inner
                    }
                }

                result.append(onset)
                if (!hasVowel) result.append("a")
                result.append(vowelPart).append(codaPart)
            }

            else -> {
                result.append(vowelSign[ch] ?: ch)
                i++
            }
        }
    }

    return result.toString().replace(Regex("\\s+"), " ").trim()
}
