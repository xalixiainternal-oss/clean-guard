package com.cleanguard.app.ui.screens.apps

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.Access
import com.cleanguard.app.util.formatBytes

private const val DAY = 24L * 60 * 60 * 1000

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(onBack: () -> Unit, onMessage: (String) -> Unit, viewModel: AppsViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    val ctx = LocalContext.current
    val hasUsage = rememberHasUsageAccess { viewModel.hasUsage() }
    var confirm by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { viewModel.onUninstallResult() }
    LaunchedEffect(Unit) {
        viewModel.uninstallRequests.collect { pkg ->
            launcher.launch(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).putExtra(Intent.EXTRA_RETURN_RESULT, true))
        }
    }
    LaunchedEffect(hasUsage) { viewModel.load() }

    val now = System.currentTimeMillis()
    val shown = remember(s.apps, s.tab) {
        when (s.tab) {
            0 -> s.apps.sortedByDescending { it.totalBytes }
            1 -> s.apps.filter { it.lastUsed < now - 30 * DAY }.sortedBy { it.lastUsed }
            else -> s.apps.filter { it.foregroundMs24h > 0 }.sortedByDescending { it.foregroundMs24h }
        }
    }

    SubScreen("Manajer Aplikasi", "UKURAN · JARANG DIPAKAI · COPOT MASSAL", onBack) {
        if (!hasUsage) item(key = "usage") { UsageAccessCard { ctx.startActivity(Access.usageIntent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        if (s.loading) item(key = "busy") { BusyCard("Membaca aplikasi") }
        item(key = "tabs") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeoChip("Semua", if (s.tab == 0) c.sky else c.surface, onClick = { viewModel.setTab(0) })
                NeoChip("Jarang dipakai", if (s.tab == 1) c.sky else c.surface, onClick = { viewModel.setTab(1) })
                NeoChip("Boros baterai (perkiraan)", if (s.tab == 2) c.sky else c.surface, onClick = { viewModel.setTab(2) })
            }
        }
        item(key = "note") {
            Text(
                when (s.tab) {
                    0 -> "Aplikasi terpasang (bukan sistem), terbesar dulu."
                    1 -> "Tidak dibuka lebih dari 30 hari atau tanpa catatan pemakaian. Butuh akses penggunaan."
                    else -> "Android tidak memberi aplikasi pihak ketiga data baterai per aplikasi tanpa root. " +
                        "Ini hanya waktu layar aktif 24 jam terakhir sebagai perkiraan."
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
        items(shown, key = { it.pkg }) { a ->
            NeoCard(Modifier.fillMaxWidth().animateItem()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NeoCheckbox(a.pkg in s.selected, { viewModel.toggle(a.pkg) }, color = c.surface, contentDescription = "Pilih ${a.label}")
                    Column(Modifier.weight(1f)) {
                        Text(a.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when {
                                s.tab == 2 -> "${a.foregroundMs24h / 60_000} menit di layar (24 jam)"
                                a.lastUsed > 0 -> "Terakhir dipakai ${(now - a.lastUsed) / DAY} hari lalu"
                                hasUsage -> "Tidak ada catatan pemakaian"
                                else -> a.pkg
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(if (a.sizeKnown) formatBytes(a.totalBytes) else "—", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        item(key = "uninstall") {
            NeoCard(Modifier.fillMaxWidth(), color = c.lavender) {
                Text("${s.selected.size} APLIKASI DIPILIH", style = MaterialTheme.typography.titleMedium)
                Text("Tiap aplikasi dicopot lewat dialog sistem Android; kamu menyetujui satu per satu.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                NeoButton("Copot terpilih", { confirm = true }, Modifier.fillMaxWidth(), color = c.red, enabled = s.selected.isNotEmpty())
            }
        }
    }

    if (confirm) {
        NeoDialog(
            onDismissRequest = { confirm = false },
            title = "Copot ${s.selected.size} aplikasi?",
            confirmText = "Lanjut",
            onConfirm = { confirm = false; viewModel.startUninstall() },
        ) { Text("Data aplikasi ikut terhapus. Android akan meminta persetujuan untuk setiap aplikasi.", style = MaterialTheme.typography.bodyMedium) }
    }
}
