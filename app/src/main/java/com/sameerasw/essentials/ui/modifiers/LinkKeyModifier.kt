/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Modifiers
 * File: LinkKeyModifier.kt
 * Description: Tags a row with its deep link key so shared components can offer "Copy link".
 */

package com.sameerasw.essentials.ui.modifiers

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.deeplink.DeepLinkTarget
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenu
import com.sameerasw.essentials.ui.components.menus.SegmentedDropdownMenuItem
import com.sameerasw.essentials.ui.navigation.Destinations
import com.sameerasw.essentials.utils.HapticUtil

private data class LinkKeyElement(
    val key: String,
    val featureId: String?,
) : ModifierNodeElement<LinkKeyNode>() {
    override fun create() = LinkKeyNode()

    override fun update(node: LinkKeyNode) {}
}

private class LinkKeyNode : Modifier.Node()

private data class LinkTargetElement(
    val target: DeepLinkTarget,
) : ModifierNodeElement<LinkTargetNode>() {
    override fun create() = LinkTargetNode()

    override fun update(node: LinkTargetNode) {}
}

private class LinkTargetNode : Modifier.Node()

fun Modifier.linkTarget(target: DeepLinkTarget): Modifier = this.then(LinkTargetElement(target))

fun Modifier.linkKey(
    key: String,
    featureId: String? = null,
): Modifier = this.then(LinkKeyElement(key, featureId))

// Returns a copy action when the modifier was tagged via linkKey/highlight inside a linkable screen
@Composable
fun rememberCopyLinkAction(modifier: Modifier): (() -> Unit)? {
    val target = remember(modifier) { modifier.foldIn<LinkTargetElement?>(null) { found, el -> found ?: el as? LinkTargetElement }?.target }
    val element = remember(modifier) { modifier.foldIn<LinkKeyElement?>(null) { found, el -> found ?: el as? LinkKeyElement } }
    val featureId = element?.featureId ?: LocalWhatsNewScope.current
    val context = LocalContext.current
    return remember<(() -> Unit)?>(target, element, featureId, context) {
        when {
            target != null -> {
                { Destinations.copyLink(context, target) }
            }
            element != null && featureId != null -> {
                { Destinations.copyLink(context, featureId, element.key) }
            }
            else -> null
        }
    }
}

@Composable
fun CopyLinkHost(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val copyLinkAction = rememberCopyLinkAction(modifier)
    val view = LocalView.current
    var showMenu by remember { mutableStateOf(false) }
    Box(
        propagateMinConstraints = true,
        modifier =
            if (copyLinkAction != null) {
                modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        try {
                            withTimeout(viewConfiguration.longPressTimeoutMillis) {
                                waitForUpOrCancellation(PointerEventPass.Initial)
                            }
                        } catch (_: PointerEventTimeoutCancellationException) {
                            HapticUtil.performVirtualKeyHaptic(view)
                            showMenu = true
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                }
            } else {
                modifier
            },
    ) {
        content()
        if (copyLinkAction != null) {
            SegmentedDropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
            ) {
                CopyLinkMenuItem {
                    showMenu = false
                    copyLinkAction()
                }
            }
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
