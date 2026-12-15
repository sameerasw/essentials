/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core UI Components
 * File: PermissionCard.kt
 * Description: Material 3 card container for rendering permission requirement states,
 * action triggers, Shizuku options, and guidance instructions.
 */

package com.sameerasw.essentials.ui.core.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.modifiers.CopyLinkHost
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.translation.TranslationManager
import com.sameerasw.essentials.translation.ui.TranslationBottomSheet
import com.sameerasw.essentials.ui.theme.Shapes
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PermissionCard(
    iconRes: Int,
    title: Any, // Can be Int (Resource ID) or String
    dependentFeatures: List<Any>, // List of Int or String
    actionLabel: Any = R.string.perm_action_grant, // Can be Int or String
    isGranted: Boolean,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryActionLabel: Any? = null, // Can be Int or String
    onSecondaryActionClick: (() -> Unit)? = null,
    shizukuActionLabel: Any? = null,
    shizukuActionEnabled: Boolean = false,
    onShizukuActionClick: (() -> Unit)? = null,
    instructions: Any? = null,
    description: Any? = null,
) {
    CopyLinkHost(modifier = modifier) {
        PermissionCardContent(
            iconRes = iconRes,
            title = title,
            dependentFeatures = dependentFeatures,
            actionLabel = actionLabel,
            isGranted = isGranted,
            onActionClick = onActionClick,
            secondaryActionLabel = secondaryActionLabel,
            onSecondaryActionClick = onSecondaryActionClick,
            shizukuActionLabel = shizukuActionLabel,
            shizukuActionEnabled = shizukuActionEnabled,
            onShizukuActionClick = onShizukuActionClick,
            instructions = instructions,
            description = description,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionCardContent(
    iconRes: Int,
    title: Any, // Can be Int (Resource ID) or String
    dependentFeatures: List<Any>, // List of Int or String
    actionLabel: Any = R.string.perm_action_grant, // Can be Int or String
    isGranted: Boolean,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryActionLabel: Any? = null, // Can be Int or String
    onSecondaryActionClick: (() -> Unit)? = null,
    shizukuActionLabel: Any? = null,
    shizukuActionEnabled: Boolean = false,
    onShizukuActionClick: (() -> Unit)? = null,
    instructions: Any? = null,
    description: Any? = null,
) {
    val grantedGreen = Color(0xFF4CAF50)
    val view = LocalView.current

    val resolvedTitle =
        when (title) {
            is Int -> stringResource(id = title)
            is String -> title
            else -> ""
        }

    val resolvedDescription =
        when (description) {
            is Int -> stringResource(id = description)
            is String -> description
            else -> null
        }

    val resolvedActionLabel =
        when (actionLabel) {
            is Int -> stringResource(id = actionLabel)
            is String -> actionLabel
            else -> ""
        }

    val resolvedSecondaryLabel =
        when (secondaryActionLabel) {
            is Int -> stringResource(id = secondaryActionLabel)
            is String -> secondaryActionLabel
            else -> null
        }

    val resolvedShizukuLabel =
        when (shizukuActionLabel) {
            is Int -> stringResource(id = shizukuActionLabel)
            is String -> shizukuActionLabel
            else -> null
        }

    val resolvedInstructions =
        when (instructions) {
            is Int -> stringResource(id = instructions)
            is String -> instructions
            else -> null
        }

    var showMenu by remember { mutableStateOf(false) }
    var translationSheetKey by remember { mutableStateOf<String?>(null) }
    val isTranslationModeActive by TranslationManager.isTranslationModeEnabled

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = Shapes.extraSmall,
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceBright,
            ),
    ) {
        Column(
            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp, end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                ListItem(
                    onClick = {
                        if (isTranslationModeActive) {
                            HapticUtil.performVirtualKeyHaptic(view)
                            showMenu = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    colors =
                        ListItemDefaults.colors(
                            containerColor = Color.Transparent,
                        ),
                    leadingContent = {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = if (isGranted) grantedGreen else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                    },
                    supportingContent =
                        if (resolvedDescription != null || dependentFeatures.isNotEmpty()) {
                            {
                                Column {
                                    if (resolvedDescription != null) {
                                        Text(
                                            text = resolvedDescription,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (dependentFeatures.isNotEmpty()) {
                                        if (resolvedDescription != null) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                        }
                                        TranslatableText(stringResId = R.string.permission_required_for, style = MaterialTheme.typography.bodySmall)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        dependentFeatures.forEach { f ->
                                            val resolvedFeature =
                                                when (f) {
                                                    is Int -> stringResource(id = f)
                                                    is String -> f
                                                    else -> ""
                                                }
                                            Text(
                                                text = "• $resolvedFeature",
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            null
                        },
                    content = {
                        Text(
                            text = resolvedTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                )

                if (isTranslationModeActive) {
                    SegmentedDropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        val context = LocalContext.current
                        val keyTitle =
                            remember(title) { TranslationManager.resolveKey(context, title) }
                        val keyDesc =
                            remember(description) {
                                TranslationManager.resolveKey(
                                    context,
                                    description,
                                )
                            }
                        val keyInst =
                            remember(instructions) {
                                TranslationManager.resolveKey(
                                    context,
                                    instructions,
                                )
                            }

                        if (keyTitle != null) {
                            SegmentedDropdownMenuItem(
                                text = { Text(stringResource(R.string.translation_menu_translate_title, keyTitle)) },
                                onClick = {
                                    showMenu = false
                                    translationSheetKey = keyTitle
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(id = R.drawable.rounded_translate_24),
                                        contentDescription = null,
                                    )
                                },
                            )
                        }

                        if (keyDesc != null) {
                            SegmentedDropdownMenuItem(
                                text = { Text(stringResource(R.string.translation_menu_translate_description, keyDesc)) },
                                onClick = {
                                    showMenu = false
                                    translationSheetKey = keyDesc
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(id = R.drawable.rounded_translate_24),
                                        contentDescription = null,
                                    )
                                },
                            )
                        }

                        if (keyInst != null) {
                            SegmentedDropdownMenuItem(
                                text = { Text(stringResource(R.string.translation_menu_translate_instructions, keyInst)) },
                                onClick = {
                                    showMenu = false
                                    translationSheetKey = keyInst
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(id = R.drawable.rounded_translate_24),
                                        contentDescription = null,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                if (isGranted) {
                    if (resolvedSecondaryLabel != null && onSecondaryActionClick != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    onActionClick()
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(resolvedActionLabel)
                            }

                            Button(
                                onClick = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    onSecondaryActionClick()
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(resolvedSecondaryLabel)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                onActionClick()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(resolvedActionLabel)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (resolvedInstructions != null) {
                            Text(
                                text = resolvedInstructions,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }

                        if (resolvedSecondaryLabel != null && onSecondaryActionClick != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        onActionClick()
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(resolvedActionLabel)
                                }

                                Button(
                                    onClick = {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        onSecondaryActionClick()
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(resolvedSecondaryLabel)
                                }
                            }
                        } else {
                            Button(
                                onClick = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    onActionClick()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(resolvedActionLabel)
                            }
                        }

                        if (resolvedShizukuLabel != null && onShizukuActionClick != null) {
                            Button(
                                onClick = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    onShizukuActionClick()
                                },
                                enabled = shizukuActionEnabled,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(resolvedShizukuLabel)
                            }
                        }
                    }
                }
            }
        }
    }

    if (translationSheetKey != null) {
        TranslationBottomSheet(
            stringKey = translationSheetKey!!,
            onDismissRequest = { translationSheetKey = null },
        )
    }
}
