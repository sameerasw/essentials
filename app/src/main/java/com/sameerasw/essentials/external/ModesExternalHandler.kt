package com.sameerasw.essentials.external

import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.os.Bundle
import com.sameerasw.essentials.domain.modes.ModesController
import com.sameerasw.essentials.domain.modes.ModesRepository

class ModesExternalHandler : ExternalHandler {
    override val path: String = "modes"

    override fun onQuery(
        context: Context,
        remainingPath: String,
        extras: Bundle?,
    ): Cursor? {
        ModesRepository.init(context)
        ModesController.refreshActive(context)
        val active = ModesController.activeModeIds.value
        val cursor = MatrixCursor(arrayOf("id", "name", "enabled", "active"))
        ModesRepository.modes.value
            .filter { remainingPath.isEmpty() || it.id == remainingPath }
            .forEach { cursor.addRow(arrayOf<Any?>(it.id, it.name, it.isEnabled, it.id in active)) }
        return cursor
    }

    override fun onUpdate(
        context: Context,
        remainingPath: String,
        value: String?,
        extras: Bundle?,
    ): Boolean {
        val enable = value?.toBooleanStrictOrNull() ?: return false
        return apply(context, modeId(remainingPath, extras), if (enable) "on" else "off") != null
    }

    override fun onAction(
        context: Context,
        remainingPath: String,
        action: String?,
        extras: Bundle?,
    ): Bundle? {
        val result = apply(context, modeId(remainingPath, extras), action ?: return null) ?: return null
        return Bundle().apply { putBoolean("value", result) }
    }

    private fun modeId(
        remainingPath: String,
        extras: Bundle?,
    ): String? = remainingPath.ifEmpty { extras?.getString(EXTRA_MODE) }?.takeIf { it.isNotBlank() }

    private fun apply(
        context: Context,
        modeId: String?,
        action: String,
    ): Boolean? {
        if (modeId == null || !ModesController.isSupported) return null
        ModesRepository.init(context)
        val mode = ModesRepository.getMode(modeId)?.takeIf { it.isEnabled } ?: return null
        ModesController.refreshActive(context)
        val isActive = mode.id in ModesController.activeModeIds.value
        val target =
            when (action) {
                "toggle" -> !isActive
                "on", "activate" -> true
                "off", "deactivate" -> false
                else -> return null
            }
        if (target == isActive) return isActive
        return if (ModesController.setActive(context, mode.id, target)) target else isActive
    }

    companion object {
        const val EXTRA_MODE = "mode"
    }
}
