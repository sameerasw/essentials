/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Modifiers
 * File: LinkKeyModifier.kt
 * Description: Tags a row with its deep link key so shared components can offer "Copy link".
 */

package com.sameerasw.essentials.ui.modifiers

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.navigation.Destinations

private data class LinkKeyElement(
    val key: String,
    val featureId: String?,
) : ModifierNodeElement<LinkKeyNode>() {
    override fun create() = LinkKeyNode()

    override fun update(node: LinkKeyNode) {}
}

private class LinkKeyNode : Modifier.Node()

fun Modifier.linkKey(
    key: String,
    featureId: String? = null,
): Modifier = this.then(LinkKeyElement(key, featureId))

// Returns a copy action when the modifier was tagged via linkKey/highlight inside a linkable screen
@Composable
fun rememberCopyLinkAction(modifier: Modifier): (() -> Unit)? {
    val element = remember(modifier) { modifier.foldIn<LinkKeyElement?>(null) { found, el -> found ?: el as? LinkKeyElement } }
    val featureId = element?.featureId ?: LocalWhatsNewScope.current
    val context = LocalContext.current
    return remember<(() -> Unit)?>(element, featureId, context) {
        if (element != null && featureId != null) {
            { Destinations.copyLink(context, featureId, element.key) }
        } else {
            null
        }
    }
}

@Composable
fun CopyLinkMenuItem(onClick: () -> Unit) {
    SegmentedDropdownMenuItem(
        text = { TranslatableText(R.string.action_copy_link) },
        onClick = onClick,
        leadingIcon = {
            Icon(
                painter = painterResource(id = R.drawable.rounded_link_24),
                contentDescription = null,
            )
        },
    )
}
