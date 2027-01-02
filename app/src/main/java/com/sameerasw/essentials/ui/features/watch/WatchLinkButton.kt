/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: WearOS Companion
 * File: WatchLinkButton.kt
 * Description: Unlink and link watch button with confirmation and authentication.
 */

package com.sameerasw.essentials.ui.features.watch

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.utils.BiometricHelper
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.WatchViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchLinkButton(
    viewModel: WatchViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isUnlinked = viewModel.isUnlinked.value
    var showSheet by remember { mutableStateOf(false) }

    if (!isUnlinked && !viewModel.isWatchDetected.value && !viewModel.hasPairedWatch.value) return

    if (isUnlinked) {
        Button(
            onClick = {
                HapticUtil.performUIHaptic(view)
                authenticate(context, context.getString(R.string.watch_link)) { viewModel.setUnlinked(context, false) }
            },
            modifier = modifier.fillMaxWidth(),
        ) {
            TranslatableText(R.string.watch_link)
        }
    } else {
        OutlinedButton(
            onClick = {
                HapticUtil.performUIHaptic(view)
                showSheet = true
            },
            modifier = modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            TranslatableText(R.string.watch_unlink)
        }
    }

    if (showSheet) {
        EssentialsBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.watch_unlink_sheet_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                TranslatableText(
                    stringResId = R.string.watch_unlink_sheet_desc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            showSheet = false
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        TranslatableText(R.string.action_cancel)
                    }
                    Button(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            authenticate(context, context.getString(R.string.watch_unlink)) {
                                showSheet = false
                                viewModel.setUnlinked(context, true)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                    ) {
                        TranslatableText(R.string.watch_unlink)
                    }
                }
            }
        }
    }
}

private fun authenticate(
    context: Context,
    title: String,
    onSuccess: () -> Unit,
) {
    val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<FragmentActivity>().firstOrNull()
    val canAuthenticate =
        BiometricManager.from(context).canAuthenticate(BiometricHelper.allowedAuthenticators(context)) == BiometricManager.BIOMETRIC_SUCCESS
    if (activity == null || !canAuthenticate) {
        onSuccess()
    } else {
        BiometricHelper.showBiometricPrompt(activity = activity, title = title, onSuccess = onSuccess)
    }
}
