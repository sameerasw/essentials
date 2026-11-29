package com.sameerasw.essentials.utils.security

import android.os.Handler
import android.os.Looper
import com.hamondev.shevery.api.SheveryPrivilege
import com.hamondev.shevery.api.SheveryProvider
import kotlin.concurrent.thread

// SDK onCreate calls connectFast, which can resolve to this provider and reinstall it recursively
class SafeSheveryProvider : SheveryProvider() {
    override fun onCreate(): Boolean {
        val appContext = context?.applicationContext ?: return true
        Handler(Looper.getMainLooper()).post {
            thread(name = "shevery-connect", isDaemon = true) {
                runCatching { SheveryPrivilege.connectFast(appContext) }
            }
        }
        return true
    }
}
