package com.sameerasw.essentials.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.diy.Automation
import com.sameerasw.essentials.domain.diy.DIYRepository
import com.sameerasw.essentials.services.AccessibilityShortcutService1
import com.sameerasw.essentials.services.AccessibilityShortcutService2
import com.sameerasw.essentials.services.AccessibilityShortcutService3
import com.sameerasw.essentials.services.SplitScreenShortcutService

object ShortcutServiceVisibility {
    private val systemTargetKeys =
        listOf(
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            "accessibility_button_targets",
            "accessibility_gesture_targets",
            "accessibility_shortcut_target_service",
            "accessibility_qs_targets",
        )

    private val slots =
        listOf(
            AccessibilityShortcutService1::class.java to Automation.Type.ACCESSIBILITY_SHORTCUT_1,
            AccessibilityShortcutService2::class.java to Automation.Type.ACCESSIBILITY_SHORTCUT_2,
            AccessibilityShortcutService3::class.java to Automation.Type.ACCESSIBILITY_SHORTCUT_3,
        )

    fun sync(context: Context) {
        val types = DIYRepository.automations.value.map { it.type }.toSet()
        val used = systemTargets(context)
        slots.forEach { (service, type) ->
            val component = ComponentName(context, service)
            setVisible(context, component, type in types || component.isIn(used))
        }
        val split = ComponentName(context, SplitScreenShortcutService::class.java)
        val gestureOn = SettingsRepository(context).getBoolean(SettingsRepository.KEY_SPLIT_SCREEN_GESTURE)
        setVisible(context, split, gestureOn || split.isIn(used))
    }

    fun showSlot(
        context: Context,
        slot: Int,
    ) {
        val service = slots.getOrNull(slot - 1)?.first ?: return
        setVisible(context, ComponentName(context, service), true)
    }

    fun showSplitScreen(context: Context): Boolean =
        setVisible(context, ComponentName(context, SplitScreenShortcutService::class.java), true)

    private fun systemTargets(context: Context): Set<String> =
        systemTargetKeys.flatMapTo(HashSet()) { key ->
            runCatching { Settings.Secure.getString(context.contentResolver, key) }
                .getOrNull()
                ?.split(':')
                .orEmpty()
        }

    private fun ComponentName.isIn(targets: Set<String>) = flattenToString() in targets || flattenToShortString() in targets

    private fun setVisible(
        context: Context,
        component: ComponentName,
        visible: Boolean,
    ): Boolean {
        val state =
            if (visible) PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        return runCatching {
            val changed = context.packageManager.getComponentEnabledSetting(component) != state
            if (changed) context.packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
            changed
        }.getOrDefault(false)
    }
}
