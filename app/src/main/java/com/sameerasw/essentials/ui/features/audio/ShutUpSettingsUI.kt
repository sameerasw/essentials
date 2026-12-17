/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Audio & Sound Controls
 * File: ShutUpSettingsUI.kt
 * Description: Composable screen for media mute and ShutUp per-app rules.
 */

package com.sameerasw.essentials.ui.features.system

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.AppSelection
import com.sameerasw.essentials.domain.model.ShutUpAppConfig
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.components.sliders.ConfigSliderItem
import com.sameerasw.essentials.ui.core.cards.FeatureCard
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.RestoreModePicker
import com.sameerasw.essentials.ui.core.sheets.AppSelectionSheet
import com.sameerasw.essentials.ui.core.sheets.ShutUpPerAppSettingsSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.AppUtil
import com.sameerasw.essentials.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShutUpSettingsUI(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    highlightKey: String? = null,
) {
    val context = LocalContext.current
    var isAppSelectionSheetOpen by remember { mutableStateOf(false) }
    var selectedConfigForEditing by remember { mutableStateOf<ShutUpAppConfig?>(null) }

    val configs by viewModel.shutUpConfigs
    val tileClassName = com.sameerasw.essentials.services.tiles.ShutUpTileService::class.java.name
    val addedTiles by viewModel.addedQSTiles
    val isTileAdded = addedTiles.any { it.contains(tileClassName) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.ensureShutUpTileConfig()
        viewModel.updateAddedQSTiles(context)
    }
    val addTile = { requestShutUpTile(context, tileClassName, viewModel) }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        RoundedCardContainer(
            modifier = Modifier,
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            ConfigSliderItem(
                title = stringResource(R.string.shut_up_restore_delay_title),
                value = viewModel.shutUpRestoreDelay.intValue.toFloat(),
                onValueChange = { viewModel.setShutUpRestoreDelay(it.toInt()) },
                valueRange = 2f..60f,
                increment = 1f,
                valueFormatter = { "${it.toInt()}s" },
                iconRes = R.drawable.rounded_timer_24,
                subtitle = stringResource(R.string.shut_up_restore_delay_desc),
                modifier = Modifier.highlight("shut_up_restore_delay_title", highlightKey),
            )

            RestoreModePicker(
                selectedMode = viewModel.shutUpRestoreMode.value,
                onModeSelected = { viewModel.setShutUpRestoreMode(it) },
                modifier = Modifier.highlight("shut_up_restore_delay_desc_picker", highlightKey),
            
            )

            val keyboards = remember { loadEnabledKeyboards(context) }
            var keyboardMenuOpen by remember { mutableStateOf(false) }
            val selectedKeyboard = viewModel.shutUpKeyboard.value
            Box {
                IconToggleItem(
                    iconRes = R.drawable.rounded_keyboard_24,
                    title = stringResource(R.string.shut_up_keyboard_title),
                    description = keyboards.firstOrNull { it.first == selectedKeyboard }?.second
                        ?: stringResource(R.string.shut_up_keyboard_skip),
                    showToggle = false,
                    onClick = { keyboardMenuOpen = true },
                    modifier = Modifier.highlight("shut_up_keyboard_title", highlightKey),
                )
                SegmentedDropdownMenu(
                    expanded = keyboardMenuOpen,
                    onDismissRequest = { keyboardMenuOpen = false },
                ) {
                    SegmentedDropdownMenuItem(
                        text = { TranslatableText(R.string.shut_up_keyboard_skip) },
                        onClick = {
                            keyboardMenuOpen = false
                            viewModel.setShutUpKeyboard("")
                        },
                    )
                    keyboards.forEach { (id, label) ->
                        SegmentedDropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                keyboardMenuOpen = false
                                viewModel.setShutUpKeyboard(id)
                            },
                        )
                    }
                }
            }

            FeatureCard(
                title = stringResource(R.string.shut_up_select_apps_title),
                description = stringResource(R.string.shut_up_select_apps_desc),
                iconRes = R.drawable.rounded_app_registration_24,
                isEnabled = true,
                showToggle = false,
                hasMoreSettings = true,
                onToggle = {},
                onClick = { isAppSelectionSheetOpen = true },
                modifier = Modifier.highlight("shut_up_select_apps_title", highlightKey),
            )
        }

        RoundedCardContainer(
            modifier = Modifier,
            spacing = 2.dp,
            cornerRadius = 24.dp,
        ) {
            configs.sortedBy { it.isTile }.forEach { config ->
                val appName =
                    remember(config.packageName) {
                        if (config.isTile) return@remember context.getString(R.string.shut_up_tile_config_title)
                        try {
                            val appInfo =
                                context.packageManager.getApplicationInfo(config.packageName, 0)
                            context.packageManager.getApplicationLabel(appInfo).toString()
                        } catch (e: Exception) {
                            config.packageName
                        }
                    }

                val appIconPainter =
                    remember(config.packageName) {
                        if (config.isTile) return@remember null
                        try {
                            val drawable = context.packageManager.getApplicationIcon(config.packageName)
                            androidx.compose.ui.graphics.painter.BitmapPainter(
                                AppUtil.drawableToBitmap(drawable).asImageBitmap(),
                            )
                        } catch (e: Exception) {
                            null
                        }
                    }

                FeatureCard(
                    title = appName,
                    description = if (config.isTile) null else config.packageName,
                    isEnabled = true,
                    onToggle = {},
                    onClick = { selectedConfigForEditing = config },
                    iconRes =
                        when {
                            config.isTile -> R.drawable.rounded_health_and_safety_24
                            appIconPainter == null -> R.drawable.rounded_help_24
                            else -> null
                        },
                    iconPainter = appIconPainter,
                    showToggle = false,
                    hasMoreSettings = true,
                    customTrailingContent = if (config.isTile && isTileAdded) null else {
                        {
                        IconButton(
                            onClick = {
                                if (config.isTile) addTile() else viewModel.createShutUpShortcut(context, config)
                            },
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.rounded_add_24),
                                contentDescription = stringResource(R.string.action_create_shortcut),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        }
                    },
                    additionalMenuItems = if (config.isTile) null else { onDismiss ->
                        SegmentedDropdownMenuItem(
                            text = { TranslatableText(R.string.action_remove) },
                            onClick = {
                                onDismiss()
                                viewModel.removeShutUpConfig(config.packageName)
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.rounded_delete_24),
                                    contentDescription = null,
                                )
                            },
                        )
                    },
                )
            }
        }

        TranslatableText(
            stringResId = R.string.shut_up_description,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (isAppSelectionSheetOpen) {
            AppSelectionSheet(
                onDismissRequest = { isAppSelectionSheetOpen = false },
                onLoadApps = { ctx ->
                    viewModel.shutUpConfigs.value.map { AppSelection(it.packageName, true) }
                },
                onSaveApps = { ctx, apps -> viewModel.saveShutUpSelectedApps(ctx, apps) },
            )
        }

        if (selectedConfigForEditing != null) {
            val frozenApps = remember { viewModel.loadFreezeSelectedApps(context) }
            val isFrozen =
                remember(selectedConfigForEditing) {
                    frozenApps.any { it.packageName == selectedConfigForEditing?.packageName }
                }

            ShutUpPerAppSettingsSheet(
                onDismissRequest = { selectedConfigForEditing = null },
                config =
                    configs.find { it.packageName == selectedConfigForEditing?.packageName }
                        ?: selectedConfigForEditing!!,
                onConfigChanged = { viewModel.updateShutUpConfig(it) },
                onCreateShortcut = { viewModel.createShutUpShortcut(context, it) },
                isFrozen = isFrozen,
                isTileAdded = isTileAdded,
                onAddTile = addTile,
                viewModel = viewModel,
            )
        }
    }
}

