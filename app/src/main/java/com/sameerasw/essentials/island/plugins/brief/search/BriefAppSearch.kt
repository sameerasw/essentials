package com.sameerasw.essentials.island.plugins.brief.search

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserHandle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.ui.IslandExpandedQueue
import com.sameerasw.essentials.island.ui.IslandHaptics
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.CameraRow
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.LocalIslandIconColor
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.island.ui.components.islandSectionBackground
import com.sameerasw.essentials.island.ui.islandTextColor
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.utils.AppBubble
import com.sameerasw.essentials.utils.AppUtil
import com.sameerasw.essentials.utils.FreezeManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class BriefApp(val label: String, val component: ComponentName, val user: UserHandle) {
    val id: String get() = "${component.flattenToString()}#${user.hashCode()}"
}

private object BriefAppsCache {
    @Volatile
    var apps: List<BriefApp>? = null
}

private val briefLaunchScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

private fun loadLaunchableApps(context: Context): List<BriefApp> {
    val pm = context.packageManager
    val launcherApps = context.getSystemService(LauncherApps::class.java)
    val installed = launcherApps.profiles.flatMap { user ->
        launcherApps.getActivityList(null, user).map {
            BriefApp(pm.getUserBadgedLabel(it.label, user).toString(), it.componentName, user)
        }
    }
    return (installed + loadFrozenApps(context, installed))
        .distinctBy { Triple(it.component.packageName, it.label, it.user) }
        .sortedBy { it.label.lowercase() }
}

// Disabled apps are left out of the launcher list
private fun loadFrozenApps(context: Context, installed: List<BriefApp>): List<BriefApp> {
    val pm = context.packageManager
    val self = Process.myUserHandle()
    val listed = installed.filter { it.user == self }.mapTo(HashSet()) { it.component.packageName }
    return SettingsRepository(context).loadFreezeSelectedApps()
        .filter { it.packageName !in listed && FreezeManager.isAppFrozen(context, it.packageName) }
        .mapNotNull { selection ->
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(selection.packageName)
            pm.queryIntentActivities(launcher, PackageManager.MATCH_DISABLED_COMPONENTS)
                .firstOrNull { it.activityInfo.enabled }
                ?.let { BriefApp(it.loadLabel(pm).toString(), ComponentName(it.activityInfo.packageName, it.activityInfo.name), self) }
        }
}

private fun loadAppIcon(context: Context, app: BriefApp): ImageBitmap {
    if (app.user == Process.myUserHandle()) return AppUtil.getLowQualityImageBitmap(context, app.component.packageName)
    val icon = context.getSystemService(LauncherApps::class.java)
        .getActivityList(app.component.packageName, app.user)
        .first()
        .getBadgedIcon(0)
    return AppUtil.drawableToBitmap(icon).asImageBitmap()
}

private fun launchBriefApp(context: Context, app: BriefApp, bubble: Boolean = false) {
    briefLaunchScope.launch {
        if (app.user == Process.myUserHandle()) {
            val unfrozen = withContext(Dispatchers.IO) {
                FreezeManager.isAppFrozen(context, app.component.packageName) &&
                    FreezeManager.unfreezeApp(context, app.component.packageName)
            }
            if (unfrozen) delay(100L)
        }
        if (bubble && app.user == Process.myUserHandle() && AppBubble.open(context, app.component.packageName)) return@launch
        runCatching {
            context.getSystemService(LauncherApps::class.java).startMainActivity(app.component, app.user, null, null)
        }
    }
}

internal fun matchApps(labels: List<String>, query: String, limit: Int = 3): List<Int> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    val lower = labels.map { it.lowercase() }
    val prefix = lower.indices.filter { lower[it].startsWith(q) }
    val words = lower.indices.filter { it !in prefix && lower[it].split(' ', '-', '.').any { w -> w.startsWith(q) } }
    val rest = lower.indices.filter { it !in prefix && it !in words && q in lower[it] }
    return (prefix + words + rest).take(limit)
}

