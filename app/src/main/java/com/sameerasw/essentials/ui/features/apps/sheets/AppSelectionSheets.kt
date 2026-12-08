/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Feature - Apps
 * File: AppSelectionSheets.kt
 * Description: UI component and settings composable for Apps feature domain.
 */

package com.sameerasw.essentials.ui.core.sheets

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.sameerasw.essentials.ui.core.controls.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.model.AppSort
import com.sameerasw.essentials.ui.components.menus.AppSortChip
import com.sameerasw.essentials.ui.components.menus.rememberAppComparator
import com.sameerasw.essentials.domain.model.AppSelection
import com.sameerasw.essentials.domain.model.NotificationApp
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.AppToggleItem
import com.sameerasw.essentials.utils.AppUtil
import com.sameerasw.essentials.utils.HapticUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppSelectionSheet(
    onDismissRequest: () -> Unit,
    onLoadApps: suspend (Context) -> List<AppSelection>,
    onSaveApps: suspend (Context, List<AppSelection>) -> Unit,
    onAppToggle: ((Context, String, Boolean) -> Unit)? = null,
    title: String = stringResource(R.string.action_select_apps),
    excludePackages: List<String> = emptyList(),
    includeSelf: Boolean = false,
    context: Context = LocalContext.current,
    headerContent: (@Composable () -> Unit)? = null,
    restrictSystemApps: Boolean = false,
    showInvertSelection: Boolean = true,
    hideSystemAppsByDefault: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedApps by remember { mutableStateOf<List<NotificationApp>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }
    var showSystemApps by remember { mutableStateOf(!hideSystemAppsByDefault) }
    var initialEnabledPackageNames by remember { mutableStateOf<Set<String>>(emptySet()) }
    var restrictedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    val scope = rememberCoroutineScope()
    val settings = remember { SettingsRepository(context) }
    var sort by remember { mutableStateOf(AppSort.fromName(settings.getString(SettingsRepository.KEY_APP_PICKER_SORT))) }
    val appComparator = rememberAppComparator(selectedApps, sort)

    // Load apps when sheet opens
    LaunchedEffect(Unit) {
        isLoadingApps = true
        withContext(Dispatchers.IO) {
            try {
                // Load saved selections first (fast operation)
                val savedSelections = onLoadApps(context)

                // Load all installed apps (heavy operation on background thread)
                val allApps = AppUtil.getInstalledApps(context, includeSelf)

                val selectionsToMerge =
                    savedSelections.ifEmpty {
                        // Default to all disabled if no preferences found
                        allApps.map { AppSelection(it.packageName, false) }
                    }

                val merged = AppUtil.mergeWithSavedApps(allApps, selectionsToMerge)

                val restricted =
                    if (restrictSystemApps) {
                        allApps.filter { AppUtil.hasSystemFlag(context, it.packageName) }.map { it.packageName }.toSet()
                    } else {
                        emptySet()
                    }

                withContext(Dispatchers.Main) {
                    restrictedPackages = restricted
                    selectedApps = merged
                    initialEnabledPackageNames =
                        merged.filter { it.isEnabled }.map { it.packageName }.toSet()
                }
            } catch (e: Exception) {
                android.util.Log.e(
                    "AppSelectionSheet",
                    context.getString(R.string.error_loading_apps, e.message ?: ""),
                )
            } finally {
                withContext(Dispatchers.Main) {
                    isLoadingApps = false
                }
            }
        }
    }

    val filteredApps =
        selectedApps
            .filter {
                val matchesSearch =
                    searchQuery.isEmpty() || it.appName.contains(searchQuery, ignoreCase = true)
                val isVisible =
                    !it.isSystemApp || showSystemApps || it.isEnabled // Always show if enabled, or if system toggle checks out
                val isExcluded = excludePackages.contains(it.packageName)
                val isRestricted = it.packageName in restrictedPackages && !it.isEnabled
                matchesSearch && isVisible && !isExcluded && !isRestricted
            }.sortedWith(
                compareByDescending<NotificationApp> {
                    initialEnabledPackageNames.contains(
                        it.packageName,
                    )
                }.then(appComparator),
            )

    EssentialsBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        insetContent = false,
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            contentPadding = com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheetDefaults.contentPadding(),
        ) {
            item(key = "title") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    AppSortChip(
                        selected = sort,
                        onSelect = {
                            sort = it
                            settings.putString(SettingsRepository.KEY_APP_PICKER_SORT, it.name)
                        },
                    )
                }
            }

            if (headerContent != null) {
                item(key = "header") {
                    Column(modifier = Modifier.padding(bottom = 16.dp)) {
                        headerContent()
                    }
                }
            }

            item(key = "search") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { TranslatableText(R.string.label_search) },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.rounded_search_24),
                                contentDescription = stringResource(R.string.action_search),
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                    )
                    if (showInvertSelection) androidx.compose.material3.IconButton(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            val updatedList =
                                selectedApps.map { app ->
                                    val isVisible = !app.isSystemApp || showSystemApps || app.isEnabled
                                    if (isVisible) app.copy(isEnabled = !app.isEnabled) else app
                                }
                            selectedApps = updatedList
                            scope.launch(Dispatchers.IO) {
                                onSaveApps(
                                    context,
                                    updatedList.map { AppSelection(it.packageName, it.isEnabled) },
                                )
                            }
                        },
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.rounded_invert_colors_24),
                            contentDescription = stringResource(R.string.action_invert_selection),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (!restrictSystemApps) item(key = "system_toggle") {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                HapticUtil.performVirtualKeyHaptic(view)
                                showSystemApps = !showSystemApps
                            }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_settings_24),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TranslatableText(
                        stringResId = R.string.toggle_show_system_apps,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = showSystemApps,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            showSystemApps = it
                        },
                    )
                }
            }

            if (isLoadingApps) {
                item(key = "loading") {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        LoadingIndicator()
                    }
                }
            } else {
                itemsIndexed(filteredApps, key = { _, app -> app.packageName }) { index, app ->
                    val top = if (index == 0) 24.dp else 0.dp
                    val bottom = if (index == filteredApps.lastIndex) 24.dp else 0.dp
                    AppToggleItem(
                        icon = app.icon,
                        title = app.appName,
                        packageName = app.packageName,
                        isSystemApp = app.isSystemApp,
                        isChecked = app.isEnabled,
                        modifier =
                            Modifier
                                .padding(bottom = if (index == filteredApps.lastIndex) 16.dp else 2.dp)
                                .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)),
                        onCheckedChange = { isChecked ->
                            val updatedList =
                                selectedApps.map {
                                    if (it.packageName == app.packageName) it.copy(isEnabled = isChecked) else it
                                }

                            // If toggled via switch, update specific app then save all
                            updatedList.find { it.packageName == app.packageName }?.let {
                                onAppToggle?.invoke(context, it.packageName, it.isEnabled)
                            }

                            selectedApps = updatedList
                            scope.launch(Dispatchers.IO) {
                                // Use updatedList here to ensure we save the new state
                                onSaveApps(
                                    context,
                                    updatedList.map {
                                        AppSelection(
                                            it.packageName,
                                            it.isEnabled,
                                        )
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SingleAppSelectionSheet(
    onDismissRequest: () -> Unit,
    onAppSelected: (NotificationApp) -> Unit,
    includeSelf: Boolean = false,
    context: Context = LocalContext.current,
    includeSystemApps: Boolean = true,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current
    var searchQuery by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<NotificationApp>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val settings = remember { SettingsRepository(context) }
    var sort by remember { mutableStateOf(AppSort.fromName(settings.getString(SettingsRepository.KEY_APP_PICKER_SORT))) }
    val appComparator = rememberAppComparator(apps, sort)
    val listState = rememberLazyListState()
    LaunchedEffect(appComparator) { listState.scrollToItem(0) }

    LaunchedEffect(Unit) {
        isLoading = true
        withContext(Dispatchers.IO) {
            try {
                // Get only user/downloaded apps
                val installedApps =
                    AppUtil.getInstalledApps(context, includeSelf).filter { includeSystemApps || !it.isSystemApp }
                withContext(Dispatchers.Main) {
                    apps = installedApps
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isLoading = false
                }
            }
        }
    }

    val filteredApps =
        apps
            .filter {
                searchQuery.isEmpty() || it.appName.contains(searchQuery, ignoreCase = true)
            }.sortedWith(appComparator)

    EssentialsBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TranslatableText(
                    stringResId = R.string.action_select_app,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                AppSortChip(
                    selected = sort,
                    onSelect = {
                        sort = it
                        settings.putString(SettingsRepository.KEY_APP_PICKER_SORT, it.name)
                    },
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { TranslatableText(R.string.label_search) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_search_24),
                        contentDescription = stringResource(R.string.action_search),
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )

            if (isLoading) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    LoadingIndicator()
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp)),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        Surface(
                            onClick = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                onAppSelected(app)
                                onDismissRequest()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = null,
                                    modifier =
                                        Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Column {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
