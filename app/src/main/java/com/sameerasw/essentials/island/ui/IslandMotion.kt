package com.sameerasw.essentials.island.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.roundToInt

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

fun <T> motionTween(durationMillis: Int = 300, delayMillis: Int = 0, easing: androidx.compose.animation.core.Easing = androidx.compose.animation.core.FastOutSlowInEasing): androidx.compose.animation.core.TweenSpec<T> =
    tween(IslandMotion.scaled(durationMillis), IslandMotion.scaled(delayMillis), easing)

fun <T> motionSpring(dampingRatio: Float = Spring.DampingRatioNoBouncy, stiffness: Float = Spring.StiffnessMedium, visibilityThreshold: T? = null): SpringSpec<T> =
    spring(dampingRatio, stiffness * IslandMotion.speed * IslandMotion.speed, visibilityThreshold)

object IslandMotion {
    @Volatile
    var speed = 1f

    @Volatile
    var bounce = 0.5f

    private const val LIQUID_PACE = 1.35f
    val liquidSpeed get() = speed * LIQUID_PACE

    @Volatile
    var systemScale = 1f

    val expandDamping: Float get() = mix(0.92f, 0.6f, bounce)
    val collapseDamping: Float get() = mix(1f, 0.76f, bounce)

    fun stiffness(response: Float): Float {
        val r = (response / speed).coerceAtLeast(0.05f)
        val w = 2.0 * PI / r
        return (w * w).toFloat()
    }

    fun k(stiffness: Float): Float = stiffness * speed * speed

    fun <T> expand(scale: Float = 1f, visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = expandDamping, stiffness = stiffness(0.5f * scale), visibilityThreshold = visibilityThreshold)

    fun <T> collapse(scale: Float = 1f, visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = collapseDamping, stiffness = stiffness(0.42f * scale), visibilityThreshold = visibilityThreshold)

    fun widthSpec(expanding: Boolean): SpringSpec<Float> =
        if (expanding) expand(0.92f, 0.5f) else collapse(0.94f, 0.5f)

    fun heightSpec(expanding: Boolean): SpringSpec<Float> =
        if (expanding) expand(1.12f, 0.5f) else collapse(1.04f, 0.5f)

    fun radiusSpec(expanding: Boolean): SpringSpec<Float> =
        if (expanding) expand(1.12f, 0.25f) else collapse(1f, 0.25f)

    fun steadyAxisSpec(): SpringSpec<Float> = motionSpring(Spring.DampingRatioNoBouncy, 700f, 0.5f)
    fun compactAxisSpec(): SpringSpec<Float> = motionSpring(0.9f, 520f, 0.5f)

    fun scaled(ms: Int) = (ms / speed).roundToInt()

    fun wall(ms: Int) = (ms * systemScale / speed).roundToInt()

    fun wall(ms: Long) = (ms * systemScale / speed).toLong()

    const val DAMPING = 0.86f
    const val STIFFNESS = 260f

    private const val EXPAND_MS_BASE = 460
    val EXPAND_MS get() = wall(EXPAND_MS_BASE)
    val size: FiniteAnimationSpec<IntSize> get() = expand(1f, IntSize(1, 1))
    fun <T> sizeFloat(): FiniteAnimationSpec<T> = expand(1f)
    val sizeSteady: FiniteAnimationSpec<IntSize> get() = motionSpring(Spring.DampingRatioNoBouncy, 700f, IntSize(1, 1))
    const val COMPACT_DAMPING = 0.78f
    const val COMPACT_STIFFNESS = 230f
    private const val COMPACT_MS_BASE = 380
    val COMPACT_MS get() = wall(COMPACT_MS_BASE)
    val compactSize: FiniteAnimationSpec<IntSize> get() = motionSpring(0.9f, 520f, IntSize(1, 1))
    val compactOffset: FiniteAnimationSpec<IntOffset> get() = motionSpring(0.9f, 520f, IntOffset(1, 1))
    fun <T> compactFloat(): FiniteAnimationSpec<T> = motionSpring(COMPACT_DAMPING, COMPACT_STIFFNESS)
    private const val COLLAPSE_MS_BASE = 480
    val COLLAPSE_MS get() = wall(COLLAPSE_MS_BASE)
    val collapseSize: FiniteAnimationSpec<IntSize> get() = collapse(1f, IntSize(1, 1))
    val offset: FiniteAnimationSpec<IntOffset> get() = motionSpring(Spring.DampingRatioNoBouncy, 300f, IntOffset(1, 1))
    fun <T> float(): FiniteAnimationSpec<T> = motionSpring(DAMPING, STIFFNESS)
    fun <T> collapseFloat(): FiniteAnimationSpec<T> = collapse(1f)
    fun collapseProgress(): FiniteAnimationSpec<Float> = motionSpring(Spring.DampingRatioNoBouncy, 300f)
    fun collapseFollow(): FiniteAnimationSpec<Float> = motionSpring(Spring.DampingRatioNoBouncy, 600f)
    fun collapseCommit(): FiniteAnimationSpec<Float> = motionSpring(Spring.DampingRatioNoBouncy, 130f)

