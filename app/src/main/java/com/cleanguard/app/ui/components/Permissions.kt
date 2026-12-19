package com.cleanguard.app.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.Access

/** Naik tiap kali layar kembali aktif (mis. setelah pengguna memberi izin di pengaturan). */
@Composable
fun rememberResumeTick(): State<Int> {
    val owner = LocalLifecycleOwner.current
    val tick = remember { mutableStateOf(0) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick.value++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return tick
}

@Composable
fun rememberHasAllFiles(): Boolean {
    val ctx = LocalContext.current
    val tick by rememberResumeTick()
    return remember(tick) { Access.hasAllFiles(ctx) }
}

@Composable
fun rememberHasUsageAccess(check: (Context) -> Boolean): Boolean {
    val ctx = LocalContext.current
    val tick by rememberResumeTick()
    return remember(tick) { check(ctx) }
}

/** Mengembalikan fungsi yang meminta akses file sesuai versi Android. */
@Composable
fun rememberAllFilesRequest(): () -> Unit {
    val ctx = LocalContext.current
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    return {
        if (Build.VERSION.SDK_INT >= 30) {
            ctx.startActivity(Access.allFilesIntent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            legacy.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
        }
    }
}

@Composable
fun PermissionCard(title: String, body: String, buttonLabel: String, onGrant: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalNeoColors.current
    NeoCard(modifier.fillMaxWidth(), color = c.yellow) {
        Text(title.uppercase(), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        NeoButton(buttonLabel, onGrant, Modifier.fillMaxWidth(), color = c.surface, icon = Icons.Outlined.Lock)
    }
}

@Composable
fun AllFilesPermissionCard(onGrant: () -> Unit) = PermissionCard(
    title = "Butuh akses semua file",
    body = "Untuk mencari sampah di seluruh penyimpanan, Android mewajibkan izin \"Akses semua file\". " +
        "CleanGuard hanya membaca nama, ukuran, dan tanggal file. Tidak ada data yang keluar dari HP. " +
        "Penghapusan hanya untuk item berlabel AMAN, dan selalu setelah kamu menyetujui.",
    buttonLabel = "Beri akses",
    onGrant = onGrant,
)

@Composable
fun UsageAccessCard(onGrant: () -> Unit) = PermissionCard(
    title = "Butuh akses penggunaan",
    body = "Untuk ukuran, cache, dan \"terakhir dipakai\" per aplikasi, Android mewajibkan izin \"Akses data penggunaan\". " +
        "Data ini hanya dibaca di HP dan tidak disimpan atau dikirim.",
    buttonLabel = "Buka pengaturan",
    onGrant = onGrant,
)
