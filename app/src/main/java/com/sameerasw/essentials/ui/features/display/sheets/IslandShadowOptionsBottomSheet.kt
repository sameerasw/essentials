package com.sameerasw.essentials.ui.features.display.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslandShadowOptionsBottomSheet(
    viewModel: MainViewModel,
    onDismissRequest: () -> Unit,
) {
    val view = LocalView.current

    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_shadow_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                ConfigSliderItem(
                    title = stringResource(R.string.island_shadow_blur_title),
                    value = viewModel.islandShadowBlur.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandShadowBlur(it)
                    },
                    valueRange = 0f..48f,
                    increment = 1f,
                    iconRes = R.drawable.rounded_blur_on_24,
                    valueFormatter = { "${it.toInt()} dp" },
                    modifier = Modifier.highlight("island_shadow_options_island_shadow_blur_title"),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.island_shadow_spread_title),
                    value = viewModel.islandShadowSpread.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandShadowSpread(it)
                    },
                    valueRange = 0f..24f,
                    increment = 1f,
                    iconRes = R.drawable.rounded_magnify_fullscreen_24,
                    valueFormatter = { "${it.toInt()} dp" },
                    modifier = Modifier.highlight("island_shadow_options_island_shadow_spread_title"),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.island_shadow_offset_y_title),
                    value = viewModel.islandShadowOffsetY.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandShadowOffsetY(it)
                    },
                    valueRange = -8f..16f,
                    increment = 1f,
                    iconRes = R.drawable.rounded_screenshot_region_24,
                    valueFormatter = { "${it.toInt()} dp" },
                    modifier = Modifier.highlight("island_shadow_options_island_shadow_offset_y_title"),
                )

                ConfigSliderItem(
                    title = stringResource(R.string.island_shadow_opacity_title),
                    value = viewModel.islandShadowOpacity.floatValue,
                    onValueChange = {
                        HapticUtil.performUIHaptic(view)
                        viewModel.setIslandShadowOpacity(it)
                    },
                    valueRange = 0.1f..1f,
                    increment = 0.02f,
                    iconRes = R.drawable.rounded_invert_colors_24,
                    valueFormatter = { "${(it * 100).roundToInt()}%" },
                    modifier = Modifier.highlight("island_shadow_options_island_shadow_opacity_title"),
                )

                IconToggleItem(
                    iconRes = R.drawable.rounded_palette_24,
                    title = stringResource(R.string.island_shadow_dynamic_title),
                    isChecked = viewModel.isIslandShadowDynamic.value,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandShadowDynamic(it)
                    },
                    modifier = Modifier.highlight("island_shadow_options_island_shadow_dynamic_title"),
                )
            }
        }
    }
}
