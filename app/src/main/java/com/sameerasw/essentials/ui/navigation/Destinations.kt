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
import android.os.Build
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.DIYTabs
import com.sameerasw.essentials.domain.deeplink.DeepLinkTarget
import com.sameerasw.essentials.domain.deeplink.DeepLinks
import com.sameerasw.essentials.domain.model.Feature
import com.sameerasw.essentials.domain.registry.FeatureRegistry
import com.sameerasw.essentials.utils.BiometricSecurityHelper

object Destinations {
    fun feature(featureId: String): Feature? = FeatureRegistry.ALL_FEATURES.find { it.id == featureId }

    fun featureRoute(
        featureId: String,
        highlightKey: String? = null,
    ): AppRoute {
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
            "Pixel Searchbar" -> AppRoute.PixelSearchbarSettings
            "LiveWallpaper" -> AppRoute.Wallpaper("live")
            "Daily Wallpaper" -> AppRoute.Wallpaper("daily")
            "App updates" -> AppRoute.HomeTab(DIYTabs.YOUR_ANDROID)
            else -> AppRoute.FeatureSettings(targetId, highlight)
        }
    }

    fun route(target: DeepLinkTarget): AppRoute =
        when (target) {
            is DeepLinkTarget.Feature -> featureRoute(target.featureId, target.settingKey)
            is DeepLinkTarget.Tab -> AppRoute.HomeTab(target.tab)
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
            BiometricSecurityHelper.runWithAuth(activity, guard, { context.startActivity(AppRoutes.toIntent(context, route)) })
        } else {
            context.startActivity(AppRoutes.toIntent(context, route))
        }
    }

    fun openDeepLink(
        activity: FragmentActivity,
        target: DeepLinkTarget,
        navigate: (AppRoute) -> Unit,
    ) {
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
    ) {
        val link = DeepLinks.build(featureId, highlightKey)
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
