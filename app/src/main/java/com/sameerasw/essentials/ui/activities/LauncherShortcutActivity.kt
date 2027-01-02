package com.sameerasw.essentials.ui.activities

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import com.sameerasw.essentials.utils.LauncherUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LauncherShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        switchLauncher()
        finish()
    }

    private fun switchLauncher() {
        if (!LauncherUtils.areShortcutsEnabled(this)) return
        val target =
            intent.getStringExtra(EXTRA_PACKAGE_NAME)?.takeIf { it in LauncherUtils.installedLaunchers(this) } ?: return
        if (target == LauncherUtils.currentLauncher(this)) return
        if (!LauncherUtils.canSwitchDirectly(this)) {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val appContext = applicationContext
        CoroutineScope(Dispatchers.IO).launch { LauncherUtils.switchTo(appContext, target) }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "package_name"
    }
}
