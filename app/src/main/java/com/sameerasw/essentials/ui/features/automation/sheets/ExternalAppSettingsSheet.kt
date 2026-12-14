/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Automation
 * File: ExternalAppSettingsSheet.kt
 * Description: Picks another app's shortcut or a broadcast to send.
 */

package com.sameerasw.essentials.ui.features.automation.sheets

import android.content.Intent
import android.content.pm.ActivityInfo
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toBitmap
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.utils.HapticUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExternalAppSettingsSheet(
    initialAction: Action.ExternalApp,
    onDismiss: () -> Unit,
    onSave: (Action.ExternalApp) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var mode by remember { mutableStateOf(initialAction.mode) }
    var broadcastAction by remember { mutableStateOf(initialAction.broadcastAction) }
    var broadcastPackage by remember {
        mutableStateOf(if (initialAction.mode == Action.ExternalAppMode.BROADCAST) initialAction.packageName else "")
    }
    var pickedPackage by remember { mutableStateOf("") }

    val providers by produceState<List<ShortcutProvider>?>(null) {
        value =
            withContext(Dispatchers.IO) {
                val pm = context.packageManager
                pm
                    .queryIntentActivities(Intent(Intent.ACTION_CREATE_SHORTCUT), 0)
                    .map { it.activityInfo }
                    .filter { it.exported && it.packageName != context.packageName }
                    .map { ShortcutProvider(it, it.loadLabel(pm).toString()) }
                    .sortedBy { it.label.lowercase() }
            }
    }

    val unsupported = stringResource(R.string.diy_external_unsupported)
    val shortcutLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val data = result.data ?: return@rememberLauncherForActivityResult
            val shortcut = IntentCompat.getParcelableExtra(data, Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java)
            if (shortcut == null) {
                Toast.makeText(context, unsupported, Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            onSave(
                Action.ExternalApp(
                    mode = Action.ExternalAppMode.SHORTCUT,
                    label = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME).orEmpty(),
                    packageName = pickedPackage,
                    intentUri = shortcut.toUri(Intent.URI_INTENT_SCHEME),
                ),
            )
        }

    EssentialsBottomSheet(onDismissRequest = onDismiss, scrollState = rememberScrollState()) {
        Column(
            modifier =
                Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.diy_action_external_app,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            val modeLabels =
                mapOf(
                    Action.ExternalAppMode.SHORTCUT to stringResource(R.string.diy_external_shortcut),
                    Action.ExternalAppMode.BROADCAST to stringResource(R.string.diy_external_broadcast),
                )

            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                SegmentedPicker(
                    items = Action.ExternalAppMode.entries,
                    selectedItem = mode,
                    onItemSelected = { mode = it },
                    labelProvider = { modeLabels[it].orEmpty() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (mode == Action.ExternalAppMode.SHORTCUT) {
                val items = providers
                if (items == null) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                } else {
                    RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                        items.forEach { provider ->
                            ShortcutProviderItem(provider) {
                                HapticUtil.performVirtualKeyHaptic(view)
                                pickedPackage = provider.info.packageName
                                val configure =
                                    Intent(Intent.ACTION_CREATE_SHORTCUT)
                                        .setClassName(provider.info.packageName, provider.info.name)
                                runCatching { shortcutLauncher.launch(configure) }
                                    .onFailure { Toast.makeText(context, unsupported, Toast.LENGTH_SHORT).show() }
                            }
                        }
                    }
                }
            } else {
                RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                    IntentField(broadcastAction, stringResource(R.string.diy_external_broadcast_action)) { broadcastAction = it }
                    IntentField(broadcastPackage, stringResource(R.string.diy_external_broadcast_package)) { broadcastPackage = it }
                }

                Button(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        onSave(
                            Action.ExternalApp(
                                mode = Action.ExternalAppMode.BROADCAST,
                                packageName = broadcastPackage.trim(),
                                broadcastAction = broadcastAction.trim(),
                            ),
                        )
                    },
                    enabled = broadcastAction.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TranslatableText(R.string.action_save)
                }
            }
        }
    }
}

private class ShortcutProvider(
    val info: ActivityInfo,
    val label: String,
)

@Composable
private fun ShortcutProviderItem(
    provider: ShortcutProvider,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val icon =
        remember(provider) {
            provider.info.loadIcon(context.packageManager).toBitmap(96, 96).asImageBitmap()
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                .clickable(onClick = onClick)
                .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(32.dp))
        Text(text = provider.label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun IntentField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                .padding(12.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
