package com.sameerasw.essentials.island

import com.sameerasw.island.model.IslandPlugin
import com.sameerasw.essentials.BuildConfig
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.telephony.TelephonyManager
import androidx.compose.runtime.Composable
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.modes.ModesController
import com.sameerasw.essentials.island.plugins.caffeinate.CaffeinatePlugin
import com.sameerasw.essentials.island.plugins.consciousgate.ConsciousGatePlugin
import com.sameerasw.essentials.island.plugins.travel.TravelPlugin
import com.sameerasw.essentials.services.LiveUpdateOpSuppressor
import com.sameerasw.essentials.ui.activities.BatteryDetailsActivity
import com.sameerasw.essentials.ui.features.display.IslandExtraSettings
import com.sameerasw.essentials.ui.features.display.IslandSettingLinks
import com.sameerasw.essentials.ui.features.input.RECOMMENDED_SHORTENER_URL
import com.sameerasw.essentials.utils.CallControlUtil
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.call.CallerLookup
import com.sameerasw.island.ExtraEntry
import com.sameerasw.island.IslandExtras
import com.sameerasw.island.PhoneCalls
import com.sameerasw.island.SettingsSlot
import com.sameerasw.island.remote.KnownProvider
import kotlinx.coroutines.flow.map

class EssentialsExtras(private val app: Context) : IslandExtras {
    override val knownProviders = listOf(
        KnownProvider(
            packageName = "com.serranoie.app.synced",
            nameRes = R.string.app_synced,
            iconRes = R.drawable.ic_synced,
            installUrl = "https://github.com/isaacsa51/Synced/releases",
        ),
        KnownProvider(
            packageName = "pl.nes0x.taskerislandintergration",
            nameRes = R.string.app_tasker_island,
            iconRes = R.drawable.rounded_bolt_24,
            installUrl = "https://github.com/Nes0x/TaskerIslandIntegration/releases",
        ),
        KnownProvider(
            packageName = "com.balajitechlabs.btllink",
            nameRes = R.string.app_btl_link,
            iconRes = R.drawable.rounded_link_24,
            installUrl = "$RECOMMENDED_SHORTENER_URL/releases",
        ),
    )

    override val entries = listOf(
        ExtraEntry(
            "conscious_gate", R.string.feat_conscious_gate_title, R.drawable.rounded_pause_24,
            SettingsRepository.KEY_ISLAND_SHOW_CONSCIOUS_GATE,
        ),
        ExtraEntry(
            "caffeinate", R.string.feat_caffeinate_title, R.drawable.rounded_coffee_24, SettingsRepository.KEY_ISLAND_SHOW_CAFFEINATE,
            listOf(
                ExtraEntry.Option(
                    SettingsRepository.KEY_ISLAND_CAFFEINATE_SHOW_TIME, R.string.island_caffeinate_show_time_title, R.drawable.rounded_timer_24,
                ),
            ),
        ),
        ExtraEntry(
            "travel", R.string.feat_location_reached_title, R.drawable.round_navigation_24, SettingsRepository.KEY_ISLAND_SHOW_TRAVEL,
        ),
    )

    override val summaryWriter = OnDeviceSummaryWriter
    override val liveUpdateHider = LiveUpdateOpSuppressor
    override val translator = IslandTranslator
    override val modeChanges get() = ModesController.activeModes.map {}
    override val duoCanShowWithScreenOff get() = SettingsRepository(app).isEnableUnsupportedFeatures()

    override val phoneCalls = object : PhoneCalls {
        override val permitted get() = PermissionUtils.hasCallPermissions(app)

        @Suppress("DEPRECATION")
        override val isIdle
            get() = runCatching { app.getSystemService(TelephonyManager::class.java).callState == TelephonyManager.CALL_STATE_IDLE }.getOrDefault(false)

        override fun callerName(number: String): String? = CallerLookup.name(app, number)

        override fun callerPhoto(number: String): Bitmap? = CallerLookup.photo(app, number)

        override fun answer() = CallControlUtil.acceptCall(app)

        override fun end() = CallControlUtil.endCall(app)

        override fun showInCallScreen() = CallControlUtil.showInCallScreen(app)
    }

    override fun plugins(): List<IslandPlugin> =
        if (BuildConfig.BUILT_IN_ISLAND) listOf(ConsciousGatePlugin(), CaffeinatePlugin(), TravelPlugin()) else emptyList()

    override fun batteryDetails(context: Context) = Intent(context, BatteryDetailsActivity::class.java)

    override fun linkUrl(path: List<String>) = IslandSettingLinks.url(path)

    @Composable
    override fun Settings(slot: SettingsSlot) {
        if (BuildConfig.BUILT_IN_ISLAND) IslandExtraSettings(slot)
    }
}
