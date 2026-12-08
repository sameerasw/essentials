package com.sameerasw.essentials.island.gestures

enum class SlideMode { None, Volume, Brightness, SoundMode, Track }

interface CompactGestures {
    val hasTap: Boolean get() = false
    val tapOpensBrief: Boolean get() = false
    val hasDoubleTap: Boolean get() = false
    val doubleTapOpensBrief: Boolean get() = false
    val hasTripleTap: Boolean get() = false
    val tripleTapOpensBrief: Boolean get() = false
    val hasLongPress: Boolean
    val longPressOpensBrief: Boolean get() = false
    val slideMode: SlideMode

    fun tap() {}
    fun doubleTap() {}
    fun tripleTap() {}
    fun longPress()

    fun slideStep(forward: Boolean)

    fun slideBegin() {}

    fun slideTo(dx: Float, rangePx: Float): Int = levelPercent()

    fun slideCommit(dx: Float)

    fun levelPercent(): Int
    fun soundMode(): RingMode
    fun soundModeAfter(dx: Float): RingMode
    fun trackForward(dx: Float): Boolean

    val hasAny: Boolean get() = hasTap || hasDoubleTap || hasTripleTap || hasLongPress || slideMode != SlideMode.None

    object None : CompactGestures {
        override val hasLongPress = false
        override val slideMode = SlideMode.None
        override fun longPress() {}
        override fun slideStep(forward: Boolean) {}
        override fun slideCommit(dx: Float) {}
        override fun levelPercent() = 0
        override fun soundMode() = RingMode.Normal
        override fun soundModeAfter(dx: Float) = RingMode.Normal
        override fun trackForward(dx: Float) = true
    }
}
