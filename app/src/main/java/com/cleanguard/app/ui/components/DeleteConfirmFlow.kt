package com.cleanguard.app.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cleanguard.app.util.formatBytes

const val CONFIRM_WORD = "HAPUS"

/**
 * Konfirmasi hapus. Tanpa item BERISIKO: satu dialog. Ada item BERISIKO: dua langkah
 * (peringatan, lalu ketik kata HAPUS). Semuanya masuk Karantina kecuali item AMAN
 * saat karantina AMAN dimatikan.
 */
@Composable
fun DeleteConfirmFlow(
    count: Int,
    bytes: Long,
    riskyCount: Int,
    permanentSafe: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }

    if (riskyCount == 0) {
        NeoDialog(onDismissRequest = onDismiss, title = "Pindahkan $count item?", confirmText = "Lanjut", onConfirm = onConfirm) {
            Text(
                "${formatBytes(bytes)} akan dipindah ke Karantina dan bisa dipulihkan selama 7 hari." +
                    if (permanentSafe) " Item AMAN dihapus permanen karena karantina AMAN dimatikan." else "",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    } else if (step == 0) {
        NeoDialog(onDismissRequest = onDismiss, title = "$riskyCount item BERISIKO", confirmText = "Saya paham", onConfirm = { step = 1 }) {
            Text(
                "Item merah bisa membuat aplikasi error atau data hilang (database, konfigurasi, data akun). " +
                    "Item ini tetap masuk Karantina 7 hari, tapi aplikasi terkait bisa bermasalah sebelum kamu memulihkannya.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    } else {
        NeoDialog(
            onDismissRequest = onDismiss, title = "Ketik $CONFIRM_WORD", confirmText = "Pindahkan",
            onConfirm = onConfirm, confirmEnabled = typed.trim() == CONFIRM_WORD,
        ) {
            Text("Ketik kata $CONFIRM_WORD untuk memindahkan $count item (${formatBytes(bytes)}) ke Karantina.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            NeoTextField(typed, { typed = it }, placeholder = CONFIRM_WORD)
        }
    }
}
