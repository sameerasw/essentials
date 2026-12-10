package com.sameerasw.essentials.island.plugins.brief.search

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.sameerasw.essentials.island.ui.IslandExpandedQueue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.ui.IslandHaptics
import com.sameerasw.essentials.island.ui.IslandTextStyles
import com.sameerasw.essentials.island.ui.components.CameraRow
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.island.ui.components.islandAccent
import com.sameerasw.essentials.island.ui.components.islandSectionBackground
import com.sameerasw.essentials.island.ui.islandTextColor
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.utils.AppUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BriefSearchChip(accent: Color, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(islandSectionBackground(accent))
            .clickable {
                IslandHaptics.button(context)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        IslandIcon(R.drawable.rounded_search_24, tint = accent, size = 16.dp)
    }
}

private data class BriefApp(val label: String, val component: ComponentName)

private object BriefAppsCache {
    @Volatile
    var apps: List<BriefApp>? = null
}

private fun loadLaunchableApps(context: Context): List<BriefApp> {
    val pm = context.packageManager
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { BriefApp(it.loadLabel(pm).toString(), ComponentName(it.activityInfo.packageName, it.activityInfo.name)) }
        .distinctBy { it.component.packageName to it.label }
        .sortedBy { it.label.lowercase() }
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
    var results by remember { mutableStateOf(emptyList<BriefApp>()) }
    DisposableEffect(Unit) {
        scope.setTextInput(true)
        IslandExpandedQueue.hidden = true
        onDispose {
            keyboard?.hide()
            scope.setTextInput(false)
            IslandExpandedQueue.hidden = false
        }
    }
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    val apps by produceState(BriefAppsCache.apps.orEmpty()) {
        value = withContext(Dispatchers.IO) { loadLaunchableApps(context) }.also { BriefAppsCache.apps = it }
    }
    LaunchedEffect(query, apps) {
        if (query.isBlank()) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(150L)
        results = withContext(Dispatchers.Default) { matchApps(apps.map { it.label }, query).map { apps[it] } }
    }
    fun launch(app: BriefApp) {
        IslandHaptics.button(context)
        keyboard?.hide()
        try {
            context.startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(app.component)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            )
        } catch (_: Exception) {
        }
        scope.collapse()
    }
    val sidePadding = spec.expandedPadding * 0.6f + spec.expandedCorner * 0.25f
    Column(Modifier.fillMaxWidth().padding(spec.expandedOutset).padding(bottom = spec.expandedBottomPadding)) {
        Spacer(Modifier.height(spec.expandedTopPadding))
        scope.CameraRow(
            start = {
                IslandIcon(R.drawable.rounded_search_24, tint = accent, size = 20.dp)
                Spacer(Modifier.width(8.dp))
                TranslatableText(
                    stringResId = R.string.island_brief_app_search_hint,
                    style = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 15.sp),
                    maxLines = 1,
                )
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
                TranslatableText(R.string.island_brief_app_search_field, style = IslandTextStyles.body, maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = {
                    query = it
                    scope.keepAlive()
                },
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
            BriefAppRow(app, index == 0, accent, Modifier.padding(horizontal = sidePadding)) { launch(app) }
        }
    }
}

@Composable
private fun BriefAppRow(app: BriefApp, selected: Boolean, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.component.packageName) {
        value = withContext(Dispatchers.IO) { runCatching { AppUtil.getLowQualityImageBitmap(context, app.component.packageName) }.getOrNull() }
    }
    val selection by animateFloatAsState(if (selected) 1f else 0f, label = "briefSearchSelection")
    val selectedBackground = islandSectionBackground(accent)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(selectedBackground.copy(alpha = selectedBackground.alpha * selection))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp)) {
            icon?.let { Image(it, null, modifier = Modifier.matchParentSize()) }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            app.label,
            style = IslandTextStyles.body.copy(color = islandTextColor(), fontSize = 15.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.graphicsLayer { alpha = selection }) {
            IslandIcon(R.drawable.rounded_keyboard_return_24, tint = accent, size = 18.dp)
        }
    }
}
