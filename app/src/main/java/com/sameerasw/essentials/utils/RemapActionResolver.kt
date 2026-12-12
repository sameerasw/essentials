/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities
 * File: RemapActionResolver.kt
 * Description: Picks the Button Remap actions that apply to the current media playback state.
 */

package com.sameerasw.essentials.utils

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.model.RemapSlot
import com.sameerasw.essentials.services.NotificationListener

fun SettingsRepository.getActiveRemapActions(
    context: Context,
    slot: RemapSlot,
): List<Action> {
    val isIdle = getBoolean(slot.idleEnabledPrefKey, false) && !isMediaPlaying(context)
    return getRemapActions(if (isIdle) slot.idlePrefKey else slot.prefKey)
}

private fun isMediaPlaying(context: Context): Boolean {
    if (context.getSystemService(AudioManager::class.java)?.isMusicActive == true) return true
    // Covers casting, where nothing plays on the phone itself. Needs notification access.
    return runCatching {
        context
            .getSystemService(MediaSessionManager::class.java)
            ?.getActiveSessions(ComponentName(context, NotificationListener::class.java))
            ?.any { it.playbackState?.state == PlaybackState.STATE_PLAYING } == true
    }.getOrDefault(false)
}
