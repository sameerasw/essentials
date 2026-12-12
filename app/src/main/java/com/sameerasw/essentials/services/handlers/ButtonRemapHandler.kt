/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: ButtonRemapHandler.kt
 * Description: Background service component for ButtonRemapHandler.kt.
 */

package com.sameerasw.essentials.services.handlers

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import android.view.KeyEvent
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.HapticFeedbackType
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.model.PowerChoice
import com.sameerasw.essentials.domain.model.RemapInput
import com.sameerasw.essentials.domain.model.RemapScreenState
import com.sameerasw.essentials.domain.model.RemapSlot
import com.sameerasw.essentials.services.InputEventListenerService
import com.sameerasw.essentials.services.automation.executors.CombinedActionExecutor
import com.sameerasw.essentials.utils.CameraFlipButton
import com.sameerasw.essentials.utils.CameraSession
import com.sameerasw.essentials.utils.PowerButtonGestures
import com.sameerasw.essentials.utils.ShellUtils
import com.sameerasw.essentials.utils.getActiveRemapActions
import com.sameerasw.essentials.utils.lensInUseAt
import com.sameerasw.essentials.utils.openLens
import com.sameerasw.essentials.utils.performHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ButtonRemapHandler(
    private val service: AccessibilityService,
    private val flashlightHandler: FlashlightHandler,
    private val volumeStepsHandler: VolumeStepsHandler,
    private val cameraSessions: () -> List<CameraSession> = { emptyList() },
) {
    private val settingsRepository = SettingsRepository(service)
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var isLongPressTriggered: Boolean = false
    private var lastPressedKeyCode: Int = -1
    private var heldKeyCode: Int = -1
    private var lastPendingActions: List<Action> = emptyList()
    private var sequenceJob: Job? = null
    private val longPressTimeout = 500L
    private val powerSettleMs = 250L
    private val flipAttempts = 10
    private val flipRetryMs = 300L

    var isVolumeDialogVisible: Boolean = false

    private val longPressRunnable =
        Runnable {
            isLongPressTriggered = true
            handleLongPress(lastPendingActions)
        }

    fun onKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }

        val prefs = service.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
        val isPauseOnVolumeDialogEnabled = prefs.getBoolean("button_remap_pause_on_volume_dialog", true)
        if (isPauseOnVolumeDialogEnabled && isVolumeDialogVisible) {
            return false
        }

        val isButtonRemapEnabled = prefs.getBoolean("button_remap_enabled", false)
        val isButtonRemapUseShizuku = prefs.getBoolean("button_remap_use_shizuku", false)
        val isAdjustEnabled = prefs.getBoolean("flashlight_adjust_intensity_enabled", false)
        val isGlobalEnabled = prefs.getBoolean("flashlight_global_enabled", false)

        val powerManager = service.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isScreenInteractive =
            try {
                powerManager.isInteractive
            } catch (e: Exception) {
                false
            }

        val isAod = isAodShowing()

        val devicePathDetected =
            !prefs.getString("shizuku_detected_device_path", null).isNullOrEmpty()
        val listenerActive = prefs.getBoolean(InputEventListenerService.PREF_LISTENER_ACTIVE, false)

        val useShell =
            isButtonRemapUseShizuku ||
                ShellUtils.isRootEnabled(service)

        val shizukuOwnsKeys =
            useShell && isButtonRemapEnabled && devicePathDetected && listenerActive && !isScreenInteractive && !isAod &&
                com.sameerasw.essentials.utils.ShellUtils.isAvailable(service) &&
                com.sameerasw.essentials.utils.ShellUtils.hasPermission(service)

        if (shizukuOwnsKeys) {
            val isTorchControl =
                flashlightHandler.isTorchOn && (isAdjustEnabled || isGlobalEnabled) && flashlightHandler.canAdjustIntensity()

            val slot = RemapSlot.forKeyCode(keyCode, isScreenOn = false)
            val isMapped = slot != null && settingsRepository.getActiveRemapActions(service, slot).isNotEmpty()

            if (isMapped || isTorchControl) {
                return true
            }
        }

        // Flashlight Brightness Control (Volume Keys + Torch On)
        if (flashlightHandler.isTorchOn && (isAdjustEnabled || isGlobalEnabled) && flashlightHandler.canAdjustIntensity()) {
            val isAlwaysTurnOffEnabled =
                prefs.getBoolean("flashlight_always_turn_off_enabled", false)
            val isFlashlightCapableButton = isFlashlightMapped(keyCode)
            val mappedActions =
                RemapSlot
                    .forKeyCode(keyCode, isScreenInteractive)
                    ?.let { settingsRepository.getActiveRemapActions(service, it) }
                    .orEmpty()

            val targetLongPressActions: List<Action> =
                if (isAlwaysTurnOffEnabled && isFlashlightCapableButton) {
                    listOf(Action.ToggleFlashlight)
                } else {
                    mappedActions.ifEmpty { listOf(Action.ToggleFlashlight) }
                }

            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.repeatCount == 0) {
                    isLongPressTriggered = false
                    lastPressedKeyCode = keyCode
                    heldKeyCode = keyCode
                    lastPendingActions = targetLongPressActions
                    handler.postDelayed(longPressRunnable, longPressTimeout)
                }
                return true
            } else if (event.action == KeyEvent.ACTION_UP) {
                handler.removeCallbacks(longPressRunnable)
                if (!isLongPressTriggered) {
                    flashlightHandler.adjustFlashlightIntensity(keyCode == KeyEvent.KEYCODE_VOLUME_UP)
                }
                return true
            }
        }

        if (!isButtonRemapEnabled) return false

        val slot = RemapSlot.forKeyCode(keyCode, isScreenInteractive) ?: return false
        val actions = settingsRepository.getActiveRemapActions(service, slot)
        val isAlwaysTurnOffEnabled = prefs.getBoolean("flashlight_always_turn_off_enabled", false)

        val finalActions =
            if (flashlightHandler.isTorchOn && isAlwaysTurnOffEnabled && isFlashlightMapped(keyCode)) {
                listOf(Action.ToggleFlashlight)
            } else {
                actions
            }

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            heldKeyCode = if (finalActions.isEmpty()) -1 else keyCode
        }
        if (heldKeyCode != keyCode) return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount == 0) {
                lastPressedKeyCode = keyCode
                lastPendingActions = finalActions
                isLongPressTriggered = false
                handler.postDelayed(longPressRunnable, longPressTimeout)
            }
            return true
        } else if (event.action == KeyEvent.ACTION_UP) {
            handler.removeCallbacks(longPressRunnable)
            if (!isLongPressTriggered && !volumeStepsHandler.adjustIfEnabled(keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
                // Short press - re-simulate volume behavior
                val am = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val direction =
                    if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                am.adjustSuggestedStreamVolume(
                    direction,
                    AudioManager.USE_DEFAULT_STREAM_TYPE,
                    AudioManager.FLAG_SHOW_UI,
                )
            }
            return true
        }

        return true
    }

    fun handleExternalVolumeLongPress(intent: Intent) {
        if (intent.action == InputEventListenerService.ACTION_VOLUME_LONG_PRESSED) {
            val direction = intent.getStringExtra(InputEventListenerService.EXTRA_DIRECTION)
            if (direction != null) {
                val isScreenOn =
                    try {
                        (service.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
                    } catch (e: Exception) {
                        false
                    }

                val slot = RemapSlot.forVolume(isUp = direction == "UP", isScreenOn = isScreenOn)
                handleLongPress(settingsRepository.getActiveRemapActions(service, slot))
            }
        }
    }

    fun handlePowerGesture(intent: Intent) {
        val prefs = service.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("button_remap_enabled", false)) return

        val gestureName = intent.getStringExtra(InputEventListenerService.EXTRA_POWER_GESTURE)
        val screenOn = intent.getBooleanExtra(InputEventListenerService.EXTRA_SCREEN_ON_BEFORE, true)

        when (gestureName) {
            "DOUBLE_PRESS" -> {
                val firstPressAt = intent.getLongExtra(InputEventListenerService.EXTRA_FIRST_PRESS_AT, 0L)
                val lensBefore = if (firstPressAt > 0) lensInUseAt(cameraSessions(), firstPressAt) else null
                val flip =
                    screenOn &&
                        settingsRepository.getBoolean(SettingsRepository.KEY_BUTTON_REMAP_POWER_CAMERA_FLIP, false) &&
                        lensBefore != null
                if (flip) {
                    scope.launch {
                        delay(powerSettleMs)
                        flipCamera(lensBefore)
                    }
                }
            }
            "HOLD" -> {
                if (!PowerButtonGestures.isHoldHandled(settingsRepository)) return
                val slot = RemapSlot(RemapInput.POWER_HOLD, if (screenOn) RemapScreenState.ON else RemapScreenState.OFF)
                val choice = settingsRepository.getPowerChoice(slot)
                scope.launch {
                    delay(powerSettleMs)
                    when (choice) {
                        PowerChoice.ASSISTANT -> {
                            sendKey("KEYCODE_WAKEUP")
                            sendKey("KEYCODE_ASSIST")
                        }
                        PowerChoice.POWER_MENU -> {
                            sendKey("KEYCODE_WAKEUP")
                            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
                        }
                        PowerChoice.ACTIONS -> {
                            sendKey(if (screenOn) "KEYCODE_WAKEUP" else "KEYCODE_SLEEP")
                            handleLongPress(settingsRepository.getActiveRemapActions(service, slot))
                        }
                    }
                }
            }
        }
    }

    private suspend fun flipCamera(lensBefore: Int) {
        var attemptsLeft = flipAttempts
        var openLens: Int? = null
        while (attemptsLeft > 0) {
            delay(flipRetryMs)
            attemptsLeft--
            openLens = openLens(cameraSessions())
            if (openLens != null) break
        }
        if (openLens == null || openLens != lensBefore) return

        if (CameraFlipButton.click(service)) return
        while (attemptsLeft > 0) {
            delay(flipRetryMs)
            attemptsLeft--
            if (CameraFlipButton.click(service)) return
        }
    }

    private suspend fun sendKey(keyCode: String) {
        withContext(Dispatchers.IO) {
            ShellUtils.runCommand(service, "input keyevent $keyCode", notifyOnError = false)
        }
    }

    private fun isFlashlightMapped(keyCode: Int): Boolean =
        listOf(true, false).any { isScreenOn ->
            RemapSlot
                .forKeyCode(keyCode, isScreenOn)
                ?.let {
                    settingsRepository.getRemapActions(it.prefKey) + settingsRepository.getRemapActions(it.idlePrefKey)
                }.orEmpty()
                .any { it is Action.ToggleFlashlight }
        }

    private fun handleLongPress(actions: List<Action>) {
        if (actions.isEmpty() || sequenceJob?.isActive == true) return
        sequenceJob = scope.launch {
            if (actions.any { it !is Action.ToggleFlashlight }) {
                triggerHapticFeedback()
            }
            actions.forEachIndexed { index, action ->
                if (index > 0) delay(CombinedActionExecutor.ACTION_SEQUENCE_GAP_MS)
                try {
                    if (action is Action.ToggleFlashlight) {
                        flashlightHandler.toggleFlashlight()
                    } else {
                        CombinedActionExecutor.execute(service, action)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun triggerHapticFeedback() {
        try {
            val vibrator =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    service.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    service.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }

            if (vibrator != null) {
                // Use default from Button Remap preference
                val prefs = service.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
                val typeName =
                    prefs.getString("button_remap_haptic_type", HapticFeedbackType.DOUBLE.name)
                val type =
                    try {
                        HapticFeedbackType.valueOf(typeName ?: HapticFeedbackType.DOUBLE.name)
                    } catch (_: Exception) {
                        HapticFeedbackType.DOUBLE
                    }
                performHapticFeedback(
                    vibrator,
                    if (type.name == "LONG") HapticFeedbackType.DOUBLE else type,
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun isAodShowing(): Boolean =
        try {
            val displayManager = service.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            display?.state == Display.STATE_DOZE || display?.state == Display.STATE_DOZE_SUSPEND
        } catch (_: Exception) {
            false
        }
}
