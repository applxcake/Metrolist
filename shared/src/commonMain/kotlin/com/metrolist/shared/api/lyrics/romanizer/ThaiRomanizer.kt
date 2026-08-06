package com.metrolist.shared.api.lyrics.romanizer

/**
 * Thai -> Latin romanizer, loosely following RTGS (Royal Thai General System)
 * conventions.
 *
 * Thai script does not mark syllable boundaries or, very often, the vowel
 * itself (the "inherent vowel" is simply left unwritten and has to be
 * inferred). This implementation walks the string one syllable at a time:
 *
 *   1. An optional leading vowel (เ แ โ ใ ไ), which is written *before* the
 *      consonant it's pronounced after.
 *   2. An onset consonant, possibly extended into:
 *        - a ห-นำ / อ-นำ pair, where a silent ห or อ only changes the tone
 *          class of the following sonorant/ย (e.g. หมา, อยาก),
 *        - a consonant cluster with a following ร/ล/ว (e.g. ปร, คล, กว).
 *   3. A vowel, either the one implied by the leading vowel from step 1, one
 *      or more combining vowel signs attached to the onset, or - if nothing
 *      is written at all - the unwritten inherent vowel.
 *   4. An optional final (coda) consonant, disambiguated via lookahead so a
 *      consonant that actually starts the *next* syllable's onset (e.g. the
 *      ว in สวัสดี, the ค in มีความ) isn't misread as this syllable's coda.
 *
 * Known limitation: a small number of Thai words (mostly Sanskrit/Pali loans
 * such as เศรษฐกิจ, or native irregulars such as จริง) have silent letters
 * that cannot be derived from spelling rules alone and would require a
 * pronunciation dictionary to get exactly right. Those are romanized on a
 * best-effort basis and may not be perfectly accurate.
 */

