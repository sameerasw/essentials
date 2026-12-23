/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Navigation
 * File: Destinations.kt
 * Description: Single place that maps features, settings and deep links to app routes.
 */

package com.sameerasw.essentials.ui.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.deeplink.DeepLinkTarget
import com.sameerasw.essentials.domain.deeplink.DeepLinks
import com.sameerasw.essentials.domain.diy.Automation as DiyAutomation
import com.sameerasw.essentials.domain.diy.DIYRepository
import com.sameerasw.essentials.domain.model.Feature
import com.sameerasw.essentials.domain.modes.ModesController
import com.sameerasw.essentials.domain.modes.ModesRepository
import com.sameerasw.essentials.domain.registry.AppSettingsRegistry
import com.sameerasw.essentials.domain.registry.FeatureRegistry
import com.sameerasw.essentials.ui.activities.LinkShortenerSheetActivity
import com.sameerasw.essentials.ui.activities.WatermarkActivity
import com.sameerasw.essentials.utils.BiometricSecurityHelper

object Destinations {
    fun feature(featureId: String): Feature? = FeatureRegistry.ALL_FEATURES.find { it.id == featureId }

    // Features that open in their own activity instead of a settings screen
    private fun standaloneIntent(
        context: Context,
        featureId: String,
    ): Intent? =
        when (featureId) {
            "Link shorteners" -> Intent(context, LinkShortenerSheetActivity::class.java)
            "Watermark" -> Intent(context, WatermarkActivity::class.java)
            else -> null
        }

    fun featureIntent(
        context: Context,
        featureId: String,
        highlightKey: String? = null,
    ): Intent = standaloneIntent(context, featureId) ?: AppRoutes.toIntent(context, featureRoute(featureId, highlightKey))

    fun featureRoute(
        featureId: String,
        highlightKey: String? = null,
    ): AppRoute {
        if (featureId == AppSettingsRegistry.FEATURE_KEY) {
            return AppRoute.HomeTab(DIYTabs.SETTINGS, highlightSetting = highlightKey)
        }
        val feature = feature(featureId)
        val isInlineChild = feature != null && !feature.hasMoreSettings && feature.parentFeatureId != null
        val targetId =
            when {
                feature?.searchTargetFeatureId != null -> feature.searchTargetFeatureId
                isInlineChild -> feature!!.parentFeatureId!!
                else -> featureId
            }
        val highlight = if (isInlineChild) featureId else highlightKey
        return when (targetId) {
            "Pixel Searchbar" -> AppRoute.PixelSearchbarSettings(highlight)
            "LiveWallpaper" -> AppRoute.Wallpaper("live", highlight)
            "Daily Wallpaper" ->
                AppRoute.Wallpaper(
                    when {
                        highlight?.startsWith("live_wallpaper_") == true -> "live"
                        highlight?.startsWith("wallpaper_music_") == true -> "music"
                        else -> "daily"
                    },
                    highlight,
                )
            "App updates" -> AppRoute.HomeTab(DIYTabs.YOUR_ANDROID, highlightSetting = highlight)
            else -> AppRoute.FeatureSettings(targetId, highlight)
        }
    }

    fun route(target: DeepLinkTarget): AppRoute =
        when (target) {
            is DeepLinkTarget.Feature -> featureRoute(target.featureId, target.settingKey)
            is DeepLinkTarget.Tab -> AppRoute.HomeTab(target.tab)
            is DeepLinkTarget.Settings -> AppRoute.HomeTab(DIYTabs.SETTINGS, highlightSetting = target.key)
            is DeepLinkTarget.Mode ->
                when {
                    !ModesController.isSupported -> AppRoute.HomeTab(DIYTabs.MODES)
                    target.modeId == null -> AppRoute.ModeEditor()
                    ModesRepository.getMode(target.modeId) != null -> AppRoute.ModeEditor(target.modeId)
                    else -> AppRoute.HomeTab(DIYTabs.MODES)
                }
            is DeepLinkTarget.Automation ->
                when {
                    target.automationId != null && DIYRepository.getAutomation(target.automationId) != null ->
                        AppRoute.AutomationEditor(automationId = target.automationId)
                    target.automationId == null && target.type != null ->
                        AppRoute.AutomationEditor(automationType = target.type.name)
                    else -> AppRoute.HomeTab(DIYTabs.DIY)
                }
            is DeepLinkTarget.Config -> AppRoute.Home
        }

    fun linkTarget(route: AppRoute): DeepLinkTarget? =
        when (route) {
            is AppRoute.FeatureSettings -> DeepLinkTarget.Feature(route.featureId)
            is AppRoute.PixelSearchbarSettings -> DeepLinkTarget.Feature("Pixel Searchbar")
            is AppRoute.Wallpaper ->
                when (route.tab) {
                    "live" -> DeepLinkTarget.Feature("LiveWallpaper")
                    "music" -> DeepLinkTarget.Feature("Daily Wallpaper", "wallpaper_music_album_art")
                    else -> DeepLinkTarget.Feature("Daily Wallpaper")
                }
            is AppRoute.TabPage -> DeepLinkTarget.Tab(route.tab)
            is AppRoute.ModeEditor -> DeepLinkTarget.Mode(route.modeId)
            is AppRoute.AutomationEditor ->
                DeepLinkTarget.Automation(
                    automationId = route.automationId,
                    type = DiyAutomation.Type.entries.find { it.name == route.automationType },
                )
            is AppRoute.HomeTab -> DeepLinkTarget.Tab(route.tab)
            AppRoute.Home -> null
        }

    fun openFeature(
        context: Context,
        featureId: String,
        highlightKey: String? = null,
    ) {
        val route = featureRoute(featureId, highlightKey)
        val activity = context as? FragmentActivity
        val guard = authGuard(featureId, route)
        if (activity != null && guard != null) {
            BiometricSecurityHelper.runWithAuth(activity, guard, { context.startActivity(featureIntent(context, featureId, highlightKey)) })
        } else {
            context.startActivity(featureIntent(context, featureId, highlightKey))
        }
    }

    fun openDeepLink(
        activity: FragmentActivity,
        target: DeepLinkTarget,
        navigate: (AppRoute) -> Unit,
    ) {
        ModesRepository.init(activity.applicationContext)
        DIYRepository.init(activity.applicationContext)
        val standalone = (target as? DeepLinkTarget.Feature)?.let { standaloneIntent(activity, it.featureId) }
        if (standalone != null) {
            activity.startActivity(standalone)
            return
        }
        val route = route(target)
        val guard = (target as? DeepLinkTarget.Feature)?.let { authGuard(it.featureId, route) }
        if (guard != null) {
            BiometricSecurityHelper.runWithAuth(activity, guard, { navigate(route) })
        } else {
            navigate(route)
        }
    }

    fun copyLink(
        context: Context,
        featureId: String,
        highlightKey: String? = null,
    ) = copyToClipboard(context, DeepLinks.build(featureId, highlightKey))

    fun copyLink(
        context: Context,
        target: DeepLinkTarget,
    ) = copyToClipboard(context, DeepLinks.build(target))

    private fun copyToClipboard(
        context: Context,
        link: String,
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("essentials_link", link))
        // Android 13+ shows its own clipboard confirmation
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, R.string.bubble_web_link_copied, Toast.LENGTH_SHORT).show()
        }
    }

    private fun authGuard(
        featureId: String,
        route: AppRoute,
    ): Feature? {
        val source = feature(featureId)
        val destination = (route as? AppRoute.FeatureSettings)?.let { feature(it.featureId) }
        return listOfNotNull(source, destination).firstOrNull { it.requiresAuth } ?: source
    }
}
