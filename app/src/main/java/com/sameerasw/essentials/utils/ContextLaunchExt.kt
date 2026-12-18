package com.sameerasw.essentials.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.sameerasw.essentials.R

fun Context.startActivityOrToast(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.link_no_apps_open, Toast.LENGTH_SHORT).show()
    }
}