private fun requestShutUpTile(
    context: android.content.Context,
    tileClassName: String,
    viewModel: MainViewModel,
) {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
        android.widget.Toast
            .makeText(context, context.getString(R.string.qs_tile_requires_android_13), android.widget.Toast.LENGTH_SHORT)
            .show()
        return
    }
    val serviceClass = com.sameerasw.essentials.services.tiles.ShutUpTileService::class.java
    context.getSystemService(android.app.StatusBarManager::class.java).requestAddTileService(
        android.content.ComponentName(context, serviceClass),
        context.getString(R.string.feat_shut_up_title),
        android.graphics.drawable.Icon.createWithResource(context, R.drawable.rounded_health_and_safety_24),
        context.mainExecutor,
    ) { result ->
        if (result == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
            result == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
        ) {
            context.getSharedPreferences("essentials_prefs", android.content.Context.MODE_PRIVATE)
                .edit()
                .putBoolean("${tileClassName}_is_added", true)
                .apply()
            viewModel.addedQSTiles.value = viewModel.addedQSTiles.value + tileClassName
        }
        if (result == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
            android.widget.Toast
                .makeText(context, context.getString(R.string.qs_tile_already_added), android.widget.Toast.LENGTH_SHORT)
                .show()
        }
    }
}

private fun loadEnabledKeyboards(context: android.content.Context): List<Pair<String, String>> =
    try {
        val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.enabledInputMethodList.map { it.id to it.loadLabel(context.packageManager).toString() }
    } catch (_: Exception) {
        emptyList()
    }
