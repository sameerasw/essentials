package com.sameerasw.essentials.domain.model

import androidx.annotation.StringRes
import com.sameerasw.essentials.R

enum class AppSort(@StringRes val titleRes: Int) {
    NAME(R.string.app_sort_name),
    SIZE(R.string.label_size),
    INSTALL_TIME(R.string.app_sort_install_time),
    RECENT(R.string.app_sort_recent),
    ;

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: NAME
    }
}
