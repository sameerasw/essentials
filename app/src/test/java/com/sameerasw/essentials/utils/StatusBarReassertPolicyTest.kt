package com.sameerasw.essentials.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertNull(plan.deltaFlags)
    }

    @Test
    fun shadeCollapseOnlyPulsesClockWithoutTouchingOtherFlags() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags =
                    setOf(
                        StatusBarManager.FLAG_CLOCK,
                        StatusBarManager.FLAG_SYSTEM_ICONS,
                        StatusBarManager.FLAG_NOTIFICATION_ICONS,
                    ),
                hasDispatchedNonEmpty = true,
                reconcilePending = false,
                trigger = StatusBarManager.ReassertTrigger.SHADE_COLLAPSE,
                elapsedSinceLastReassertMs = StatusBarManager.MIN_REASSERT_INTERVAL_MS,
            )
        assertTrue(plan.shouldReassert)
        assertEquals(StatusBarManager.SHADE_SETTLE_MS, plan.settleDelayMs)
        assertEquals(
            setOf(StatusBarManager.FLAG_SYSTEM_ICONS, StatusBarManager.FLAG_NOTIFICATION_ICONS),
            plan.deltaFlags,
        )
    }

    @Test
    fun shadeCollapseSkipsWhenClockIsNotHidden() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = setOf(StatusBarManager.FLAG_SYSTEM_ICONS, StatusBarManager.FLAG_NOTIFICATION_ICONS),
                hasDispatchedNonEmpty = true,
                reconcilePending = false,
                trigger = StatusBarManager.ReassertTrigger.SHADE_COLLAPSE,
                elapsedSinceLastReassertMs = StatusBarManager.MIN_REASSERT_INTERVAL_MS,
            )
        assertFalse(plan.shouldReassert)
        assertNull(plan.deltaFlags)
    }

    @Test
    fun shadeCollapseRespectsCooldownToPreventRapidPulses() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = setOf(StatusBarManager.FLAG_CLOCK),
                hasDispatchedNonEmpty = true,
                reconcilePending = false,
                trigger = StatusBarManager.ReassertTrigger.SHADE_COLLAPSE,
                elapsedSinceLastReassertMs = StatusBarManager.MIN_REASSERT_INTERVAL_MS - 1L,
            )
        assertFalse(plan.shouldReassert)
        assertNull(plan.deltaFlags)
    }

    @Test
    fun unlockPulsesOnlyActiveClockAndSystemIconsAndPreservesRest() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags =
                    setOf(
                        StatusBarManager.FLAG_SYSTEM_ICONS,
                        StatusBarManager.FLAG_CLOCK,
                        StatusBarManager.FLAG_NOTIFICATION_ICONS,
                        StatusBarManager.FLAG_HOME,
                    ),
                hasDispatchedNonEmpty = true,
                reconcilePending = false,
                trigger = StatusBarManager.ReassertTrigger.UNLOCK,
            )
        assertTrue(plan.shouldReassert)
        assertEquals(StatusBarManager.UNLOCK_SETTLE_MS, plan.settleDelayMs)
        assertEquals(
            setOf(StatusBarManager.FLAG_NOTIFICATION_ICONS, StatusBarManager.FLAG_HOME),
            plan.deltaFlags,
        )
    }

    @Test
    fun unlockReassertsWithoutPulseWhenOnlyNotificationIconsAreHidden() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = setOf(StatusBarManager.FLAG_NOTIFICATION_ICONS),
                hasDispatchedNonEmpty = true,
                reconcilePending = false,
                trigger = StatusBarManager.ReassertTrigger.UNLOCK,
            )
        assertTrue(plan.shouldReassert)
        assertEquals(StatusBarManager.UNLOCK_SETTLE_MS, plan.settleDelayMs)
        assertNull(plan.deltaFlags)
    }

    @Test
    fun unlockReassertsWhenReconcileIsPending() {
        val plan =
            StatusBarManager.planReassert(
                activeFlags = emptySet(),
                hasDispatchedNonEmpty = false,
                reconcilePending = true,
                trigger = StatusBarManager.ReassertTrigger.UNLOCK,
            )
        assertTrue(plan.shouldReassert)
        assertEquals(StatusBarManager.UNLOCK_SETTLE_MS, plan.settleDelayMs)
        assertNull(plan.deltaFlags)
    }
}
