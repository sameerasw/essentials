/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: WearOS Companion
 * File: WatchControls.kt
 * Description: Stores, runs and syncs the custom watch control buttons.
 */

package com.sameerasw.essentials.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.ActionGsonAdapter
import com.sameerasw.essentials.domain.diy.ActionToggle
import com.sameerasw.essentials.services.DeviceInfoSyncManager
import com.sameerasw.essentials.services.automation.executors.CombinedActionExecutor
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.UUID

data class WatchControl(
    val id: String = UUID.randomUUID().toString(),
    val iconName: String = "",
    val actions: List<Action> = emptyList(),
) {
    val key: String get() = WatchControls.KEY_PREFIX + id
}

class WatchControlIcon(
    val bitmap: Bitmap,
    val isTinted: Boolean,
)

object WatchControls {
    const val PREF_KEY = "watch_custom_controls"
    const val KEY_PREFIX = "custom:"
    const val DATA_PATH = "/watch_controls"
    const val RUN_PATH = "/run_watch_control"
    private const val TAG = "WatchControls"
    private const val SYNC_ICON_PX = 96
    private val STATE_RECHECKS_MS = listOf(700L, 2_500L)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var syncJob: Job? = null

    private fun prefs(context: Context) = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)

    fun load(context: Context): List<WatchControl> =
        try {
            JsonParser.parseString(prefs(context).getString(PREF_KEY, null) ?: "[]").asJsonArray.map {
                val item = it.asJsonObject
                WatchControl(
                    id = item["id"].asString,
                    iconName = item["icon"]?.asString.orEmpty(),
                    actions = ActionGsonAdapter.listFromJson(item["actions"].toString()),
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read custom controls", e)
            emptyList()
        }

    fun save(
        context: Context,
        controls: List<WatchControl>,
    ) {
        val array = JsonArray()
        controls.forEach { control ->
            array.add(
                JsonObject().apply {
                    addProperty("id", control.id)
                    addProperty("icon", control.iconName)
                    add("actions", JsonParser.parseString(ActionGsonAdapter.listToJson(control.actions)))
                },
            )
        }
        prefs(context).edit { putString(PREF_KEY, array.toString()) }
    }

    fun label(
        context: Context,
        control: WatchControl,
    ): String =
        ActionToggle.of(control.actions)?.let { context.getString(it.title) }
            ?: control.actions.joinToString(" + ") { label(context, it) }

    private fun label(
        context: Context,
        action: Action,
    ): String =
        when (action) {
            is Action.OpenApp -> appLabel(context, action.packageName)
            is Action.OpenActivity -> action.label
            is Action.ExternalApp -> action.displayName
            else -> ""
        }.ifBlank { context.getString(action.title) }

    private fun appLabel(
        context: Context,
        packageName: String,
    ): String =
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        } catch (_: Exception) {
            ""
        }

    fun icon(
        context: Context,
        control: WatchControl,
        sizePx: Int,
    ): WatchControlIcon? {
        val pickedRes =
            if (control.iconName.isBlank()) 0 else context.resources.getIdentifier(control.iconName, "drawable", context.packageName)
        if (pickedRes != 0) return tintedIcon(context, pickedRes, sizePx)
        ActionToggle.of(control.actions)?.let { return tintedIcon(context, it.icon, sizePx) }
        val action = control.actions.firstOrNull() ?: return null
        val appIcon =
            when (action) {
                is Action.OpenApp -> ActivityLauncherUtil.loadAppIcon(context, action.packageName, sizePx)
                is Action.OpenActivity -> ActivityLauncherUtil.loadShortcutIcon(context, action, sizePx)
                is Action.ExternalApp -> ActivityLauncherUtil.loadAppIcon(context, action.packageName, sizePx)
                else -> null
            }
        return appIcon?.let { WatchControlIcon(it, isTinted = false) } ?: tintedIcon(context, action.icon, sizePx)
    }

    fun iconPng(
        context: Context,
        iconName: String,
    ): ByteArray? {
        val iconRes = context.resources.getIdentifier(iconName, "drawable", context.packageName)
        return if (iconRes == 0) null else tintedIcon(context, iconRes, SYNC_ICON_PX)?.bitmap?.toPng()
    }

    private fun tintedIcon(
        context: Context,
        iconRes: Int,
        sizePx: Int,
    ): WatchControlIcon? {
        val drawable = ContextCompat.getDrawable(context, iconRes)?.mutate() ?: return null
        drawable.setTint(Color.WHITE)
        return WatchControlIcon(drawable.toBitmap(sizePx, sizePx), isTinted = true)
    }

    fun run(
        context: Context,
        id: String,
    ) {
        val control = load(context).find { it.id == id } ?: return
        scope.launch {
            val app = context.applicationContext
            val actions = ActionToggle.of(control.actions)?.let { listOfNotNull(it.nextAction(app)) } ?: control.actions
            CombinedActionExecutor.executeAll(ScreenOffAccessibilityService.instance ?: app, actions)
            STATE_RECHECKS_MS.forEach {
                delay(it)
                DeviceInfoSyncManager.refreshControlStates(app)
            }
        }
    }

    fun states(context: Context): String {
        val states = JsonObject()
        load(context).forEach { control ->
            isOn(context, control)?.let { states.addProperty(control.id, it) }
        }
        return states.toString()
    }

    private fun isOn(
        context: Context,
        control: WatchControl,
    ): Boolean? {
        ActionToggle.of(control.actions)?.let { return it.isOn(context) }
        val soundMode = (control.actions.singleOrNull() as? Action.SoundMode)?.mode ?: return null
        return context.getSystemService(AudioManager::class.java)?.ringerMode ==
            when (soundMode) {
                Action.SoundModeType.SOUND -> AudioManager.RINGER_MODE_NORMAL
                Action.SoundModeType.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                Action.SoundModeType.SILENT -> AudioManager.RINGER_MODE_SILENT
            }
    }

    @Synchronized
    fun sync(context: Context) {
        val app = context.applicationContext
        if (!PlayServices.isAvailable(app) || WatchLink.isUnlinked(app)) return
        syncJob?.cancel()
        syncJob =
            scope.launch {
                val items =
                    load(app).mapTo(ArrayList()) { control ->
                        ensureActive()
                        DataMap().apply {
                            putString("id", control.id)
                            putString("label", label(app, control))
                            icon(app, control, SYNC_ICON_PX)?.let {
                                putBoolean("tinted", it.isTinted)
                                putAsset("icon", Asset.createFromBytes(it.bitmap.toPng()))
                            }
                        }
                    }
                val request = PutDataMapRequest.create(DATA_PATH)
                request.dataMap.putDataMapArrayList("controls", items)
                ensureActive()
                Wearable
                    .getDataClient(app)
                    .putDataItem(request.asPutDataRequest().setUrgent())
                    .addOnFailureListener { Log.e(TAG, "Failed to sync custom controls", it) }
            }
    }

    private fun Bitmap.toPng(): ByteArray =
        ByteArrayOutputStream().use {
            compress(Bitmap.CompressFormat.PNG, 100, it)
            it.toByteArray()
        }
}
