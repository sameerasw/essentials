/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: WearOS Companion
 * File: WatchSettingsUI.kt
 * Description: Composable screen for Smartwatch sync and remote lock options.
 */

package com.sameerasw.essentials.ui.features.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.WearUpdateManager
import com.sameerasw.essentials.viewmodels.WatchViewModel

@Composable
fun WatchSettingsUI(
    viewModel: WatchViewModel,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val view = LocalView.current
    val context = LocalContext.current
    val isWatchDetected = viewModel.isWatchDetected.value
    val connectedWatchName = viewModel.connectedWatchName.value

    val isWearUpdateRequired = viewModel.isWearUpdateRequired.value
    val wearUpdate by WearUpdateManager.available.collectAsState()
    var showUpdateSheet by remember { mutableStateOf(false) }

    if (showUpdateSheet) {
        WatchUpdateSheet(onDismissRequest = { showUpdateSheet = false })
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
    ) {
        if (isWatchDetected) {
            if (!viewModel.isUnlinked.value) WatchUpdateCard(modifier = Modifier.padding(bottom = 18.dp))

            RoundedCardContainer(
                modifier =
                    Modifier
                        .padding(bottom = 18.dp)
                        .fillMaxWidth(),
                cornerRadius = 24.dp,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceBright)
                            .clickable(enabled = !viewModel.isUnlinked.value) {
                                HapticUtil.performUIHaptic(view)
                                android.widget.Toast
                                    .makeText(
                                        context,
                                        context.getString(R.string.watch_syncing),
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                com.sameerasw.essentials.services.DeviceInfoSyncManager.forceSync(
                                    context,
                                )
                                com.sameerasw.essentials.services.CalendarSyncManager
                                    .forceSync(context)
                            }.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(100.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                                    shape = CircleShape,
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.rounded_watch_24),
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = connectedWatchName ?: stringResource(R.string.watch_unknown_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    TranslatableText(
                        stringResId = if (viewModel.isUnlinked.value) R.string.watch_unlinked_status else R.string.watch_connected_status,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    if (!viewModel.isUnlinked.value && isWearUpdateRequired && wearUpdate?.isUpdateAvailable != true) {
                        Spacer(modifier = Modifier.height(16.dp))
                        RoundedCardContainer(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .background(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(12.dp),
                                    ),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                TranslatableText(
                                    stringResId = R.string.watch_update_required_title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                TranslatableText(
                                    stringResId = R.string.watch_update_required_desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        HapticUtil.performUIHaptic(view)
                                        showUpdateSheet = true
                                    },
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError,
                                        ),
                                ) {
                                    TranslatableText(stringResId = R.string.watch_update_action)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            RoundedCardContainer(
                modifier =
                    Modifier
                        .padding(bottom = 18.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(24.dp),
                        ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    TranslatableText(
                        stringResId = R.string.watch_no_companion_title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    TranslatableText(
                        stringResId = R.string.watch_no_companion_desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                    Button(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            uriHandler.openUri("http://github.com/sameerasw/essentials-wear/releases/latest")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onPrimary,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.rounded_download_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TranslatableText(R.string.action_download_from_github)
                    }
                }
            }
        }
    }
}
