/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Activities
 * File: DeepLinkActivity.kt
 * Description: Entry point for essentials:// and web links, forwarded to the main activity.
 */

package com.sameerasw.essentials.ui.activities

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.sameerasw.essentials.domain.deeplink.DeepLinks
import com.sameerasw.essentials.utils.AppIconUtil

class DeepLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data
        if (uri != null) {
            startActivity(
                AppIconUtil.mainIntent(this).apply {
                    putExtra(DeepLinks.EXTRA_URI, uri.toString())
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                },
            )
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
