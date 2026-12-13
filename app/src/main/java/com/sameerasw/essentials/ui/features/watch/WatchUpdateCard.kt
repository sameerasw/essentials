package com.sameerasw.essentials.ui.features.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.UpdateInfo
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.utils.AppVersion
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.WearUpdateManager
import com.sameerasw.essentials.utils.WearUpdatePhase

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WatchUpdateCard(modifier: Modifier = Modifier) {
    val view = LocalView.current
    val uriHandler = LocalUriHandler.current
    val info by WearUpdateManager.available.collectAsState()
    val watchApp by WearUpdateManager.watchApp.collectAsState()
    val phase by WearUpdateManager.phase.collectAsState()

    val update = info ?: return
    if (!update.isUpdateAvailable && phase != WearUpdatePhase.Done) return

    RoundedCardContainer(modifier = modifier.fillMaxWidth(), cornerRadius = 24.dp) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceBright)
                    .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.wear_update_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = listOfNotNull(watchApp.versionName, update.versionName).distinct().joinToString(" → "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            WearUpdateActions(update)

            if (update.releaseUrl.isNotEmpty()) {
                TextButton(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        uriHandler.openUri(update.releaseUrl)
                    },
                ) {
                    Text(stringResource(R.string.wear_update_release_notes))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WearUpdateActions(update: UpdateInfo) {
    val context = LocalContext.current
    val view = LocalView.current
    val uriHandler = LocalUriHandler.current
    val watchApp by WearUpdateManager.watchApp.collectAsState()
    val phase by WearUpdateManager.phase.collectAsState()

    val canDownload = (update.isUpdateAvailable || AppVersion.alwaysOfferDownload) && update.downloadUrl.isNotEmpty()

    val status =
        when (phase) {
            WearUpdatePhase.Idle ->
                when {
                    !canDownload -> null
                    !watchApp.supportsInAppUpdate -> R.string.wear_update_manual
                    !watchApp.canInstall -> R.string.wear_update_permission
                    else -> null
                }
            is WearUpdatePhase.Downloading -> R.string.wear_update_downloading
            is WearUpdatePhase.Sending -> R.string.wear_update_sending
            WearUpdatePhase.Waiting -> R.string.wear_update_waiting
            WearUpdatePhase.NeedsPermission -> R.string.wear_update_permission
            WearUpdatePhase.Installing -> R.string.wear_update_installing
            WearUpdatePhase.Done -> R.string.wear_update_done
            WearUpdatePhase.Failed -> R.string.wear_update_failed
        }

    if (status != null) {
        Text(
            text = stringResource(status),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    when (val current = phase) {
        is WearUpdatePhase.Downloading ->
            LinearWavyProgressIndicator(
                progress = { current.progress },
                modifier = Modifier.fillMaxWidth(),
            )

        is WearUpdatePhase.Sending ->
            LinearWavyProgressIndicator(
                progress = { current.progress },
                modifier = Modifier.fillMaxWidth(),
            )

        WearUpdatePhase.Installing -> LoadingIndicator()

        else ->
            if (canDownload) {
                Button(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        if (watchApp.supportsInAppUpdate) {
                            WearUpdateManager.start(context)
                        } else {
                            uriHandler.openUri(update.releaseUrl)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            when {
                                !watchApp.supportsInAppUpdate -> R.string.action_download_from_github
                                current == WearUpdatePhase.Idle || current == WearUpdatePhase.Done ->
                                    R.string.wear_update_action
                                else -> R.string.action_retry
                            },
                        ),
                    )
                }
            }
    }

    if (phase != WearUpdatePhase.Idle && phase != WearUpdatePhase.Done) {
        FilledTonalButton(
            onClick = {
                HapticUtil.performUIHaptic(view)
                WearUpdateManager.cancel(context)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}
