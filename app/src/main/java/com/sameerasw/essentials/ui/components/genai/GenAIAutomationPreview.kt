/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: GenAIAutomationPreview.kt
 * Description: Shows exactly what an AI suggested automation will save.
 */

package com.sameerasw.essentials.ui.components.genai

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.Automation
import com.sameerasw.essentials.domain.diy.DIYShareManager
import com.sameerasw.essentials.domain.genai.AutomationCatalog
import com.sameerasw.essentials.domain.genai.BuildResult
import com.sameerasw.essentials.domain.genai.Problem
import com.sameerasw.essentials.ui.components.diy.ActionItem
import com.sameerasw.essentials.ui.components.diy.automationSummary
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer

@Composable
fun GenAIAutomationPreview(
    result: BuildResult,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val automation = result.automation
    val missingPermissions = remember(automation) { DIYShareManager.missingPermissions(context, automation) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WhenCard(automation)

        if (automation.type == Automation.Type.TRIGGER) {
            ActionGroup(null, automation.actionList)
        } else {
            ActionGroup(R.string.diy_in_action_label, automation.entryActionList)
            ActionGroup(R.string.diy_out_action_label, automation.exitActionList)
        }

        val notes =
            buildList {
                result.problems.forEach { add(problemText(context, it)) }
                if (!result.canCreate) add(context.getString(R.string.genai_incomplete_hint))
                if (missingPermissions.isNotEmpty()) {
                    val names = missingPermissions.joinToString { context.getString(it.titleRes) }
                    add(context.getString(R.string.genai_saved_disabled, names))
                }
            }
        if (notes.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    notes.forEach {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhenCard(automation: Automation) {
    val icon =
        when (automation.type) {
            Automation.Type.APP -> R.drawable.rounded_apps_24
            Automation.Type.STATE -> automation.state?.icon
            else -> automation.trigger?.icon
        } ?: return
    val title =
        when (automation.type) {
            Automation.Type.APP -> R.string.diy_create_app_title
            Automation.Type.STATE -> automation.state?.title
            else -> automation.trigger?.title
        } ?: return

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                automationSummary(automation)?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionGroup(
    label: Int?,
    actions: List<Action>,
) {
    if (actions.isEmpty()) return
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        label?.let {
            Text(
                text = stringResource(it),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        RoundedCardContainer(cornerRadius = 18.dp) {
            actions.forEach { action ->
                ActionItem(action = action, detail = remember(action) { actionDetail(context, action) })
            }
        }
    }
}

private fun problemText(
    context: Context,
    problem: Problem,
): String =
    when (problem) {
        is Problem.UnknownId -> context.getString(R.string.genai_problem_unsupported, problem.id)
        is Problem.Unsupported -> context.getString(R.string.genai_problem_unsupported, problem.text)
        is Problem.NameNotFound -> context.getString(R.string.genai_problem_name_not_found, problem.name)
        is Problem.MissingValue -> context.getString(R.string.genai_problem_missing_value, titleOf(context, problem.id))
        Problem.DismissNeedsNotification -> context.getString(R.string.genai_problem_dismiss)
        Problem.MissingTrigger -> context.getString(R.string.genai_problem_missing_trigger)
        Problem.MissingState -> context.getString(R.string.genai_problem_missing_state)
        Problem.MissingApps -> context.getString(R.string.genai_problem_missing_apps)
        Problem.MissingActions -> context.getString(R.string.genai_problem_missing_actions)
    }

private fun titleOf(
    context: Context,
    id: String,
): String {
    val entries = AutomationCatalog.triggers + AutomationCatalog.states + AutomationCatalog.actions
    val type = entries.find { it.id == id }?.type ?: return id
    val title =
        when (id) {
            "Schedule" -> R.string.diy_trigger_schedule
            "NotificationReceived" -> R.string.diy_trigger_notification_received
            "TimePeriod" -> R.string.diy_state_time_period
            "BatteryRange", "BatteryLevelReaches" -> R.string.diy_metric_battery_level
            "Wait" -> R.string.diy_action_wait
            "SendNotification" -> R.string.diy_action_send_notification
            "SoundMode" -> R.string.diy_action_sound_mode
            "SetVolume" -> R.string.diy_action_set_volume
            "DimWallpaper" -> R.string.diy_action_dim_wallpaper
            "DeviceEffects" -> R.string.diy_action_device_effects
            "SetChargingMode" -> R.string.diy_action_set_charging_mode
            "SetMode" -> R.string.diy_action_set_mode
            "OpenApp" -> R.string.diy_action_open_app
            "FreezeApps" -> R.string.diy_action_freeze_apps
            "UnfreezeApps" -> R.string.diy_action_unfreeze_apps
            "FreezeTag", "UnfreezeTag" -> R.string.diy_action_freeze_tag
            "Keyboard" -> R.string.diy_set_keyboard_title
            else -> null
        }
    return title?.let(context::getString) ?: type.simpleName ?: id
}
