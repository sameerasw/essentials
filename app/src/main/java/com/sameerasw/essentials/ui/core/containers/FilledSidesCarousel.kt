/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Core UI Containers
 * File: FilledSidesCarousel.kt
 * Description: Full-width paged carousel with rounded filled pages and swipe haptics, shared by the DIY editor and App Ops.
 */

package com.sameerasw.essentials.ui.core.containers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.carousel.CarouselState
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilledSidesCarousel(
    state: CarouselState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(index: Int) -> Unit,
) {
    val view = LocalView.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp

    val nestedScrollConnection =
        remember {
            object : NestedScrollConnection {
                var accumulatedScroll = 0f
                val threshold = 40f

                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source == NestedScrollSource.UserInput) {
                        accumulatedScroll += available.x

                        if (kotlin.math.abs(accumulatedScroll) >= threshold) {
                            HapticUtil.performSliderHaptic(view)
                            accumulatedScroll = 0f
                        }
                    }
                    return Offset.Zero
                }
            }
        }

    HorizontalMultiBrowseCarousel(
        state = state,
        preferredItemWidth = screenWidth,
        itemSpacing = 4.dp,
        modifier = modifier.nestedScroll(nestedScrollConnection),
        contentPadding = PaddingValues(horizontal = 18.dp),
    ) { index ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            content(index)
        }
    }
}
