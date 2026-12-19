package com.cleanguard.app.ui.screens.adblock

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import kotlinx.coroutines.delay

@Composable
fun AppFilterScreen(onBack: () -> Unit, vm: AdBlockViewModel = hiltViewModel()) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    var search by remember { mutableStateOf("") }
    val c = LocalNeoColors.current
    LaunchedEffect(Unit) { vm.loadApps() }
    val shown = remember(apps, search) {
        apps.orEmpty().filter { it.label.contains(search, true) || it.pkg.contains(search, true) }
    }
    SubScreen("Filter per Aplikasi", "${cfg.apps.size} DIPILIH", onBack) {
        item(key = "mode") {
            NeoCard(Modifier.fillMaxWidth(), color = c.sky) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (cfg.onlySelected) "FILTER HANYA YANG DIPILIH" else "FILTER SEMUA KECUALI YANG DIPILIH", style = MaterialTheme.typography.titleSmall)
                        Text("Perubahan langsung diterapkan. Mode \"hanya\" butuh minimal satu aplikasi.", style = MaterialTheme.typography.bodySmall)
                    }
                    NeoToggle(cfg.onlySelected, { on -> vm.change { it.copy(onlySelected = on) } }, contentDescription = "Filter hanya aplikasi terpilih")
                }
            }
        }
        item(key = "search") { NeoTextField(search, { search = it }, placeholder = "Cari aplikasi", capitalization = KeyboardCapitalization.None) }
        if (apps == null) item(key = "busy") { BusyCard("Memuat aplikasi") }
        items(shown, key = { it.pkg }) { app ->
            NeoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.titleSmall)
                        Text(app.pkg, style = MaterialTheme.typography.labelSmall)
                    }
                    NeoCheckbox(app.pkg in cfg.apps, { vm.toggleApp(app.pkg) }, contentDescription = "Pilih ${app.label}")
                }
            }
        }
    }
}

@Composable
fun DnsLogScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: AdBlockViewModel = hiltViewModel()) {
    val c = LocalNeoColors.current
    var version by remember { mutableLongStateOf(vm.log.version) }
    LaunchedEffect(Unit) { while (true) { delay(250); version = vm.log.version } }
    val entries = remember(version) { vm.log.snapshot() }
    SubScreen("Log DNS Langsung", "DI MEMORI SAJA · MAKS 500", onBack) {
        item(key = "clear") {
            Text("Ketuk baris: yang diblokir di-whitelist, yang diizinkan diblokir.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            NeoButton("Hapus log & statistik", { vm.clearData(); onMessage("Log dan statistik dihapus.") }, Modifier.fillMaxWidth(), color = c.surface)
        }
        items(entries, key = { it.id }) { e ->
            NeoCard(
                Modifier.fillMaxWidth(),
                color = if (e.blocked) c.red else c.surface,
                onClick = {
                    if (e.blocked) { vm.allow(e.domain); onMessage("${e.domain} di-whitelist.") }
                    else { vm.block(e.domain); onMessage("${e.domain} diblokir.") }
                },
            ) {
                Text(e.domain, style = MaterialTheme.typography.titleSmall)
                Text("${if (e.blocked) "DIBLOKIR" else "DIIZINKAN"} · ${e.app}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun hhmm(m: Int) = "%02d:%02d".format(m / 60, m % 60)

@Composable
private fun TimeStepper(label: String, minute: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("$label ${hhmm(minute)}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        NeoButton("-30", { onChange((minute + 1410) % 1440) }, color = LocalNeoColors.current.surface)
        NeoButton("+30", { onChange((minute + 30) % 1440) }, color = LocalNeoColors.current.surface)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BootScheduleScreen(onBack: () -> Unit, vm: AdBlockViewModel = hiltViewModel()) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    val w = cfg.window
    val c = LocalNeoColors.current
    SubScreen("Boot & Jadwal Aktif", "PENGATURAN PEMBLOKIR", onBack) {
        item(key = "boot") {
            NeoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MULAI SAAT BOOT", style = MaterialTheme.typography.titleMedium)
                        Text("Memakai izin RECEIVE_BOOT_COMPLETED. Menyala lagi hanya bila terakhir kali aktif. Sebagian merek membatasi autostart.", style = MaterialTheme.typography.bodySmall)
                    }
                    NeoToggle(cfg.startOnBoot, { on -> vm.change { it.copy(startOnBoot = on) } }, contentDescription = "Mulai saat boot")
                }
            }
        }
        item(key = "window") {
            NeoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("JADWAL AKTIF", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    NeoToggle(w.enabled, { on -> vm.change { it.copy(window = w.copy(enabled = on)) } }, contentDescription = "Jadwal aktif")
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEachIndexed { i, name ->
                        val day = i + 1
                        NeoChip(name, if (day in w.days) c.mint else c.surface, Modifier.heightIn(min = 48.dp), onClick = {
                            vm.change { it.copy(window = w.copy(days = if (day in w.days) w.days - day else w.days + day)) }
                        })
                    }
                }
                Spacer(Modifier.height(12.dp))
                TimeStepper("Mulai", w.startMinute) { m -> vm.change { it.copy(window = w.copy(startMinute = m)) } }
                Spacer(Modifier.height(10.dp))
                TimeStepper("Selesai", w.endMinute) { m -> vm.change { it.copy(window = w.copy(endMinute = m)) } }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Selesai lebih kecil dari mulai = melewati tengah malam. Di luar jadwal VPN tetap menyala " +
                        "tetapi semua domain diteruskan. Jam dicek pada tiap permintaan, jadi tidak butuh alarm presisi dan tidak terpengaruh Doze.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
fun AboutBlockerScreen(onBack: () -> Unit) {
    SubScreen("Tentang Pemblokir", "CARA KERJA & BATASAN", onBack) {
        item(key = "limits") { LimitsCard() }
        item(key = "how") {
            NeoCard(Modifier.fillMaxWidth()) {
                Text("CARA KERJA", style = MaterialTheme.typography.titleMedium)
                Text(
                    "VPN lokal hanya menerima lalu lintas DNS. Domain di daftar blokir dijawab kosong; sisanya diteruskan " +
                        "ke DNS jaringanmu (cadangan 9.9.9.9 bila tidak ada). Lalu lintas lain tidak lewat CleanGuard.\n\n" +
                        "Selain itu, satu-satunya lalu lintas keluar adalah unduhan daftar atas aksi atau jadwalmu. " +
                        "Log dan statistik tidak pernah dikirim.\n\nHanya satu VPN yang bisa aktif, jadi VPN lain akan " +
                        "mematikan pemblokir. Aturan daftar juga berlaku untuk subdomain; bila sebuah situs rusak, whitelist domainnya.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
