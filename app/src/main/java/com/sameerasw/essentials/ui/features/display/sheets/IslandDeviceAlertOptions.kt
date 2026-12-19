package com.sameerasw.essentials.ui.features.display.sheets

import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.BluetoothDeviceIcons
import com.sameerasw.essentials.utils.BluetoothDeviceOrder
import com.sameerasw.essentials.utils.HapticUtil

private class AlertDevice(val address: String, val name: String)

@Composable
internal fun IslandDeviceAlertOptions() {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { SettingsRepository(context) }
    val devices = remember { alertDevices(context) }
    val listed = remember(devices) { devices.map { it.address } }
    var version by remember { mutableStateOf(0) }

    TranslatableText(
        stringResId = R.string.island_devices_alerts_title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp),
    )
    RoundedCardContainer(modifier = Modifier.whatsNewSetting("island_devices_alerts", "Island"), spacing = 2.dp, cornerRadius = 24.dp) {
        devices.forEach { device ->
            IconToggleItem(
                iconRes = BluetoothDeviceIcons.resolve(context, device.address, device.name),
                title = device.name,
                isChecked = version.let { settings.isIslandDeviceAlertEnabled(device.address) },
                onCheckedChange = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    settings.setIslandDeviceAlert(device.address, it, listed)
                    version++
                },
            )
        }
        IconToggleItem(
            iconRes = R.drawable.rounded_add_24,
            title = stringResource(R.string.island_devices_alerts_new),
            isChecked = version.let { settings.isIslandDeviceAlertNewEnabled() },
            onCheckedChange = {
                HapticUtil.performVirtualKeyHaptic(view)
                settings.setIslandDeviceAlertNew(it, listed)
                version++
            },
            modifier = Modifier.highlight("island_visibility_devices_alerts_new"),
        )
    }
}

// The same devices the plugin can announce: shown in Batteries and not a computer
private fun alertDevices(context: Context): List<AlertDevice> = try {
    val bonded = context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()
        .filter { it.bluetoothClass?.majorDeviceClass != BluetoothClass.Device.Major.COMPUTER }
        .associateBy { it.address }
    BluetoothDeviceOrder.visibleAddresses(context, bonded.keys.toList()).mapNotNull { address ->
        bonded[address]?.let { AlertDevice(address, it.alias ?: it.name ?: context.getString(R.string.island_devices_unknown)) }
    }
} catch (_: SecurityException) {
    emptyList()
}