@Composable
internal fun BriefAppSearch(scope: IslandExpandedScope, morphModifier: Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    val spec = scope.spec
    val accent = islandAccent()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }
    DisposableEffect(Unit) {
        scope.setTextInput(true)
        scope.holdOpen(true)
        IslandExpandedQueue.hidden = true
        onDispose {
            keyboard?.hide()
            scope.setTextInput(false)
            scope.holdOpen(false)
            IslandExpandedQueue.hidden = false
        }
    }
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(Unit) {
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        focus.requestFocus()
        keyboard?.show()
    }
    val apps by produceState(BriefAppsCache.apps.orEmpty()) {
        value = withContext(Dispatchers.IO) { loadLaunchableApps(context) }.also { BriefAppsCache.apps = it }
    }
    val settings = remember { SettingsRepository(context) }
    val recentIds = remember { settings.getIslandBriefRecentApps() }
    val recentLimit = ((LocalConfiguration.current.screenHeightDp / 2 - SEARCH_HEADER_DP) / SEARCH_ROW_DP).coerceIn(1, 5)
    val results by remember(apps, recentLimit) {
        val labels = apps.map { it.label }
        val byId = apps.associateBy { it.id }
        derivedStateOf {
            if (query.isBlank()) {
                recentIds.mapNotNull(byId::get).take(recentLimit)
            } else {
                matchApps(labels, query).map { apps[it] }
            }
        }
    }
    val bubbleAvailable = remember { AppBubble.isAvailable(context) }
    val bubblesByDefault = remember { bubbleAvailable && SettingsRepository(context).isIslandBriefAppSearchBubblesEnabled() }
    fun launch(app: BriefApp, bubble: Boolean = bubblesByDefault) {
        IslandHaptics.button(context)
        keyboard?.hide()
        settings.addIslandBriefRecentApp(app.id)
        launchBriefApp(context.applicationContext, app, bubble)
        scope.collapse()
    }
    fun launchAlternate(app: BriefApp) {
        if (bubblesByDefault) {
            IslandHaptics.longPress(context)
            launch(app, bubble = false)
        } else if (bubbleAvailable) {
            IslandHaptics.longPress(context)
            launch(app, bubble = true)
        }
    }
    val sidePadding = spec.expandedPadding * 0.6f + spec.expandedCorner * 0.25f
    Column(Modifier.fillMaxWidth().padding(spec.expandedOutset).padding(bottom = spec.expandedBottomPadding)) {
        Spacer(Modifier.height(spec.expandedTopPadding))
        scope.CameraRow(
            start = {
                IslandIcon(R.drawable.rounded_search_24, tint = accent, size = 20.dp)
            },
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = sidePadding)
                .then(morphModifier)
                .clip(RoundedCornerShape(50))
                .background(islandSectionBackground(accent))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                TranslatableText(R.string.island_brief_app_search_hint, style = IslandTextStyles.body, maxLines = 1)
            }
            @Suppress("DEPRECATION")
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 15.sp),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { results.firstOrNull()?.let(::launch) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onKeyEvent { event ->
                        if (event.key == Key.Back && event.type == KeyEventType.KeyUp) {
                            onBack()
                            true
                        } else {
                            false
                        }
                    },
            )
        }
        results.forEachIndexed { index, app ->
            Spacer(Modifier.height(4.dp))
            BriefAppRow(app, index == 0, accent, Modifier.padding(horizontal = sidePadding), onClick = { launch(app) }, onLongClick = { launchAlternate(app) })
        }
    }
}

private const val SEARCH_HEADER_DP = 130
private const val SEARCH_ROW_DP = 52

private val grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun BriefAppRow(
    app: BriefApp,
    selected: Boolean,
    accent: Color,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.component, app.user) {
        value = withContext(Dispatchers.IO) { runCatching { loadAppIcon(context, app) }.getOrNull() }
    }
    val selection by animateFloatAsState(if (selected) 1f else 0f, label = "briefSearchSelection")
    val ink = if (accent.luminance() > 0.179f) Color.Black else Color.White
    val frozen by produceState(false, app.component.packageName, app.user) {
        value = app.user == Process.myUserHandle() &&
            withContext(Dispatchers.IO) { FreezeManager.isAppFrozen(context, app.component.packageName) }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = accent.alpha * selection))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp)) {
            icon?.let { Image(it, null, modifier = Modifier.matchParentSize(), colorFilter = if (frozen) grayscale else null) }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            app.label,
            style = IslandTextStyles.body.copy(color = lerp(islandTextColor(), ink, selection), fontSize = 15.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.graphicsLayer { alpha = selection }) {
            CompositionLocalProvider(LocalIslandIconColor provides null) {
                IslandIcon(R.drawable.rounded_keyboard_return_24, tint = ink, size = 18.dp)
            }
        }
    }
}
