package com.sameerasw.essentials.island.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.channels.Channel
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

class LiquidBond(
    val id: String,
    val radius: (Rect) -> Float = { it.height / 2f },
    val presence: () -> Float = { 1f },
)

val LocalLiquidField = staticCompositionLocalOf<LiquidField?> { null }

// Shapes that overlap and then pull apart trail a spring-driven neck until it tears, and only overlapping again bonds them back
@Stable
class LiquidField {
    var reach = 0f

    private class Node(val bounds: Rect, val bond: LiquidBond)
    private class Link(var strength: Float = 0f, var velocity: Float = 0f, var apart: Float = 0f, var broken: Boolean = true)

    private val nodes = mutableStateMapOf<String, Node>()
    private val links = HashMap<String, Link>()
    private var tick by mutableIntStateOf(0)
    var gooStrength by mutableFloatStateOf(0f)
        private set
    var activeBounds by mutableStateOf(Rect.Zero)
        private set
    private val wake = Channel<Unit>(Channel.CONFLATED)

    fun report(bounds: Rect, bond: LiquidBond) {
        val known = Snapshot.withoutReadObservation { nodes[bond.id] }
        if (known != null && known.bond === bond && known.bounds == bounds) return
        nodes[bond.id] = Node(bounds, bond)
        wake.trySend(Unit)
    }

    fun remove(id: String) {
        nodes.remove(id)
        wake.trySend(Unit)
    }

    suspend fun run() {
        for (signal in wake) {
            var last = 0L
            do {
                val frame = withFrameNanos { it }
                val dt = if (last == 0L) FALLBACK_DT else ((frame - last) / NANOS).coerceAtMost(MAX_DT)
                last = frame
            } while (step(dt * IslandMotion.liquidSpeed))
        }
    }

    private fun step(dt: Float): Boolean {
        var moving = false
        var maxGoo = 0f
        var minL = Float.POSITIVE_INFINITY
        var minT = Float.POSITIVE_INFINITY
        var maxR = Float.NEGATIVE_INFINITY
        var maxB = Float.NEGATIVE_INFINITY
        val live = HashSet<String>()
        forEachPair { a, b ->
            val key = a.bond.id + "|" + b.bond.id
            live += key
            val link = links.getOrPut(key) { Link() }
            val gap = gapBetween(a.bounds, b.bounds)
            val presence = min(a.bond.presence(), b.bond.presence())
            if (presence <= 0f) {
                link.broken = true
                link.strength = 0f
                link.velocity = 0f
            } else if (gap <= 0f) {
                link.apart = 0f
                link.broken = false
            } else {
                link.apart += dt
            }
            var target = if (link.broken) 0f else targetFor(gap, link.apart)
            if (gap > 0f && target < NECK_BREAK) {
                link.broken = true
                target = 0f
            }
            var remaining = dt
            while (remaining > 0f) {
                val h = min(remaining, SUBSTEP)
                val stiffness = if (link.broken) HEAL_STIFFNESS else STIFFNESS
                val damping = if (link.broken) HEAL_DAMPING else DAMPING
                link.velocity += (stiffness * (target - link.strength) - damping * link.velocity) * h
                link.strength += link.velocity * h
                remaining -= h
            }
            val effective = link.strength.coerceIn(0f, 1f) * presence
            if (effective > maxGoo) maxGoo = effective
            if (effective > MIN_DRAW) {
                minL = min(minL, min(a.bounds.left, b.bounds.left))
                minT = min(minT, min(a.bounds.top, b.bounds.top))
                maxR = max(maxR, max(a.bounds.right, b.bounds.right))
                maxB = max(maxB, max(a.bounds.bottom, b.bounds.bottom))
            }
            if (abs(link.strength - target) > EPSILON || abs(link.velocity) > EPSILON || (gap > 0f && !link.broken)) moving = true
        }
        links.keys.retainAll(live)
        gooStrength = smooth(maxGoo)
        activeBounds = if (minL < maxR && minT < maxB) Rect(minL, minT, maxR, maxB) else Rect.Zero
        tick++
        return moving
    }