private val initialConsonant =
    mapOf(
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

private val finalConsonant =
    mapOf(
        '\u0e01' to "k",
        '\u0e02' to "k",
        '\u0e03' to "k",
        '\u0e04' to "k",
        '\u0e05' to "k",
        '\u0e06' to "k",
        '\u0e07' to "ng",
        '\u0e08' to "t",
        '\u0e09' to "t",
        '\u0e0a' to "t",
        '\u0e0b' to "t",
        '\u0e0c' to "t",
        '\u0e0d' to "n",
        '\u0e0e' to "t",
        '\u0e0f' to "t",
        '\u0e10' to "t",
        '\u0e11' to "t",
        '\u0e12' to "t",
        '\u0e13' to "n",
        '\u0e14' to "t",
        '\u0e15' to "t",
        '\u0e16' to "t",
        '\u0e17' to "t",
        '\u0e18' to "t",
        '\u0e19' to "n",
        '\u0e1a' to "p",
        '\u0e1b' to "p",
        '\u0e1c' to "p",
        '\u0e1d' to "p",
        '\u0e1e' to "p",
        '\u0e1f' to "p",
        '\u0e20' to "p",
        '\u0e21' to "m",
        '\u0e22' to "i",
        '\u0e23' to "n",
        '\u0e25' to "n",
        '\u0e27' to "o",
        '\u0e2c' to "n",
        '\u0e28' to "t",
        '\u0e29' to "t",
        '\u0e2a' to "t", // ศ ษ ส as finals -> "t"
        // ห and อ have no sound as finals / are not used as finals in practice; omitted.
    )

private const val SARA_A = '\u0e30' // ะ
private const val MAI_HAN_AKAT = '\u0e31' // ั
private const val SARA_AA = '\u0e32' // า
private const val SARA_AM = '\u0e33' // ำ
private const val SARA_I = '\u0e34' // ิ
private const val SARA_II = '\u0e35' // ี
private const val SARA_UE = '\u0e36' // ึ
private const val SARA_UEE = '\u0e37' // ื
private const val SARA_U = '\u0e38' // ุ
private const val SARA_UU = '\u0e39' // ู
private const val SARA_E = '\u0e40' // เ
private const val SARA_AE = '\u0e41' // แ
private const val SARA_O = '\u0e42' // โ
private const val SARA_AI_MAIMUAN = '\u0e43' // ใ
private const val SARA_AI_MAIMALAI = '\u0e44' // ไ
private const val MAITAIKHU = '\u0e47' // ็ (shortens vowel, no sound of its own)
private const val O_ANG = '\u0e2d' // อ - consonant / vowel carrier
private const val WO_WAEN = '\u0e27' // ว
private const val YO_YAK = '\u0e22' // ย
private const val NIKHAHIT = '\u0e4d' // ํ (rare, combines with sara aa forms)
private const val HO_NAM = '\u0e2b' // ห used as a silent tone-modifying leader
private const val THANTHAKHAT = '\u0e4c' // ์  silences the preceding consonant

private val leadingVowels = setOf(SARA_E, SARA_AE, SARA_O, SARA_AI_MAIMUAN, SARA_AI_MAIMALAI)
private val toneMarks = setOf('\u0e48', '\u0e49', '\u0e4a', '\u0e4b') // ่ ้ ๊ ๋
private val otherSkip = setOf('\u0e4e', '\u0e4f')
private val skipChars = toneMarks + otherSkip

// Above/below vowel signs that attach directly on the onset consonant.
private val topBottomVowels = setOf(SARA_I, SARA_II, SARA_UE, SARA_UEE, SARA_U, SARA_UU, MAI_HAN_AKAT, NIKHAHIT)

// ร ล ว as the second member of a consonant cluster (ตัวควบกล้ำ).
private val clusterSecond = mapOf('\u0e23' to "r", '\u0e25' to "l", '\u0e27' to "w")

// Consonants that can legitimately lead a ร/ล/ว cluster: kr, kl, kw, khr, khl, khw,
// pr, pl, tr, phr, phl, br, fr, fl, dr.
private val clusterLeaders = setOf('\u0e01', '\u0e02', '\u0e04', '\u0e15', '\u0e1a', '\u0e1b', '\u0e1c', '\u0e1e', '\u0e1f', '\u0e14')

// Low-class sonorants that ห can silently lead (ห นำ), raising their tone class
// without being pronounced itself, e.g. หมา, ไหม, หนึ่ง.
private val lowSonorantsAfterHo = setOf('\u0e07', '\u0e0d', '\u0e19', '\u0e21', '\u0e22', '\u0e23', '\u0e25', '\u0e27')

private fun Char.isThai() = this in '\u0e00'..'\u0e7f'

private fun StringBuilder.addSpace() {
    if (isNotEmpty() && last() != ' ') append(' ')
}

internal fun romanizeThai(text: String): String {
    val n = text.length
    val out = StringBuilder(n * 2)
    var i = 0

    fun leadingVowelFallback(ch: Char): String =
        when (ch) {
            SARA_E -> "e"
            SARA_AE -> "ae"
            SARA_O -> "o"
            SARA_AI_MAIMUAN, SARA_AI_MAIMALAI -> "ai"
            else -> ""
        }

    while (i < n) {
        val ch = text[i]

        if (!ch.isThai()) {
            out.append(ch)
            i++
            continue
        }

        if (ch in '\u0e50'..'\u0e59') {
            out.append('0' + (ch - '\u0e50'))
            i++
            continue
        }

        if (ch == '\u0e2f' || ch == '\u0e46') { // ฯ ๆ pass through as-is
            out.addSpace()
            out.append(ch)
            i++
            continue
        }

        if (ch !in initialConsonant && ch !in leadingVowels) {
            i++
            continue
        }

        out.addSpace()

        val hasLeadingVowel = ch in leadingVowels
        val leadingCh = if (hasLeadingVowel) ch else null
        if (hasLeadingVowel) i++

        if (i >= n || text[i] !in initialConsonant) {
            if (leadingCh != null) out.append(leadingVowelFallback(leadingCh))
            continue
        }

        var onsetCh = text[i]
        var onset = initialConsonant.getValue(onsetCh)
        i++

        // ห นำ: ห silently leads a low-class sonorant, which becomes the true onset.
        // อ นำ: อ silently leads ย in a small closed set of common words (อยาก, อยู่, ...).
        if (onsetCh == HO_NAM && i < n && text[i] in lowSonorantsAfterHo) {
            onsetCh = text[i]
            onset = initialConsonant.getValue(onsetCh)
            i++
        } else if (!hasLeadingVowel && onsetCh == O_ANG && i < n && text[i] == YO_YAK) {
            onsetCh = text[i]
            onset = initialConsonant.getValue(onsetCh)
            i++
        }

        if (i < n && text[i] == THANTHAKHAT) {
            i++
            continue
        }

        // Consonant cluster: onset + ร/ล/ว, only for recognized cluster leaders and
        // only when what follows is consistent with a cluster (a vowel, a coda
        // consonant, a tone mark, or syllable end) rather than ร/ล/ว itself being
        // the vowel-bearing onset of the *next* syllable.
        if (onsetCh in clusterLeaders && i < n && text[i] in clusterSecond) {
            val next2 = if (i + 1 < n) text[i + 1] else null
            val looksLikeCluster =
                next2 == null ||
                    next2 in topBottomVowels || next2 == SARA_A || next2 == SARA_AA ||
                    next2 == SARA_AM || next2 in skipChars || next2 == THANTHAKHAT ||
                    next2 in finalConsonant || next2 in leadingVowels
            if (looksLikeCluster) {
                onset += clusterSecond.getValue(text[i])
                i++
                if (i < n && text[i] == THANTHAKHAT) {
                    i++
                    continue
                }
            }
        }

        var vowel = StringBuilder()
        var coda = ""
        var hasVowel = false

        if (hasLeadingVowel) {
            // เ/แ/โ/ใ/ไ + onset [+ possible second vowel part].
            when {
                i < n && text[i] == SARA_AA -> {
                    // เ...า -> "ao" (e.g. เกา, เรา, เขา, เหา); other leading vowels
                    // followed by า don't occur, so this is effectively เ-า only.
                    if (leadingCh == SARA_E) {
                        vowel.append("ao")
                        i++
                        hasVowel = true
                    } else {
                        vowel.append(leadingVowelFallback(leadingCh!!))
                        hasVowel = true
                    }
                }

                i < n && text[i] == SARA_A -> {
                    vowel.append(leadingVowelFallback(leadingCh!!))
                    i++
                    hasVowel = true
                }

                i < n && text[i] == SARA_UEE -> {
                    // เ-ือ : "uea" (e.g. เพื่อน, เรือ). A tone mark may sit between the
                    // ื and the อ (เพื่อน = ื + ่ + อ), so skip over it before checking.
                    vowel.append("uea")
                    i++
                    hasVowel = true
                    var j = i
                    while (j < n && text[j] in skipChars) j++
                    if (j < n && text[j] == O_ANG) i = j + 1
                }

                i < n && text[i] == SARA_II && i + 1 < n && text[i + 1] == YO_YAK -> {
                    // เ-ีย : "ia" (e.g. เสีย, เดียว)
                    vowel.append("ia")
                    i += 2
                    hasVowel = true
                }

                i < n && text[i] == O_ANG -> {
                    // เ-อ : "oe"
                    vowel.append("oe")
                    i++
                    hasVowel = true
                    if (i < n && text[i] == SARA_A) i++
                    if (i < n && text[i] == YO_YAK && (i + 1 >= n || text[i + 1] !in initialConsonant)) {
                        vowel = StringBuilder("oei")
                        i++
                    }
                }

                i < n && text[i] == SARA_I -> {
                    // เ-ิ : short "oe" as in เกิด, เดิน (no visible อ, same sound).
                    vowel.append("oe")
                    i++
                    hasVowel = true
                }

                else -> {
                    vowel.append(leadingVowelFallback(leadingCh!!))
                    hasVowel = true
                }
            }

            // ไ/ใ-vowel syllables are never phonetically closed by a written final in
            // standard Thai; a small set of words (e.g. ไทย) spell a trailing ย that
            // is not pronounced. Skip a lone silent ย right after such a vowel.
            if (leadingCh != SARA_AI_MAIMUAN && leadingCh != SARA_AI_MAIMALAI &&
                i < n && text[i] == YO_YAK
            ) {
                val peek = i + 1
                if (peek >= n || !text[peek].isThai() || text[peek] in skipChars) i++
            }

            // Leading-vowel syllables can still take a written coda consonant
            // (e.g. เกาะ has none, but เดิน, แมว = ม+ว, เพลง etc. do).
            if (leadingCh != SARA_AI_MAIMUAN && leadingCh != SARA_AI_MAIMALAI &&
                i < n && text[i] in finalConsonant
            ) {
                val nxt = text[i]
                val after = i + 1
                if (after < n && text[after] == THANTHAKHAT) {
                    i += 2
                } else {
                    coda = finalConsonant.getValue(nxt)
                    i++
                    while (i < n && text[i] in skipChars) i++
                    if (i < n && text[i] == THANTHAKHAT) i++
                }
            }
        } else {
            loop@ while (i < n) {
                val nxt = text[i]
                when {
                    nxt in skipChars -> {
                        i++
                    }

                    nxt == SARA_A -> {
                        vowel.append("a")
                        hasVowel = true
                        i++
                        break@loop
                    }

                    nxt == MAI_HAN_AKAT -> {
                        // ั followed by ว forms the -ua diphthong (หัว); plain ั is "a".
                        if (i + 1 < n && text[i + 1] == WO_WAEN &&
                            (i + 2 >= n || text[i + 2] !in initialConsonant || text[i + 2] in finalConsonant)
                        ) {
                            vowel.append("ua")
                            hasVowel = true
                            i += 2
                        } else {
                            vowel.append("a")
                            hasVowel = true
                            i++
                        }
                    }

                    nxt == SARA_I || nxt == SARA_II || nxt == SARA_UE || nxt == SARA_UEE ||
                        nxt == SARA_U || nxt == SARA_UU -> {
                        vowel.append(
                            when (nxt) {
                                SARA_I, SARA_II -> "i"
                                SARA_UE, SARA_UEE -> "ue"
                                else -> "u"
                            },
                        )
                        hasVowel = true
                        i++
                    }

                    nxt == NIKHAHIT -> {
                        i++
                    }

                    nxt == SARA_AM -> {
                        vowel.append("am")
                        hasVowel = true
                        i++
                        break@loop
                    }

                    nxt == SARA_AA -> {
                        vowel.append("a")
                        hasVowel = true
                        i++
                        if (i < n && text[i] == WO_WAEN && (i + 1 >= n || text[i + 1] !in initialConsonant)) {
                            // -าว : "ao" diphthong (e.g. ขาว, ยาว)
                            vowel.append("o")
                            i++
                        }
                        break@loop
                    }

                    nxt == MAITAIKHU -> {
                        i++
                    }

                    nxt == WO_WAEN && !hasVowel -> {
                        // Bare consonant + ว + ย with no vowel signs = unmarked "uai"
                        // diphthong (e.g. สวย). A bare consonant + ว with nothing else
                        // falls through to the inherent-vowel default, since ว alone
                        // is ambiguous without a pronunciation dictionary.
                        if (i + 1 < n && text[i + 1] == YO_YAK &&
                            (i + 2 >= n || text[i + 2] !in initialConsonant || text[i + 2] in finalConsonant)
                        ) {
                            vowel.append("uai")
                            hasVowel = true
                            i += 2
                        }
                        break@loop
                    }

                    nxt in leadingVowels -> {
                        break@loop
                    }

                    nxt == O_ANG && !hasVowel -> {
                        // อ acts as the vowel nucleus ("o") when it does NOT itself
                        // start a brand-new syllable, i.e. when followed by: end of
                        // text, a coda consonant, a tone mark, or a non-Thai boundary.
                        val peek = i + 1
                        val isVowelNucleus =
                            peek >= n || text[peek] in finalConsonant ||
                                text[peek] in skipChars || text[peek] == THANTHAKHAT || !text[peek].isThai()
                        if (isVowelNucleus) {
                            vowel.append("o")
                            hasVowel = true
                            i++
                        }
                        break@loop
                    }

                    else -> {
                        break@loop
                    }
                }
            }

            // Coda consonant - but only if it doesn't itself carry a vowel sign, in
            // which case it's actually the *next* syllable's onset (e.g. the ว in
            // สวัสดี is the onset of วัส-, not a coda of ส-; the ค in มีความ is the
            // onset of khwam-, not a coda of mi-).
            if (i < n && text[i] in finalConsonant) {
                val nxt = text[i]
                val after = i + 1
                val afterCh = if (after < n) text[after] else null
                val startsNextSyllable =
                    afterCh == MAI_HAN_AKAT || afterCh in topBottomVowels ||
                        afterCh == SARA_A || afterCh == SARA_AA || afterCh == SARA_AM ||
                        (nxt in clusterLeaders && afterCh in clusterSecond)
                when {
                    startsNextSyllable -> {
                        Unit
                    }

                    after < n && afterCh == THANTHAKHAT -> {
                        i += 2
                    }

                    else -> {
                        coda = finalConsonant.getValue(nxt)
                        i++
                        while (i < n && text[i] in skipChars) i++
                        if (i < n && text[i] == THANTHAKHAT) i++
                    }
                }
            }

            if (!hasVowel) {
                // Inherent, unwritten vowel. Whether this is realized as short "a" or
                // short "o" is technically lexical (RTGS: "implied vowels ... are
                // transcribed as pronounced"), but a closed syllable with no written
                // vowel is short "o" in the overwhelming majority of common Thai
                // words (khon, phom, rot, ...), so that's used as the default; an
                // open syllable defaults to short "a".
                vowel.append(if (coda.isNotEmpty()) "o" else "a")
            }
        }

        out.append(onset).append(vowel).append(coda)
    }

    return out.toString().replace(Regex("\\s+"), " ").trim()
}
