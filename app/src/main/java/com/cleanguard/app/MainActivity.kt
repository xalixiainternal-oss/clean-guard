package com.cleanguard.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.provider.Settings
import com.cleanguard.app.data.SettingsStore
import com.cleanguard.app.ui.motion.*
import javax.inject.Inject
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cleanguard.app.ui.navigation.CleanGuardRoot
import com.cleanguard.app.ui.theme.NeoTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighestRefreshRate()
        setContent {
            val motionSetting by settings.motion.collectAsStateWithLifecycle()
            val themeSetting by settings.theme.collectAsStateWithLifecycle()
            // "Remove animations" di sistem selalu menang atas pilihan di aplikasi.
            val scale = remember { Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
            val dark = when (themeSetting) {
                ThemeSetting.SYSTEM -> isSystemInDarkTheme()
                ThemeSetting.LIGHT -> false
                ThemeSetting.DARK -> true
            }
            CompositionLocalProvider(LocalMotion provides resolveMotion(motionSetting, scale)) {
                NeoTheme(darkTheme = dark) { CleanGuardRoot(startRoute = intent?.getStringExtra("route")) }
            }
        }
    }

    /** Minta mode layar dengan refresh rate tertinggi (resolusi sama). Tidak hardcode 120 Hz. */
    @Suppress("DEPRECATION")
    private fun requestHighestRefreshRate() {
        val d: Display = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay)
            ?: return
        val cur = d.mode
        val best = pickHighestRefreshMode(
            d.supportedModes.map { ModeInfo(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) },
            cur.physicalWidth, cur.physicalHeight,
        ) ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.id }
    }
}
