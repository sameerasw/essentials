/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Application Activities
 * File: AppLockActivity.kt
 * Description: Activity component for AppLockActivity.kt.
 */

package com.sameerasw.essentials

import androidx.compose.ui.res.stringResource
import com.sameerasw.essentials.R
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import java.util.concurrent.Executor

class AppLockActivity : AppCompatActivity() {
    private lateinit var executor: Executor
    private lateinit var biometricPrompt: BiometricPrompt
    private lateinit var promptInfo: BiometricPrompt.PromptInfo
    private var packageToLock: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        packageToLock = intent.getStringExtra("package_to_lock")
        if (packageToLock == null) {
            finish()
            return
        }

        val appLabel =
            try {
                val appInfo = packageManager.getApplicationInfo(packageToLock!!, 0)
                packageManager.getApplicationLabel(appInfo).toString()
            } catch (e: PackageManager.NameNotFoundException) {
                packageToLock
            }

        setContent {
            EssentialsTheme {
                AppLockScreen()
            }
        }

        executor = ContextCompat.getMainExecutor(this)
        biometricPrompt =
            BiometricPrompt(
                this,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationError(
                        errorCode: Int,
                        errString: CharSequence,
                    ) {
                        super.onAuthenticationError(errorCode, errString)
                        Log.d("AppLock", "Authentication error: $errString ($errorCode)")
                        notifyFailureAndFinish()
                    }

                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        Log.d("AppLock", "Authentication succeeded!")
                        notifySuccessAndFinish()
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        Log.d("AppLock", "Authentication failed")
                    }
                },
            )

        val authenticators = com.sameerasw.essentials.utils.BiometricHelper.allowedAuthenticators(this)
        val promptInfoBuilder =
            BiometricPrompt.PromptInfo
                .Builder()
                .setTitle(getString(R.string.feat_app_lock_title))
                .setSubtitle(getString(R.string.app_lock_unlock_to_access, appLabel))
                .setAllowedAuthenticators(authenticators)
                .setConfirmationRequired(false)
        if (authenticators and androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL == 0) {
            promptInfoBuilder.setNegativeButtonText(getString(R.string.action_cancel))
        }
        promptInfo = promptInfoBuilder.build()

        biometricPrompt.authenticate(promptInfo)
    }

    @Composable
    private fun AppLockScreen() {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(top = 140.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(96.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_shield_lock_24),
                        contentDescription = stringResource(R.string.content_desc_lock_icon),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier =
                            Modifier
                                .size(80.dp)
                                .align(Alignment.Center),
                    )

                    AsyncImage(
                        model = R.mipmap.ic_launcher_round,
                        contentDescription = stringResource(R.string.content_desc_essentials_icon),
                        modifier =
                            Modifier
                                .size(32.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background)
                                .padding(2.dp),
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                TranslatableText(
                    stringResId = R.string.app_lock_locked_title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Spacer(modifier = Modifier.height(8.dp))

                TranslatableText(
                    stringResId = R.string.app_lock_locked_desc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .padding(horizontal = 48.dp)
                            .alpha(0.6f),
                )
            }
        }
    }

    private fun notifySuccessAndFinish() {
        val intent =
            Intent("APP_AUTHENTICATED").apply {
                `package` = packageName
                putExtra("package_name", packageToLock)
            }
        sendBroadcast(intent)

        val accessibilityIntent =
            Intent(this, ScreenOffAccessibilityService::class.java).apply {
                action = "APP_AUTHENTICATED"
                putExtra("package_name", packageToLock)
            }
        startService(accessibilityIntent)

        finish()
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun notifyFailureAndFinish() {
        val intent =
            Intent("APP_AUTHENTICATION_FAILED").apply {
                `package` = packageName
            }
        sendBroadcast(intent)

        val serviceIntent =
            Intent(this, ScreenOffAccessibilityService::class.java).apply {
                action = "APP_AUTHENTICATION_FAILED"
            }
        startService(serviceIntent)
        finish()
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        notifyFailureAndFinish()
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }
}
