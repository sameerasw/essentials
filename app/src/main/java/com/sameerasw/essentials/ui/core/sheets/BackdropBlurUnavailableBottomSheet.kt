package com.sameerasw.essentials.ui.core.sheets

import android.os.PowerManager
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.ui.IslandBackdropBlurSupport
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.utils.HapticUtil

@Composable
internal fun BackdropBlurUnavailableBottomSheet(
    status: IslandBackdropBlurSupport.Status,
    onDismissRequest: () -> Unit,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }
    val checks =
        listOf<Pair<Int, Boolean?>>(
            R.string.island_blur_check_os to IslandBackdropBlurSupport.available,
            R.string.island_blur_check_api to IslandBackdropBlurSupport.apiPresent,
            R.string.island_blur_check_window to IslandBackdropBlurSupport.windowBlurEnabled(context),
            R.string.island_blur_check_power to (context.getSystemService(PowerManager::class.java)?.isPowerSaveMode != true),
            R.string.island_transparency_title to settings.isIslandTransparencyEnabled(),
            R.string.island_backdrop_blur_title to settings.isIslandBackdropBlurEnabled(),
            R.string.island_blur_check_layer to IslandBackdropBlurSupport.layerWorked,
        )
    val reason =
        when (status) {
            IslandBackdropBlurSupport.Status.Available -> R.string.island_backdrop_blur_available_note
            IslandBackdropBlurSupport.Status.UnsupportedOs -> R.string.island_backdrop_blur_unavailable_os
            IslandBackdropBlurSupport.Status.WindowBlurDisabled -> R.string.island_backdrop_blur_unavailable_disabled
            else -> R.string.island_backdrop_blur_unavailable_api
        }
    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_backdrop_blur_title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (status != IslandBackdropBlurSupport.Status.Available) {
                AssistChip(
                    onClick = {},
                    label = { TranslatableText(R.string.island_backdrop_blur_incompatible_chip) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.rounded_info_24),
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize),
                        )
                    },
                    colors =
                        AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            labelColor = MaterialTheme.colorScheme.onErrorContainer,
                            leadingIconContentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    border = null,
                )
            }
            if (status == IslandBackdropBlurSupport.Status.Available) {
                TranslatableText(
                    stringResId = R.string.island_backdrop_blur_available_title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            TranslatableText(
                stringResId = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                checks.forEach { (label, passed) -> BlurCheckRow(label, passed) }
            }
            Button(
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    onDismissRequest()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                TranslatableText(R.string.action_got_it)
            }
        }
    }
}

@Composable
private fun BlurCheckRow(
    @StringRes label: Int,
    passed: Boolean?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceBright)
                .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painter =
                painterResource(
                    when (passed) {
                        true -> R.drawable.rounded_check_circle_24
                        false -> R.drawable.rounded_cancel_24
                        null -> R.drawable.rounded_info_24
                    },
                ),
            contentDescription = null,
            tint =
                when (passed) {
                    true -> MaterialTheme.colorScheme.primary
                    false -> MaterialTheme.colorScheme.error
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            modifier = Modifier.size(20.dp),
        )
        TranslatableText(
            stringResId = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
