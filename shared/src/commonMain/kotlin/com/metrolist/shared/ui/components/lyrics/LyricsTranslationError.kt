package com.metrolist.shared.ui.components.lyrics

import androidx.compose.runtime.Composable
import com.metrolist.shared.api.lyrics.LyricsTranslationFailure
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.lyrics_translation_empty_response
import com.metrolist.shared.generated.resources.lyrics_translation_incomplete_response
import com.metrolist.shared.generated.resources.lyrics_translation_invalid_response
import com.metrolist.shared.generated.resources.lyrics_translation_timeout
import com.metrolist.shared.generated.resources.lyrics_translation_unavailable
import org.jetbrains.compose.resources.stringResource

@Composable
fun lyricsTranslationErrorText(failure: LyricsTranslationFailure?): String? =
    failure?.let {
        stringResource(
            when (it) {
                LyricsTranslationFailure.EMPTY_RESPONSE -> Res.string.lyrics_translation_empty_response
                LyricsTranslationFailure.INVALID_RESPONSE -> Res.string.lyrics_translation_invalid_response
                LyricsTranslationFailure.INCOMPLETE_RESPONSE -> Res.string.lyrics_translation_incomplete_response
                LyricsTranslationFailure.TIMEOUT -> Res.string.lyrics_translation_timeout
                LyricsTranslationFailure.REQUEST_FAILED -> Res.string.lyrics_translation_unavailable
            },
        )
    }
