package com.sameerasw.essentials.ui.features.display

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

@Composable
fun IslandNotchSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val view = LocalView.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IslandPreviewControls()

        RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
            IconToggleItem(
                iconRes = R.drawable.rounded_vertical_align_top_24,
                title = stringResource(R.string.island_bond_edge_title),
                isChecked = viewModel.isIslandBondEdge.value,
                enabled = viewModel.isIslandKeepOnLandscape.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandBondEdge(checked)
                },
                modifier = Modifier.highlight("island_bond_edge", highlightSetting),
            )

            ConfigSliderItem(
                title = stringResource(R.string.island_bond_scale_title),
                value = viewModel.islandBondScale.floatValue,
                onValueChange = {
                    HapticUtil.performUIHaptic(view)
                    viewModel.setIslandBondScale(it)
                },
                valueRange = 0.1f..3f,
                increment = 0.05f,
                iconRes = R.drawable.rounded_arrows_outward_24,
                valueFormatter = { "%.2fx".format(it) },
                allowDecimals = true,
                modifier = Modifier.highlight("island_bond_scale", highlightSetting),
            )

            IconToggleItem(
                iconRes = R.drawable.rounded_vertical_align_top_24,
                title = stringResource(R.string.island_always_bond_title),
                isChecked = viewModel.isIslandAlwaysBond.value,
                onCheckedChange = { checked ->
                    HapticUtil.performVirtualKeyHaptic(view)
                    viewModel.setIslandAlwaysBond(checked)
                },
                modifier = Modifier.highlight("island_always_bond", highlightSetting),
            )

            AnimatedVisibility(
                visible = viewModel.isIslandAlwaysBond.value,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_arrows_outward_24,
                    title = stringResource(R.string.island_bond_keep_gap_title),
                    isChecked = viewModel.isIslandBondKeepGap.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandBondKeepGap(checked)
                    },
                    modifier = Modifier.highlight("island_bond_keep_gap", highlightSetting),
                )
            }
        }
    }
}
