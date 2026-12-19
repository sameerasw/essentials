package com.sameerasw.essentials.ui.features.display

import com.sameerasw.essentials.ui.modifiers.whatsNewSetting
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.remote.KnownProviders
import com.sameerasw.essentials.island.remote.ProviderDiscovery
import com.sameerasw.essentials.island.remote.ProviderInfo
import com.sameerasw.essentials.island.remote.PairingResult
import com.sameerasw.essentials.island.remote.ProviderPairing
import com.sameerasw.essentials.island.remote.ProviderTrustStore
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.features.display.sheets.IslandProviderPairingSheet
import com.sameerasw.essentials.utils.HapticUtil

@Composable
fun IslandProvidersSection(onChanged: () -> Unit = {}) {
    val context = LocalContext.current
    val view = LocalView.current
    val trust = remember { ProviderTrustStore(SettingsRepository(context)) }
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose {}
    }
    val providers = remember(refresh) { ProviderDiscovery.query(context) }
    val suggested = KnownProviders.all.filter { known -> providers.none { it.packageName == known.packageName } }
    var pending by remember { mutableStateOf<ProviderInfo?>(null) }
    val scope = rememberCoroutineScope()

    val settings = remember { SettingsRepository(context) }
    var expanded by remember { mutableStateOf(settings.getBoolean(SettingsRepository.KEY_ISLAND_APPS_EXPANDED, true)) }
    val installed = providers.map { it.packageName }.toSet()
    var seen by remember {
        mutableStateOf(settings.getString(SettingsRepository.KEY_ISLAND_APPS_SEEN, null)?.split(",")?.toSet())
    }
    // Apps count as seen once the list has been open, and everything on the very first visit
    LaunchedEffect(installed, expanded) {
        if (expanded || seen == null) {
            seen = installed
            settings.putString(SettingsRepository.KEY_ISLAND_APPS_SEEN, installed.joinToString(","))
        }
    }
    val hasNew = !expanded && seen?.let { known -> installed.any { it !in known } } == true

    RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
        IconToggleItem(
            iconRes = R.drawable.rounded_apps_24,
            title = stringResource(R.string.island_providers_title),
            showToggle = false,
            modifier = Modifier.whatsNewSetting("island_apps_section", "Island"),
            onClick = {
                HapticUtil.performVirtualKeyHaptic(view)
                expanded = !expanded
                settings.putBoolean(SettingsRepository.KEY_ISLAND_APPS_EXPANDED, expanded)
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasNew) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                            Text(
                                text = stringResource(R.string.island_providers_new),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    val turn by animateFloatAsState(if (expanded) 180f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "appsChevron")
                    Icon(
                        painter = painterResource(R.drawable.rounded_keyboard_arrow_down_24),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { rotationZ = turn },
                    )
                }
            },
        )
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                providers.forEach { provider ->
                    IconToggleItem(
                        leadingIcon = ProviderAppIcon(provider.packageName),
                        title = provider.label,
                        isChecked = remember(refresh, provider.packageName) { trust.isEnabled(provider.packageName) },
                        onCheckedChange = { checked ->
                            HapticUtil.performVirtualKeyHaptic(view)
                            if (checked) {
                                pending = provider
                            } else {
                                trust.disable(provider.packageName)
                                scope.launch { ProviderPairing.revoke(context, provider) }
                            }
                            refresh++
                            onChanged()
                        },
                        onSettingsClick = { ProviderDiscovery.openSettings(context, provider) },
                        modifier = Modifier.whatsNewSetting("island_app_${provider.packageName}", "Island"),
                    )
                }
                suggested.forEach { known ->
                    IconToggleItem(
                        iconRes = known.iconRes,
                        title = stringResource(known.nameRes),
                        showToggle = false,
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            known.open(context)
                        },
                        modifier = Modifier.whatsNewSetting("island_app_${known.packageName}", "Island"),
                    )
                }
            }
        }
    }

    pending?.let { provider ->
        ProviderPairingFlow(
            provider = provider,
            onChanged = {
                refresh++
                onChanged()
            },
            onDismissRequest = { pending = null },
        )
    }
}

@Composable
fun ProviderPairingFlow(provider: ProviderInfo, onChanged: () -> Unit, onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val trust = remember { ProviderTrustStore(SettingsRepository(context)) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    IslandProviderPairingSheet(
        provider = provider,
        busy = busy,
        onAllow = {
            busy = true
            scope.launch {
                val result = ProviderPairing.grant(context, provider)
                if (result == PairingResult.Granted && trust.enable(context, provider.packageName)) {
                    onChanged()
                    onDismissRequest()
                } else {
                    val message = if (result == PairingResult.Refused) R.string.island_provider_pair_refused else R.string.island_provider_pair_failed
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
                busy = false
            }
        },
        onDismissRequest = { if (!busy) onDismissRequest() },
    )
}
