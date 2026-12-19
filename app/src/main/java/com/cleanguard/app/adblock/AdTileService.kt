package com.cleanguard.app.adblock

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AdTileService : TileService() {
    private var scope: CoroutineScope? = null

    override fun onStartListening() {
        scope?.cancel()
        scope = MainScope().also { s -> s.launch { VpnController.status.collect { render(it.running) } } }
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
    }

    private fun render(on: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Blokir Iklan"
        tile.updateTile()
    }

    override fun onClick() {
        if (VpnController.status.value.running) VpnController.stop(this)
        else if (VpnService.prepare(this) != null) askPermission()
        // Android 12+ bisa menolak start dari latar belakang; jatuh ke activity.
        else runCatching { VpnController.start(this) }.onFailure { askPermission() }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun askPermission() {
        val intent = Intent(this, VpnPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
