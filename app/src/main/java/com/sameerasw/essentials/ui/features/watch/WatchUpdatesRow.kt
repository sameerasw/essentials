package com.sameerasw.essentials.ui.features.watch

import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.modifiers.CopyLinkHost
import com.sameerasw.essentials.domain.model.UpdateInfo
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.UpdateBottomSheet
import com.sameerasw.essentials.ui.modifiers.highlight
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.WearUpdateManager

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WatchUpdatesRow(modifier: Modifier = Modifier) {
    val view = LocalView.current
    var showSheet by remember { mutableStateOf(false) }

    RoundedCardContainer(modifier = modifier) {
        CopyLinkHost(modifier = Modifier.highlight("watch_updates")) {
        ListItem(
            onClick = {
                HapticUtil.performUIHaptic(view)
                showSheet = true
            },
            modifier = Modifier.fillMaxWidth(),
            leadingContent = {
                Icon(
                    painter = painterResource(id = R.drawable.rounded_mobile_arrow_down_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            },
            contentPadding = PaddingValues(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceBright),
            content = { Text(stringResource(R.string.wear_update_title)) },
        )
        }
    }

    if (showSheet) {
        WatchUpdateSheet(onDismissRequest = { showSheet = false })
    }
}

@Composable
fun WatchUpdateSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val available by WearUpdateManager.available.collectAsState()
    var fetched by remember { mutableStateOf<UpdateInfo?>(null) }
    var isChecking by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        fetched = WearUpdateManager.latest(context)
        isChecking = false
        if (fetched == null) {
            Toast.makeText(context, R.string.wear_update_failed, Toast.LENGTH_SHORT).show()
            onDismissRequest()
        }
    }

    val info = available ?: fetched

    UpdateBottomSheet(
        updateInfo = info,
        isChecking = isChecking,
        onDismissRequest = onDismissRequest,
        footer = { info?.let { WearUpdateActions(it) } },
    )
}
