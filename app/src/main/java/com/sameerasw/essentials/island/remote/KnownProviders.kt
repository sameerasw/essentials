package com.sameerasw.essentials.island.remote

import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.sameerasw.essentials.R

data class KnownProvider(
    val packageName: String,
    @StringRes val nameRes: Int,
    @DrawableRes val iconRes: Int,
    val installUrl: String,
) {
    fun isInstalled(context: Context): Boolean =
        try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    fun open(context: Context) {
        InlineInstall.openOrInstall(context, packageName, installUrl)
    }
}

object KnownProviders {
    val all: List<KnownProvider> =
        listOf(
            KnownProvider(
                packageName = OvercastLink.PACKAGE,
                nameRes = R.string.app_overcast,
                iconRes = R.drawable.rounded_partly_cloudy_day_24,
                installUrl = "https://play.google.com/store/apps/details?id=${OvercastLink.PACKAGE}",
            ),
            KnownProvider(
                packageName = AirSyncLink.PACKAGE,
                nameRes = R.string.app_airsync,
                iconRes = R.drawable.rounded_laptop_mac_24,
                installUrl = "https://play.google.com/store/apps/details?id=${AirSyncLink.PACKAGE}",
            ),
            KnownProvider(
                packageName = "com.serranoie.app.minus",
                nameRes = R.string.app_minus,
                iconRes = R.drawable.ic_minus,
                installUrl = "https://play.google.com/store/apps/details?id=com.serranoie.app.minus",
            ),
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
        )
}
