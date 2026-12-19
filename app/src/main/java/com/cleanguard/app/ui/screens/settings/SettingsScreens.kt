package com.cleanguard.app.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.cleanguard.app.adblock.BlocklistRepository
import com.cleanguard.app.adblock.DnsLog
import com.cleanguard.app.adblock.StatsRecorder
import com.cleanguard.app.data.SettingsStore
import com.cleanguard.app.data.db.BatteryDao
import com.cleanguard.app.data.db.FileIndexDao
import com.cleanguard.app.data.db.NotifDao
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.motion.MotionSetting
import com.cleanguard.app.ui.motion.ThemeSetting
import com.cleanguard.app.ui.navigation.Routes
import com.cleanguard.app.ui.theme.LocalNeoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    val settings: SettingsStore,
    private val stats: StatsRecorder,
    private val log: DnsLog,
    private val notif: NotifDao,
    private val battery: BatteryDao,
    private val index: FileIndexDao,
) : ViewModel() {
    /** Menghapus statistik dan log; tidak menyentuh file, karantina, brankas, atau pengaturan. */
    fun clearData(done: () -> Unit) {
        viewModelScope.launch {
            log.clear()
            stats.clear()
            notif.clear()
            battery.clear()
            index.clear()
            done()
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onMessage: (String) -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val c = LocalNeoColors.current
    val motion by vm.settings.motion.collectAsStateWithLifecycle()
    val theme by vm.settings.theme.collectAsStateWithLifecycle()
    val safe by vm.settings.quarantineSafe.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }

    SubScreen("Pengaturan", "CLEANGUARD", onBack) {
        item(key = "motion") {
            NeoCard(Modifier.fillMaxWidth()) {
                Text("ANIMASI", style = MaterialTheme.typography.titleMedium)
                Text("Penuh: semua efek. Hemat: transisi singkat tanpa pantulan. Mati: tanpa animasi. \"Remove animations\" di sistem selalu didahulukan.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                ChipsRow(MotionSetting.entries.map { it to it.label }, motion) { vm.settings.setMotion(it) }
            }
        }
        item(key = "theme") {
            NeoCard(Modifier.fillMaxWidth()) {
                Text("TEMA", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ChipsRow(ThemeSetting.entries.map { it to it.label }, theme) { vm.settings.setTheme(it) }
            }
        }
        item(key = "quarantine") {
            NeoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("KARANTINA UNTUK ITEM AMAN", style = MaterialTheme.typography.titleSmall)
                        Text("Aktif: item AMAN juga bisa dipulihkan 7 hari. Mati: dihapus permanen.", style = MaterialTheme.typography.bodySmall)
                    }
                    NeoToggle(safe, { vm.settings.setQuarantineSafe(it) }, contentDescription = "Karantina untuk item aman")
                }
            }
        }
        item(key = "links") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NeoListRow("Karantina", { onOpen(Routes.QUARANTINE) }, icon = Icons.Outlined.Shield)
                NeoListRow("Jadwal Pembersihan", { onOpen(Routes.SCHEDULE) }, icon = Icons.Outlined.Schedule)
                NeoListRow("Blokir Iklan", { onOpen(Routes.ADBLOCK) }, icon = Icons.Outlined.Block)
                NeoListRow("Backup & Pengingat", { onOpen(Routes.T_BACKUP) }, icon = Icons.Outlined.Backup)
            }
        }
        item(key = "delete") {
            NeoCard(Modifier.fillMaxWidth(), color = c.orange) {
                Text("HAPUS DATA", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Menghapus log DNS, statistik blokir, hitungan notifikasi, riwayat baterai, dan indeks pencari. " +
                        "File, karantina, brankas, dan pengaturanmu tidak disentuh.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                NeoButton("Hapus data statistik", { confirm = true }, Modifier.fillMaxWidth(), color = c.surface)
            }
        }
    }
    if (confirm) {
        NeoDialog(
            onDismissRequest = { confirm = false },
            title = "Hapus data statistik?",
            confirmText = "Hapus",
            onConfirm = { confirm = false; vm.clearData { onMessage("Data statistik dihapus.") } },
        ) { Text("Tindakan ini tidak bisa dibatalkan.", style = MaterialTheme.typography.bodyMedium) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipsRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val c = LocalNeoColors.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { (v, label) -> NeoChip(label, if (v == selected) c.mint else c.surface, Modifier.heightIn(min = 48.dp), onClick = { onSelect(v) }) }
    }
}

