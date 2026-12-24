package com.sameerasw.essentials.ui.core.sheets

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.utils.HapticUtil

private const val GROUP_URL = "https://groups.google.com/g/madebysameerasw"
private const val STORE_URL = "https://play.google.com/store/apps/details?id=com.sameerasw.island"
private const val WEB_URL = "https://play.google.com/apps/testing/com.sameerasw.island"

// How to get the Island app while it is in closed testing
@Composable
fun IslandTestingBottomSheet(onDismissRequest: () -> Unit) {
    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_testing_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp),
            )
            TranslatableText(
                stringResId = R.string.island_testing_desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                Step(R.drawable.rounded_person_24, R.string.island_testing_step_group, R.string.island_testing_join, GROUP_URL)
                Step(R.drawable.rounded_science_24, R.string.island_testing_step_store, R.string.island_testing_play_store, STORE_URL)
                Step(R.drawable.rounded_open_in_new_24, R.string.island_testing_step_web, R.string.island_testing_web, WEB_URL)
            }
        }
    }
}

@Composable
private fun Step(@DrawableRes icon: Int, title: Int, action: Int, url: String) {
    val uriHandler = LocalUriHandler.current
    val view = LocalView.current
    val open = {
        HapticUtil.performUIHaptic(view)
        runCatching { uriHandler.openUri(url) }
        Unit
    }
    IconToggleItem(
        iconRes = icon,
        title = stringResource(title),
        showToggle = false,
        onClick = open,
        trailingContent = {
            Button(
                onClick = open,
                shape = MaterialTheme.shapes.extraLarge,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                TranslatableText(stringResId = action, style = MaterialTheme.typography.labelMedium)
            }
        },
    )
}