    private fun targetFor(gap: Float, apart: Float): Float {
        if (gap <= 0f) return 1f
        if (reach <= 0f) return 0f
        val stretched = (gap / reach).coerceAtMost(1f)
        val age = (apart / NECK_LIFE_S).coerceAtMost(1f)
        return (1f - stretched * stretched * stretched) * (1f - age * age)
    }

    private fun smooth(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun gapBetween(a: Rect, b: Rect): Float {
        val dx = max(a.left - b.right, b.left - a.right)
        val dy = max(a.top - b.bottom, b.top - a.bottom)
        return max(dx, dy)
    }

    private inline fun forEachPair(block: (Node, Node) -> Unit) {
        val ordered = nodes.values.sortedBy { it.bond.id }
        for (i in ordered.indices) for (j in i + 1 until ordered.size) block(ordered[i], ordered[j])
    }

    private fun metaballRect(node: Node, local: Rect, otherLocal: Rect): Rect {
        if (node.bond.id != "surface" && local.width > local.height * 1.15f) {
            val d = local.height
            return if (local.center.x < otherLocal.center.x) {
                Rect(local.right - d, local.top, local.right, local.bottom)
            } else {
                Rect(local.left, local.top, local.left + d, local.bottom)
            }
        }
        return local
    }

    fun drawMetaballs(scope: DrawScope, origin: Offset, color: Color, growPx: Float = 0f) {
        tick
        val solid = color.copy(alpha = 1f)
        val drawn = HashSet<String>()
        forEachPair { a, b ->
            val link = links[a.bond.id + "|" + b.bond.id] ?: return@forEachPair
            val presence = min(a.bond.presence(), b.bond.presence())
            val strength = link.strength.coerceIn(0f, 1f) * presence
            if (strength < MIN_DRAW) return@forEachPair
            val first = a.bounds.translate(-origin)
            val second = b.bounds.translate(-origin)
            if (abs(first.center.y - second.center.y) > min(first.height, second.height) / 2f) return@forEachPair
            if (drawn.add(a.bond.id)) {
                val base = metaballRect(a, first, second)
                val rect = if (growPx > 0f) base.inflate(growPx) else base
                val r = min(a.bond.radius(base), min(base.width, base.height) / 2f) + growPx
                scope.drawRoundRect(solid, rect.topLeft, rect.size, CornerRadius(r, r))
            }
            if (drawn.add(b.bond.id)) {
                val base = metaballRect(b, second, first)
                val rect = if (growPx > 0f) base.inflate(growPx) else base
                val r = min(b.bond.radius(base), min(base.width, base.height) / 2f) + growPx
                scope.drawRoundRect(solid, rect.topLeft, rect.size, CornerRadius(r, r))
            }
        }
    }

    fun draw(scope: DrawScope, origin: Offset, color: Color, cutOut: Boolean = false) {
        tick
        forEachPair { a, b ->
            val link = links[a.bond.id + "|" + b.bond.id] ?: return@forEachPair
            val presence = min(a.bond.presence(), b.bond.presence())
            val strength = link.strength.coerceIn(0f, 1.1f) * presence
            if (strength < MIN_DRAW) return@forEachPair
            val first = a.bounds.translate(-origin)
            val second = b.bounds.translate(-origin)
            val firstRadius = a.bond.radius(a.bounds)
            val secondRadius = b.bond.radius(b.bounds)
            if (abs(first.center.y - second.center.y) > min(first.height, second.height) / 2f) return@forEachPair
            var path = horizontalNeck(first, firstRadius, second, secondRadius, strength) ?: return@forEachPair
            if (cutOut) path = path.without(first, firstRadius).without(second, secondRadius)
            scope.drawPath(path, color)
        }
    }

    private fun Path.without(rect: Rect, radius: Float): Path {
        val inner = rect.deflate(SEAM)
        val shape = Path().apply { addRoundRect(RoundRect(inner, CornerRadius((radius - SEAM).coerceAtLeast(0f)))) }
        return Path.combine(PathOperation.Difference, this, shape)
    }

    private fun horizontalNeck(a: Rect, ra: Float, b: Rect, rb: Float, strength: Float): Path? {
        val (left, right) = if (a.center.x <= b.center.x) a to b else b to a
        val (rl, rr) = if (a.center.x <= b.center.x) ra to rb else rb to ra
        val top = max(left.top, right.top)
        val bottom = min(left.bottom, right.bottom)
        val overlap = bottom - top
        if (overlap <= 0f) return null
        if (isCapsule(left, rl) && isCapsule(right, rr)) return capsuleNeck(left, right, strength.coerceAtMost(1f))
        val cy = (top + bottom) / 2f
        val half = overlap / 2f * NECK_FILL * strength.coerceAtMost(1f)
        if (half < 1f) return null
        val yTop = cy - half
        val yBottom = cy + half
        val midX = (left.right + right.left) / 2f
        return Path().apply {
            moveTo(left.right - inset(left, rl, yTop), yTop)
            quadraticTo(midX, cy - half * WAIST * strength.coerceAtMost(1f), right.left + inset(right, rr, yTop), yTop)
            lineTo(right.left + inset(right, rr, yBottom), yBottom)
            quadraticTo(midX, cy + half * WAIST * strength.coerceAtMost(1f), left.right - inset(left, rl, yBottom), yBottom)
            close()
        }
    }

    private fun isCapsule(rect: Rect, radius: Float) = radius >= rect.height / 2f - 1f

    private fun capsuleNeck(left: Rect, right: Rect, strength: Float): Path? {
        val rl = min(left.height, left.width) / 2f
        val rr = min(right.height, right.width) / 2f
        val start = Offset(left.right - rl + rl * NECK_COS, left.center.y)
        val end = Offset(right.left + rr - rr * NECK_COS, right.center.y)
        if (start.x >= end.x) return null
        val midX = (left.right + right.left) / 2f
        val joined = ((strength - NECK_BREAK) / (1f - NECK_BREAK)).coerceIn(0f, 1f)
        if (strength < NECK_BREAK) return tornNeck(left, right, start, end, rl, rr, strength / NECK_BREAK)
        val waist = min(rl, rr) * NECK_SIN * NECK_PINCH * sqrt(joined)

        val startHandle = neckHandle(rl, waist, midX - start.x)
        val endHandle = neckHandle(rr, waist, end.x - midX)
        val startRise = rl * NECK_SIN
        val endRise = rr * NECK_SIN
        return Path().apply {
            moveTo(start.x, start.y - startRise)
            cubicTo(
                start.x + startHandle * NECK_SIN, start.y - startRise + startHandle * NECK_COS,
                end.x - endHandle * NECK_SIN, end.y - endRise + endHandle * NECK_COS,
                end.x, end.y - endRise,
            )
            lineTo(end.x, end.y + endRise)
            cubicTo(
                end.x - endHandle * NECK_SIN, end.y + endRise - endHandle * NECK_COS,
                start.x + startHandle * NECK_SIN, start.y + startRise - startHandle * NECK_COS,
                start.x, start.y + startRise,
            )
            close()
        }
    }

    private fun neckHandle(radius: Float, waist: Float, room: Float) =
        ((radius * NECK_SIN - waist) / (0.75f * NECK_COS)).coerceIn(0f, max(0f, (room + radius * NECK_CROSS) / NECK_SIN))

    private fun tornNeck(left: Rect, right: Rect, start: Offset, end: Offset, rl: Float, rr: Float, stretch: Float): Path {
        val midX = (left.right + right.left) / 2f
        val startHandle = neckHandle(rl, 0f, midX - start.x)
        val endHandle = neckHandle(rr, 0f, end.x - midX)
        val p0 = Offset(start.x, -rl * NECK_SIN)
        val p1 = p0 + Offset(NECK_SIN, NECK_COS) * startHandle
        val p3 = Offset(end.x, -rr * NECK_SIN)
        val p2 = p3 + Offset(-NECK_SIN, NECK_COS) * endHandle
        val torn = (p0 + p1 * 3f + p2 * 3f + p3) / 8f
        val eased = smooth(stretch.coerceIn(0f, 1f))
        return Path().apply {
            healingHalf(start.y, p0, (p0 + p1) / 2f, (p0 + p1 * 2f + p2) / 4f, torn, rl, left.right, 1f, eased)
            healingHalf(end.y, p3, (p3 + p2) / 2f, (p3 + p2 * 2f + p1) / 4f, torn, rr, right.left, -1f, eased)
        }
    }

    private fun Path.healingHalf(
        centerY: Float,
        root: Offset,
        neckFirst: Offset,
        neckSecond: Offset,
        neckTip: Offset,
        radius: Float,
        capEdge: Float,
        facing: Float,
        eased: Float,
    ) {
        val arc = radius * NECK_ARC
        val capTip = Offset(capEdge, 0f)
        val first = lerp(root + Offset(facing * NECK_SIN, NECK_COS) * arc, neckFirst, eased)
        val second = lerp(capTip + Offset(0f, -arc), neckSecond, eased)
        val tip = lerp(capTip, neckTip, eased)
        moveTo(root.x, centerY + root.y)
        cubicTo(first.x, centerY + first.y, second.x, centerY + second.y, tip.x, centerY + tip.y)
        lineTo(tip.x, centerY - tip.y)
        cubicTo(second.x, centerY - second.y, first.x, centerY - first.y, root.x, centerY - root.y)
        close()
    }

    private fun inset(rect: Rect, radius: Float, y: Float): Float {
        val r = min(radius, rect.height / 2f)
        val past = abs(y - rect.center.y) - (rect.height / 2f - r)
        return if (past <= 0f) 0f else r - sqrt((r * r - past * past).coerceAtLeast(0f))
    }

    private companion object {
        const val NANOS = 1_000_000_000f
        const val FALLBACK_DT = 1f / 60f
        const val MAX_DT = 1f / 30f
        const val SUBSTEP = 1f / 120f
        const val STIFFNESS = 700f
        const val DAMPING = 2f * 0.6f * 26.5f
        const val EPSILON = 0.002f
        const val MIN_DRAW = 0.005f
        const val HEAL_STIFFNESS = 140f
        const val HEAL_DAMPING = 2f * 11.8f
        const val NECK_LIFE_S = 0.42f
        const val NECK_FILL = 0.9f
        const val WAIST = 0.25f
        const val NECK_SIN = 0.819f
        const val NECK_COS = 0.574f
        const val NECK_CROSS = 0.35f
        const val NECK_PINCH = 0.9f
        const val NECK_BREAK = 0.22f
        const val NECK_ARC = 0.324f
        const val SEAM = 1f
    }
}

private const val GOO_MIN = 0.03f
private val MAX_GOO_DP = 9.dp

@Composable
fun LiquidBridges(
    field: LiquidField,
    color: Color = Color.Black,
    modifier: Modifier = Modifier,
    metaball: Boolean = false,
    outlineColor: Color? = null,
    outlineThickness: Dp = 0.dp,
) {
    LaunchedEffect(field) { field.run() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    if (metaball && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val density = LocalDensity.current
        val maxGooPx = with(density) { MAX_GOO_DP.toPx() }
        val outlinePx = with(density) { outlineThickness.toPx() }
        val thresholdFilter = remember {
            ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, 0f,
                        0f, 1f, 0f, 0f, 0f,
                        0f, 0f, 1f, 0f, 0f,
                        0f, 0f, 0f, 26f, -26f * 128f,
                    ),
                ),
            )
        }
        val boxOffset = remember { IntArray(2) }
        val cachedRadius = remember { FloatArray(1) { -1f } }
        val cachedEffect = remember { arrayOfNulls<androidx.compose.ui.graphics.RenderEffect>(1) }
        fun resolveEffect(goo: Float): androidx.compose.ui.graphics.RenderEffect? {
            val r = ((maxGooPx * goo) * 2f).roundToInt() / 2f
            val clamped = r.coerceAtLeast(0.5f)
            if (cachedRadius[0] != clamped || cachedEffect[0] == null) {
                cachedRadius[0] = clamped
                cachedEffect[0] = RenderEffect.createColorFilterEffect(
                    thresholdFilter,
                    RenderEffect.createBlurEffect(clamped, clamped, Shader.TileMode.DECAL),
                ).asComposeRenderEffect()
            }
            return cachedEffect[0]
        }
        val tightBoxModifier = Modifier.layout { measurable, _ ->
            val goo = field.gooStrength
            val bounds = field.activeBounds
            if (goo <= GOO_MIN || bounds.isEmpty) {
                boxOffset[0] = 0
                boxOffset[1] = 0
                val p = measurable.measure(Constraints.fixed(0, 0))
                layout(0, 0) { p.place(0, 0) }
            } else {
                val pad = (maxGooPx * 2.5f + outlinePx).roundToInt()
                val left = (bounds.left - origin.x).roundToInt() - pad
                val top = (bounds.top - origin.y).roundToInt() - pad
                val right = (bounds.right - origin.x).roundToInt() + pad
                val bottom = (bounds.bottom - origin.y).roundToInt() + pad
                val w = (right - left).coerceAtLeast(0)
                val h = (bottom - top).coerceAtLeast(0)
                boxOffset[0] = left
                boxOffset[1] = top
                val p = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { p.place(left, top) }
            }
        }
        Box(
            modifier
                .fillMaxSize()
                .onGloballyPositioned { origin = it.positionInRoot() },
        ) {
            if (outlineColor != null && outlinePx > 0f && outlineColor.alpha > 0.01f) {
                Box(
                    tightBoxModifier
                        .graphicsLayer {
                            val goo = field.gooStrength
                            if (goo > GOO_MIN) {
                                alpha = outlineColor.alpha
                                renderEffect = resolveEffect(goo)
                                compositingStrategy = CompositingStrategy.Offscreen
                            } else {
                                alpha = 0f
                                renderEffect = null
                                compositingStrategy = CompositingStrategy.Auto
                            }
                        }
                        .drawBehind {
                            if (field.gooStrength > GOO_MIN) {
                                field.drawMetaballs(
                                    this,
                                    Offset(origin.x + boxOffset[0], origin.y + boxOffset[1]),
                                    outlineColor,
                                    growPx = outlinePx,
                                )
                            }
                        },
                )
            }
            Box(
                tightBoxModifier
                    .graphicsLayer {
                        val goo = field.gooStrength
                        if (goo > GOO_MIN) {
                            renderEffect = resolveEffect(goo)
                            compositingStrategy = CompositingStrategy.Offscreen
                        } else {
                            renderEffect = null
                            compositingStrategy = CompositingStrategy.Auto
                        }
                    }
                    .drawBehind {
                        if (field.gooStrength > GOO_MIN) {
                            field.drawMetaballs(
                                this,
                                Offset(origin.x + boxOffset[0], origin.y + boxOffset[1]),
                                color,
                            )
                        }
                    },
            )
        }
    } else {
        Box(
            modifier
                .fillMaxSize()
                .onGloballyPositioned { origin = it.positionInRoot() }
                .graphicsLayer()
                .drawBehind { field.draw(this, origin, color) },
        )
    }
}

// Drawn as part of the main island, over its shadow and glow but under its body and content.
// On API 31+ with metaball enabled, LiquidBridges handles the metaball fusion via RenderEffect.
@Composable
fun Modifier.liquidNecks(field: LiquidField, color: Color = Color.Black, metaball: Boolean = false): Modifier {
    if (metaball && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return this
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin = it.positionInRoot() }
        .drawBehind { field.draw(this, origin, color, cutOut = true) }
}
