/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Automation
 * File: DIYScreen.kt
 * Description: UI component and settings composable for Automation feature domain.
 */

package com.sameerasw.essentials.ui.composables

import com.sameerasw.essentials.ui.core.sheets.WhatIsThisButton
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.modifiers.appMarquee
import com.sameerasw.essentials.ui.navigation.LocalOpenAutomationId
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.sameerasw.essentials.ui.components.rememberPullTitleHeaderState
import com.sameerasw.essentials.ui.components.PullTitleHeader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.diy.Automation
import com.sameerasw.essentials.domain.diy.DIYRepository
import com.sameerasw.essentials.domain.diy.State as DIYState
import com.sameerasw.essentials.domain.diy.Trigger
import com.sameerasw.essentials.ui.activities.AutomationEditorActivity
import com.sameerasw.essentials.ui.components.diy.AutomationItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.AutomationShareSheet
import com.sameerasw.essentials.ui.core.sheets.NewAutomationSheet
import com.sameerasw.essentials.ui.modifiers.scrollMotionBlur
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.DIYViewModel

@Composable
fun DIYScreen(
    modifier: Modifier = Modifier,
    viewModel: DIYViewModel = viewModel(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    showNewAutomationSheet: Boolean = false,
    onDismissNewAutomationSheet: () -> Unit = {},
    onNewAutomationClick: (() -> Unit)? = null,
    onHelpClick: (() -> Unit)? = null,
    tabNameInToolbar: Boolean = false,
) {
    val context = LocalContext.current
    val automations by viewModel.automations.collectAsState()
    val focusManager = LocalFocusManager.current

    var showGenAIPill by remember { mutableStateOf(false) }
    val genAIState by viewModel.genAIState.collectAsState()

    var shareTarget by remember { mutableStateOf<Automation?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }

    fun exitSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    LaunchedEffect(automations) {
        val ids = automations.map { it.id }.toSet()
        selectedIds = selectedIds intersect ids
        if (automations.isEmpty()) exitSelection()
    }

    BackHandler(enabled = selectionMode) { exitSelection() }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { focusManager.clearFocus() })
                    },
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.Start,
        ) {
            if (automations.isEmpty()) {
                val view = androidx.compose.ui.platform.LocalView.current
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        TranslatableText(
                            stringResId = R.string.diy_no_automations,
                        )
                        if (onNewAutomationClick != null) {
                            Spacer(modifier = Modifier.height(16.dp))
                            androidx.compose.material3.Button(
                                onClick = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    onNewAutomationClick()
                                },
                            ) {
                                TranslatableText(R.string.action_new_automation)
                            }
                        }
                    }
                }
            } else {
                val (enabledAutomations, disabledAutomations) =
                    remember(automations) {
                        automations.partition { it.isEnabled }
                    }
                val (groupedEntries, singletons) =
                    remember(enabledAutomations) {
                        val byKey = enabledAutomations.groupBy { it.groupKey() }
                        val multi = byKey.entries.filter { it.value.size >= 2 }
                        val singles = byKey.entries.filter { it.value.size == 1 }.flatMap { it.value }
                        multi to singles
                    }
                val isMotionBlurEnabled =
                    remember(context) {
                        context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
                            .getBoolean("motion_blur", false)
                    }
                val lazyListState = rememberLazyListState()
                val view = androidx.compose.ui.platform.LocalView.current
                val headerState = rememberPullTitleHeaderState()

                @Composable
                fun AutomationRow(automation: Automation) {
                    AutomationItem(
                        automation = automation,
                        onClick = {
                            context.startActivity(
                                AutomationEditorActivity.createIntent(
                                    context,
                                    automation.id,
                                ),
                            )
                        },
                        onDelete = {
                            viewModel.deleteAutomation(automation.id)
                        },
                        onToggle = {
                            viewModel.toggleAutomation(automation.id)
                        },
                        onTest = {
                            viewModel.testAutomation(automation)
                        },
                        onShare = { shareTarget = automation },
                        selectionMode = selectionMode,
                        selected = automation.id in selectedIds,
                        isOpen = automation.id == LocalOpenAutomationId.current,
                        onSelectedChange = { checked ->
                            selectionMode = true
                            selectedIds =
                                if (checked) selectedIds + automation.id else selectedIds - automation.id
                        },
                    )
                }

                LazyColumn(
                    state = lazyListState,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .nestedScroll(headerState.nestedScrollConnection)
                            .scrollMotionBlur(lazyListState, enabled = isMotionBlurEnabled),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding =
                        PaddingValues(
                            top = contentPadding.calculateTopPadding(),
                            bottom = contentPadding.calculateBottomPadding(),
                            start = 16.dp,
                            end = 16.dp,
                        ),
                ) {
                    item {
                        Column {
                            PullTitleHeader(
                                title = stringResource(if (tabNameInToolbar) R.string.automation_channel_name else R.string.tab_diy),
                                state = headerState,
                                caption = if (tabNameInToolbar) null else stringResource(R.string.diy_header_caption),
                                tab = DIYTabs.DIY,
                            )
                            AnimatedVisibility(
                                visible = selectionMode,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                val selected = automations.filter { it.id in selectedIds }
                                val hasEnabled = selected.any { it.isEnabled }
                                val hasDisabled = selected.any { !it.isEnabled }
                                Column(
                                    modifier = Modifier.padding(top = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TranslatableText(
                                        stringResId = R.string.diy_selected_count,
                                        formatArgs = listOf(selected.size),
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(start = 16.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SelectionActionButton(
                                            icon = R.drawable.rounded_close_24,
                                            text = stringResource(R.string.action_cancel),
                                            outlined = true,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            HapticUtil.performVirtualKeyHaptic(view)
                                            exitSelection()
                                        }
                                        if (hasEnabled) {
                                            SelectionActionButton(
                                                icon = R.drawable.rounded_do_not_disturb_on_24,
                                                text = stringResource(R.string.action_disable),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                HapticUtil.performVirtualKeyHaptic(view)
                                                viewModel.setAutomationsEnabled(selectedIds, false)
                                            }
                                        }
                                        if (hasDisabled) {
                                            SelectionActionButton(
                                                icon = R.drawable.rounded_check_24,
                                                text = stringResource(R.string.action_enable),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                HapticUtil.performVirtualKeyHaptic(view)
                                                viewModel.setAutomationsEnabled(selectedIds, true)
                                            }
                                        }
                                        SelectionActionButton(
                                            icon = R.drawable.rounded_delete_24,
                                            text = stringResource(R.string.action_delete),
                                            enabled = selected.isNotEmpty(),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            HapticUtil.performVirtualKeyHaptic(view)
                                            viewModel.deleteAutomations(selectedIds)
                                            exitSelection()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (enabledAutomations.isNotEmpty()) {
                        items(
                            items = groupedEntries,
                            key = { "group_${it.key.id}" },
                        ) { (groupKey, groupItems) ->
                            val openId = LocalOpenAutomationId.current
                            var isGroupExpanded by rememberSaveable(groupKey.id) {
                                mutableStateOf(false)
                            }
                            LaunchedEffect(openId) {
                                if (openId != null && groupItems.any { it.id == openId }) {
                                    isGroupExpanded = true
                                }
                            }
                            val chevronRotation by animateFloatAsState(
                                targetValue = if (isGroupExpanded) 180f else 0f,
                                label = "group_chevron_${groupKey.id}",
                            )
                            val selectedInGroup = groupItems.count { it.id in selectedIds }

                            RoundedCardContainer {
                                Card(
                                    colors =
                                        CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceBright,
                                        ),
                                    shape = MaterialTheme.shapes.extraSmall,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                HapticUtil.performUIHaptic(view)
                                                isGroupExpanded = !isGroupExpanded
                                            },
                                ) {
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(14.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(id = groupKey.iconRes),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier =
                                                    Modifier
                                                        .padding(10.dp)
                                                        .size(20.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(groupKey.titleRes),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (selectedInGroup > 0) {
                                                TranslatableText(
                                                    stringResId = R.string.diy_selected_count,
                                                    formatArgs = listOf(selectedInGroup),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(12.dp),
                                        ) {
                                            Text(
                                                text = groupItems.size.toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                        Icon(
                                            painter = painterResource(id = R.drawable.rounded_keyboard_arrow_down_24),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                                        )
                                    }
                                }

                                AnimatedVisibility(
                                    visible = isGroupExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    RoundedCardContainer(cornerRadius = 0.dp) {
                                        groupItems.forEach { automation ->
                                            AutomationRow(automation)
                                        }
                                    }
                                }
                            }
                        }

                        if (singletons.isNotEmpty()) {
                            item(key = "enabled_singletons") {
                                RoundedCardContainer {
                                    singletons.forEach { automation ->
                                        AutomationRow(automation)
                                    }
                                }
                            }
                        }
                    }

                    if (disabledAutomations.isNotEmpty()) {
                        item {
                            var isDisabledExpanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                            val chevronRotation by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (isDisabledExpanded) 180f else 0f,
                                label = "disabled_chevron",
                            )
                            Column {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.extraLarge)
                                            .clickable {
                                                HapticUtil.performUIHaptic(view)
                                                isDisabledExpanded = !isDisabledExpanded
                                            }.padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.label_disabled)} (${disabledAutomations.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        painter = painterResource(id = R.drawable.rounded_keyboard_arrow_down_24),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                                    )
                                }
                                AnimatedVisibility(
                                    visible = isDisabledExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    RoundedCardContainer(modifier = Modifier.padding(top = 8.dp)) {
                                        disabledAutomations.forEach { automation ->
                                            AutomationRow(automation)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    onHelpClick?.let { help ->
                        item { WhatIsThisButton(onClick = help, modifier = Modifier.padding(top = 8.dp)) }
                    }
                }
            }
        }

        shareTarget?.let { target ->
            AutomationShareSheet(automation = target, onDismissRequest = { shareTarget = null })
        }

        if (showNewAutomationSheet) {
            NewAutomationSheet(
                onDismiss = onDismissNewAutomationSheet,
                onOptionSelected = { type ->
                    onDismissNewAutomationSheet()
                    context.startActivity(AutomationEditorActivity.createIntent(context, type))
                },
                onAIDescribeRequested = {
                    showGenAIPill = true
                },
                isGenAILoading = genAIState is com.sameerasw.essentials.viewmodels.GenAIState.Loading,
            )
        }

        if (showGenAIPill) {
            val currentResult =
                (genAIState as? com.sameerasw.essentials.viewmodels.GenAIState.Success)?.result
            com.sameerasw.essentials.ui.components.genai.GenAIFloatingPill(
                onSend = { prompt ->
                    viewModel.requestGenAISuggestion(prompt, context)
                },
                onDismiss = {
                    showGenAIPill = false
                    viewModel.dismissGenAISuggestion()
                },
                onConfirm = { result ->
                    viewModel.confirmGenAISuggestion(result)
                    showGenAIPill = false
                },
                onEdit = { result ->
                    DIYRepository.draft = result.automation
                    showGenAIPill = false
                    viewModel.dismissGenAISuggestion()
                    context.startActivity(AutomationEditorActivity.createIntent(context, result.automation.id))
                },
                onReset = {
                    viewModel.dismissGenAISuggestion()
                },
                isLoading = genAIState is com.sameerasw.essentials.viewmodels.GenAIState.Loading,
                result = currentResult,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        when (val state = genAIState) {
            is com.sameerasw.essentials.viewmodels.GenAIState.Error -> {
                androidx.compose.runtime.LaunchedEffect(state) {
                    android.widget.Toast
                        .makeText(
                            context,
                            state.message,
                            android.widget.Toast.LENGTH_LONG,
                        ).show()
                    viewModel.dismissGenAISuggestion()
                }
            }

            else -> {}
        }
    }
}

@Composable
internal fun SelectionActionButton(
    icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val content: @Composable () -> Unit = {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
        )
        Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
        Text(
            text = text,
            maxLines = 1,
            modifier = Modifier.appMarquee(),
        )
    }
    if (outlined) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) { content() }
    } else {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) { content() }
    }
}

private data class AutomationGroupKey(
    val id: String,
    @StringRes val titleRes: Int,
    @DrawableRes val iconRes: Int,
)

private fun Automation.groupKey(): AutomationGroupKey =
    when (type) {
        Automation.Type.TRIGGER -> {
            val t = trigger
            AutomationGroupKey(
                id = "trigger:${t?.let { it::class.simpleName } ?: "unknown"}:${(t as? Trigger.SystemMetric)?.metric?.name.orEmpty()}",
                titleRes = t?.title ?: R.string.diy_create_trigger_title,
                iconRes = t?.icon ?: R.drawable.rounded_do_not_disturb_on_24,
            )
        }

        Automation.Type.STATE -> {
            val s = state
            AutomationGroupKey(
                id = "state:${s?.let { it::class.simpleName } ?: "unknown"}:${(s as? DIYState.SystemMetric)?.metric?.name.orEmpty()}",
                titleRes = s?.title ?: R.string.diy_create_state_title,
                iconRes = s?.icon ?: R.drawable.rounded_do_not_disturb_on_24,
            )
        }

        Automation.Type.APP ->
            AutomationGroupKey(
                id = "app",
                titleRes = R.string.diy_create_app_title,
                iconRes = R.drawable.rounded_apps_24,
            )

        Automation.Type.ACTION_SHORTCUT ->
            AutomationGroupKey(
                id = "action_shortcut",
                titleRes = R.string.diy_create_action_shortcut_title,
                iconRes = R.drawable.rounded_rocket_launch_24,
            )

        Automation.Type.ACCESSIBILITY_SHORTCUT,
        Automation.Type.ACCESSIBILITY_SHORTCUT_1,
        Automation.Type.ACCESSIBILITY_SHORTCUT_2,
        Automation.Type.ACCESSIBILITY_SHORTCUT_3,
        ->
            AutomationGroupKey(
                id = "accessibility_shortcut",
                titleRes = R.string.diy_trigger_accessibility_button,
                iconRes = R.drawable.rounded_circle_24,
            )

        Automation.Type.PIXEL_SEARCHBAR ->
            AutomationGroupKey(
                id = "pixel_searchbar",
                titleRes = R.string.diy_create_pixel_searchbar_title,
                iconRes = R.drawable.rounded_search_24,
            )
    }
