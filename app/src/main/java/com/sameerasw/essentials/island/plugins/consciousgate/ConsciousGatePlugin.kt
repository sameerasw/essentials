package com.sameerasw.essentials.island.plugins.consciousgate

import com.sameerasw.essentials.utils.AppIconUtil
import android.graphics.Bitmap
import com.sameerasw.essentials.island.ui.components.RollingText
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.plugins.launchPackage
import com.sameerasw.essentials.island.ui.components.IslandBitmap
import com.sameerasw.essentials.utils.AppUtil

class ConsciousGatePlugin : BaseIslandPlugin() {
    override val id = "conscious_gate"

    override val settingKeys = setOf(SettingsRepository.KEY_ISLAND_SHOW_CONSCIOUS_GATE)

    private var cachedPkg: String? = null
    private var cachedIcon: Bitmap? = null
    private var lastHapticSecond = -1L
    private val tick = Runnable { refresh() }

    override fun onStop() {
        ctx?.mainHandler?.removeCallbacks(tick)
        lastHapticSecond = -1L
    }

    override fun refresh() {
        val c = ctx ?: return
        c.mainHandler.removeCallbacks(tick)
        val gate = GateState.read(settings)
        if (gate == null) {
            lastHapticSecond = -1L
            publish(null)
            return
        }

        val timer = gate.timer
        if (cachedPkg != gate.packageName || cachedIcon == null) {
            cachedPkg = gate.packageName
            cachedIcon = try {
                AppUtil.drawableToBitmap(AppIconUtil.islandAppIcon(context, gate.packageName))
            } catch (_: Exception) {
                null
            }
        }
        val icon = cachedIcon
        val label = context.getString(R.string.conscious_gate_island_wasting_time)
        val pkg = gate.packageName

        publish(
            IslandItem(
                key = ITEM_KEY,
                priority = IslandPriority.CONSCIOUS_GATE,
                placement = CompactPlacement.Dynamic,
                compact = listOf(
                    CompactCell("gate.icon") { IslandBitmap(icon, 20.dp, circle = true) },
                    CompactCell("gate.timer", edgePadded = true) { RollingText(timer) },
                ),
                line = LineContent(icon = { IslandBitmap(icon, 24.dp, circle = true) }, start = label, end = timer),
                expanded = ExpandedContent { scope -> ConsciousGateExpanded(label, timer, icon, scope) },
                onOpen = { launchPackage(context, pkg) },
            ),
        )

        if (lastHapticSecond != gate.secondsLeft) {
            lastHapticSecond = gate.secondsLeft
            feelGateSecond(context)
        }
        c.mainHandler.postDelayed(tick, gate.nextTickMs)
    }

    companion object {
        const val ITEM_KEY = "conscious_gate"
    }
}
