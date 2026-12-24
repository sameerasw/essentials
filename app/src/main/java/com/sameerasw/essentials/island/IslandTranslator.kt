package com.sameerasw.essentials.island

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.sameerasw.essentials.translation.TranslationManager
import com.sameerasw.essentials.translation.ui.TranslationBottomSheet
import com.sameerasw.essentials.translation.ui.TranslationMenuItems
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import com.sameerasw.island.Translator

// The in-app translation tool, for the pages that come from island-core
object IslandTranslator : Translator {
    override val isActive: Boolean get() = TranslationManager.isTranslationModeEnabled.value

    @Composable
    override fun translated(source: Any, text: String, formatArgs: List<Any>): String {
        if (TranslationManager.liveOverrides.isEmpty()) return text
        val resources = LocalContext.current.resources
        val locale = resources.configuration.locales[0]
        val key = when (source) {
            is Int -> runCatching { resources.getResourceEntryName(source) }.getOrNull()
            else -> TranslationManager.session.edits.firstOrNull { it.locale == locale.language && it.originalValue.trim() == text.trim() }?.key
        } ?: return text
        val override = TranslationManager.liveOverrides[Pair(key, locale.language)] ?: return text
        if (formatArgs.isEmpty()) return override
        return runCatching { String.format(locale, override, *formatArgs.toTypedArray()) }.getOrDefault(text)
    }

    @Composable
    override fun MenuItems(texts: List<Any>, onSelect: (String) -> Unit) =
        TranslationMenuItems(title = texts.firstOrNull(), description = texts.getOrNull(1), options = texts.drop(2), onSelectKey = onSelect)

    @Composable
    override fun Sheet(key: String, onDismiss: () -> Unit) {
        EssentialsTheme { TranslationBottomSheet(stringKey = key, onDismissRequest = onDismiss) }
    }
}
