/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Layer Models & Registries
 * File: DIYTabs.kt
 * Description: Domain model and business logic entry for DIYTabs.kt.
 */

package com.sameerasw.essentials.domain

import androidx.annotation.StringRes
import com.sameerasw.essentials.R

enum class DIYTabs(
    @StringRes val title: Int,
    val subtitle: Any,
    val iconRes: Int,
) {
    ESSENTIALS(
        R.string.app_name,
        if (com.sameerasw.essentials.BuildConfig.DEV_BUILD) "=^._.^= ∫ Debug" else "=^..^=",
        R.drawable.ic_stat_name,
    ),
    FREEZE(R.string.tab_freeze, R.string.tab_freeze_subtitle, R.drawable.rounded_mode_cool_24),
    YOUR_ANDROID(R.string.tab_your_android, "", R.drawable.rounded_mobile_24),
    DIY(R.string.tab_diy, R.string.tab_diy_subtitle, R.drawable.rounded_experiment_24),
    MODES(R.string.tab_modes, "", R.drawable.rounded_photo_filter_24),
    SETTINGS(R.string.label_settings, "", R.drawable.rounded_settings_24),
    ;

    @get:StringRes
    val displayTitle: Int
        get() = if (this == FREEZE) R.string.tab_freeze_title else title

    companion object {
        val MOVABLE = listOf(FREEZE, YOUR_ANDROID, DIY, MODES)
        val DEFAULT_VISIBLE = listOf(FREEZE, YOUR_ANDROID, DIY)
        const val MAX_LABELED_TOOLBAR_ITEMS = 4

        fun toolbarTabs(middle: List<DIYTabs>): List<DIYTabs> = listOf(ESSENTIALS) + middle + SETTINGS
    }
}
