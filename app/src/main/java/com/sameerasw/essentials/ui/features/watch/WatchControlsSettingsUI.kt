/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Watch
 * File: WatchControlsSettingsUI.kt
 * Description: UI component and settings composable for Watch feature domain.
 */

package com.sameerasw.essentials.ui.features.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.sameerasw.essentials.R
import com.sameerasw.essentials.services.DeviceInfoSyncManager
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.features.watch.sheets.WatchControlEditorSheet
import com.sameerasw.essentials.ui.features.watch.sheets.WatchControlIconView
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.WatchControl
import com.sameerasw.essentials.utils.WatchControls
import com.sameerasw.essentials.viewmodels.MainViewModel
import sh.calvin.reorderable.ReorderableColumn

@Composable
fun WatchControlsSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs =
        remember {
            context.getSharedPreferences("essentials_prefs", android.content.Context.MODE_PRIVATE)
        }

    val defaultLayout = "LOCK,SOUND,FLASHLIGHT,FLASHLIGHT_PULSE,AOD,TAP_TO_WAKE"
    val savedLayout = prefs.getString("watch_controls_layout", defaultLayout) ?: defaultLayout
    var activeControls by remember {
        mutableStateOf(
            savedLayout.split(",").filter { it.isNotBlank() },
        )
    }

    var customControls by remember { mutableStateOf(WatchControls.load(context)) }
    var editedControl by remember { mutableStateOf<WatchControl?>(null) }

    val allPossible =
        listOf("LOCK", "SOUND", "FLASHLIGHT", "FLASHLIGHT_PULSE", "AOD", "TAP_TO_WAKE") + customControls.map { it.key }
    var disabledControls by remember {
        mutableStateOf(allPossible.filter { it !in activeControls })
    }

    val controlIcons =
        mapOf(
            "LOCK" to R.drawable.rounded_lock_24,
            "SOUND" to R.drawable.rounded_volume_up_24,
            "FLASHLIGHT" to R.drawable.rounded_flashlight_on_24,
            "FLASHLIGHT_PULSE" to R.drawable.outline_backlight_high_24,
            "AOD" to R.drawable.rounded_mobile_text_2_24,
            "TAP_TO_WAKE" to R.drawable.rounded_touch_app_24,
        )

    val controlNames =
        mapOf(
            "LOCK" to R.string.feat_lock_from_watch_title,
            "SOUND" to R.string.tile_sound_mode,
            "FLASHLIGHT" to R.string.tile_flashlight,
            "FLASHLIGHT_PULSE" to R.string.tile_flashlight_pulse,
            "AOD" to R.string.feat_always_on_display_title,
            "TAP_TO_WAKE" to R.string.tile_tap_to_wake,
        )

    fun save() {
        prefs.edit {
            putString("watch_controls_layout", activeControls.joinToString(","))
        }
        DeviceInfoSyncManager.forceSync(context)
    }

    fun saveCustom(controls: List<WatchControl>) {
        customControls = controls
        WatchControls.save(context, controls)
        save()
    }

    editedControl?.let { control ->
        val exists = customControls.any { it.id == control.id }
        WatchControlEditorSheet(
            viewModel = viewModel,
            control = control,
            onDismissRequest = { editedControl = null },
            onSave = { saved ->
                if (!exists) activeControls = activeControls + saved.key
                saveCustom(if (exists) customControls.map { if (it.id == saved.id) saved else it } else customControls + saved)
                editedControl = null
            },
            onDelete =
                if (exists) {
                    {
                        activeControls = activeControls - control.key
                        disabledControls = disabledControls - control.key
                        if (activeControls.isEmpty() && disabledControls.isNotEmpty()) {
                            activeControls = disabledControls.take(1)
                            disabledControls = disabledControls.drop(1)
                        }
                        saveCustom(customControls.filter { it.id != control.id })
                        editedControl = null
                    }
                } else {
                    null
                },
        )
    }

    @Composable
    fun ControlLabel(
        key: String,
        isActive: Boolean,
        modifier: Modifier,
    ) {
        val custom = customControls.find { it.key == key }
        if (custom != null) {
            WatchControlIconView(custom, 24.dp)
        } else {
            Icon(
                painter = painterResource(id = controlIcons[key] ?: R.drawable.rounded_watch_24),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text =
                if (custom != null) {
                    remember(custom) { WatchControls.label(context, custom) }
                } else {
                    stringResource(controlNames[key] ?: R.string.feat_watch_controls_title)
                },
            style = MaterialTheme.typography.bodyLarge,
            color = if (isActive) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
    }

    fun edit(key: String) {
        customControls.find { it.key == key }?.let {
            HapticUtil.performUIHaptic(view)
            editedControl = it
        }
    }

    fun hide(key: String) {
        if (activeControls.size <= 1) return
        HapticUtil.performVirtualKeyHaptic(view)
        activeControls = activeControls - key
        disabledControls = disabledControls + key
        save()
    }

    fun show(key: String) {
        HapticUtil.performVirtualKeyHaptic(view)
        disabledControls = disabledControls - key
        activeControls = activeControls + key
        save()
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TranslatableText(
            stringResId = R.string.watch_controls_reorder_title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoundedCardContainer {
            ReorderableColumn(
                list = activeControls,
                onSettle = { fromIndex, toIndex ->
                    activeControls = activeControls.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
                    save()
                },
                onMove = { HapticUtil.performUIHaptic(view) },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) { _, control, isDragging ->
                key(control) {
                    ReorderableItem {
                        ControlRow(
                            containerColor =
                                if (isDragging) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceBright,
                            onClick = { edit(control) },
                            onLongClick = { hide(control) },
                        ) {
                            ControlLabel(control, isActive = true, modifier = Modifier.weight(1f))
                            Icon(
                                painter = painterResource(id = R.drawable.rounded_drag_handle_24),
                                contentDescription = stringResource(R.string.content_desc_drag_reorder),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier =
                                    Modifier
                                        .draggableHandle()
                                        .padding(8.dp)
                                        .size(24.dp),
                            )
                        }
                    }
                }
            }

            ControlRow(
                containerColor = MaterialTheme.colorScheme.surfaceBright,
                onClick = {
                    HapticUtil.performUIHaptic(view)
                    editedControl = WatchControl()
                },
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.rounded_add_24),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                TranslatableText(
                    stringResId = R.string.button_remap_add_action,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        TranslatableText(
            stringResId = R.string.watch_controls_long_press_hint,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (disabledControls.isNotEmpty()) {
            RoundedCardContainer {
                disabledControls.forEach { control ->
                    key(control) {
                        ControlRow(
                            containerColor = MaterialTheme.colorScheme.surfaceBright,
                            onClick = { edit(control) },
                            onLongClick = { show(control) },
                        ) {
                            ControlLabel(control, isActive = false, modifier = Modifier.weight(1f))
                            IconButton(onClick = { show(control) }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.rounded_add_24),
                                    contentDescription = stringResource(R.string.action_enable),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlRow(
    containerColor: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(containerColor, MaterialTheme.shapes.extraSmall)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
