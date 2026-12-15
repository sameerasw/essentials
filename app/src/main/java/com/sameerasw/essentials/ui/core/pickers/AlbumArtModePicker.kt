/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Core Components
 * File: AlbumArtModePicker.kt
 * Description: Reusable core UI component for AlbumArtModePicker.kt.
 */

package com.sameerasw.essentials.ui.core.pickers

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.modifiers.CopyLinkHost
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlbumArtModePicker(
    selectedMode: String,
    onModeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    CopyLinkHost(modifier = modifier) {
        AlbumArtModePickerContent(selectedMode = selectedMode, onModeSelected = onModeSelected)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumArtModePickerContent(
    selectedMode: String,
    onModeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modes = listOf("default", "fill")
    val icons =
        listOf(
            R.drawable.rounded_award_star_24,
            R.drawable.rounded_fullscreen_portrait_24,
        )
    val labels = listOf(stringResource(R.string.label_mode_default), stringResource(R.string.album_art_mode_fill))

    val view = LocalView.current

    RoundedCardContainer(modifier = modifier) {
        Row(
            modifier =
                Modifier
                    .background(
                        color = MaterialTheme.colorScheme.surfaceBright,
                        shape = RoundedCornerShape(MaterialTheme.shapes.extraSmall.bottomEnd),
                    ).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            val modifiers = List(modes.size) { Modifier.weight(1f) }

            modes.forEachIndexed { index, mode ->
                ToggleButton(
                    checked = selectedMode == mode,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        onModeSelected(mode)
                    },
                    modifier = modifiers[index].semantics { role = Role.RadioButton },
                    shapes =
                        when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                ) {
                    Icon(
                        painter = painterResource(id = icons[index]),
                        contentDescription = labels[index],
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}
