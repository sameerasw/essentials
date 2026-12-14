package com.sameerasw.essentials.island.plugins.media

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.ui.IslandHaptics

private class OutputInfo(val name: String?, val onPhone: Boolean)

private fun readOutput(context: Context): OutputInfo {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return OutputInfo(null, true)
    val devices = runCatching { audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }.getOrDefault(emptyList())
    fun rank(type: Int): Int =
        when (type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_HEARING_AID, 26, 27, 30 -> 0
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> 1
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> 2
            AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC -> 3
            else -> 99
        }
    val best = devices.filter { rank(it.type) < 99 }.minByOrNull { rank(it.type) } ?: return OutputInfo(null, true)
    val name = best.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) && rank(best.type) != 1 }
    return OutputInfo(name, false)
}

internal val OUTPUT_CHIP_HEIGHT = 34.dp

@Composable
fun MediaOutputChip(
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var output by remember { mutableStateOf(readOutput(context)) }
    DisposableEffect(context) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val callback =
            object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                    output = readOutput(context)
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                    output = readOutput(context)
                }
            }
        audio?.registerAudioDeviceCallback(callback, null)
        onDispose { audio?.unregisterAudioDeviceCallback(callback) }
    }
    val label = output.name ?: stringResource(if (output.onPhone) R.string.media_output_this_phone else R.string.media_output_wired)
    Row(
        modifier
            .height(OUTPUT_CHIP_HEIGHT)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f))
            .clickable {
                IslandHaptics.button(context)
                onClick()
            }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(if (output.onPhone) R.drawable.rounded_speaker_24 else R.drawable.rounded_headphones_24),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}
