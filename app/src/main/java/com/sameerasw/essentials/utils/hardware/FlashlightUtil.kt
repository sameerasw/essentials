/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Hardware Utilities
 * File: FlashlightUtil.kt
 * Description: Controls camera torch intensity and pulse patterns.
 */

package com.sameerasw.essentials.utils

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

object FlashlightUtil {
    private const val TAG = "FlashlightUtil"

    private val maxLevels = ConcurrentHashMap<String, Int>()

    @Volatile
    private var torchCameraId: String? = null

    private fun safeSetTorchMode(
        cameraManager: CameraManager,
        cameraId: String,
        enabled: Boolean,
    ): Boolean {
        try {
            cameraManager.setTorchMode(cameraId, enabled)
            return true
        } catch (e: CameraAccessException) {
            if (e.reason == CameraAccessException.CAMERA_IN_USE) {
                return false
            }
            Log.e(TAG, "Failed to set torch mode ($enabled) for camera $cameraId", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set torch mode ($enabled) for camera $cameraId", e)
        }
        return true
    }

    private fun safeSetTorchStrength(
        cameraManager: CameraManager,
        cameraId: String,
        level: Int,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        try {
            cameraManager.turnOnTorchWithStrengthLevel(cameraId, level)
            return true
        } catch (e: CameraAccessException) {
            if (e.reason == CameraAccessException.CAMERA_IN_USE) {
                return false
            }
            Log.e(TAG, "Failed to set torch strength ($level) for camera $cameraId", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set torch strength ($level) for camera $cameraId", e)
        }
        return true
    }

    suspend fun warmUp(context: Context): String? =
        withContext(Dispatchers.IO) {
            getCameraId(context)?.also { getMaxLevel(context, it) }
        }

    fun isIntensitySupported(
        context: Context,
        cameraId: String,
    ): Boolean = getMaxLevel(context, cameraId) > 1

    fun getMaxLevel(
        context: Context,
        cameraId: String,
    ): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1
        maxLevels[cameraId]?.let { return it }
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return try {
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            val maxLevel = characteristics.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
            maxLevels[cameraId] = maxLevel
            maxLevel
        } catch (e: Exception) {
            Log.e(TAG, "Error reading max torch level", e)
            1
        }
    }

    fun getDefaultLevel(
        context: Context,
        cameraId: String,
    ): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return try {
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            characteristics.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) ?: 1
        } catch (e: Exception) {
            1
        }
    }

    fun getCurrentLevel(
        context: Context,
        cameraId: String,
    ): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return try {
            cameraManager.getTorchStrengthLevel(cameraId)
        } catch (e: Exception) {
            1
        }
    }

    /**
     * Smoothly transitions the flashlight intensity between two levels.
     * Level 0 means the torch is OFF.
     */
    suspend fun fadeFlashlight(
        context: Context,
        cameraId: String,
        fromLevel: Int,
        toLevel: Int,
        durationMs: Long = 250L,
        steps: Int = 10,
    ): Boolean =
        withContext(Dispatchers.Default) {
            Log.d(
                TAG,
                "fadeFlashlight: from=$fromLevel, to=$toLevel, duration=${durationMs}ms, steps=$steps",
            )
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || DeviceUtils.isMediatekDevice()) {
                return@withContext safeSetTorchMode(cameraManager, cameraId, toLevel > 0)
            }

            val effectiveSteps = steps.coerceAtLeast(1)
            val delayPerStep = (durationMs / effectiveSteps).coerceAtLeast(10L)
            try {
                var success = true
                for (i in 1..effectiveSteps) {
                    val level = fromLevel + ((toLevel - fromLevel) * i / effectiveSteps)
                    success =
                        if (level > 0) {
                            safeSetTorchStrength(cameraManager, cameraId, level)
                        } else if (i == effectiveSteps) {
                            safeSetTorchMode(cameraManager, cameraId, false)
                        } else {
                            true
                        }

                    if (!success) return@withContext false

                    delay(delayPerStep)
                }

                if (toLevel > 0) {
                    safeSetTorchStrength(cameraManager, cameraId, toLevel)
                } else {
                    safeSetTorchMode(cameraManager, cameraId, false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e !is CameraAccessException || e.reason != CameraAccessException.CAMERA_IN_USE) {
                    Log.e(TAG, "Error during flashlight fade", e)
                    return@withContext safeSetTorchMode(cameraManager, cameraId, toLevel > 0)
                }
                false
            }
        }

    /**
     * Legacy wrapper for backward compatibility or simpler calls.
     */
    suspend fun fadeFlashlight(
        context: Context,
        cameraId: String,
        targetOn: Boolean,
        maxLevel: Int = getMaxLevel(context, cameraId),
        durationMs: Long = 400L,
        steps: Int = 20,
    ): Boolean {
        val currentLevel = if (targetOn) 0 else getCurrentLevel(context, cameraId)
        val targetLevel = if (targetOn) maxLevel else 0
        return fadeFlashlight(context, cameraId, currentLevel, targetLevel, durationMs, steps)
    }

    fun getCameraId(context: Context): String? {
        torchCameraId?.let { return it }
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        try {
            var targetCameraId: String? = null
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val flashAvailable = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: false
                val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                if (flashAvailable && lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                    targetCameraId = id
                    break
                }
            }
            if (targetCameraId == null) {
                for (id in cameraManager.cameraIdList) {
                    val chars = cameraManager.getCameraCharacteristics(id)
                    if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) {
                        targetCameraId = id
                        break
                    }
                }
            }
            torchCameraId = targetCameraId
            return targetCameraId
        } catch (e: Exception) {
            Log.e(TAG, "Error getting camera ID", e)
        }
        return null
    }
}
