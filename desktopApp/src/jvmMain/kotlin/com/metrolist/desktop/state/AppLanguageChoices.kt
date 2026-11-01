package com.metrolist.desktop.state

import androidx.compose.runtime.Composable
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_language_system
import com.metrolist.shared.generated.resources.language_hinglish
import com.metrolist.shared.settings.HINGLISH_LANGUAGE_TAG
import com.metrolist.shared.ui.settings.SettingsChoice
import org.jetbrains.compose.resources.stringResource

@Composable
fun appLanguageChoices(): List<SettingsChoice> =
    DesktopLocaleManager.languages().map { language ->
        SettingsChoice(
            language.tag,
            when {
                language.isSystem -> stringResource(Res.string.app_language_system)
                language.tag == HINGLISH_LANGUAGE_TAG -> stringResource(Res.string.language_hinglish)
                else -> requireNotNull(language.displayName)
            },
        )
    }
