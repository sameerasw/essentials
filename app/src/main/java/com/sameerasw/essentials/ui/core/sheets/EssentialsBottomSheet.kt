/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Core Components
 * File: EssentialsBottomSheet.kt
 * Description: Reusable core UI component for EssentialsBottomSheet.kt.
 */

package com.sameerasw.essentials.ui.core.sheets

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.ui.modifiers.BlurDirection
import com.sameerasw.essentials.ui.modifiers.progressiveBlur

object EssentialsBottomSheetDefaults {
    val TopInset = 48.dp

    @Composable
    fun contentPadding(
        start: Dp = 0.dp,
        end: Dp = 0.dp,
        top: Dp = 0.dp,
        bottom: Dp = 0.dp,
    ): PaddingValues =
        PaddingValues(
            start = start,
            end = end,
            top = TopInset + top,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + bottom,
        )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EssentialsBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    edgeToEdge: Boolean = false,
    scrollState: ScrollState? = null,
    insetContent: Boolean = true,
    maxContentHeight: Dp = Dp.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = containerColor,
        scrimColor = scrimColor,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier.statusBarsPadding(),
    ) {
        val density = LocalDensity.current
        val fadePx = with(density) { SHEET_TOP_FADE.toPx() }
        val blurHeightPx = with(density) { SHEET_TOP_BLUR_HEIGHT.toPx() }
        val blurRadiusPx = with(density) { SHEET_TOP_BLUR.toPx() }
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxContentHeight)
                        .then(
                            if (dragHandle != null) {
                                Modifier
                                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = fadePx),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }.progressiveBlur(
                                        blurRadius = blurRadiusPx,
                                        height = blurHeightPx,
                                        direction = BlurDirection.TOP,
                                        showGradientOverlay = false,
                                    )
                            } else {
                                Modifier
                            },
                        ).then(if (scrollState != null) Modifier.verticalScroll(scrollState) else Modifier)
                        .imePadding(),
            ) {
                if (insetContent && dragHandle != null) Spacer(modifier = Modifier.height(EssentialsBottomSheetDefaults.TopInset))
                content()
                if (insetContent && !edgeToEdge) {
                    Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
            if (dragHandle != null) {
                Box(modifier = Modifier.align(Alignment.TopCenter)) { dragHandle() }
            }
        }
    }
}

private val SHEET_TOP_FADE = 12.dp
private val SHEET_TOP_BLUR_HEIGHT = 28.dp
private val SHEET_TOP_BLUR = 12.dp
