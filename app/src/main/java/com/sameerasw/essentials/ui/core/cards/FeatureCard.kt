/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core UI Components
 * File: FeatureCard.kt
 * Description: Reusable high-level feature card composable with pastel icon containers
 * and status indicators.
 */

package com.sameerasw.essentials.ui.core.cards

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sameerasw.essentials.ui.theme.OneUiSquircle
import com.sameerasw.essentials.ui.theme.UiDesign
import com.sameerasw.essentials.ui.theme.LocalUiDesign
import com.sameerasw.essentials.ui.theme.cardListItemColors
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.sameerasw.essentials.ui.core.controls.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.modifiers.CopyLinkMenuItem
import com.sameerasw.essentials.ui.modifiers.rememberCopyLinkAction
import com.sameerasw.essentials.ui.modifiers.whatsNewFeature
import com.sameerasw.essentials.utils.ColorUtil
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FeatureCard(
    title: Any, // Can be Int (Resource ID) or String
    isEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    hasMoreSettings: Boolean = true,
    isToggleEnabled: Boolean = true,
    showToggle: Boolean = true,
    onDisabledToggleClick: (() -> Unit)? = null,
    description: Any? = null,
    descriptionOverride: String? = null,
    isBeta: Boolean = false,
    isUnsupported: Boolean = false,
    isLegacy: Boolean = false,
    isPinned: Boolean = false,
    onPinToggle: (() -> Unit)? = null,
    onHelpClick: (() -> Unit)? = null,
    onCopyLink: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    additionalMenuItems: (@Composable (onDismiss: () -> Unit) -> Unit)? = null,
    customTrailingContent: (@Composable () -> Unit)? = null,
    iconPainter: androidx.compose.ui.graphics.painter.Painter? = null,
    hasBadge: Boolean = false,
    containerColor: androidx.compose.ui.graphics.Color? = null,
    isSelected: Boolean = false,
    iconSize: androidx.compose.ui.unit.Dp = 24.dp,
    hasIconBackground: Boolean = true,
    iconTint: androidx.compose.ui.graphics.Color? = null,
    oneUiAppIcon: Boolean = false,
    whatsNewId: String? = null,
    colorKey: Any? = null,
    isInIslandApp: Boolean = false,
) {
    val useAppIcon = oneUiAppIcon && LocalUiDesign.current == UiDesign.ONE_UI
    val selectedContainer by androidx.compose.animation.animateColorAsState(
        targetValue =
            if (isSelected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                containerColor ?: MaterialTheme.colorScheme.surfaceBright
            },
        label = "feature_card_selected",
    )
    val view = LocalView.current
    var showMenu by remember { mutableStateOf(false) }
    var translationSheetKey by remember { mutableStateOf<String?>(null) }
    val taggedCopyLink = rememberCopyLinkAction(modifier)
    val copyLinkAction = onCopyLink ?: taggedCopyLink

    val menuState = com.sameerasw.essentials.ui.state.LocalMenuStateManager.current
    androidx.compose.runtime.DisposableEffect(showMenu) {
        if (showMenu) {
            menuState.activeId = title
        } else {
            if (menuState.activeId == title) {
                menuState.activeId = null
            }
        }
        onDispose {
            if (menuState.activeId == title) {
                menuState.activeId = null
            }
        }
    }

    val isBlurred = menuState.activeId != null && menuState.activeId != title
    val blurRadius by animateDpAsState(
        targetValue = if (isBlurred) 10.dp else 0.dp,
        animationSpec = tween(durationMillis = 500),
        label = "blur",
    )
    val alpha by animateFloatAsState(
        targetValue = if (isBlurred) 0.5f else 1f,
        animationSpec = tween(durationMillis = 500),
        label = "alpha",
    )

    val resolvedTitle =
        when (title) {
            is Int -> stringResource(id = title)
            is String -> title
            else -> ""
        }
    // Use the stable resource ID (or explicit colorKey) so icon colors stay consistent across locales.
    val resolvedColorKey = colorKey ?: if (title is Int) title else resolvedTitle
    val appIconBrush =
        remember(resolvedColorKey) {
            val base = ColorUtil.getAppIconColorFor(resolvedColorKey)
            Brush.linearGradient(
                colors = listOf(lerp(base, Color.White, 0.22f), base),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        }

    androidx.compose.material3.ListItem(
        onClick = {
            HapticUtil.performVirtualKeyHaptic(view)
            if (!isToggleEnabled && !hasMoreSettings && onDisabledToggleClick != null) {
                onDisabledToggleClick()
            } else {
                onClick()
            }
        },
        onLongClick = {
            HapticUtil.performVirtualKeyHaptic(view)
            if (onLongClick != null) {
                onLongClick()
            } else {
                showMenu = true
            }
        },
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .alpha(alpha)
                .blur(blurRadius)
                .then(if (whatsNewId != null) Modifier.whatsNewFeature(whatsNewId) else Modifier),
        leadingContent =
            if (iconPainter != null || iconRes != null) {
                {
                    Box {
                        val containerModifier =
                            if (useAppIcon) {
                                Modifier
                                    .size(40.dp)
                                    .background(
                                        brush = appIconBrush,
                                        shape = OneUiSquircle,
                                    )
                            } else if (hasIconBackground) {
                                Modifier
                                    .size(40.dp)
                                    .background(
                                        color = ColorUtil.iconContainerColor(resolvedColorKey),
                                        shape = CircleShape,
                                    )
                            } else {
                                Modifier.size(40.dp)
                            }
                        Box(
                            modifier = containerModifier,
                            contentAlignment = Alignment.Center,
                        ) {
                            if (iconPainter != null) {
                                androidx.compose.foundation.Image(
                                    painter = iconPainter,
                                    contentDescription = resolvedTitle,
                                    modifier = Modifier.size(iconSize),
                                )
                            } else if (iconRes != null) {
                                val context = LocalContext.current
                                val iconBitmap =
                                    remember(iconRes) {
                                        try {
                                            if (iconRes != 0) {
                                                val drawable = ContextCompat.getDrawable(context, iconRes)
                                                drawable?.toBitmap()?.asImageBitmap()
                                            } else {
                                                null
                                            }
                                        } catch (e: Throwable) {
                                            null
                                        }
                                    }
                                if (iconBitmap != null) {
                                    Image(
                                        bitmap = iconBitmap,
                                        contentDescription = resolvedTitle,
                                        modifier = Modifier.size(iconSize),
                                        colorFilter = ColorFilter.tint(
                                            if (useAppIcon) Color.White else iconTint ?: ColorUtil.iconTintColor(resolvedColorKey)
                                        ),
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(id = R.drawable.rounded_settings_24),
                                        contentDescription = resolvedTitle,
                                        modifier = Modifier.size(iconSize),
                                        tint = if (useAppIcon) Color.White else iconTint ?: ColorUtil.iconTintColor(resolvedColorKey),
                                    )
                                }
                            }
                        }

                        if (hasBadge) {
                            androidx.compose.material3.Badge(
                                modifier =
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 4.dp, y = (-4).dp)
                                        .size(18.dp),
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ) {
                                val composition by com.airbnb.lottie.compose.rememberLottieComposition(
                                    com.airbnb.lottie.compose.LottieCompositionSpec
                                        .RawRes(R.raw.update_motion),
                                )
                                val progress by com.airbnb.lottie.compose.animateLottieCompositionAsState(
                                    composition = composition,
                                    iterations = com.airbnb.lottie.compose.LottieConstants.IterateForever,
                                )
                                val onErrorColor = MaterialTheme.colorScheme.onError
                                val dynamicProperties =
                                    com.airbnb.lottie.compose.rememberLottieDynamicProperties(
                                        com.airbnb.lottie.compose.rememberLottieDynamicProperty(
                                            property = com.airbnb.lottie.LottieProperty.COLOR_FILTER,
                                            value =
                                                android.graphics.PorterDuffColorFilter(
                                                    onErrorColor.toArgb(),
                                                    android.graphics.PorterDuff.Mode.SRC_ATOP,
                                                ),
                                            keyPath = arrayOf("**"),
                                        ),
                                    )

                                com.airbnb.lottie.compose.LottieAnimation(
                                    composition = composition,
                                    progress = { progress },
                                    dynamicProperties = dynamicProperties,
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .padding(1.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                null
            },
        supportingContent =
            if (descriptionOverride != null || description != null) {
                {
                    val desc = descriptionOverride ?: description
                    val resolvedDescription =
                        when (desc) {
                            is Int -> stringResource(id = desc)
                            is String -> desc
                            else -> ""
                        }
                    Text(
                        text = resolvedDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                null
            },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                if (showToggle && hasMoreSettings) {
                    VerticalDivider(
                        modifier =
                            Modifier
                                .height(32.dp)
                                .width(1.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                }

                if (showToggle) {
                    Box {
                        Switch(
                            checked = if (isToggleEnabled) isEnabled else false,
                            onCheckedChange = { checked ->
                                if (isToggleEnabled) {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    onToggle(checked)
                                }
                            },
                            enabled = isToggleEnabled,
                        )

                        if (!isToggleEnabled && onDisabledToggleClick != null) {
                            Box(
                                modifier =
                                    Modifier
                                        .matchParentSize()
                                        .zIndex(1f)
                                        .clickable(
                                            interactionSource =
                                                remember {
                                                    androidx.compose.foundation.interaction
                                                        .MutableInteractionSource()
                                                },
                                            indication = null,
                                        ) {
                                            HapticUtil.performVirtualKeyHaptic(view)
                                            onDisabledToggleClick()
                                        },
                            )
                        }
                    }
                }

                if (customTrailingContent != null) {
                    customTrailingContent()
                }
            }
        },
        colors =
            cardListItemColors(selectedContainer),
        contentPadding =
            androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp,
                vertical = 16.dp,
            ),
        content = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = resolvedTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isInIslandApp) {
                    Icon(
                        painter = painterResource(id = com.sameerasw.island.R.drawable.ic_island_24),
                        contentDescription = stringResource(R.string.island_title),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                if (isBeta) {
                    FeatureTagIcon(
                        iconRes = R.drawable.rounded_science_24,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        contentDescription = stringResource(R.string.label_beta),
                    )
                }
                if (isUnsupported) {
                    FeatureTagIcon(
                        iconRes = R.drawable.rounded_dangerous_24,
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        contentDescription = stringResource(R.string.label_unsupported),
                    )
                }
                if (isLegacy) {
                    FeatureTagIcon(
                        iconRes = R.drawable.rounded_archive_24,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        contentDescription = stringResource(R.string.label_legacy),
                    )
                }
            }

            SegmentedDropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
            ) {
                val isTranslationModeActive by com.sameerasw.essentials.translation.TranslationManager.isTranslationModeEnabled
                if (isTranslationModeActive) {
                    com.sameerasw.essentials.translation.ui.TranslationMenuItems(
                        title = title,
                        description = description ?: descriptionOverride,
                        onSelectKey = { key ->
                            showMenu = false
                            translationSheetKey = key
                        },
                    )
                }

                if (onPinToggle != null) {
                    SegmentedDropdownMenuItem(
                        text = {
                            Text(
                                if (isPinned) {
                                    stringResource(R.string.action_unpin)
                                } else {
                                    stringResource(
                                        R.string.action_pin,
                                    )
                                },
                            )
                        },
                        onClick = {
                            showMenu = false
                            onPinToggle()
                        },
                        leadingIcon = {
                            Icon(
                                painter =
                                    painterResource(
                                        id = if (isPinned) R.drawable.rounded_bookmark_remove_24 else R.drawable.rounded_bookmark_24,
                                    ),
                                contentDescription = null,
                            )
                        },
                    )
                }

                if (copyLinkAction != null) {
                    CopyLinkMenuItem {
                        showMenu = false
                        copyLinkAction()
                    }
                }

                if (onHelpClick != null) {
                    SegmentedDropdownMenuItem(
                        text = {
                            TranslatableText(R.string.action_what_is_this)
                        },
                        onClick = {
                            showMenu = false
                            onHelpClick()
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.rounded_help_24),
                                contentDescription = null,
                            )
                        },
                    )
                }

                if (additionalMenuItems != null) {
                    additionalMenuItems { showMenu = false }
                }
            }
        },
    )

    if (translationSheetKey != null) {
        com.sameerasw.essentials.translation.ui.TranslationBottomSheet(
            stringKey = translationSheetKey!!,
            onDismissRequest = { translationSheetKey = null },
        )
    }
}
