package com.metrolist.shared.utils

private val playbackCountLabel = Regex("[\\s\u00a0\u202f]+(?:views?|plays?)\\s*$", RegexOption.IGNORE_CASE)

/** Remove API metric labels without changing localized numbers or compact units. */
fun String.withoutPlaybackCountLabel(): String = replace(playbackCountLabel, "").trim()
