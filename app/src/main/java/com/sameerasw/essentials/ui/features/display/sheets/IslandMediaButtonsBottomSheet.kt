package com.sameerasw.essentials.ui.features.display.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.plugins.media.MediaButtonKind
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslandMediaButtonsBottomSheet(onDismissRequest: () -> Unit) {
    EssentialsBottomSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_media_buttons_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IslandPrefToggle(
                    settingKey = SettingsRepository.KEY_ISLAND_MEDIA_SHOW_PREVIOUS,
                    iconRes = R.drawable.rounded_skip_previous_24,
                    title = stringResource(R.string.island_media_show_previous_title),
                )
                IslandPrefToggle(
                    settingKey = SettingsRepository.KEY_ISLAND_MEDIA_SHOW_LIKE,
                    iconRes = R.drawable.rounded_favorite_24,
                    title = stringResource(R.string.island_media_show_like_title),
                    defaultValue = true,
                )
                MediaButtonKind.entries.forEach { kind ->
                    IslandPrefToggle(
                        settingKey = kind.key,
                        iconRes = kind.iconRes,
                        title = stringResource(kind.titleRes),
                    )
                }
            }
        }
    }
}
