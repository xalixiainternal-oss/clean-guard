package com.cleanguard.app.adblock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.cleanguard.app.ui.screens.adblock.rememberVpnStarter
import com.cleanguard.app.ui.theme.NeoTheme

/** Layar transparan untuk meminta izin VPN dari Quick Settings. */
class VpnPermissionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NeoTheme {
                val start = rememberVpnStarter(onDone = { finish() })
                androidx.compose.runtime.LaunchedEffect(Unit) { start() }
            }
        }
    }
}
