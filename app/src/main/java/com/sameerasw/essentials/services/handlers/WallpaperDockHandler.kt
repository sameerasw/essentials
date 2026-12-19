/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: WallpaperDockHandler.kt
 * Description: Tracks the launcher dock icon bounds for the live wallpaper dock container.
 */

package com.sameerasw.essentials.services.handlers

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.sameerasw.essentials.data.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object WallpaperDockBridge {
    private val _bounds = MutableStateFlow<Rect?>(null)
    val bounds: StateFlow<Rect?> = _bounds

    fun publish(rect: Rect?) {
        if (_bounds.value != rect) _bounds.value = rect
    }
}

class WallpaperDockHandler(
    private val service: AccessibilityService,
) {
    private val repository = SettingsRepository(service)
    private val thread = HandlerThread("essentials-dock").apply { start() }
    private val handler = Handler(thread.looper)
    private val scanRunnable = Runnable { scan() }

    @Volatile private var homePackage: String? = null

    private val prefsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsRepository.KEY_LIVE_WALLPAPER_DOCK || key == SettingsRepository.KEY_LIVE_WALLPAPER_SELECTED_VIDEO) {
                updateEventSubscription()
                if (isActive()) requestScan(0) else WallpaperDockBridge.publish(null)
            }
        }

    fun start() {
        repository.registerLiveWallpaperPrefsListener(prefsListener)
        updateEventSubscription()
        if (isActive()) requestScan(0)
    }

    fun destroy() {
        repository.unregisterLiveWallpaperPrefsListener(prefsListener)
        handler.removeCallbacksAndMessages(null)
        thread.quitSafely()
        WallpaperDockBridge.publish(null)
    }

    private fun isActive(): Boolean = repository.isLiveWallpaperDockEnabled() && repository.isLiveWallpaperDailyImageSelected()

    // content change events are only subscribed while the dock is on, and the service hands them straight here
    fun updateEventSubscription() {
        val info = service.serviceInfo ?: return
        val target =
            if (isActive()) {
                info.eventTypes or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            } else {
                info.eventTypes and AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED.inv()
            }
        if (info.eventTypes != target) {
            info.eventTypes = target
            service.serviceInfo = info
        }
    }

    fun onWindowsChanged() {
        if (isActive()) requestScan(WINDOW_SCAN_DELAY)
    }

    fun onContentChanged(event: AccessibilityEvent) {
        if (!isActive()) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != homePackage) return
        requestScan(CONTENT_SCAN_DELAY)
    }

    private fun requestScan(delayMs: Long) {
        handler.removeCallbacks(scanRunnable)
        handler.postDelayed(scanRunnable, delayMs)
    }

    private fun resolveHomePackage(): String? =
        try {
            service.packageManager
                .resolveActivity(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    PackageManager.MATCH_DEFAULT_ONLY,
                )?.activityInfo
                ?.packageName
        } catch (_: Exception) {
            null
        }

    private fun scan() {
        if (!isActive()) {
            WallpaperDockBridge.publish(null)
            return
        }
        val home = resolveHomePackage() ?: return
        homePackage = home

        // launcher or dock not on screen (app open, drawer, recents): keep the last bounds as is
        val root =
            try {
                service.windows
                    ?.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName == home }
                    ?.root
            } catch (_: Exception) {
                null
            } ?: return

        val hotseat = findHotseat(root, home) ?: return
        if (!hotseat.isVisibleToUser) return
        val bounds = if (isVivoStockLauncher(home)) vivoIconBounds(root, hotseat) else iconBounds(hotseat)
        WallpaperDockBridge.publish(bounds)
    }

    private fun findHotseat(
        root: AccessibilityNodeInfo,
        home: String,
    ): AccessibilityNodeInfo? {
        root.findAccessibilityNodeInfosByViewId("$home:id/hotseat")?.firstOrNull()?.let { return it }

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            if (node.viewIdResourceName?.endsWith(":id/hotseat") == true) return node
            for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
        }
        return null
    }

    private fun iconBounds(hotseat: AccessibilityNodeInfo): Rect? {
        val union = Rect()
        val bounds = Rect()

        fun addIcon(node: AccessibilityNodeInfo) {
            if (!node.isVisibleToUser) return
            node.getBoundsInScreen(bounds)
            if (bounds.isEmpty) return
            if (union.isEmpty) union.set(bounds) else union.union(bounds)
        }

        for (i in 0 until hotseat.childCount) {
            val child = hotseat.getChild(i) ?: continue
            val id = child.viewIdResourceName.orEmpty()
            if (id.contains("search", ignoreCase = true) || id.contains("qsb", ignoreCase = true)) continue
            if (child.childCount > 0 && !child.isClickable) {
                for (j in 0 until child.childCount) child.getChild(j)?.let { addIcon(it) }
            } else {
                addIcon(child)
            }
        }
        return if (union.isEmpty) null else union
    }

    private fun vivoIconBounds(
        root: AccessibilityNodeInfo,
        hotseat: AccessibilityNodeInfo,
    ): Rect? {
        val itemRects = mutableListOf<Rect>()
        var iconGraphic: Rect? = null
        var qsbWidgetTop: Int? = null
        val bounds = Rect()

        fun findIconGraphic(
            node: AccessibilityNodeInfo,
            budget: IntArray = intArrayOf(MAX_NODES),
        ): Rect? {
            if (budget[0] <= 0) return null
            budget[0]--
            if (node.viewIdResourceName?.endsWith(FOLDER_ICON_ID_SUFFIX) == true && node.isVisibleToUser) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (!rect.isEmpty) return rect
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                findIconGraphic(child, budget)?.let { return it }
            }
            return null
        }

        // Prefer the actual widget host top inside a search/qsb row so container top padding
        // doesn't clip the bottom of the dock icons when no folder icon reference is present.
        fun findSearchWidgetTop(node: AccessibilityNodeInfo): Int? {
            if (!node.isVisibleToUser) return null
            val className = node.className?.toString().orEmpty()
            val id = node.viewIdResourceName.orEmpty()
            if (className.endsWith("AppWidgetHostView") || id.endsWith(WIDGET_LAYOUT_ID_SUFFIX)) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (!rect.isEmpty) return rect.top
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                findSearchWidgetTop(child)?.let { return it }
            }
            return null
        }

        fun collectDockItems(node: AccessibilityNodeInfo) {
            if (!node.isVisibleToUser) return
            val isSingleChildWrapper = node.childCount == 1
            val hasMultipleClickableChildren =
                node.childCount >= 2 &&
                    (0 until node.childCount).count { idx ->
                        val child = node.getChild(idx)
                        child != null && child.isVisibleToUser && child.isClickable
                    } >= 2
            if (isSingleChildWrapper || (!node.isClickable && node.childCount > 0) || hasMultipleClickableChildren) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { collectDockItems(it) }
                }
                return
            }
            node.getBoundsInScreen(bounds)
            if (bounds.isEmpty) return
            itemRects.add(Rect(bounds))
            if (iconGraphic == null) {
                iconGraphic = findIconGraphic(node)
            }
        }

        for (i in 0 until hotseat.childCount) {
            val child = hotseat.getChild(i) ?: continue
            val id = child.viewIdResourceName.orEmpty()
            if (id.contains("search", ignoreCase = true) || id.contains("qsb", ignoreCase = true)) {
                if (child.isVisibleToUser) {
                    val top =
                        findSearchWidgetTop(child)
                            ?: run {
                                child.getBoundsInScreen(bounds)
                                if (bounds.isEmpty) null else bounds.top
                            }
                    if (top != null) qsbWidgetTop = minOf(qsbWidgetTop ?: top, top)
                }
                continue
            }
            collectDockItems(child)
        }

        // When no folder is in the dock, borrow the icon square size from a workspace folder
        // (if any) so removing the dock folder keeps identical alignment.
        val fallbackIconSize = if (iconGraphic == null) findIconGraphic(root)?.height() else null

        return VivoDockBoundsCalculator
            .compute(
                itemRects = itemRects.map { it.toDockRect() },
                iconGraphic = iconGraphic?.toDockRect(),
                fallbackIconSize = fallbackIconSize,
                qsbWidgetTop = qsbWidgetTop,
            )?.toAndroidRect()
    }

    private fun Rect.toDockRect(): DockRect = DockRect(left, top, right, bottom)

    private fun DockRect.toAndroidRect(): Rect = Rect(left, top, right, bottom)

    private fun isVivoStockLauncher(homePackage: String): Boolean =
        homePackage == VIVO_STOCK_LAUNCHER_PACKAGE &&
            (
                Build.MANUFACTURER.equals("vivo", ignoreCase = true) ||
                    Build.MANUFACTURER.equals("iqoo", ignoreCase = true)
            )

    companion object {
        private const val WINDOW_SCAN_DELAY = 250L
        private const val CONTENT_SCAN_DELAY = 300L
        private const val MAX_NODES = 400
        private const val VIVO_STOCK_LAUNCHER_PACKAGE = "com.android.launcher3"
        private const val FOLDER_ICON_ID_SUFFIX = ":id/containerForIconInFolder"
        private const val WIDGET_LAYOUT_ID_SUFFIX = ":id/app_widget_view_layout"
    }
}

