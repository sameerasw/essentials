package com.sameerasw.essentials.domain.model

import androidx.annotation.StringRes
import com.sameerasw.essentials.R

enum class FreezeSort(@StringRes val titleRes: Int) {
    NAME(R.string.freeze_sort_name),
    SIZE(R.string.label_size),
    INSTALL_TIME(R.string.freeze_sort_install_time),
}
