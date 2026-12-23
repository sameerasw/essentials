package com.sameerasw.essentials.island.plugins.consciousgate

import android.content.Context
import android.graphics.Bitmap
import android.os.PowerManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.HapticFeedbackType
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.CameraRow
import com.sameerasw.essentials.island.ui.components.IslandBitmap
import com.sameerasw.essentials.island.ui.components.RollingText
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import com.sameerasw.essentials.utils.HapticUtil
import java.util.Locale

internal class GateState(val packageName: String, private val remainingMs: Long) {
    val secondsLeft: Long get() = remainingMs / 1000L

    val timer: String get() = String.format(Locale.getDefault(), "%02d:%02d", secondsLeft / 60L, secondsLeft % 60L)

    val nextTickMs: Long get() = (remainingMs % 1000L).let { if (it == 0L) 1000L else it }.coerceIn(50L, 1000L)

    companion object {
        fun read(settings: SettingsRepository): GateState? {
            if (!settings.isIslandShowConsciousGateEnabled()) return null
            val session = ScreenOffAccessibilityService.instance?.getActiveConsciousGateSession() ?: return null
            val elapsed = (System.currentTimeMillis() - session.startTimeMillis).coerceAtLeast(0L)
            val remaining = session.durationMillis - elapsed
            return if (remaining > 0L) GateState(session.packageName, remaining) else null
        }
    }
}

internal fun feelGateSecond(context: Context) {
    val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
    val interactive = context.getSystemService(PowerManager::class.java)?.isInteractive != false
    if (interactive && prefs.getBoolean("conscious_gate_feel_every_second", false)) {
        HapticUtil.performHapticForService(context, HapticFeedbackType.SUBTLE)
    }
}

@Composable
internal fun ConsciousGateExpanded(label: String, timer: String, icon: Bitmap?, scope: IslandExpandedScope) {
    Column(Modifier.padding(scope.spec.expandedOutset).padding(top = scope.spec.expandedTopPadding, bottom = scope.spec.expandedBottomPadding)) {
        scope.CameraRow(
            title = label,
            start = { IslandBitmap(icon, scope.spec.cellSize, circle = true) },
        )
        RollingText(
            text = timer,
            style = IslandTextStyles.compact.copy(fontSize = 40.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = scope.spec.expandedPadding + scope.spec.expandedCorner * 0.35f),
        )
    }
}
