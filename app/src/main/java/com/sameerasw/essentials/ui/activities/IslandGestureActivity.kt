package com.sameerasw.essentials.ui.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import com.sameerasw.essentials.bridge.LocalBridge
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.ui.features.display.actions.GestureActionPickerSheet
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import com.sameerasw.essentials.viewmodels.MainViewModel
import com.sameerasw.island.bridge.api.IslandBridgeContract

// Picks what a gesture on the island or Duo does
class IslandGestureActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val gesture = intent.getStringExtra(EXTRA_GESTURE)
        if (gesture != ISLAND_LONG_PRESS && gesture !in IslandBridgeContract.DUO_GESTURES) {
            finish()
            return
        }
        enableEdgeToEdge()
        val settings = SettingsRepository(this)
        setContent {
            LaunchedEffect(Unit) { viewModel.check(this@IslandGestureActivity) }
            EssentialsTheme {
                GestureActionPickerSheet(
                    viewModel = viewModel,
                    currentAction = if (gesture == ISLAND_LONG_PRESS) settings.getIslandLongPressAction() else settings.getDuoAction(gesture),
                    onActionSelected = { save(settings, gesture, it) },
                    onPickerClosed = ::finish,
                )
            }
        }
    }

    private fun save(settings: SettingsRepository, gesture: String?, action: Action?) {
        when (gesture) {
            ISLAND_LONG_PRESS -> settings.setIslandLongPressAction(action)
            IslandBridgeContract.DUO_TAP -> settings.setDuoTapAction(action)
            IslandBridgeContract.DUO_DOUBLE_TAP -> settings.setDuoDoubleTapAction(action)
            IslandBridgeContract.DUO_LONG_PRESS -> settings.setDuoLongPressAction(action)
            IslandBridgeContract.DUO_SWIPE_DOWN -> settings.setDuoSwipeDownAction(action)
        }
        LocalBridge.refresh()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }

    companion object {
        const val ISLAND_LONG_PRESS = "island_long_press"
        private const val EXTRA_GESTURE = "gesture"

        fun intent(context: Context, gesture: String): Intent =
            Intent(context, IslandGestureActivity::class.java).putExtra(EXTRA_GESTURE, gesture)
    }
}
