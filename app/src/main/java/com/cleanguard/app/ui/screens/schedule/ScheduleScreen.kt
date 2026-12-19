package com.cleanguard.app.ui.screens.schedule

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(onBack: () -> Unit, onMessage: (String) -> Unit, viewModel: ScheduleViewModel = hiltViewModel()) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    val ctx = LocalContext.current
    val hasAccess = rememberHasAllFiles()
    val request = rememberAllFilesRequest()
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) onMessage("Notifikasi ditolak: pembersihan tetap jalan, tapi tanpa ringkasan.")
    }

    SubScreen("Pembersih Terjadwal", "WORKMANAGER · HANYA ITEM AMAN", onBack) {
        if (!hasAccess) item(key = "perm") { AllFilesPermissionCard(request) }
        item(key = "main") {
            NeoCard(Modifier.fillMaxWidth(), color = if (s.enabled) c.mint else c.surface) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (s.enabled) "JADWAL AKTIF" else "JADWAL MATI", style = MaterialTheme.typography.headlineSmall)
                        Text("Membersihkan otomatis item berlabel AMAN, lalu mengirim ringkasan.", style = MaterialTheme.typography.bodySmall)
                    }
                    NeoToggle(s.enabled, { on ->
                        if (on && Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        viewModel.update(s.copy(enabled = on))
                    }, contentDescription = "Aktifkan pembersihan terjadwal")
                }
            }
        }
        item(key = "freq") {
            NeoCard(Modifier.fillMaxWidth()) {
                Text("SEBERAPA SERING", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(1 to "Harian", 7 to "Mingguan", 30 to "Bulanan").forEach { (d, label) ->
                        NeoChip(label, if (s.everyDays == d) c.sky else c.surface, onClick = { viewModel.update(s.copy(everyDays = d)) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("HANYA SAAT MENGISI DAYA", style = MaterialTheme.typography.titleSmall)
                        Text("Hemat baterai; disarankan.", style = MaterialTheme.typography.bodySmall)
                    }
                    NeoToggle(s.onlyCharging, { viewModel.update(s.copy(onlyCharging = it)) }, contentDescription = "Hanya saat mengisi daya")
                }
            }
        }
        item(key = "run") {
            NeoCard(Modifier.fillMaxWidth(), color = c.lavender) {
                Text("COBA SEKARANG", style = MaterialTheme.typography.titleMedium)
                Text("Menjalankan satu putaran di latar belakang; hasilnya muncul sebagai notifikasi.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                NeoButton("Jalankan sekarang", { viewModel.runNow(); onMessage("Berjalan di latar belakang…") }, Modifier.fillMaxWidth(), color = c.surface, enabled = hasAccess)
            }
        }
        item(key = "limits") {
            NeoCard(Modifier.fillMaxWidth(), color = c.yellow) {
                Text("BATASAN JUJUR", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Android menentukan jam pastinya (jadwal hemat daya bisa menunda beberapa jam). " +
                        "Item AMAN yang dibersihkan masuk Karantina 7 hari (kecuali kamu mematikannya di layar Karantina). " +
                        "Cache aplikasi lain tidak bisa dihapus otomatis oleh Android.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
