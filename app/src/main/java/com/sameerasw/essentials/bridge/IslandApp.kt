package com.sameerasw.essentials.bridge

import com.sameerasw.essentials.ui.activities.IslandTestingActivity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.model.Feature
import com.sameerasw.essentials.ui.features.display.IslandSettingLinks
import com.sameerasw.essentials.viewmodels.MainViewModel
import com.sameerasw.island.bridge.api.IslandBridgeContract

// The separate Island app
object IslandApp {
    fun isInstalled(context: Context): Boolean = installedPackage(context) != null

    private fun installedPackage(context: Context): String? =
        (listOfNotNull(ExternalIsland.approvedPackage.value) + IslandBridgeContract.CLIENT_PACKAGES)
            .firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

    fun open(context: Context, featureId: String, settingKey: String? = null) {
        val packageName = installedPackage(context)
        if (packageName == null) {
            context.startActivity(Intent(context, IslandTestingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val link = Uri.Builder().scheme("island").authority("open").apply {
            (IslandSettingLinks.place(featureId).path + IslandSettingLinks.path(featureId, settingKey)).forEach(::appendPath)
        }.build()
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, link).setPackage(packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

// Stands in for the island or Duo in the version without them
class IslandAppFeature(source: Feature, private val overlay: OverlaySwitch) : Feature(
    id = source.id,
    title = source.title,
    iconRes = source.iconRes,
    category = source.category,
    description = source.description,
    parentFeatureId = source.parentFeatureId,
    aboutDescription = source.aboutDescription,
    animationRes = source.animationRes,
) {
    override val isInIslandApp = true

    override fun isEnabled(viewModel: MainViewModel) = ExternalIsland.shown[overlay] == true

    override fun isToggleEnabled(viewModel: MainViewModel, context: Context) = overlay in ExternalIsland.shown

    override fun onToggle(viewModel: MainViewModel, context: Context, enabled: Boolean) {
        if (ExternalIsland.canSwitch(overlay)) overlay.set(SettingsRepository(context), enabled) else IslandApp.open(context, id)
    }

    override fun onClick(context: Context, viewModel: MainViewModel) = IslandApp.open(context, id)
}
