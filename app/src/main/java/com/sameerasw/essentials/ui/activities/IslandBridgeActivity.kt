package com.sameerasw.essentials.ui.activities

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.sameerasw.essentials.R
import com.sameerasw.essentials.bridge.ExternalIsland
import com.sameerasw.essentials.ui.theme.EssentialsTheme
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.island.bridge.api.IslandBridgeContract

class IslandBridgeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val caller = callingPackage
        when {
            caller == null || caller !in IslandBridgeContract.CLIENT_PACKAGES -> finish()
            intent?.action == IslandBridgeContract.ACTION_LONG_PRESS_SETTINGS -> {
                if (ExternalIsland.isTrusted(caller)) openLongPressSettings()
                finish()
            }
            intent?.action == IslandBridgeContract.ACTION_DUO_SETTINGS -> {
                if (ExternalIsland.isTrusted(caller)) openDuoSettings(intent.getStringExtra(IslandBridgeContract.EXTRA_GESTURE))
                finish()
            }
            intent?.action != IslandBridgeContract.ACTION_APPROVE -> finish()
            ExternalIsland.isTrusted(caller) -> {
                setResult(RESULT_OK)
                finish()
            }
            else -> askApproval(caller)
        }
    }

    private fun openLongPressSettings() = startActivity(IslandGestureActivity.intent(this, IslandGestureActivity.ISLAND_LONG_PRESS))

    private fun openDuoSettings(gesture: String?) {
        if (gesture in IslandBridgeContract.DUO_GESTURES) startActivity(IslandGestureActivity.intent(this, gesture.orEmpty()))
    }

    private fun askApproval(caller: String) {
        enableEdgeToEdge()
        setContent {
            EssentialsTheme {
                AlertDialog(
                    onDismissRequest = ::finish,
                    icon = { Icon(painterResource(R.drawable.rounded_shield_24), contentDescription = null) },
                    title = { Text(stringResource(R.string.island_bridge_approve_title)) },
                    text = { Text(stringResource(R.string.island_bridge_approve_message)) },
                    confirmButton = {
                        val view = LocalView.current
                        // Stops other apps from covering this dialog to trick a tap
                        SideEffect { view.rootView.filterTouchesWhenObscured = true }
                        Button(
                            onClick = {
                                HapticUtil.performUIHaptic(view)
                                if (ExternalIsland.approve(caller)) setResult(RESULT_OK)
                                finish()
                            },
                        ) { Text(stringResource(R.string.island_provider_allow)) }
                    },
                    dismissButton = {
                        val view = LocalView.current
                        TextButton(
                            onClick = {
                                HapticUtil.performUIHaptic(view)
                                finish()
                            },
                        ) { Text(stringResource(R.string.island_provider_deny)) }
                    },
                )
            }
        }
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }
}
