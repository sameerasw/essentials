package com.sameerasw.essentials.ui.components.menus

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.model.AppSort
import com.sameerasw.essentials.domain.model.NotificationApp
import com.sameerasw.essentials.utils.HapticUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AppSortChip(
    selected: AppSort,
    onSelect: (AppSort) -> Unit,
) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }

    Box {
        FilterChip(
            selected = false,
            onClick = {
                HapticUtil.performVirtualKeyHaptic(view)
                expanded = true
            },
            label = { Text(stringResource(R.string.label_sort)) },
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.rounded_swap_vert_24),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
        )
        SegmentedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            AppSort.entries.forEach { sort ->
                SegmentedDropdownMenuItem(
                    text = { Text(stringResource(sort.titleRes)) },
                    onClick = {
                        expanded = false
                        onSelect(sort)
                    },
                    trailingIcon =
                        if (sort == selected) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.rounded_check_24),
                                    contentDescription = null,
                                )
                            }
                        } else {
                            null
                        },
                )
            }
        }
    }
}

@Composable
fun rememberAppComparator(
    apps: List<NotificationApp>,
    sort: AppSort,
): Comparator<NotificationApp> {
    val context = LocalContext.current
    val packageNames = remember(apps) { apps.map { it.packageName } }
    val keys by produceState(emptyMap<String, Long>(), packageNames, sort) {
        value = withContext(Dispatchers.IO) { appSortKeys(context, packageNames, sort) }
    }
    return remember(keys) {
        compareByDescending<NotificationApp> { keys[it.packageName] ?: 0L }.thenBy { it.appName.lowercase() }
    }
}

private fun appSortKeys(
    context: Context,
    packageNames: List<String>,
    sort: AppSort,
): Map<String, Long> {
    if (sort == AppSort.NAME) return emptyMap()
    val pm = context.packageManager
    return packageNames.associateWith { packageName ->
        runCatching {
            val info = pm.getPackageInfo(packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES)
            if (sort == AppSort.INSTALL_TIME) {
                info.firstInstallTime
            } else {
                val appInfo = info.applicationInfo!!
                (listOf(appInfo.sourceDir) + appInfo.splitSourceDirs.orEmpty()).sumOf { File(it).length() }
            }
        }.getOrDefault(0L)
    }
}
