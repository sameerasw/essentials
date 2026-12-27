package com.sameerasw.essentials.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusBarReassertPolicyTest {
    @Test
    fun skipsReassertWhenIdleAndNoPriorNonEmptyDispatch() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = emptySet(),
                hasDispatchedNonEmpty = false,
                reconcilePending = false,
            )
        assertFalse(plan.shouldReassert)
        assertEquals(0L, plan.settleDelayMs)
        assertFalse(plan.pulseDelta)
    }

    @Test
    fun reassertsWithoutPulseWhenOnlyNotificationIconsAreHidden() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = setOf(StatusBarManager.FLAG_NOTIFICATION_ICONS),
                hasDispatchedNonEmpty = true,
                reconcilePending = false,
            )
        assertTrue(plan.shouldReassert)
        assertEquals(250L, plan.settleDelayMs)
        assertFalse(plan.pulseDelta)
    }

    @Test
    fun pulsesDeltaWhenClockIsHidden() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = setOf(StatusBarManager.FLAG_CLOCK),
                hasDispatchedNonEmpty = true,
                reconcilePending = false,
                settleDelayMs = 150L,
            )
        assertTrue(plan.shouldReassert)
        assertEquals(150L, plan.settleDelayMs)
        assertTrue(plan.pulseDelta)
    }

    @Test
    fun pulsesDeltaWhenSystemIconsAreHiddenByRequestOrPersistentSetting() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = setOf(StatusBarManager.FLAG_SYSTEM_ICONS, StatusBarManager.FLAG_CLOCK),
                hasDispatchedNonEmpty = true,
                reconcilePending = false,
            )
        assertTrue(plan.shouldReassert)
        assertEquals(250L, plan.settleDelayMs)
        assertTrue(plan.pulseDelta)
    }

    @Test
    fun reassertsWithoutPulseWhenClearingPreviouslyAppliedFlags() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = emptySet(),
                hasDispatchedNonEmpty = true,
                reconcilePending = false,
            )
        assertTrue(plan.shouldReassert)
        assertEquals(250L, plan.settleDelayMs)
        assertFalse(plan.pulseDelta)
    }

    @Test
    fun reassertsWhenReconcileIsPending() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = emptySet(),
                hasDispatchedNonEmpty = false,
                reconcilePending = true,
            )
        assertTrue(plan.shouldReassert)
        assertEquals(250L, plan.settleDelayMs)
        assertFalse(plan.pulseDelta)
    }
}
