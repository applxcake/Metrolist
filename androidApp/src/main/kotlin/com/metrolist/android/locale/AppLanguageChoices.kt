package com.metrolist.android.locale

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.metrolist.android.BuildConfig
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_language_system
import com.metrolist.shared.generated.resources.language_hinglish
import com.metrolist.shared.settings.HINGLISH_LANGUAGE_TAG
import com.metrolist.shared.ui.settings.SettingsChoice
import org.jetbrains.compose.resources.stringResource
import java.util.Locale

@Composable
fun rememberAppLanguageChoices(): List<SettingsChoice> {
    val systemDefaultLabel = stringResource(Res.string.app_language_system)
    val hinglishLabel = stringResource(Res.string.language_hinglish)
    return remember(systemDefaultLabel, hinglishLabel) {
        listOf(SettingsChoice(AppLocale.SYSTEM, systemDefaultLabel)) +
            BuildConfig.BUNDLED_LANGUAGE_TAGS
                .split(',')
                .filter(String::isNotBlank)
                .map { tag ->
                    val locale = Locale.forLanguageTag(tag)
                    SettingsChoice(tag, if (tag == HINGLISH_LANGUAGE_TAG) hinglishLabel else locale.getDisplayName(locale).ifBlank { tag })
                }.sortedBy(SettingsChoice::label)
    }
}
