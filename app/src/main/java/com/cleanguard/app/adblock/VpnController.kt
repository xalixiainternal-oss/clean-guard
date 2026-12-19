package com.cleanguard.app.adblock

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VpnStatus(
    val running: Boolean = false,
    val error: String? = null,
    /** Nama server Private DNS mode ketat (melewati filter), bila ada. */
    val privateDns: String? = null,
    val dohSeen: Boolean = false,
    val outsideSchedule: Boolean = false,
)

object VpnController {
    private val _status = MutableStateFlow(VpnStatus())
    val status = _status.asStateFlow()

    fun update(f: (VpnStatus) -> VpnStatus) = _status.update(f)

    /** Panggil hanya setelah izin VPN diberikan (VpnService.prepare() == null). */
    fun start(ctx: Context) {
        ContextCompat.startForegroundService(ctx, Intent(ctx, AdVpnService::class.java))
    }

    fun stop(ctx: Context) {
        ctx.startService(Intent(ctx, AdVpnService::class.java).setAction(AdVpnService.ACTION_STOP))
    }

    fun refreshTile(ctx: Context) {
        runCatching { TileService.requestListeningState(ctx, ComponentName(ctx, AdTileService::class.java)) }
    }
}
