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
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.sameerasw.essentials.ui.core.controls.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.draw.rotate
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
import com.sameerasw.essentials.domain.model.NotificationCategory
import com.sameerasw.essentials.domain.model.withCategory
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.AppToggleItem
import com.sameerasw.essentials.utils.AppUtil
import com.sameerasw.essentials.utils.HapticUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppCategoryPicker(
    val loadCategories: suspend (List<String>) -> Map<String, List<NotificationCategory>>,
    val loadSelection: () -> Map<String, Map<String, Boolean>>,
    val onSelectionChange: (Map<String, Map<String, Boolean>>) -> Unit,
)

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
    categoryPicker: AppCategoryPicker? = null,
) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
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
    var categories by remember { mutableStateOf<Map<String, List<NotificationCategory>>>(emptyMap()) }
    var categorySelection by remember { mutableStateOf<Map<String, Map<String, Boolean>>>(emptyMap()) }
    var expandedApp by remember { mutableStateOf<String?>(null) }

    fun selectCategories(next: Map<String, Map<String, Boolean>>) {
        if (next == categorySelection) return
        categorySelection = next
        categoryPicker?.onSelectionChange?.invoke(next)
    }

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

                val savedCategories = categoryPicker?.loadSelection?.invoke().orEmpty()
                val knownCategories = categoryPicker?.loadCategories?.invoke(merged.map { it.packageName }).orEmpty()

                withContext(Dispatchers.Main) {
                    restrictedPackages = restricted
                    categorySelection = savedCategories
                    categories = knownCategories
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
                            val inverted = updatedList.zip(selectedApps).filter { (new, old) -> new.isEnabled != old.isEnabled }.mapTo(HashSet()) { it.first.packageName }
                            selectCategories(
                                categorySelection.mapValues { (name, chosen) -> if (name in inverted) chosen.mapValues { !it.value } else chosen },
                            )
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
                val expandedIndex = filteredApps.indexOfFirst { it.packageName == expandedApp }
                itemsIndexed(filteredApps, key = { _, app -> app.packageName }) { index, app ->
                    val expanded = index == expandedIndex
                    val first = index == 0
                    val last = index == filteredApps.lastIndex
                    val afterExpanded = expandedIndex >= 0 && index == expandedIndex + 1
                    val beforeExpanded = index == expandedIndex - 1
                    val top by animateDpAsState(if (first || expanded || afterExpanded) 24.dp else 4.dp, label = "topCorner")
                    val bottom by animateDpAsState(if (last || expanded || beforeExpanded) 24.dp else 4.dp, label = "bottomCorner")
                    val sectionTop by animateDpAsState(if (expanded && !first) 14.dp else 0.dp, label = "sectionTop")
                    val sectionBottom by animateDpAsState(if (last || expanded) 16.dp else 2.dp, label = "sectionBottom")
                    val appCategories = categories[app.packageName].orEmpty()
                    val appBottom by animateDpAsState(if (expanded) 4.dp else if (last || beforeExpanded) 24.dp else 4.dp, label = "appBottomCorner")
                    val arrowRotation by animateFloatAsState(if (expanded) 180f else 0f, label = "categoryArrow")
                    Column(Modifier.padding(top = sectionTop, bottom = sectionBottom)) {
                        AppToggleItem(
                            icon = app.icon,
                            title = app.appName,
                            packageName = app.packageName,
                            isSystemApp = app.isSystemApp,
                            isChecked = app.isEnabled,
                            modifier = Modifier.clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = appBottom, bottomEnd = appBottom)),
                            trailingAction = if (appCategories.isEmpty()) null else {
                                {
                                    IconButton(
                                        onClick = {
                                            HapticUtil.performVirtualKeyHaptic(view)
                                            expandedApp = if (expanded) null else app.packageName
                                        },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.rounded_keyboard_arrow_down_24),
                                            contentDescription = stringResource(R.string.action_show_categories),
                                            tint = if (app.packageName in categorySelection) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.rotate(arrowRotation),
                                        )
                                    }
                                }
                            },
                            onCheckedChange = { isChecked ->
                                val updatedList =
                                    selectedApps.map {
                                        if (it.packageName == app.packageName) it.copy(isEnabled = isChecked) else it
                                    }

                                updatedList.find { it.packageName == app.packageName }?.let {
                                    onAppToggle?.invoke(context, it.packageName, it.isEnabled)
                                }

                                selectedApps = updatedList
                                selectCategories(categorySelection - app.packageName)
                                scope.launch(Dispatchers.IO) {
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
                        AnimatedVisibility(
                            visible = expanded,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            Column {
                                appCategories.forEachIndexed { i, category ->
                                    val end = if (i == appCategories.lastIndex) bottom else 4.dp
                                    AppToggleItem(
                                        title = category.name,
                                        checkbox = true,
                                        isChecked = categorySelection[app.packageName]?.get(category.id) ?: app.isEnabled,
                                        modifier = Modifier
                                            .padding(start = 16.dp, top = 2.dp)
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = end, bottomEnd = end)),
                                        onCheckedChange = { selected ->
                                            selectCategories(categorySelection.withCategory(app.packageName, category.id, selected, app.isEnabled))
                                        },
                                    )
                                }
                            }
                        }
                    }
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
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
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
