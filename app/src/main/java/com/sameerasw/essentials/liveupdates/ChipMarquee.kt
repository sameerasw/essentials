package com.sameerasw.essentials.liveupdates

import android.icu.text.BreakIterator
import android.os.Handler
import com.sameerasw.essentials.ui.state.MarqueeSpeed

// The chip can't scroll, so long text is faked by reposting a sliding window of it, one pass per appearance
class ChipMarquee(private val handler: Handler, private val onStep: () -> Unit) {
    private var key: Pair<String, String>? = null
    private var frames: List<String> = emptyList()
    private var index = 0
    private var scheduled = false
    private val step = Runnable {
        scheduled = false
        if (index < frames.lastIndex) index++
        onStep()
    }

    fun frame(update: LiveUpdate): LiveUpdate {
        val text = update.chipText?.trim()?.replace(WHITESPACE, " ")
        if (text == null || text.codePointCount(0, text.length) <= LiveUpdatesNotifier.MAX_CHIP_CHARS) {
            reset()
            return update
        }
        val next = update.sourceId to text
        if (next != key) {
            reset()
            key = next
            // Ends back on the start of the text and stays there
            frames = windows(text).let { it + it.first() }
        }
        return update.copy(chipText = frames[index])
    }

    // Called once the current frame is on screen; both ends are held longer so they can be read
    fun scheduleNext() {
        if (scheduled || index >= frames.lastIndex) return
        scheduled = true
        val delay = when (index) {
            0 -> START_HOLD_MS
            frames.lastIndex - 1 -> END_HOLD_MS
            else -> (STEP_MS / MarqueeSpeed.multiplier).toLong()
        }
        handler.postDelayed(step, delay)
    }

    fun reset() {
        handler.removeCallbacks(step)
        scheduled = false
        key = null
        frames = emptyList()
        index = 0
    }

    // Slides by whole characters as read, so emoji and combining marks never get split
    private fun windows(text: String): List<String> {
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(text)
        val bounds = generateSequence(iterator.first()) { iterator.next().takeIf { it != BreakIterator.DONE } }.toList()
        val result = mutableListOf<String>()
        for (start in 0 until bounds.lastIndex) {
            var end = start + 1
            while (end < bounds.lastIndex && text.codePointCount(bounds[start], bounds[end + 1]) <= LiveUpdatesNotifier.MAX_CHIP_CHARS) end++
            val window = text.substring(bounds[start], bounds[end])
            if (!window.startsWith(" ")) result.add(window.trimEnd())
            if (end == bounds.lastIndex) break
        }
        return result
    }

    private companion object {
        const val START_HOLD_MS = 2_000L
        const val END_HOLD_MS = 1_500L
        const val STEP_MS = 750L
        val WHITESPACE = Regex("\\s+")
    }
}
