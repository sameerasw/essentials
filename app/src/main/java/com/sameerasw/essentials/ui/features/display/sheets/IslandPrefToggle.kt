package com.sameerasw.essentials.ui.features.display.sheets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import com.sameerasw.essentials.utils.HapticUtil

@Composable
fun IslandPrefToggle(
    settingKey: String,
    iconRes: Int,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    defaultValue: Boolean = false,
    enabled: Boolean = true,
    forceChecked: Boolean = false,
    onInfoClick: (() -> Unit)? = null,
    onChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var checked by remember { mutableStateOf(settings.getBoolean(settingKey, defaultValue)) }
    IconToggleItem(
        iconRes = iconRes,
        title = title,
        description = description,
        isChecked = forceChecked || checked,
        enabled = enabled,
        onInfoClick = onInfoClick,
        onCheckedChange = {
            HapticUtil.performVirtualKeyHaptic(view)
            checked = it
            settings.putBoolean(settingKey, it)
            onChanged(it)
        },
        modifier = modifier.whatsNewSetting(settingKey),
    )
}

@Composable
fun rememberIslandShowsWhileLocked(): Boolean {
    val context = LocalContext.current
    return remember { SettingsRepository(context).getIslandShowWhen() != SettingsRepository.ISLAND_SHOW_WHEN_UNLOCKED }
}
