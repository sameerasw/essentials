package com.sameerasw.essentials.island.model

import androidx.annotation.StringRes
import com.sameerasw.essentials.R

enum class NotchMirrorShape(
    val key: String,
    @StringRes val labelRes: Int,
) {
    SQUIRCLE("squircle", R.string.notch_mirror_shape_squircle),
    PORTRAIT_OVAL("portrait_oval", R.string.notch_mirror_shape_portrait_oval),
    CIRCLE("circle", R.string.notch_mirror_shape_circle),
    WIDE_PILL("wide_pill", R.string.notch_mirror_shape_wide_pill),
    ;

    companion object {
        fun fromKey(key: String?): NotchMirrorShape =
            entries.firstOrNull { it.key == key } ?: SQUIRCLE
    }
}
