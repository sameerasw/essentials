package com.sameerasw.essentials.ui.features.liveupdates

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveUpdatesMediaOptionsBottomSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    var chip by remember { mutableStateOf(settings.getLiveUpdatesMediaChip()) }
    var showPaused by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_MEDIA_SHOW_PAUSED, false)) }
    var like by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_LIVE_UPDATES_MEDIA_LIKE, false)) }
    val chipLabels = mapOf(
        SettingsRepository.LIVE_UPDATES_MEDIA_CHIP_SONG to stringResource(R.string.live_updates_media_chip_song),
        SettingsRepository.LIVE_UPDATES_MEDIA_CHIP_ARTIST to stringResource(R.string.live_updates_media_chip_artist),
        SettingsRepository.LIVE_UPDATES_MEDIA_CHIP_NONE to stringResource(R.string.label_none),
    )

    EssentialsBottomSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.duo_show_media_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                        .padding(top = 12.dp),
                ) {
                    TranslatableText(
                        stringResId = R.string.live_updates_media_chip_title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SegmentedPicker(
                        items = chipLabels.keys.toList(),
                        selectedItem = chip,
                        onItemSelected = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            chip = it
                            settings.setLiveUpdatesMediaChip(it)
                        },
                        labelProvider = { chipLabels[it].orEmpty() },
                        title = R.string.live_updates_media_chip_title,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                IconToggleItem(
                    iconRes = R.drawable.rounded_pause_24,
                    title = stringResource(R.string.live_updates_media_show_paused_title),
                    isChecked = showPaused,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        showPaused = it
                        settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_MEDIA_SHOW_PAUSED, it)
                    },
                )

                IconToggleItem(
                    iconRes = R.drawable.rounded_favorite_24,
                    title = stringResource(R.string.live_updates_media_like_title),
                    isChecked = like,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        like = it
                        settings.putBoolean(SettingsRepository.KEY_LIVE_UPDATES_MEDIA_LIKE, it)
                    },
                )
            }
        }
    }
}
