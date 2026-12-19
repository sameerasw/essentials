/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: ActionClipboard.kt
 * Description: Copies a configured action to the clipboard and reads it back.
 */

package com.sameerasw.essentials.domain.diy

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import com.google.gson.JsonObject
import com.google.gson.JsonParser

object ActionClipboard {
    private const val KEY = "essentialsAction"

    fun copy(
        context: Context,
        action: Action,
    ) {
        val json = JsonObject().apply { add(KEY, ActionGsonAdapter.gson.toJsonTree(action, Action::class.java)) }
        val clip = ClipData.newPlainText(KEY, json.toString())
        // Actions can carry tokens, so keep them out of the clipboard preview
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    }

    fun read(context: Context): Action? {
        val text =
            context
                .getSystemService(ClipboardManager::class.java)
                .primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.text
                ?.toString() ?: return null
        val element = runCatching { JsonParser.parseString(text).asJsonObject.get(KEY) }.getOrNull() ?: return null
        return ActionGsonAdapter.fromJson(element.toString())
    }
}
