package com.cleanguard.app.ui.screens.adblock

import android.Manifest
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.cleanguard.app.adblock.VpnController
import com.cleanguard.app.ui.components.NeoDialog

/** Rationale -> izin notifikasi (13+) -> dialog VPN sistem -> mulai. */
@Composable
fun rememberVpnStarter(onDone: () -> Unit = {}): () -> Unit {
    val ctx = LocalContext.current
    var rationale by remember { mutableStateOf(false) }

    fun start() {
        VpnController.start(ctx)
        onDone()
    }

    val vpn = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (VpnService.prepare(ctx) == null) start()
        else {
            VpnController.update { s -> s.copy(error = "Izin VPN ditolak.") }
            onDone()
        }
    }
    fun askVpn() {
        val intent = VpnService.prepare(ctx)
        if (intent == null) start() else vpn.launch(intent)
    }
    val notification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { askVpn() }

    if (rationale) {
        NeoDialog(
            onDismissRequest = { rationale = false; onDone() },
            title = "Izin VPN lokal",
            confirmText = "Lanjut",
            onConfirm = {
                rationale = false
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) notification.launch(Manifest.permission.POST_NOTIFICATIONS) else askVpn()
            },
        ) {
            Text(
                "Android akan menampilkan permintaan VPN. CleanGuard hanya menerima permintaan DNS (nama domain) " +
                    "di perangkat ini. Tidak ada server CleanGuard, dan isi HTTPS tidak dibaca. Domain yang diizinkan " +
                    "diteruskan ke DNS jaringanmu. Izin notifikasi dipakai untuk status layanan.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    return {
        if (VpnService.prepare(ctx) == null) start() else rationale = true
    }
}
