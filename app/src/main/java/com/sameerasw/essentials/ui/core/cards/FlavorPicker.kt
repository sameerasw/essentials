package com.sameerasw.essentials.ui.core.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.R
import com.sameerasw.essentials.bridge.IslandApp
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

@Composable
fun FlavorPicker(viewModel: MainViewModel, onSwitch: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val full = viewModel.isFullFlavor.value
    val labels = mapOf(false to stringResource(R.string.app_icon_default), true to stringResource(R.string.flavor_full))
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TranslatableText(R.string.flavor_title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        SegmentedPicker(
            items = listOf(false, true),
            selectedItem = full,
            onItemSelected = {
                viewModel.setFullFlavor(it, context)
                if (it != BuildConfig.BUILT_IN_ISLAND) onSwitch()
            },
            labelProvider = { labels.getValue(it) },
            containerColor = Color.Transparent,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        TranslatableText(
            stringResId = if (full) R.string.flavor_full_desc else R.string.flavor_default_desc,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (viewModel.isFlavorSwitchMissing) {
            TranslatableText(
                stringResId = R.string.flavor_unavailable,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (!full) {
            FilledTonalButton(
                onClick = {
                    HapticUtil.performUIHaptic(view)
                    IslandApp.open(context, "Island")
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                TranslatableText(if (IslandApp.isInstalled(context)) R.string.island_action_open_label else R.string.flavor_install_island)
            }
        }
    }
}
