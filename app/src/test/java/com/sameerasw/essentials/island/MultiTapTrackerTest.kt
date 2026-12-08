package com.sameerasw.essentials.island

import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.ActionGsonAdapter
import com.sameerasw.essentials.island.gestures.MultiTapTracker
import org.junit.Assert.assertEquals
import org.junit.Test

class MultiTapTrackerTest {
    @Test
    fun singleTapCommitsImmediatelyWhenNoMultiTapConfigured() {
        val tracker = MultiTapTracker()
        tracker.onDown(100f, 50f, slop = 24f, hasPending = false)
        val res = tracker.onUp(100f, 50f, hasDoubleTap = false, hasTripleTap = false)
        assertEquals(MultiTapTracker.Resolution.Commit(1), res)
        assertEquals(0, tracker.tapCount)
    }

    @Test
    fun doubleTapWaitsOnFirstAndCommitsOnSecondWhenTripleTapOff() {
        val tracker = MultiTapTracker()
        tracker.onDown(100f, 50f, slop = 24f, hasPending = false)
        assertEquals(MultiTapTracker.Resolution.Wait(1), tracker.onUp(100f, 50f, hasDoubleTap = true, hasTripleTap = false))

        tracker.onDown(102f, 51f, slop = 24f, hasPending = true)
        assertEquals(MultiTapTracker.Resolution.Commit(2), tracker.onUp(102f, 51f, hasDoubleTap = true, hasTripleTap = false))
        assertEquals(0, tracker.tapCount)
    }

    @Test
    fun tripleTapWaitsThroughSecondAndCommitsOnThird() {
        val tracker = MultiTapTracker()
        tracker.onDown(100f, 50f, slop = 24f, hasPending = false)
        assertEquals(MultiTapTracker.Resolution.Wait(1), tracker.onUp(100f, 50f, hasDoubleTap = true, hasTripleTap = true))

        tracker.onDown(101f, 50f, slop = 24f, hasPending = true)
        assertEquals(MultiTapTracker.Resolution.Wait(2), tracker.onUp(101f, 50f, hasDoubleTap = true, hasTripleTap = true))

        tracker.onDown(101f, 51f, slop = 24f, hasPending = true)
        assertEquals(MultiTapTracker.Resolution.Commit(3), tracker.onUp(101f, 51f, hasDoubleTap = true, hasTripleTap = true))
        assertEquals(0, tracker.tapCount)
    }

    @Test
    fun tapOutsideDoubleTapSlopResetsCount() {
        val tracker = MultiTapTracker()
        tracker.onDown(100f, 50f, slop = 24f, hasPending = false)
        assertEquals(MultiTapTracker.Resolution.Wait(1), tracker.onUp(100f, 50f, hasDoubleTap = true, hasTripleTap = false))

        tracker.onDown(200f, 50f, slop = 24f, hasPending = true)
        assertEquals(MultiTapTracker.Resolution.Wait(1), tracker.onUp(200f, 50f, hasDoubleTap = true, hasTripleTap = false))
    }

    @Test
    fun timeoutReturnsPendingTapCountAndResets() {
        val tracker = MultiTapTracker()
        tracker.onDown(100f, 50f, slop = 24f, hasPending = false)
        assertEquals(MultiTapTracker.Resolution.Wait(1), tracker.onUp(100f, 50f, hasDoubleTap = true, hasTripleTap = true))
        tracker.onDown(100f, 50f, slop = 24f, hasPending = true)
        assertEquals(MultiTapTracker.Resolution.Wait(2), tracker.onUp(100f, 50f, hasDoubleTap = true, hasTripleTap = true))

        assertEquals(2, tracker.onTimeout())
        assertEquals(0, tracker.tapCount)
    }

    @Test
    fun showIslandBriefActionRoundTripsThroughJson() {
        val json = ActionGsonAdapter.toJson(Action.ShowIslandBrief)
        assertEquals(Action.ShowIslandBrief, ActionGsonAdapter.fromJson(json))
    }
}
