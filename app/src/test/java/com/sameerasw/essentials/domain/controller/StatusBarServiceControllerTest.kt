/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Controllers
 * File: StatusBarServiceControllerTest.kt
 * Description: JVM unit tests for StatusBarServiceController and StatusBarManager flag mapping and lifecycle state.
 */

package com.sameerasw.essentials.domain.controller

import com.sameerasw.essentials.utils.StatusBarManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusBarServiceControllerTest {
    @Test
    fun emptyFlagsMapToNoPrimaryMask() {
        assertEquals(StatusBarServiceController.DISABLE_NONE, StatusBarManager.toPrimaryMask(emptySet()))
    }

    @Test
    fun individualFlagsMapToTheirOwnBits() {
        assertEquals(
            StatusBarServiceController.DISABLE_EXPAND,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_STATUSBAR_EXPANSION)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_NOTIFICATION_ICONS,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_NOTIFICATION_ICONS)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_NOTIFICATION_ALERTS,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_NOTIFICATION_PEEK)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_SYSTEM_INFO,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_SYSTEM_ICONS)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_HOME,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_HOME)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_CLOCK,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_CLOCK)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_RECENT,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_RECENTS)),
        )
        assertEquals(
            StatusBarServiceController.DISABLE_SEARCH,
            StatusBarManager.toPrimaryMask(setOf(StatusBarManager.FLAG_SEARCH)),
        )
    }

    @Test
    fun statusBarIconFlagsCombineIntoSingleMask() {
        val flags =
            setOf(
                StatusBarManager.FLAG_SYSTEM_ICONS,
                StatusBarManager.FLAG_CLOCK,
                StatusBarManager.FLAG_NOTIFICATION_ICONS,
                StatusBarManager.FLAG_NOTIFICATION_PEEK,
            )

        assertEquals(0x00960000, StatusBarManager.toPrimaryMask(flags))
    }

    @Test
    fun unknownFlagsAreIgnored() {
        val flags = setOf(StatusBarManager.FLAG_NONE, "not-a-flag")

        assertEquals(StatusBarServiceController.DISABLE_NONE, StatusBarManager.toPrimaryMask(flags))
    }

    @Test
    fun quickSettingsMapsToSecondaryMask() {
        assertEquals(
            StatusBarServiceController.DISABLE2_QUICK_SETTINGS,
            StatusBarManager.toSecondaryMask(setOf(StatusBarManager.FLAG_QUICK_SETTINGS)),
        )
    }

    @Test
    fun primaryFlagsDoNotProduceSecondaryMask() {
        val flags = setOf(StatusBarManager.FLAG_CLOCK, StatusBarManager.FLAG_HOME, StatusBarManager.FLAG_NOTIFICATION_PEEK)

        assertEquals(StatusBarServiceController.DISABLE2_NONE, StatusBarManager.toSecondaryMask(flags))
        assertEquals(StatusBarServiceController.DISABLE2_NONE, StatusBarManager.toSecondaryMask(emptySet()))
    }

    @Test
    fun disableConstantsKeepTheirDocumentedValues() {
        assertEquals(0x00000000, StatusBarServiceController.DISABLE_NONE)
        assertEquals(0x00010000, StatusBarServiceController.DISABLE_EXPAND)
        assertEquals(0x02000000, StatusBarServiceController.DISABLE_SEARCH)
        assertEquals(0x00000000, StatusBarServiceController.DISABLE2_NONE)
        assertEquals(0x00000001, StatusBarServiceController.DISABLE2_QUICK_SETTINGS)
    }

    @Test
    fun paramTypesAreSingleCachedArrays() {
        val params = declaredField("PARAM_TYPES").get(StatusBarServiceController)
        val userParams = declaredField("USER_PARAM_TYPES").get(StatusBarServiceController)

        assertSame(params, declaredField("PARAM_TYPES").get(StatusBarServiceController))
        assertSame(userParams, declaredField("USER_PARAM_TYPES").get(StatusBarServiceController))
        val paramArray = params as Array<*>
        val userParamArray = userParams as Array<*>
        assertEquals(3, paramArray.size)
        assertEquals(4, userParamArray.size)
        assertEquals(Int::class.javaPrimitiveType, paramArray[0])
        assertEquals(Int::class.javaPrimitiveType, userParamArray[3])
    }

    @Test
    fun invalidateWithNoAppliedMasksLeavesNothingActive() {
        resetControllerState()
        try {
            StatusBarServiceController.invalidate()
            assertFalse(StatusBarServiceController.hasActiveMasks())
            assertFalse(booleanField("primaryReconcilePending"))
            assertFalse(booleanField("secondaryReconcilePending"))
            assertFalse(booleanField("secondaryUnsupportedForProxy"))
        } finally {
            resetControllerState()
        }
    }

    @Test
    fun invalidateMarksAppliedMasksForReconcileAndClearsCaches() {
        resetControllerState()
        try {
            setIntField("lastAppliedPrimaryMask", StatusBarServiceController.DISABLE_EXPAND)
            setIntField("lastAppliedSecondaryMask", StatusBarServiceController.DISABLE2_QUICK_SETTINGS)
            setBooleanField("secondaryUnsupportedForProxy", true)
            setObjectField("cachedCallerPackage", "root")
            setObjectField("cachedPrimaryMethod", String::class.java.getMethod("length"))
            setObjectField("cachedSecondaryMethod", String::class.java.getMethod("isEmpty"))

            StatusBarServiceController.invalidate()

            assertTrue(booleanField("primaryReconcilePending"))
            assertTrue(booleanField("secondaryReconcilePending"))
            assertTrue(StatusBarServiceController.hasActiveMasks())
            assertFalse(booleanField("secondaryUnsupportedForProxy"))
            assertNull(declaredField("cachedCallerPackage").get(StatusBarServiceController))
            assertNull(declaredField("cachedPrimaryMethod").get(StatusBarServiceController))
            assertNull(declaredField("cachedSecondaryMethod").get(StatusBarServiceController))
        } finally {
            resetControllerState()
        }
    }

    @Test
    fun notificationAlertsUsesOfficialShellFlagToken() {
        assertEquals("notification-alerts", StatusBarManager.FLAG_NOTIFICATION_PEEK)
        assertEquals(
            "cmd statusbar send-disable-flag notification-alerts",
            StatusBarManager.commandFor(setOf(StatusBarManager.FLAG_NOTIFICATION_PEEK)),
        )
        assertEquals("cmd statusbar send-disable-flag none", StatusBarManager.commandFor(emptySet()))
    }

    @Test
    fun isMissingMethodErrorUnwrapsInvocationTargetException() {
        val method =
            StatusBarServiceController::class.java
                .getDeclaredMethod("isMissingMethodError", Throwable::class.java)
                .apply { isAccessible = true }

        assertTrue(method.invoke(StatusBarServiceController, NoSuchMethodException()) as Boolean)
        assertTrue(
            method.invoke(
                StatusBarServiceController,
                java.lang.reflect.InvocationTargetException(NoSuchMethodError()),
            ) as Boolean,
        )
        assertTrue(
            method.invoke(
                StatusBarServiceController,
                java.lang.reflect.InvocationTargetException(UnsupportedOperationException()),
            ) as Boolean,
        )
        assertFalse(
            method.invoke(
                StatusBarServiceController,
                java.lang.reflect.InvocationTargetException(SecurityException("denied")),
            ) as Boolean,
        )
    }

    @Test
    fun onShizukuBinderDeadBumpsEpochAndMarksReconcilePending() {
        val stateLock = managerField("stateLock").get(StatusBarManager)!!
        synchronized(stateLock) {
            val startEpoch = managerField("stateEpoch").getInt(StatusBarManager)
            managerField("hasDispatchedNonEmpty").setBoolean(StatusBarManager, true)
            managerField("reconcilePending").setBoolean(StatusBarManager, false)
            managerField("lastAppliedFlags").set(StatusBarManager, setOf(StatusBarManager.FLAG_CLOCK))

            try {
                StatusBarManager.onShizukuBinderDead()

                assertEquals(startEpoch + 1, managerField("stateEpoch").getInt(StatusBarManager))
                assertTrue(managerField("reconcilePending").getBoolean(StatusBarManager))
                assertNull(managerField("lastAppliedFlags").get(StatusBarManager))
            } finally {
                managerField("hasDispatchedNonEmpty").setBoolean(StatusBarManager, false)
                managerField("reconcilePending").setBoolean(StatusBarManager, false)
                managerField("lastAppliedFlags").set(StatusBarManager, null)
            }
        }
    }

    private fun managerField(name: String) =
        StatusBarManager::class.java.getDeclaredField(name).apply { isAccessible = true }

    private fun declaredField(name: String) =
        StatusBarServiceController::class.java.getDeclaredField(name).apply { isAccessible = true }

    private fun booleanField(name: String): Boolean = declaredField(name).getBoolean(StatusBarServiceController)

    private fun setIntField(name: String, value: Int) {
        declaredField(name).setInt(StatusBarServiceController, value)
    }

    private fun setBooleanField(name: String, value: Boolean) {
        declaredField(name).setBoolean(StatusBarServiceController, value)
    }

    private fun setObjectField(name: String, value: Any?) {
        declaredField(name).set(StatusBarServiceController, value)
    }

    private fun resetControllerState() {
        val controllerLock = declaredField("lock").get(StatusBarServiceController)!!
        synchronized(controllerLock) {
            setIntField("lastAppliedPrimaryMask", StatusBarServiceController.DISABLE_NONE)
            setIntField("lastAppliedSecondaryMask", StatusBarServiceController.DISABLE2_NONE)
            setBooleanField("primaryReconcilePending", false)
            setBooleanField("secondaryReconcilePending", false)
            setBooleanField("secondaryUnsupportedForProxy", false)
            setObjectField("cachedCallerPackage", null)
            setObjectField("cachedRawBinder", null)
            setObjectField("cachedService", null)
            setObjectField("cachedServiceClass", null)
            setObjectField("cachedPrimaryMethod", null)
            setObjectField("cachedSecondaryMethod", null)
        }
    }
}
