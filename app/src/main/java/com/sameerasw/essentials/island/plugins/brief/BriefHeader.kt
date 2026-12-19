package com.sameerasw.essentials.island.plugins.brief

import android.content.Context
import android.net.wifi.WifiManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.plugins.signal.SignalIndicator
import com.sameerasw.essentials.island.plugins.signal.SignalStatus
import com.sameerasw.essentials.island.plugins.soundmode.SoundStatus
import com.sameerasw.essentials.island.plugins.timebattery.BatteryStatus
import com.sameerasw.essentials.island.ui.IslandMorph
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.BatteryGlyph
import com.sameerasw.essentials.island.ui.components.BatteryRing
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.MarqueeText
import com.sameerasw.essentials.island.ui.components.RollingText
import com.sameerasw.essentials.island.ui.morphTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val ChipHeight = 24.dp
private val ChipGap = 4.dp
internal val ChipAreaHeight = ChipHeight * 2 + ChipGap
private val WifiNameMaxWidth = 104.dp
private const val CLOCK_SIZE = 46f
private const val CLOCK_SECONDS_SIZE = 36f

@OptIn(ExperimentalTextApi::class)
private val WideClockFont = FontFamily(
    Font(
        R.font.google_sans_flex,
        weight = FontWeight.ExtraLight,
        variationSettings = FontVariation.Settings(
            FontVariation.width(125f),
            FontVariation.weight(200),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
)

@Composable
internal fun BriefHeader(
    scope: IslandExpandedScope,
    time: String,
    seconds: Boolean,
    wideFont: Boolean,
    date: String,
    accent: Color,
    alarm: String?,
    sound: SoundStatus?,
    signal: SignalStatus?,
    battery: BatteryStatus?,
    batteryColor: Color,
    iconStyle: Boolean,
    statusIcon: Boolean,
    wifiName: Boolean,
    onClockClick: () -> Unit,
    onSignalClick: () -> Unit,
) {
    val spec = scope.spec
    val cameraLeft = spec.growDirection > 0
    val cameraRight = spec.growDirection < 0
    val modeName = sound?.modeName
    val systemAsChips = alarm == null && modeName == null
    val horizontalPadding = spec.expandedPadding + spec.expandedCorner * 0.35f
    // A corner camera sits flush with the card edge, so the side padding already covers part of its slot
    val cornerInset = (spec.cameraSlotWidth - horizontalPadding).coerceAtLeast(0.dp)

    Row(
        Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(start = if (cameraLeft) cornerInset else 0.dp)
                .height(spec.compactHeight + ChipAreaHeight)
                .morphTag(IslandMorph.ICON)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClockClick),
            verticalArrangement = Arrangement.Center,
        ) {
            BriefClock(time, if (seconds) CLOCK_SECONDS_SIZE else CLOCK_SIZE, wideFont)
            Text(date, style = IslandTextStyles.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!cameraLeft && !cameraRight) Spacer(Modifier.width(spec.cameraSlotWidth))
        Column(
            Modifier
                .weight(1f)
                .padding(end = if (cameraRight) cornerInset else 0.dp),
            horizontalAlignment = Alignment.End,
        ) {
            if (!systemAsChips) {
                Row(
                    Modifier.height(spec.compactHeight).morphTag(IslandMorph.END),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sound?.let { IslandIcon(it.ringerIcon, tint = accent, size = 18.dp) }
                    signal?.let {
                        SignalIndicator(
                            it.wifiLevel,
                            it.mobileLevel,
                            accent,
                            it.label,
                            modifier = Modifier.clip(CircleShape).clickable(onClick = onSignalClick).padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    battery?.let {
                        if (iconStyle) {
                            BatteryGlyph(it.level, batteryColor, showLevel = true, charging = it.charging && statusIcon, powerSave = it.powerSave && statusIcon, limited = it.limited && statusIcon)
                        } else {
                            BatteryRing(it.level, batteryColor, showLevel = true, charging = it.charging && statusIcon, powerSave = it.powerSave && statusIcon, limited = it.limited && statusIcon)
                        }
                    }
                }
            }
            Column(
                if (systemAsChips) {
                    Modifier.height(spec.compactHeight + ChipAreaHeight).morphTag(IslandMorph.END)
                } else {
                    Modifier.height(ChipAreaHeight)
                },
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(ChipGap, Alignment.CenterVertically),
            ) {
                if (systemAsChips) {
                    signal?.let { WifiChip(it, accent, wifiName, onSignalClick) }
                    Row(horizontalArrangement = Arrangement.spacedBy(ChipGap)) {
                        sound?.let {
                            BriefChip(accent) { IslandIcon(it.ringerIcon, tint = accent, size = 14.dp) }
                        }
                        battery?.let {
                            BriefChip(accent) {
                                BatteryRing(it.level, batteryColor, size = 14.dp, charging = it.charging && statusIcon, powerSave = it.powerSave && statusIcon, limited = it.limited && statusIcon)
                                Text("${it.level}%", style = IslandTextStyles.compact.copy(fontSize = 13.sp), maxLines = 1)
                            }
                        }
                    }
                } else {
                    alarm?.let {
                        BriefChip(accent) {
                            IslandIcon(R.drawable.rounded_alarm_24, tint = accent, size = 14.dp)
                            Text(it, style = IslandTextStyles.compact.copy(fontSize = 13.sp), maxLines = 1)
                        }
                    }
                    if (sound != null && modeName != null) {
                        BriefChip(accent) {
                            IslandIcon(sound.modeIcon, tint = accent, size = 14.dp)
                            Text(modeName, style = IslandTextStyles.compact.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BriefClock(time: String, size: Float, wide: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val title = IslandTextStyles.title
        val base = title.copy(fontSize = size.sp, lineHeight = size.sp, fontFamily = if (wide) WideClockFont else title.fontFamily, fontWeight = if (wide) FontWeight.ExtraLight else title.fontWeight)
        val natural = measurer.measure(time, base, maxLines = 1, softWrap = false).size.width
        val scale = if (natural > constraints.maxWidth && natural > 0) constraints.maxWidth.toFloat() / natural else 1f
        RollingText(time, style = base.copy(fontSize = (size * scale).sp, lineHeight = (size * scale).sp))
    }
}

@Composable
private fun BriefChip(accent: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .height(ChipHeight)
            .clip(RoundedCornerShape(50))
            .background(briefCardColor(accent))
            .then(modifier)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

@Composable
private fun WifiChip(signal: SignalStatus, accent: Color, showName: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val wifi = signal.wifiLevel != null
    val name by produceState<String?>(null, wifi, showName, signal.wifiLevel) {
        value = if (wifi && showName) withContext(Dispatchers.IO) { readWifiName(context) } else null
    }
    BriefChip(accent, Modifier.clickable(onClick = onClick)) {
        SignalIndicator(signal.wifiLevel, signal.mobileLevel, accent, if (wifi) null else signal.label)
        if (wifi) {
            val text = name ?: stringResource(R.string.island_network_wifi)
            val style = IslandTextStyles.compact.copy(fontSize = 13.sp)
            val measurer = rememberTextMeasurer()
            val width = with(LocalDensity.current) { measurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp() + 2.dp }
            MarqueeText(text = text, style = style, modifier = Modifier.width(width.coerceAtMost(WifiNameMaxWidth)))
        }
    }
}

@Suppress("DEPRECATION")
private fun readWifiName(context: Context): String? =
    runCatching {
        context.applicationContext.getSystemService(WifiManager::class.java)
            ?.connectionInfo?.ssid
            ?.removeSurrounding("\"")
            ?.takeUnless { it.isBlank() || it == "<unknown ssid>" }
    }.getOrNull()