    private const val HIDE_BUBBLE_MS_BASE = 460
    val HIDE_BUBBLE_MS get() = wall(HIDE_BUBBLE_MS_BASE)
    fun hideBubble(): FiniteAnimationSpec<Float> = spring(dampingRatio = 0.95f, stiffness = stiffness(0.4f))
    fun <T> showBubble(): FiniteAnimationSpec<T> = motionSpring(Spring.DampingRatioNoBouncy, 160f)

    fun splitBubble(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = mix(0.8f, 0.55f, bounce), stiffness = stiffness(0.62f))

    private const val BUBBLE_POP_DELAY_MS_BASE = 75
    val BUBBLE_POP_DELAY_MS get() = wall(BUBBLE_POP_DELAY_MS_BASE)

    private const val SQUASH_MS_BASE = 560
    val SQUASH_MS get() = wall(SQUASH_MS_BASE)
    fun squash(): FiniteAnimationSpec<Float> = motionSpring(Spring.DampingRatioNoBouncy, 380f)

    fun release(): FiniteAnimationSpec<Float> = motionSpring(Spring.DampingRatioNoBouncy, 380f)

    fun fling(): FiniteAnimationSpec<Float> = motionSpring(Spring.DampingRatioNoBouncy, 700f)
    fun <T> settle(): FiniteAnimationSpec<T> = motionSpring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)

    fun <T> contentIn(): FiniteAnimationSpec<T> = motionTween(durationMillis = 250, delayMillis = 70)
    fun <T> contentOut(): FiniteAnimationSpec<T> = motionTween(durationMillis = 120)
    fun contentScaleIn(): FiniteAnimationSpec<Float> = spring(dampingRatio = 0.74f, stiffness = stiffness(0.42f))
    fun contentScaleOut(): FiniteAnimationSpec<Float> = motionTween(durationMillis = 170)
    fun contentBlur(): FiniteAnimationSpec<Float> = motionTween(durationMillis = 230)

    const val CONTENT_SCALE = 0.14f
    fun contentSpring(): FiniteAnimationSpec<Float> = contentScaleIn()

    fun <T> smoothSpatial(): FiniteAnimationSpec<T> = motionSpring(Spring.DampingRatioNoBouncy, 320f)
    fun <T> expressiveFastSpatial(): FiniteAnimationSpec<T> = motionSpring(0.7f, 650f)
    fun <T> expressiveDefaultSpatial(): FiniteAnimationSpec<T> = motionSpring(0.82f, 300f)
    fun <T> expressiveSlowSpatial(): FiniteAnimationSpec<T> = motionSpring(0.82f, 160f)
    fun <T> expressiveFastEffects(): FiniteAnimationSpec<T> = motionSpring(1f, 3000f)
    fun <T> expressiveDefaultEffects(): FiniteAnimationSpec<T> = motionSpring(1f, 1300f)
    fun <T> expressiveSlowEffects(): FiniteAnimationSpec<T> = motionSpring(1f, 650f)

    const val COLLAPSE_THRESHOLD = 0.3f
    const val DISMISS_THRESHOLD = 0.3f
}
