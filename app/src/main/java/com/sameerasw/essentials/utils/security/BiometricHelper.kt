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
    fun allowedAuthenticators(context: Context): Int {
        val biometrics =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            }
        val biometricsOnly = SettingsRepository(context).getBoolean(SettingsRepository.KEY_BIOMETRICS_ONLY, false)
        return if (biometricsOnly) { biometrics } else { biometrics or BiometricManager.Authenticators.DEVICE_CREDENTIAL } //@neoapps-dev: disables DEVICE_CREDENTIAL when the option is enabled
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

        val authenticators = allowedAuthenticators(activity)
        val promptInfoBuilder =
            BiometricPrompt.PromptInfo
                .Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(authenticators)
                .setConfirmationRequired(false)
        if (authenticators and BiometricManager.Authenticators.DEVICE_CREDENTIAL == 0) { //@neoapps-dev: biometric-only prompt needs a cancel button or itll crash lol
            promptInfoBuilder.setNegativeButtonText(activity.getString(R.string.action_cancel))
        }

        biometricPrompt.authenticate(promptInfoBuilder.build())
    }
}
