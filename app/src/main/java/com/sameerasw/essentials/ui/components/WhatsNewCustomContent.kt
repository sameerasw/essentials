/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Components
 * File: WhatsNewCustomContent.kt
 * Description: UI layout element for WhatsNewCustomContent.kt.
 */

package com.sameerasw.essentials.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.remote.OvercastLink
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.theme.AppFontFamily
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

private data class ReleaseHighlight(
    val iconRes: Int,
    val title: String,
    val summary: String,
    val body: String,
)

private val releaseHighlights =
    listOf(
        ReleaseHighlight(
            iconRes = R.drawable.rounded_cake_24,
            title = "Essentials turns 1!",
            summary = "A year of Essentials, thank you",
            body =
                "It has been exactly one year, and what a journey it has been.\n\n" +
                    "Essentials started when I gave up on root but still wanted to get the most out of my phone without it. " +
                    "I made a small tool for that, the community loved it, and it simply kept growing from there.\n\n" +
                    "Today it has 4k+ stars and 750k+ downloads, and it has been featured by HowToMen, Sam Beckman, Android Authority and many more.\n\n" +
                    "Thank you for all the love, the bugs, the support and the feedback. (っ◕‿◕)っ",
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_photo_filter_24,
            title = "Modes",
            summary = "Android modes - supercharged",
            body = "With more customizations and actions of Essentials and DIY automations",
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_share_24,
            title = "Share island configs",
            summary = "Export your island setup and share it",
            body = "Happy with how your island looks and behaves? Share your configuration with others, or import one someone else made.",
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_repartition_24,
            title = "Island stays on order",
            summary = "Persistent ordering for island items",
            body = "Everyone asked why the items jump left and right, It was to maintain the best balance but now you can keep the ordering at a little cost of empty space.",
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_apps_24,
            title = "More island apps",
            summary = "More things can live on your island",
            body = "The island supports more apps than before, so more of what is happening on your phone is a glance away.",
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_wallpaper_24,
            title = "Live wallpaper with dock and clock",
            summary = "Daily wallpaper, custom or album art",
            body = "A live wallpaper with a dock and a clock. Use the daily wallpaper or pick your own custom one, and let it follow your album art.",
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_admin_panel_settings_24,
            title = "App Ops",
            summary = "Take control of apps",
            body = "Browse app operations by app or by operation, and change what each app is allowed to do.",
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_palette_24,
            title = "More app customizations",
            summary = "Make Essentials look the way you like",
            body = "Custom colors, system font, toolbar customizations, experimental app themes and more, so Essentials can look and feel like yours.",
        ),
        ReleaseHighlight(
            iconRes = R.drawable.rounded_celebration_24,
            title = "What's new?",
            summary = "New indications and an app tour",
            body = "After an update, new features and settings are highlighted for a day so you can spot them easily, and an app tour walks you through everything. You can turn the highlights off any time.",
        ),
    )

private val previousUpdatesStart = releaseHighlights.size

/**
 * Slot for custom content to be displayed in the "What's New" screen.
 */
@Composable
fun WhatsNewCustomContent(
    mainViewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val view = LocalView.current
    val overcastInstalled = OvercastLink.isInstalled(context)
    var expandedSection by rememberSaveable { mutableStateOf<Int?>(null) }

    LifecycleResumeEffect(Unit) {
        mainViewModel.check(context)
        onPauseOrDispose { }
    }

    fun toggle(section: Int) {
        HapticUtil.performUIHaptic(view)
        expandedSection = if (expandedSection == section) null else section
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        releaseHighlights.forEachIndexed { index, item ->
            WhatsNewSectionCard(
                title = item.title,
                summary = item.summary,
                expanded = expandedSection == index,
                onToggle = { toggle(index) },
                icon = { SectionIcon(item.iconRes) },
            ) {
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        TranslatableText(
            stringResId = R.string.whats_new_previous_updates,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp),
        )

        WhatsNewSectionCard(
            title = "Overcast is now on Play Store",
            summary = "Get the weather island provider from Google Play",
            expanded = expandedSection == previousUpdatesStart,
            onToggle = { toggle(previousUpdatesStart) },
            icon = { SectionIcon(R.drawable.overcast_logo, tinted = false) },
        ) {
            Text(
                text = "Overcast brings live weather to your island as an external provider. It is now available on Google Play, so you can install it and keep it up to date like any other app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StackedActionCard(
                iconRes = R.drawable.rounded_cloud_24,
                title = "Overcast",
                description = if (overcastInstalled) "Installed and ready to use" else "Not installed yet",
                actionLabel = if (overcastInstalled) "Open" else "Get it on Google Play",
                actionIconRes = if (overcastInstalled) R.drawable.rounded_open_in_new_24 else R.drawable.rounded_download_24,
                isPrimaryAction = !overcastInstalled,
                onAction = {
                    if (overcastInstalled) OvercastLink.openApp(context) else OvercastLink.openInstallPage(context)
                },
            )
        }

        WhatsNewSectionCard(
            title = stringResource(R.string.whats_new_watchface_title),
            summary = stringResource(R.string.whats_new_watchface_summary),
            expanded = expandedSection == previousUpdatesStart + 1,
            onToggle = { toggle(previousUpdatesStart + 1) },
            icon = { SectionIcon(R.drawable.rounded_watch_24) },
        ) {
            TranslatableText(
                stringResId = R.string.whats_new_watchface_desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EssentialsWatchfacePromoContent()
        }
    }
}

@Composable
fun ShakeForHelpCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    mainViewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    WhatsNewSectionCard(
        title = "Shake to get help",
        summary = "Shake your phone for instant help",
        expanded = expanded,
        onToggle = onToggle,
        icon = { SectionIcon(R.drawable.rounded_mobile_vibrate_24) },
    ) {
        Text(
            text = "Shake your phone anywhere in Essentials to open help for the screen you are on. Inside a feature you get that feature's guide, and everywhere else you get the general Help and Guides.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer {
            IconToggleItem(
                iconRes = R.drawable.rounded_mobile_vibrate_24,
                title = stringResource(R.string.label_shake_for_help),
                isChecked = mainViewModel.isShakeForHelpEnabled.value,
                onCheckedChange = { mainViewModel.setShakeForHelpEnabled(it, context) },
            )
        }

        Text(
            text = "Give your phone a shake now to try it!",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private val CARD_ICON_SIZE = 64.dp

@Composable
private fun SectionIcon(
    iconRes: Int,
    tinted: Boolean = true,
) {
    Box(
        modifier =
            Modifier
                .size(CARD_ICON_SIZE)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (tinted) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(CARD_ICON_SIZE),
            )
        }
    }
}

@Composable
private fun WhatsNewSectionCard(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    icon: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, label = "whatsNewChevron")

    Surface(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                icon()
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style =
                            MaterialTheme.typography.titleLarge.copy(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    painter = painterResource(id = R.drawable.rounded_keyboard_arrow_down_24),
                    contentDescription = null,
                    modifier = Modifier.rotate(chevronRotation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (expanded) {
                Column(
                    modifier = Modifier.padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )
            }
        }
    }
}
