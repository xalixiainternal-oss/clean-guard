package com.cleanguard.app.ui.screens.tools

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.view.Display
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.db.BatteryDao
import com.cleanguard.app.data.db.CleanLogDao
import com.cleanguard.app.data.db.DnsStatDao
import com.cleanguard.app.tools.*
import com.cleanguard.app.tools.core.*
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.formatBytes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class BatteryViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    dao: BatteryDao,
    private val prefs: ToolPrefs,
) : ToolViewModel() {
    val samples = flow { emit(System.currentTimeMillis() - 3 * 86_400_000L) }.flatMapLatest { dao.observeSince(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var recording by mutableStateOf(prefs.batteryRecording)
        private set
    val now = readBattery(ctx)

    fun record(on: Boolean) {
        prefs.batteryRecording = on
        recording = on
        ToolWork.battery(ctx, on)
    }
}

@Composable
fun BatteryScreen(onBack: () -> Unit, vm: BatteryViewModel = hiltViewModel()) {
    val c = LocalNeoColors.current
    val samples by vm.samples.collectAsStateWithLifecycle()
    val now = vm.now
    val points = remember(samples) { samples.map { BatteryPoint(it.level, it.tempC, it.charging) } }
    SubScreen("Kesehatan & Riwayat Baterai", "3 HARI TERAKHIR", onBack) {
        item(key = "now") {
            NeoCard(Modifier.fillMaxWidth(), color = c.lime) {
                Text("${now?.sample?.level ?: "?"}% · ${now?.sample?.tempC ?: "?"}°C", style = MaterialTheme.typography.headlineMedium)
                Text(if (now?.sample?.charging == true) "Sedang mengisi" else "Tidak mengisi", style = MaterialTheme.typography.bodyMedium)
                Text(
                    now?.cycles?.let { "Siklus pengisian: $it" } ?: "Jumlah siklus hanya tersedia di Android 14+ dan bila pabrikan menyediakannya.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        item(key = "rec") {
            NeoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("REKAM RIWAYAT", style = MaterialTheme.typography.titleSmall)
                        Text("Sampel tiap sekitar 15 menit, disimpan 14 hari di HP. Android bisa menunda saat hemat daya.", style = MaterialTheme.typography.bodySmall)
                    }
                    NeoToggle(vm.recording, vm::record, contentDescription = "Rekam riwayat baterai")
                }
            }
        }
        if (samples.size >= 2) {
            item(key = "level") {
                NeoCard(Modifier.fillMaxWidth()) {
                    Text("LEVEL (%)", style = MaterialTheme.typography.titleSmall)
                    NeoBarChart(downsample(samples.map { it.level.toFloat() }), Modifier.fillMaxWidth().height(80.dp), color = c.green)
                }
            }
            item(key = "temp") {
                NeoCard(Modifier.fillMaxWidth()) {
                    Text("SUHU (°C)", style = MaterialTheme.typography.titleSmall)
                    NeoBarChart(downsample(samples.map { it.tempC }), Modifier.fillMaxWidth().height(80.dp), color = c.orange)
                    Text("Sampel mengisi: ${samples.count { it.charging }} dari ${samples.size}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item(key = "tips") {
            NeoCard(Modifier.fillMaxWidth(), color = c.sky) {
                Text("TIPS DARI DATAMU", style = MaterialTheme.typography.titleSmall)
                batteryTips(points).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

private fun downsample(v: List<Float>, buckets: Int = 24): List<Float> {
    if (v.size <= buckets) return v
    val size = v.size.toFloat() / buckets
    return List(buckets) { i -> v.subList((i * size).toInt(), ((i + 1) * size).toInt().coerceAtLeast((i * size).toInt() + 1)).average().toFloat() }
}

@Suppress("DEPRECATION")
private fun displayOf(ctx: Context): Display? =
    if (Build.VERSION.SDK_INT >= 30) ctx.display else (ctx.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay

@Composable
fun DeviceScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val c = LocalNeoColors.current
    val display = remember { displayOf(ctx) }
    val modes = remember { display?.supportedModes?.map { "${it.physicalWidth}x${it.physicalHeight} @ ${"%.0f".format(it.refreshRate)} Hz" }.orEmpty().distinct() }
    val sensors = remember { ctx.getSystemService(SensorManager::class.java).getSensorList(Sensor.TYPE_ALL).map { it.name }.distinct().sorted() }
    val mem = remember { ActivityManager.MemoryInfo().also { ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(it) } }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<FrameStats?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(testing) {
        if (!testing) return@LaunchedEffect
        val deltas = ArrayList<Long>()
        var last = 0L
        val end = System.nanoTime() + 5_000_000_000L
        while (isActive && System.nanoTime() < end) {
            withFrameNanos { t ->
                if (last != 0L) deltas += t - last
                last = t
                tick++ // memaksa frame baru tiap vsync
            }
        }
        // Frame pertama sering lebih lambat karena warm-up.
        result = frameStats(deltas.drop(5), display?.refreshRate ?: 60f)
        testing = false
    }

    SubScreen("Info Perangkat & Tes Hz", "DATA DARI SISTEM ANDROID", onBack) {
        item(key = "info") {
            NeoCard(Modifier.fillMaxWidth(), color = c.sky) {
                listOf(
                    "Perangkat" to "${Build.MANUFACTURER} ${Build.MODEL}",
                    "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    "Prosesor" to "${Runtime.getRuntime().availableProcessors()} inti · ${Build.SUPPORTED_ABIS.firstOrNull()}",
                    "Memori" to "${formatBytes(mem.totalMem)} (bebas ${formatBytes(mem.availMem)})",
                ).forEach { (k, v) -> Text("$k: $v", style = MaterialTheme.typography.bodyMedium) }
                Spacer(Modifier.height(8.dp))
                NeoBadge("LAYAR AKTIF ${"%.0f".format(display?.refreshRate ?: 0f)} Hz", c.surface)
            }
        }
        item(key = "hz") {
            NeoCard(Modifier.fillMaxWidth(), color = c.lavender) {
                Text("TES REFRESH RATE (5 DETIK)", style = MaterialTheme.typography.titleSmall)
                Text("Layar dipaksa menggambar tiap frame. Layar adaptif bisa menurunkan Hz saat tampilan diam, jadi biarkan tes berjalan.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                NeoButton(if (testing) "Menguji… ($tick)" else "Mulai tes", { result = null; testing = true }, Modifier.fillMaxWidth(), color = c.surface, enabled = !testing)
                result?.let { r ->
                    Spacer(Modifier.height(8.dp))
                    Text("Hz aktual: ${"%.1f".format(r.averageHz)}", style = MaterialTheme.typography.headlineMedium)
                    Text("Jitter: ${"%.2f".format(r.jitterMs)} ms · Frame terlewat: ${r.dropped} dari ${r.frames}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item(key = "modesTitle") { SectionTitle("Mode layar", subtitle = "${modes.size} mode") }
        items(modes, key = { it }) { Text(it, style = MaterialTheme.typography.bodyMedium) }
        item(key = "sensorsTitle") { SectionTitle("Sensor", subtitle = "${sensors.size} sensor") }
        items(sensors, key = { "s:$it" }) { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

@HiltViewModel
class HistoryViewModel @Inject constructor(log: CleanLogDao, stats: DnsStatDao) : ToolViewModel() {
    data class State(val bytes: Long = 0, val items: Int = 0, val blocked: Int = 0, val streak: Int = 0, val days: Int = 0)

    val state = combine(log.observeTotalBytes(), log.observeTotalItems(), stats.observeTotal(), log.observeTimestamps()) { b, n, blocked, ts ->
        val zone = java.time.ZoneId.systemDefault()
        val days = ts.map { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() }.toSet()
        State(b, n, blocked, streak(days, LocalDate.now().toEpochDay()), days.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), State())
}

@Composable
fun HistoryScreen(onBack: () -> Unit, vm: HistoryViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    SubScreen("Riwayat & Pencapaian", "ANGKA APA ADANYA, TANPA HADIAH", onBack) {
        val cards = listOf(
            Triple("DIBERSIHKAN", formatBytes(s.bytes), c.mint),
            Triple("ITEM DIPINDAH", "${s.items}", c.sky),
            Triple("IKLAN/PELACAK DIBLOKIR", "${s.blocked}", c.lavender),
            Triple("RUNTUN HARI", "${s.streak}", c.yellow),
            Triple("HARI PERNAH MEMBERSIHKAN", "${s.days}", c.lime),
        )
        items(cards, key = { it.first }) { (label, value, color) ->
            NeoCard(Modifier.fillMaxWidth(), color = color) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(value, style = MaterialTheme.typography.displaySmall)
            }
        }
        item(key = "note") {
            Text(
                "Runtun = hari berurutan yang ada pembersihan, berakhir hari ini atau kemarin; tidak ada notifikasi atau hukuman bila putus. " +
                    "Angka blokir dari statistik pemblokir iklan dan ikut hilang bila statistik dihapus.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val repo: BackupRepository,
    private val prefs: ToolPrefs,
) : ToolViewModel() {
    var pending by mutableStateOf<Backup?>(null)
    var reminder by mutableIntStateOf(prefs.reminderDays)
        private set

    fun export(uri: Uri) = work("Mengekspor") { repo.export(uri); "Cadangan disimpan." }
    fun read(uri: Uri) = work("Membaca cadangan") { pending = repo.read(uri); null }
    fun applyPending() { val b = pending ?: return; pending = null; work("Menerapkan") { repo.apply(b); reminder = b.reminderDays; "Cadangan diterapkan." } }
    fun updateReminder(days: Int) { prefs.reminderDays = days; reminder = days; ToolWork.reminder(ctx, days) }
}

@Composable
fun BackupScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: BackupViewModel = hiltViewModel()) {
    val c = LocalNeoColors.current
    val ctx = LocalContext.current
    val busy by vm.busy.collectAsStateWithLifecycle()
    ForwardMessages(vm, onMessage)
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { if (it != null) vm.export(it) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) vm.read(it) }
    SubScreen("Widget, Shortcut & Backup", "EKSPOR/IMPOR JSON LEWAT SAF", onBack) {
        busy?.let { item(key = "busy") { BusyCard(it) } }
        item(key = "backup") {
            NeoCard(Modifier.fillMaxWidth(), color = c.mint) {
                Text("CADANGAN PENGATURAN", style = MaterialTheme.typography.titleMedium)
                Text("Mencakup whitelist dan aturan blokir, filter aplikasi, daftar URL, jadwal, batas data, dan aturan risiko (bila kamu mengubahnya). Tidak berisi log, statistik, karantina, atau brankas.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                NeoButton("Ekspor ke file", { export.launch("cleanguard-backup.json") }, Modifier.fillMaxWidth(), color = c.surface, enabled = busy == null)
                Spacer(Modifier.height(8.dp))
                NeoButton("Impor dari file", { import.launch(arrayOf("application/json", "text/plain", "*/*")) }, Modifier.fillMaxWidth(), color = c.surface, enabled = busy == null)
            }
        }
        item(key = "reminder") {
            NeoCard(Modifier.fillMaxWidth()) {
                Text("PENGINGAT PEMBERSIHAN", style = MaterialTheme.typography.titleSmall)
                Text("Notifikasi berkala untuk membuka CleanGuard. Tidak membersihkan apa pun sendiri.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                ChipRow(listOf(0 to "Mati", 7 to "Mingguan", 14 to "2 minggu", 30 to "Bulanan"), vm.reminder) { vm.updateReminder(it) }
            }
        }
        item(key = "widget") {
            NeoCard(Modifier.fillMaxWidth(), color = c.sky) {
                Text("WIDGET & SHORTCUT", style = MaterialTheme.typography.titleSmall)
                Text("Tahan lama layar utama, pilih Widget, lalu CleanGuard: penyimpanan bebas dan tombol Bersihkan Aman (hanya item AMAN, lewat Karantina bila diaktifkan). Tahan lama ikon aplikasi untuk shortcut Bersihkan, Blokir Iklan, Cari File.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    vm.pending?.let { b ->
        NeoDialog(
            onDismissRequest = { vm.pending = null },
            title = "Terapkan cadangan?",
            confirmText = "Terapkan",
            onConfirm = { vm.applyPending() },
        ) {
            Text(
                "Menimpa whitelist (${b.whitelist.size}), aturan blokir (${b.customBlock.size}), jadwal, dan pengaturan lain. " +
                    (if (b.riskRules != null) "Termasuk aturan risiko sendiri; aturan BERISIKO bawaan tetap berlaku. " else "") +
                    "Status nyala/mati pemblokir tidak diubah.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
