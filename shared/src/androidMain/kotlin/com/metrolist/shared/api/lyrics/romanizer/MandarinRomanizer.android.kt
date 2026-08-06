package com.metrolist.shared.api.lyrics.romanizer

import com.github.houbb.pinyin.util.PinyinHelper

internal actual fun romanizeMandarin(text: String): String =
    PinyinHelper
        .toPinyin(text)
        .replace(Regex(" {2,}"), " ")
        .replace(Regex("\\s+([，。！？,.!?;:])"), "$1")
        .replace(Regex("([，。！？,.!?;:])\\s+"), "$1")
