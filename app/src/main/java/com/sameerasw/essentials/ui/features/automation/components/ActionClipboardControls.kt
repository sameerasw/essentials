/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Automation
 * File: ActionClipboardControls.kt
 * Description: Copy and paste controls shared by the action lists and pickers.
 */

package com.sameerasw.essentials.ui.features.automation.components

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.ActionClipboard
import com.sameerasw.essentials.domain.diy.ActionRegistry
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.utils.HapticUtil

@Composable
fun ActionContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onRemove: () -> Unit,
) {
    SegmentedDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        SegmentedDropdownMenuItem(
            text = { Text(stringResource(R.string.diy_share_copy)) },
            onClick = {
                onDismiss()
                onCopy()
            },
            leadingIcon = { Icon(painterResource(R.drawable.rounded_content_copy_24), contentDescription = null) },
        )
        SegmentedDropdownMenuItem(
            text = { Text(stringResource(R.string.action_remove)) },
            onClick = {
                onDismiss()
                onRemove()
            },
            leadingIcon = { Icon(painterResource(R.drawable.rounded_delete_24), contentDescription = null) },
        )
    }
}

fun copyAction(
    context: Context,
    action: Action,
) {
    ActionClipboard.copy(context, action)
    // Android 13 and later confirm a copy on their own
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, R.string.diy_share_copied, Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun ActionPickerHeader(
    categories: List<ActionRegistry.ActionCategory>,
    onPaste: (Action) -> Unit,
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.weight(1f)) { title() }
        OutlinedIconButton(
            onClick = {
                HapticUtil.performVirtualKeyHaptic(view)
                val action = ActionClipboard.read(context)
                val isAllowed = categories.any { category -> category.actions.any { action != null && it::class == action::class } }
                when {
                    action == null -> Toast.makeText(context, R.string.diy_paste_action_empty, Toast.LENGTH_SHORT).show()
                    !isAllowed -> Toast.makeText(context, R.string.diy_paste_action_unsupported, Toast.LENGTH_SHORT).show()
                    else -> onPaste(action)
                }
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.rounded_content_paste_24),
                contentDescription = stringResource(R.string.diy_import_paste),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
