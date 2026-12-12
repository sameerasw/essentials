/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities
 * File: PlayServices.kt
 * Description: Checks Google Play services so calls to it can be skipped when it is missing or disabled.
 */

package com.sameerasw.essentials.utils

import android.content.Context
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability

object PlayServices {
    // Calling a Play services API while it is disabled makes it post an "enable Google Play services" notification
    fun isAvailable(context: Context): Boolean =
        runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)
}
