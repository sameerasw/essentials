/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: SwipeUpBubbleHandler.kt
 * Description: Bubbles the foreground app when a navigation swipe is carried to the top of the screen.
 */

package com.sameerasw.essentials.services.handlers

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.Surface
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.input.InputEvent
import com.sameerasw.essentials.input.InputEventReader
import com.sameerasw.essentials.utils.AppBubble
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.ShellUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.concurrent.thread

class SwipeUpBubbleHandler(
    private val context: Context,
    private val foregroundPackage: () -> String?,
    private val islandAvailable: () -> Boolean,
    private val showHint: (shown: Boolean, expandsApp: Boolean, proximity: Float) -> Unit,
) {
    private data class TouchDevice(
        val path: String,
        val maxY: Int,
    )

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val readers = mutableListOf<InputEventReader>()

    @Volatile
    private var generation = 0
    private var running = false

    fun update(screenOn: Boolean) {
        val wanted =
            screenOn &&
                SettingsRepository(context).getBoolean(SettingsRepository.KEY_SWIPE_UP_BUBBLE, false) &&
                ShellUtils.isAvailable(context) &&
                ShellUtils.hasPermission(context)
        if (wanted == running) return
        if (wanted) start() else stop()
    }

    fun stop() {
        running = false
        generation++
        synchronized(readers) {
            readers.forEach { it.close() }
            readers.clear()
        }
    }

    private fun start() {
        running = true
        val session = ++generation
        thread(name = "swipe-bubble-scan") {
            val output = ShellUtils.runCommandWithOutput(context, "getevent -pl", notifyOnError = false).orEmpty()
            parseTouchDevices(output).forEach { device ->
                thread(name = "swipe-bubble-read") { read(device, session) }
            }
        }
    }

    private fun parseTouchDevices(output: String): List<TouchDevice> =
        output
            .split("add device")
            .mapNotNull { block ->
                val path = PATH.find(block)?.value ?: return@mapNotNull null
                if ("ABS_MT_POSITION_X" !in block) return@mapNotNull null
                val maxY = MAX_Y.find(block)?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
                TouchDevice(path, maxY)
            }

    private fun read(
        device: TouchDevice,
        session: Int,
    ) {
        val reader = InputEventReader(device.path)
        synchronized(readers) {
            if (session != generation || !reader.open()) return
            readers.add(reader)
        }
        val gesture = Gesture(device.maxY)
        while (session == generation) {
            val event = reader.readEvent() ?: break
            gesture.accept(event)
        }
        main.post { gesture.cancel() }
        reader.close()
    }

    // Follows the first finger only, a second finger cancels the gesture
    private inner class Gesture(
        private val maxY: Int,
    ) {
        private var slot = 0
        private var y = -1
        private var starting = false
        private var lifted = false
        private var secondFinger = false

        private var target: Deferred<AppBubble.Foreground?>? = null
        private var reopenOnLift: String? = null
        private var useIsland = false
        private var hintShown = false
        private var hintProximity = 0f
        private var expandsApp = false
        private var tracking = false
        private var inTopZone = false

        private val hold = Runnable { trigger() }

        private fun trigger() {
            val query = target ?: return
            scope.launch {
                val foreground = query.await()
                Log.d(TAG, "Held at top: $foreground")
                if (foreground == null) return@launch
                if (target !== query || !inTopZone) return@launch
                hideHint()
                HapticUtil.performDetachHaptic(context, HOLD_HAPTIC_STRENGTH)
                target = null
                if (foreground.isBubbled) reopenOnLift = foreground.packageName
                val toggled = AppBubble.toggle(context, foreground)
                Log.d(TAG, "Toggle ${foreground.packageName}: $toggled")
            }
        }

        // Letting go on the island needs no hold, unless the hold has already triggered
        private fun triggerOnLift() {
            val query = target ?: return
            cancel()
            scope.launch {
                val foreground = query.await() ?: return@launch
                HapticUtil.performDetachHaptic(context, HOLD_HAPTIC_STRENGTH)
                val toggled = AppBubble.toggle(context, foreground)
                Log.d(TAG, "Toggle on lift ${foreground.packageName}: $toggled")
                if (foreground.isBubbled) reopen(foreground.packageName)
            }
        }

        // The island is the target, so the finger is followed on the way there
        private fun followIsland(position: Int) {
            val height = position.toFloat() / maxY
            if (height > HINT_ZONE) {
                hideHint()
                return
            }
            val proximity = ((PULL_ZONE - height) / (PULL_ZONE - ISLAND_ZONE)).coerceIn(0f, 1f)
            val stepped = (proximity * PULL_STEPS).toInt() / PULL_STEPS.toFloat()
            if (!hintShown || stepped != hintProximity) {
                hintShown = true
                hintProximity = stepped
                showHint(true, expandsApp, stepped)
            }
        }

        private fun hideHint() {
            if (!hintShown) return
            hintShown = false
            hintProximity = 0f
            showHint(false, expandsApp, 0f)
        }

        fun accept(event: InputEvent) {
            if (event.type == EV_ABS) {
                when (event.code) {
                    ABS_MT_SLOT -> slot = event.value
                    ABS_MT_TRACKING_ID ->
                        if (slot != 0) {
                            if (event.value >= 0) secondFinger = true
                        } else if (event.value >= 0) {
                            starting = true
                            lifted = false
                            secondFinger = false
                        } else {
                            lifted = true
                        }
                    ABS_MT_POSITION_Y -> if (slot == 0) y = event.value
                }
            } else if (event.type == EV_SYN && event.code == SYN_REPORT) {
                val position = y
                val down = starting
                val up = lifted
                val multiTouch = secondFinger
                starting = false
                lifted = false
                main.post { frame(position, down, up, multiTouch) }
            }
        }

        private fun frame(
            position: Int,
            down: Boolean,
            up: Boolean,
            multiTouch: Boolean,
        ) {
            if (down) begin(position)
            if (!tracking) return
            if (multiTouch) {
                cancel()
                return
            }
            if (useIsland && target != null) followIsland(position)
            // Leaving takes a little further than entering, so a finger resting on the edge keeps its timer
            val zone = if (useIsland) ISLAND_ZONE else TOP_ZONE
            val top = position < maxY * if (inTopZone) zone + ZONE_SLACK else zone
            if (top != inTopZone) {
                inTopZone = top
                Log.d(TAG, "${if (top) "Entered" else "Left"} target at ${position.toFloat() / maxY}")
                if (top) {
                    main.postDelayed(hold, if (useIsland) ISLAND_HOLD_MS else HOLD_MS)
                } else {
                    main.removeCallbacks(hold)
                }
            }
            if (up) {
                if (useIsland && inTopZone) triggerOnLift()
                val packageName = reopenOnLift
                cancel()
                if (packageName != null) reopen(packageName)
            }
        }

        private fun begin(position: Int) {
            cancel()
            if (position < maxY * BOTTOM_ZONE || !isPortraitAndUnlocked()) return
            val packageName = foregroundPackage() ?: return
            val query = scope.async { AppBubble.foreground(context, packageName) }
            target = query
            tracking = true
            useIsland =
                SettingsRepository(context).getBoolean(SettingsRepository.KEY_SWIPE_UP_BUBBLE_USE_ISLAND, true) &&
                    islandAvailable()
            expandsApp = false
            scope.launch {
                val foreground = query.await() ?: return@launch
                if (target !== query) return@launch
                expandsApp = foreground.isBubbled
                if (hintShown) showHint(true, expandsApp, hintProximity)
            }
        }

        fun cancel() {
            hideHint()
            main.removeCallbacks(hold)
            tracking = false
            inTopZone = false
            target = null
            reopenOnLift = null
        }
    }

    // Lifting after the swipe can send the full screen app home, so it is brought back
    private fun reopen(packageName: String) {
        scope.launch {
            delay(SYSTEM_GESTURE_MS)
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return@launch
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { Log.w(TAG, "Couldn't reopen $packageName", it) }
        }
    }

    private fun isPortraitAndUnlocked(): Boolean {
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val locked = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        return display?.rotation == Surface.ROTATION_0 && !locked
    }

    private companion object {
        const val TAG = "SwipeUpBubble"
        const val EV_SYN = 0
        const val SYN_REPORT = 0
        const val EV_ABS = 3
        const val ABS_MT_SLOT = 47
        const val ABS_MT_POSITION_Y = 54
        const val ABS_MT_TRACKING_ID = 57
        const val BOTTOM_ZONE = 0.96f
        const val TOP_ZONE = 0.2f
        const val HINT_ZONE = 0.55f
        const val PULL_ZONE = 0.42f
        const val ISLAND_ZONE = 0.24f
        const val ZONE_SLACK = 0.04f
        const val PULL_STEPS = 10
        const val HOLD_MS = 500L
        const val ISLAND_HOLD_MS = 1_000L
        const val HOLD_HAPTIC_STRENGTH = 0.5f
        const val SYSTEM_GESTURE_MS = 500L
        val PATH = Regex("/dev/input/event\\d+")
        val MAX_Y = Regex("ABS_MT_POSITION_Y\\s*:.*?max (\\d+)")
    }
}
