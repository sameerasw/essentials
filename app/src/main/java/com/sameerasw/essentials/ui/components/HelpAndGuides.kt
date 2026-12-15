/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: HelpAndGuides.kt
 * Description: UI layout element for HelpAndGuides.kt.
 */

package com.sameerasw.essentials.ui.components

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.registry.AppSettingsRegistry
import com.sameerasw.essentials.ui.modifiers.CopyLinkHost
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.ui.modifiers.linkKey
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer

data class InstructionStep(
    val instruction: String,
    val imageRes: Int,
)

data class InstructionSection(
    val key: String,
    val title: String,
    val iconRes: Int,
    val description: String? = null,
    val steps: List<InstructionStep> = emptyList(),
    val links: List<Pair<String, String>> = emptyList(), // Pair(label, url)
)

@Composable
fun HelpAndGuidesContent(highlightSetting: String? = null) {
    val sections =
        listOf(
            InstructionSection(
                key = "guide_perms",
                title = stringResource(R.string.instruction_section_perms_title),
                iconRes = R.drawable.rounded_security_24,
                steps =
                    listOf(
                        InstructionStep(
                            instruction = stringResource(R.string.instruction_step_perms_1),
                            imageRes = R.drawable.accessibility_1,
                        ),
                        InstructionStep(
                            instruction = stringResource(R.string.instruction_step_perms_2),
                            imageRes = R.drawable.accessibility_2,
                        ),
                        InstructionStep(
                            instruction = stringResource(R.string.instruction_step_perms_3),
                            imageRes = R.drawable.accessibility_3,
                        ),
                    ),
            ),
            InstructionSection(
                key = "guide_shizuku",
                title = stringResource(R.string.instruction_section_shizuku_title),
                iconRes = R.drawable.rounded_adb_24,
                description = stringResource(R.string.instruction_section_shizuku_desc),
                links =
                    listOf(
                        stringResource(R.string.perm_shizuku_title) to "https://github.com/rushiranpise/Shizuku-Next",
                        stringResource(R.string.perm_porter_title) to "https://github.com/d4rken-org/porter",
                    ),
            ),
            InstructionSection(
                key = "guide_maps",
                title = stringResource(R.string.instruction_section_maps_title),
                iconRes = R.drawable.rounded_navigation_24,
                description = stringResource(R.string.instruction_section_maps_desc),
            ),
            InstructionSection(
                key = "guide_freeze",
                title = stringResource(R.string.instruction_section_freeze_title),
                iconRes = R.drawable.rounded_mode_cool_24,
                description = stringResource(R.string.instruction_section_freeze_desc),
            ),
            InstructionSection(
                key = "guide_security",
                title = stringResource(R.string.instruction_section_security_title),
                iconRes = R.drawable.rounded_security_24,
                description = stringResource(R.string.instruction_section_security_desc),
            ),
            InstructionSection(
                key = "guide_battery_saver",
                title = stringResource(R.string.instruction_section_battery_saver_title),
                iconRes = R.drawable.rounded_battery_charging_60_24,
                description = stringResource(R.string.instruction_section_battery_saver_desc),
            ),
            InstructionSection(
                key = "guide_lighting",
                title = stringResource(R.string.instruction_section_lighting_title),
                iconRes = R.drawable.rounded_blur_linear_24,
                description = stringResource(R.string.instruction_section_lighting_desc),
            ),
            InstructionSection(
                key = "guide_button",
                title = stringResource(R.string.instruction_section_button_title),
                iconRes = R.drawable.rounded_switch_access_3_24,
                description = stringResource(R.string.instruction_section_button_desc),
            ),
            InstructionSection(
                key = "guide_flashlight",
                title = stringResource(R.string.instruction_section_flashlight_title),
                iconRes = R.drawable.rounded_flashlight_on_24,
                description = stringResource(R.string.instruction_section_flashlight_desc),
            ),
            InstructionSection(
                key = "guide_notification_snoozing",
                title = stringResource(R.string.instruction_section_notification_snoozing_title),
                iconRes = R.drawable.rounded_notifications_paused_24,
                description = stringResource(R.string.instruction_section_notification_snoozing_desc),
            ),
            InstructionSection(
                key = "guide_safe_volume",
                title = stringResource(R.string.instruction_section_safe_volume_title),
                iconRes = R.drawable.rounded_sound_detection_loud_sound_24,
                description = stringResource(R.string.instruction_section_safe_volume_desc),
            ),
            InstructionSection(
                key = "guide_genai",
                title = stringResource(R.string.instruction_section_genai_title),
                iconRes = R.drawable.rounded_auto_awesome_24,
                description = stringResource(R.string.instruction_section_genai_desc),
            ),
            InstructionSection(
                key = "guide_freezetags",
                title = stringResource(R.string.instruction_section_freezetags_title),
                iconRes = R.drawable.rounded_bookmark_24,
                description = stringResource(R.string.instruction_section_freezetags_desc),
            ),
            InstructionSection(
                key = "guide_diy",
                title = stringResource(R.string.instruction_section_diy_title),
                iconRes = R.drawable.rounded_settings_24,
                description = stringResource(R.string.instruction_section_diy_desc),
            ),
            InstructionSection(
                key = "guide_backup",
                title = stringResource(R.string.instruction_section_backup_title),
                iconRes = R.drawable.rounded_save_24,
                description = stringResource(R.string.instruction_section_backup_desc),
            ),
            InstructionSection(
                key = "guide_about",
                title = stringResource(R.string.instruction_section_about_title),
                iconRes = R.drawable.ic_stat_name,
                description = stringResource(R.string.instruction_section_about_desc),
            ),
        )

    RoundedCardContainer {
        sections.forEach { section ->
            ExpandableGuideSection(section, highlightSetting)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpandableGuideSection(
    section: InstructionSection,
    highlightSetting: String? = null,
) {
    var expanded by remember { mutableStateOf(highlightSetting == section.key) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "arrow_rotation",
    )
    val context = LocalContext.current

    val sectionModifier =
        Modifier
            .linkKey(section.key, AppSettingsRegistry.FEATURE_KEY)
            .highlight(highlightSetting == section.key)
    CopyLinkHost(modifier = sectionModifier) {
        Card(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { expanded = !expanded },
            shape = RoundedCornerShape(4.dp),
            colors =
                CardDefaults.cardColors(
                    containerColor = if (expanded) MaterialTheme.colorScheme.surfaceBright else MaterialTheme.colorScheme.surfaceContainerLow,
                ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = section.iconRes),
                                contentDescription = null,
                                tint = if (expanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.background,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    TranslatableText(
                        text = section.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )

                    Icon(
                        painter = painterResource(id = R.drawable.rounded_keyboard_arrow_down_24),
                        contentDescription =
                            if (expanded) {
                                stringResource(R.string.action_collapse)
                            } else {
                                stringResource(
                                    R.string.action_expand,
                                )
                            },
                        modifier = Modifier.rotate(rotation),
                    )
                }

                // Content
                AnimatedVisibility(visible = expanded) {
                    Column(
                        modifier =
                            Modifier
                                .padding(top = 24.dp)
                                .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (section.description != null) {
                            TranslatableText(
                                text = section.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(fraction = 0.95f),
                            )
                        }

                        if (section.steps.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                section.steps.forEachIndexed { index, step ->
                                    InstructionStepItem(
                                        stepNumber = index + 1,
                                        instruction = step.instruction,
                                        imageRes = step.imageRes,
                                    )
                                }
                            }
                        }

                        if (section.links.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(fraction = 0.95f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                section.links.forEach { (label, url) ->
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
                                            context.startActivity(intent)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.brand_github),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        TranslatableText(text = label)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstructionStepItem(
    stepNumber: Int,
    instruction: String,
    imageRes: Int,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TranslatableText(
            text = instruction,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )

        Image(
            painter = painterResource(id = imageRes),
            contentDescription =
                stringResource(
                    R.string.instruction_step_image_description,
                    stepNumber,
                ),
            modifier =
                Modifier
                    .fillMaxWidth(fraction = 0.95f)
                    .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.FillWidth,
        )
    }
}
