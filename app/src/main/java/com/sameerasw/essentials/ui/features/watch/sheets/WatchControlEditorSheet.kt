/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: WearOS Companion
 * File: WatchControlEditorSheet.kt
 * Description: Sheet for choosing the actions and icon of a custom watch control.
 */

package com.sameerasw.essentials.ui.features.watch.sheets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.diy.ActionRegistry
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.FREEZE_TAG_ICONS
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.ui.features.system.ActionSequenceEditor
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.WatchControl
import com.sameerasw.essentials.utils.WatchControlIcon
import com.sameerasw.essentials.utils.WatchControls
import com.sameerasw.essentials.viewmodels.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WatchControlIconView(
    control: WatchControl,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState<WatchControlIcon?>(null, control, sizePx) {
        value = withContext(Dispatchers.IO) { WatchControls.icon(context, control, sizePx) }
    }
    Box(modifier.size(size)) {
        icon?.let {
            if (it.isTinted) {
                Icon(it.bitmap.asImageBitmap(), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            } else {
                Image(it.bitmap.asImageBitmap(), contentDescription = null)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchControlEditorSheet(
    viewModel: MainViewModel,
    control: WatchControl,
    onDismissRequest: () -> Unit,
    onSave: (WatchControl) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var draft by remember { mutableStateOf(control) }
    val iconNames =
        remember {
            val actionIcons =
                ActionRegistry
                    .getCategories()
                    .flatMap { it.actions }
                    .map { context.resources.getResourceEntryName(it.icon) }
            (FREEZE_TAG_ICONS + actionIcons).distinct()
        }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ActionSequenceEditor(
                viewModel = viewModel,
                actions = draft.actions,
                onActionsChange = { draft = draft.copy(actions = it) },
                screenOnOnly = true,
                listKey = control.id,
                emptyText = stringResource(R.string.diy_no_actions),
            )

            if (draft.actions.isNotEmpty()) {
                TranslatableText(
                    stringResId = R.string.freeze_tag_icon_picker_label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp),
                )
                RoundedCardContainer {
                    FlowRow(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceBright)
                                .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconTile(isSelected = draft.iconName.isBlank(), onClick = { draft = draft.copy(iconName = "") }) {
                            WatchControlIconView(draft.copy(iconName = ""), 24.dp)
                        }
                        iconNames.forEach { name ->
                            val iconRes = remember(name) { context.resources.getIdentifier(name, "drawable", context.packageName) }
                            if (iconRes != 0) {
                                val isSelected = draft.iconName == name
                                IconTile(isSelected = isSelected, onClick = { draft = draft.copy(iconName = name) }) {
                                    Icon(
                                        painter = painterResource(iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                        tint =
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onDelete != null) {
                    TextButton(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onDelete()
                        },
                    ) {
                        TranslatableText(R.string.action_delete)
                    }
                }
                TextButton(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        onDismissRequest()
                    },
                ) {
                    TranslatableText(R.string.action_cancel)
                }
                Button(
                    enabled = draft.actions.isNotEmpty(),
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        onSave(draft)
                    },
                ) {
                    TranslatableText(R.string.action_save)
                }
            }
        }
    }
}

@Composable
private fun IconTile(
    isSelected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                .semantics { selected = isSelected }
                .clickable(role = Role.RadioButton) {
                    HapticUtil.performVirtualKeyHaptic(view)
                    onClick()
                },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
