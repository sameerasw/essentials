/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Watch
 * File: WatchControlsSettingsUI.kt
 * Description: UI component and settings composable for Watch feature domain.
 */

package com.sameerasw.essentials.ui.features.watch

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.sameerasw.essentials.R
import com.sameerasw.essentials.services.DeviceInfoSyncManager
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.modifiers.scrollMotionBlur
import com.sameerasw.essentials.ui.features.watch.sheets.WatchControlEditorSheet
import com.sameerasw.essentials.ui.features.watch.sheets.WatchControlIconView
import com.sameerasw.essentials.utils.WatchControl
import com.sameerasw.essentials.utils.WatchControls
import com.sameerasw.essentials.viewmodels.MainViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.math.min

@Composable
fun WatchControlsSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightSetting: String? = null,
) {
    val context = LocalContext.current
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

    val hapticFeedback = LocalHapticFeedback.current
    val lazyListState = rememberLazyListState()
    val reorderableLazyListState =
        rememberReorderableLazyListState(lazyListState) { from, to ->
            val originalActiveSize = activeControls.size
            val fromKey: String =
                when {
                    from.index < originalActiveSize ->
                        activeControls.getOrNull(from.index)
                            ?: return@rememberReorderableLazyListState

                    from.index == originalActiveSize -> "separator"
                    else ->
                        disabledControls.getOrNull(from.index - originalActiveSize - 1)
                            ?: return@rememberReorderableLazyListState
                }
            if (fromKey == "separator") return@rememberReorderableLazyListState

            if (from.index < originalActiveSize) {
                activeControls = activeControls.toMutableList().apply { removeAt(from.index) }
            } else {
                disabledControls =
                    disabledControls
                        .toMutableList()
                        .apply { removeAt(from.index - originalActiveSize - 1) }
            }

            val newActiveSize = activeControls.size
            val newDisabledSize = disabledControls.size
            if (to.index < newActiveSize) {
                activeControls = activeControls.toMutableList().apply { add(to.index, fromKey) }
            } else if (to.index == newActiveSize) {
                activeControls = activeControls.toMutableList().apply { add(newActiveSize, fromKey) }
            } else {
                val pos = min(to.index - newActiveSize - 1, newDisabledSize)
                disabledControls = disabledControls.toMutableList().apply { add(pos, fromKey) }
            }

            // Enforce at least 1 active
            if (from.index < originalActiveSize && activeControls.isEmpty() && disabledControls.isNotEmpty()) {
                val restore = disabledControls[0]
                activeControls = listOf(restore)
                disabledControls = disabledControls.drop(1)
            }

            save()
            hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }

    TranslatableText(
        stringResId = R.string.watch_controls_reorder_title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val isMotionBlurEnabled = prefs.getBoolean("motion_blur", false)

    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .scrollMotionBlur(lazyListState, enabled = isMotionBlurEnabled)
                .padding(horizontal = 16.dp),
        state = lazyListState,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(activeControls.size, key = { activeControls[it] }) { index ->
            val key = activeControls[index]
            ReorderableItem(reorderableLazyListState, key = key) { _ ->
                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = {
                                    customControls.find { it.key == key }?.let {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                        editedControl = it
                                    }
                                }, onLongPress = {
                                    if (activeControls.size > 1 && key in activeControls) {
                                        activeControls = activeControls - key
                                        disabledControls = disabledControls + key
                                    }
                                    save()
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                })
                            },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ControlLabel(key, isActive = true, modifier = Modifier.weight(1f))
                        IconButton(
                            modifier =
                                Modifier.draggableHandle(
                                    onDragStarted = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                    },
                                    onDragStopped = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                    },
                                ),
                            onClick = {},
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.rounded_drag_handle_24),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item {
            ReorderableItem(reorderableLazyListState, key = "separator") { _ ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    TranslatableText(
                        stringResId = R.string.watch_controls_long_press_hint,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier =
                            Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(disabledControls.size, key = { disabledControls[it] }) { index ->
            val key = disabledControls[index]
            ReorderableItem(reorderableLazyListState, key = key) { _ ->
                OutlinedCard(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = {
                                    customControls.find { it.key == key }?.let {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                        editedControl = it
                                    }
                                }, onLongPress = {
                                    if (key in disabledControls) {
                                        disabledControls = disabledControls - key
                                        activeControls = activeControls + key
                                        save()
                                    }
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                })
                            },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ControlLabel(key, isActive = false, modifier = Modifier.weight(1f))
                        IconButton(
                            modifier =
                                Modifier.draggableHandle(
                                    onDragStarted = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                    },
                                    onDragStopped = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                    },
                                ),
                            onClick = {},
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.rounded_drag_handle_24),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            )
                        }
                    }
                }
            }
        }

        item(key = "add_control") {
            Card(
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    editedControl = WatchControl()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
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
        }
    }
}