internal data class DockRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val isEmpty: Boolean get() = left >= right || top >= bottom
}

internal object VivoDockBoundsCalculator {
    private const val CLIPPED_EDGE_RATIO = 0.9f
    private const val LABEL_SPACE_RATIO = 0.85f
    private const val VIVO_TALL_CELL_RATIO = 1.05f
    private const val VIVO_ICON_WIDTH_RATIO = 0.59f
    private const val VIVO_ICON_TOP_OFFSET_RATIO = 0.107f

    fun compute(
        itemRects: List<DockRect>,
        iconGraphic: DockRect?,
        fallbackIconSize: Int?,
        qsbWidgetTop: Int?,
    ): DockRect? {
        if (itemRects.isEmpty()) return null

        val sorted = itemRects.sortedBy { it.left }
        var left = sorted.minOf { it.left }
        var top = sorted.minOf { it.top }
        var right = sorted.maxOf { it.right }
        var bottom = sorted.maxOf { it.bottom }

        val medianWidth =
            if (sorted.size >= 2) {
                val widths = sorted.map { it.width }.sorted()
                widths[widths.size / 2]
            } else {
                right - left
            }

        // Expand edge cells clipped by an offset row container (e.g. OriginOS hotseat).
        if (sorted.size >= 2) {
            val first = sorted.first()
            val last = sorted.last()
            if (first.width < medianWidth * CLIPPED_EDGE_RATIO) {
                left = minOf(left, first.right - medianWidth)
            }
            if (last.width < medianWidth * CLIPPED_EDGE_RATIO) {
                right = maxOf(right, last.left + medianWidth)
            }
        }

        val unionHeight = bottom - top
        if (iconGraphic != null && iconGraphic.height < unionHeight * LABEL_SPACE_RATIO) {
            // Tighten bounds to the visual icon square when cells reserve empty label height.
            val sideInset = ((medianWidth - iconGraphic.width) / 2).coerceAtLeast(0)
            top = iconGraphic.top
            bottom = iconGraphic.bottom
            left += sideInset
            right -= sideInset
        } else if (unionHeight > medianWidth * VIVO_TALL_CELL_RATIO) {
            val iconSize = fallbackIconSize ?: (medianWidth * VIVO_ICON_WIDTH_RATIO).toInt()
            if (iconSize in 1 until unionHeight) {
                val sideInset = ((medianWidth - iconSize) / 2).coerceAtLeast(0)
                val topInset = (iconSize * VIVO_ICON_TOP_OFFSET_RATIO).toInt().coerceAtLeast(0)
                top += topInset
                bottom = minOf(bottom, top + iconSize)
                left += sideInset
                right -= sideInset
            }
        } else if (qsbWidgetTop != null && bottom > qsbWidgetTop) {
            val minBottom = top + (unionHeight * 0.5f).toInt()
            bottom = maxOf(minBottom, qsbWidgetTop)
        }

        val result = DockRect(left, top, right, bottom)
        return if (result.isEmpty) null else result
    }
}
