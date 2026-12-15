/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Core Components
 * File: ConfigPickerItem.kt
 * Description: Reusable core UI component for ConfigPickerItem.kt.
 */

package com.sameerasw.essentials.ui.core.cards

import com.sameerasw.essentials.R
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Row
import android.widget.Toast
import com.sameerasw.essentials.ui.theme.cardListItemColors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.translation.TranslationManager
import com.sameerasw.essentials.translation.ui.TranslationBottomSheet
import com.sameerasw.essentials.ui.components.menus.LocalDropdownMenuDismiss
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.modifiers.CopyLinkMenuItem
import com.sameerasw.essentials.ui.modifiers.rememberCopyLinkAction
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConfigPickerItem(
    title: String,
    selectedValue: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    iconRes: Int? = null,
    isEnabled: Boolean = true,
    onDisabledClick: (() -> Unit)? = null,
    options: List<Any> = emptyList(),
    infoText: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val isTranslationModeActive by TranslationManager.isTranslationModeEnabled

    var isMenuExpanded by remember { mutableStateOf(false) }
    var isLongPressMenu by remember { mutableStateOf(false) }
    var translationSheetKey by remember { mutableStateOf<String?>(null) }
    val copyLinkAction = rememberCopyLinkAction(modifier)

    val onLongClickAction: (() -> Unit)? =
        if (isTranslationModeActive || copyLinkAction != null) {
            {
                HapticUtil.performVirtualKeyHaptic(view)
                isLongPressMenu = true
                isMenuExpanded = true
            }
        } else {
            null
        }

    ListItem(
        onClick = {
            if (isEnabled) {
                HapticUtil.performVirtualKeyHaptic(view)
                isLongPressMenu = false
                isMenuExpanded = true
            } else if (onDisabledClick != null) {
                HapticUtil.performVirtualKeyHaptic(view)
                onDisabledClick()
            }
        },
        onLongClick = onLongClickAction,
        enabled = isEnabled,
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent =
            if (iconRes != null && iconRes != 0) {
                {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = title,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                null
            },
        contentPadding =
            PaddingValues(
                horizontal = 16.dp,
                vertical = 16.dp,
            ),
        supportingContent =
            if (description != null) {
                {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                null
            },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
            if (infoText != null) {
                IconButton(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        Toast.makeText(context, infoText, Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_info_24),
                        contentDescription = infoText,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box {
                Surface(
                    onClick = {
                        if (isEnabled) {
                            HapticUtil.performVirtualKeyHaptic(view)
                            isLongPressMenu = false
                            isMenuExpanded = true
                        }
                    },
                    enabled = isEnabled,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        text = selectedValue,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }

                SegmentedDropdownMenu(
                    expanded = isMenuExpanded,
                    onDismissRequest = {
                        isMenuExpanded = false
                        isLongPressMenu = false
                    },
                ) {
                    if (isTranslationModeActive) {
                        com.sameerasw.essentials.translation.ui.TranslationMenuItems(
                            title = title,
                            description = description,
                            options = options,
                            onSelectKey = { key ->
                                isMenuExpanded = false
                                translationSheetKey = key
                            },
                        )
                    }

                    if (isLongPressMenu && copyLinkAction != null) {
                        CopyLinkMenuItem {
                            isMenuExpanded = false
                            copyLinkAction()
                        }
                    }

                    CompositionLocalProvider(
                        LocalDropdownMenuDismiss provides { isMenuExpanded = false },
                    ) {
                        content()
                    }
                }
            }
            }
        },
        colors =
            cardListItemColors(),
        content = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
    )

    if (translationSheetKey != null) {
        TranslationBottomSheet(
            stringKey = translationSheetKey!!,
            onDismissRequest = { translationSheetKey = null },
        )
    }
}
