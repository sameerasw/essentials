/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Core Components
 * File: NotificationReportBottomSheet.kt
 * Description: Bottom sheet to pick notifications and media sessions and copy their raw data.
 */

package com.sameerasw.essentials.ui.core.sheets

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.theme.Shapes
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.NotificationReportUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationReportBottomSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val entries = remember { NotificationReportUtil.collect(context) }
    var selected by remember { mutableStateOf(emptySet<String>()) }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.notification_report_title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TranslatableText(
                stringResId = R.string.notification_report_privacy_notice,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.large)
                        .padding(16.dp),
            )

            when {
                entries == null -> TranslatableText(R.string.notification_report_unavailable)
                entries.isEmpty() -> TranslatableText(R.string.notification_report_empty)
                else -> {
                    val (media, notifications) = entries.partition { it.isMedia }
                    listOf(
                        R.string.notification_report_media to media,
                        R.string.notification_report_notifications to notifications,
                    ).filter { it.second.isNotEmpty() }.forEach { (titleRes, section) ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TranslatableText(
                                stringResId = titleRes,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp),
                            )
                            RoundedCardContainer {
                                section.forEach { entry ->
                                    val isSelected = entry.id in selected
                                    ReportEntryRow(entry, isSelected) {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        selected = if (isSelected) selected - entry.id else selected + entry.id
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            val report = NotificationReportUtil.buildReport(entries.filter { it.id in selected })
                            if (copyReport(context, report)) {
                                Toast.makeText(context, context.getString(R.string.notification_report_copied), Toast.LENGTH_SHORT).show()
                                onDismissRequest()
                            } else {
                                Toast.makeText(context, context.getString(R.string.notification_report_too_large), Toast.LENGTH_LONG).show()
                            }
                        },
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TranslatableText(R.string.notification_report_copy)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportEntryRow(
    entry: NotificationReportUtil.Entry,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceBright, Shapes.extraSmall)
                .clickable(onClick = onClick)
                .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.appName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (entry.summary.isNotBlank()) {
                Text(
                    text = entry.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Checkbox(checked = isSelected, onCheckedChange = null)
    }
}

private fun copyReport(
    context: Context,
    report: String,
): Boolean =
    runCatching {
        val clip = ClipData.newPlainText("notification_report", report)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    }.isSuccess
