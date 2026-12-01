package com.sameerasw.essentials.domain.model

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

@Keep
data class FreezeBackupData(
    @SerializedName(value = "apps", alternate = ["a"]) val apps: List<AppSelection>? = null,
    @SerializedName(value = "tags", alternate = ["b"]) val tags: List<AppTag>? = null,
    @SerializedName(value = "appTagMap", alternate = ["c"]) val appTagMap: Map<String, List<String>>? = null,
)