@Composable
private fun TextScreen(title: String, subtitle: String, onBack: () -> Unit, sections: List<Pair<String, String>>) {
    val c = LocalNeoColors.current
    SubScreen(title, subtitle, onBack) {
        items(sections.size, key = { it }) { i ->
            val (head, body) = sections[i]
            NeoCard(Modifier.fillMaxWidth(), color = if (i % 2 == 0) c.surface else c.muted) {
                Text(head.uppercase(), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) = TextScreen(
    "Kebijakan Privasi", "RINGKAS DAN APA ADANYA", onBack,
    listOf(
        "Data yang dikumpulkan" to "Tidak ada. CleanGuard tidak punya akun, server, analytics, pelaporan error pihak ketiga, atau iklan. Hasil pemindaian, log, dan statistik hanya ada di HP-mu.",
        "Lalu lintas jaringan" to "Hanya dua jenis. (1) Unduhan daftar blokir dari URL yang kamu atur, hanya saat kamu menekan Perbarui atau menyalakan pembaruan mingguan; server URL itu bisa melihat alamat IP-mu. (2) Permintaan DNS yang diizinkan, diteruskan ke DNS jaringanmu (cadangan 9.9.9.9 bila tidak ada). Isi HTTPS tidak dibaca.",
        "Pemblokir iklan" to "VPN lokal hanya menerima permintaan nama domain dan memproses semuanya di HP. Log DNS hanya di memori (hilang saat aplikasi berhenti); statistik per hari tersimpan lokal dan bisa dihapus kapan saja.",
        "Izin" to "Akses file untuk memindai dan membersihkan, akses data penggunaan untuk pemakaian aplikasi dan data internet, VPN untuk pemblokir, notifikasi untuk status layanan, akses notifikasi hanya untuk menghitung (isi tidak dibaca), biometrik/PIN untuk brankas. Tiap izin dijelaskan sebelum diminta.",
        "Penghapusan" to "Semua penghapusan file lewat Karantina 7 hari kecuali kamu mematikannya. Uninstall menghapus seluruh data CleanGuard, termasuk brankas.",
        "Perubahan" to "Perubahan kebijakan ikut dalam pembaruan aplikasi dan tercatat di repositori.",
    ),
)

@Composable
fun FaqScreen(onBack: () -> Unit) = TextScreen(
    "Cara Kerja & FAQ", "JAWABAN SINGKAT", onBack,
    listOf(
        "Apakah menghapus itu aman?" to "Setiap item punya level risiko: AMAN (hijau), HATI-HATI (kuning), BERISIKO (merah, perlu mengetik HAPUS). Semua masuk Karantina 7 hari dan bisa dipulihkan. Aturannya ada di risk_rules.json dan bisa diedit.",
        "Kenapa iklan YouTube masih muncul?" to "Iklan YouTube dan TikTok datang dari domain yang sama dengan videonya, sehingga tidak bisa dipisahkan lewat DNS. Iklan dari jaringan iklan pihak ketiga (game, aplikasi utilitas, banner) bisa diblokir.",
        "Pemblokir tidak bekerja di satu aplikasi" to "Cek apakah Private DNS mode ketat atau DoH di aplikasi itu aktif; keduanya melewati filter. Bisa juga domainnya perlu di-whitelist (lihat Log DNS).",
        "Kenapa statistik per aplikasi sering \"tidak diketahui\"?" to "Android biasanya mengirim DNS lewat resolver sistem, bukan langsung dari aplikasi, sehingga pemilik permintaan tidak selalu terlihat.",
        "Bagaimana Skor Kesehatan dihitung?" to "Penyimpanan 35, sampah 20, RAM 15, baterai 20, pemblokir 10 poin; rumus lengkap ada di layar Skor Kesehatan. Ini indikator kasar.",
        "Brankas lupa/uninstall?" to "Isi brankas ikut terhapus saat aplikasi di-uninstall atau datanya dihapus, dan tidak ada pemulihan. Ekspor file penting ke tempat lain.",
        "Layar 120 Hz?" to "Aplikasi meminta mode layar dengan refresh rate tertinggi pada resolusi yang sama. Cek di Info Perangkat > Tes Hz. Layar adaptif bisa menurunkan Hz saat tampilan diam.",
    ),
)
