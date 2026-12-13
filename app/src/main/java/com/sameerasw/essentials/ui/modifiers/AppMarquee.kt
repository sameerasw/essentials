package com.sameerasw.essentials.ui.modifiers

import androidx.compose.foundation.MarqueeDefaults
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.Modifier
import com.sameerasw.essentials.ui.state.MarqueeSpeed

fun Modifier.appMarquee(iterations: Int = MarqueeDefaults.Iterations): Modifier =
    basicMarquee(iterations = iterations, velocity = MarqueeDefaults.Velocity * MarqueeSpeed.multiplier)
