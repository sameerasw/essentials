/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Security Utilities
 * File: BiometricHelper.kt
 * Description: BiometricPrompt wrapper for authenticating user identity.
 */

package com.sameerasw.essentials.utils

import com.sameerasw.essentials.R
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.sameerasw.essentials.data.repository.SettingsRepository

object BiometricHelper {
    private val biometricAuthenticators: Int
        get() =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            }

    fun canUseBiometrics(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(biometricAuthenticators) == BiometricManager.BIOMETRIC_SUCCESS

    // Keeps the screen lock fallback when biometrics can't be used, or there would be no way in
    private fun isBiometricsOnly(context: Context): Boolean =
        SettingsRepository(context).getBoolean(SettingsRepository.KEY_BIOMETRICS_ONLY) && canUseBiometrics(context)

    fun allowedAuthenticators(context: Context): Int =
        if (isBiometricsOnly(context)) {
            biometricAuthenticators
        } else {
            biometricAuthenticators or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }

    fun promptInfo(
        context: Context,
        title: String,
        subtitle: String,
    ): BiometricPrompt.PromptInfo {
        val authenticators = allowedAuthenticators(context)
        val builder =
            BiometricPrompt.PromptInfo
                .Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(authenticators)
                .setConfirmationRequired(false)
        // Required without the screen lock option, and not allowed with it
        if (authenticators and BiometricManager.Authenticators.DEVICE_CREDENTIAL == 0) {
            builder.setNegativeButtonText(context.getString(R.string.action_cancel))
        }
        return builder.build()
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String = activity.getString(R.string.auth_required_title),
        subtitle: String = activity.getString(R.string.auth_confirm_identity_proceed),
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {},
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val biometricPrompt =
            BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(
                        errorCode: Int,
                        errString: CharSequence,
                    ) {
                        super.onAuthenticationError(errorCode, errString)
                        onError(errString.toString())
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        onError(activity.getString(com.sameerasw.essentials.R.string.error_auth_failed))
                    }
                },
            )

        biometricPrompt.authenticate(promptInfo(activity, title, subtitle))
    }
}
