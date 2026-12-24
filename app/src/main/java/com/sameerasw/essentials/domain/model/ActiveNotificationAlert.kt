/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Models
 * File: ActiveNotificationAlert.kt
 * Description: Data class representing an incoming notification alert for Duo notification island.
 */

package com.sameerasw.essentials.domain.model

import android.app.PendingIntent
import android.graphics.Bitmap

data class ActiveNotificationAlert(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val icon: Bitmap?,
    val contentIntent: PendingIntent?,
    val timestamp: Long = System.currentTimeMillis(),
    val appColor: Int? = null,
    val senderName: String? = null,
    val appName: String? = null,
    val appIcon: Bitmap? = null,
    val actions: List<NotificationActionItem> = emptyList(),
    val chatIcon: Bitmap? = null,
    val isSilent: Boolean = false,
    val blockedByDnd: Boolean = false,
    val otpCode: String? = null,
    val ongoing: Boolean = false,
    val autoCancel: Boolean = false,
    val isConversation: Boolean = false,
    val hubOnly: Boolean = false,
    val themedIcon: Bitmap? = null,
    val smallIcon: Bitmap? = null,
    val image: Bitmap? = null,
    val expandedText: String? = null,
    val categoryId: String? = null,
)

