package com.metrolist.shared.settings

const val HINGLISH_LANGUAGE_TAG = "hi-Latn"

// The old Hinglish tag is not a CLDR locale; use Hindi plural rules with Latin-script resources.
fun canonicalAppLanguageTag(tag: String): String = if (tag.equals("hin", ignoreCase = true)) HINGLISH_LANGUAGE_TAG else tag
