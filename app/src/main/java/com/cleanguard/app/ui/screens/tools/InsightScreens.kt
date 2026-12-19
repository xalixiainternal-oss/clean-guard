package com.cleanguard.app.ui.screens.tools

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.db.NotifDao
import com.cleanguard.app.tools.*
import com.cleanguard.app.tools.core.AppTraits
import com.cleanguard.app.tools.core.Suspicion
import com.cleanguard.app.tools.core.SuspicionRules
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.Access
import com.cleanguard.app.util.formatBytes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

private fun Context.labelOf(pkg: String) = runCatching { packageManager.getApplicationInfo(pkg, 0).loadLabel(packageManager).toString() }.getOrDefault(pkg)

private fun Context.openSettings(intent: Intent) { runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

private fun Context.openNotifListenerSettings() = openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

@HiltViewModel
class DataUsageViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val prefs: ToolPrefs,
) : ToolViewModel() {
    data class Row(val label: String, val wifi: Long, val mobile: Long)
    data class State(val rows: List<Row> = emptyList(), val week: List<Long> = emptyList(), val today: Long = 0, val limitMb: Int = 0)

    private val _state = MutableStateFlow(State(limitMb = prefs.dataLimitMb))
    val state = _state.asStateFlow()

    fun load() = work("Membaca statistik jaringan") {
        val s = withContext(Dispatchers.IO) {
            val today = LocalDate.now()
            val rows = DataUsage.perUid(ctx, today).take(30).map { u ->
                val names = ctx.packageManager.getPackagesForUid(u.uid)
                val label = when {
                    u.uid == -4 -> "Aplikasi terhapus"
                    u.uid == -5 -> "Tethering / hotspot"
                    u.uid == 1000 -> "Sistem Android"
                    names.isNullOrEmpty() -> "UID ${u.uid}"
                    else -> ctx.labelOf(names[0])
                }
                Row(label, u.wifi, u.mobile)
            }
            val week = (6 downTo 0L).map { DataUsage.deviceTotal(ctx, today.minusDays(it)) }
            State(rows, week, week.last(), prefs.dataLimitMb)
        }
        _state.value = s
        null
    }

    fun setLimit(mb: Int) {
        prefs.dataLimitMb = mb
        prefs.lastLimitDay = -1
        ToolWork.dataLimit(ctx, mb > 0)
        _state.update { it.copy(limitMb = mb) }
    }
}

@Composable
fun DataUsageScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: DataUsageViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val c = LocalNeoColors.current
    val s by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val granted = rememberHasUsageAccess { usageGranted(it) }
    var limit by remember(s.limitMb) { mutableStateOf(if (s.limitMb > 0) s.limitMb.toString() else "") }
    ForwardMessages(vm, onMessage)
    LaunchedEffect(granted) { if (granted) vm.load() }

    SubScreen("Data Internet per Aplikasi", "HARI INI · WI-FI VS SELULER", onBack) {
        if (!granted) {
            item(key = "perm") { UsageAccessCard { ctx.openSettings(Access.usageIntent(ctx)) } }
            return@SubScreen
        }
        busy?.let { item(key = "busy") { BusyCard(it) } }
        item(key = "week") {
            NeoCard(Modifier.fillMaxWidth(), color = c.sky) {
                Text("HARI INI: ${formatBytes(s.today)}", style = MaterialTheme.typography.titleLarge)
                Text("7 hari terakhir (total Wi-Fi + seluler)", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                NeoBarChart(s.week.map { it.toFloat() }, Modifier.fillMaxWidth().height(80.dp), color = c.surface)
            }
        }
        item(key = "limit") {
            NeoCard(Modifier.fillMaxWidth()) {
                Text("BATAS HARIAN (MB)", style = MaterialTheme.typography.titleSmall)
                Text("Notifikasi sekali sehari bila terlampaui; dicek tiap jam, jadi bisa terlambat. Kosong = mati.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                NeoTextField(limit, { limit = it.filter(Char::isDigit).take(6) }, placeholder = "contoh 500", keyboardType = KeyboardType.Number)
                Spacer(Modifier.height(8.dp))
                NeoButton("Simpan batas", { vm.setLimit(limit.toIntOrNull() ?: 0); onMessage("Batas disimpan.") }, Modifier.fillMaxWidth(), color = c.mint)
            }
        }
        items(s.rows, key = { it.label }) { r ->
            NeoCard(Modifier.fillMaxWidth()) {
                Text(r.label, style = MaterialTheme.typography.titleSmall)
                Text("Wi-Fi ${formatBytes(r.wifi)} · Seluler ${formatBytes(r.mobile)}", style = MaterialTheme.typography.bodySmall)
            }
        }
        item(key = "note") {
            Text("Android 9 ke bawah tidak memberi data seluler per aplikasi tanpa izin telepon, jadi bisa tampak nol.", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@HiltViewModel
class AppAuditViewModel @Inject constructor(@ApplicationContext private val ctx: Context) : ToolViewModel() {
    private val _apps = MutableStateFlow<List<AppProfile>?>(null)
    val apps = _apps.asStateFlow()

    fun load(usage: Boolean) = work("Membaca aplikasi") {
        _apps.value = withContext(Dispatchers.IO) { AppProfiles.load(ctx, usage) }
        null
    }
}

@Composable
fun AuditScreen(onBack: () -> Unit, vm: AppAuditViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val c = LocalNeoColors.current
    val apps by vm.apps.collectAsStateWithLifecycle()
    val usage = rememberHasUsageAccess { usageGranted(it) }
    var onlyRare by remember { mutableStateOf(false) }
    LaunchedEffect(usage) { vm.load(usage) }
    val shown = remember(apps, onlyRare) {
        apps.orEmpty().filter { it.sensitive.isNotEmpty() }
            .filter { !onlyRare || (it.daysSinceUsed ?: 0) >= 30 }
            .sortedByDescending { it.sensitive.size }
    }
    SubScreen("Audit Izin & Privasi", "IZIN SENSITIF YANG SUDAH DIBERIKAN", onBack) {
        if (!usage) item(key = "perm") { UsageAccessCard { ctx.openSettings(Access.usageIntent(ctx)) } }
        else item(key = "filter") { ChipRow(listOf(false to "Semua", true to "Jarang dipakai (30+ hari)"), onlyRare) { onlyRare = it } }
        if (apps == null) item(key = "busy") { BusyCard("Membaca aplikasi") }
        items(shown, key = { it.pkg }) { a ->
            val rare = (a.daysSinceUsed ?: 0) >= 30
            NeoCard(Modifier.fillMaxWidth(), color = if (rare) c.orange else c.surface) {
                Text(a.label, style = MaterialTheme.typography.titleSmall)
                Text(a.sensitive.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                Text(
                    a.daysSinceUsed?.let { if (rare) "Terakhir dipakai $it hari lalu: pertimbangkan mencabut izin" else "Dipakai $it hari lalu" } ?: "Terakhir dipakai tidak diketahui",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                NeoButton("Buka pengaturan aplikasi", { ctx.openSettings(Access.appSettingsIntent(a.pkg)) }, Modifier.fillMaxWidth(), color = c.surface)
            }
        }
    }
}

@Composable
fun SuspiciousScreen(onBack: () -> Unit, vm: AppAuditViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val c = LocalNeoColors.current
    val apps by vm.apps.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.load(false) }
    val flagged = remember(apps) {
        apps.orEmpty().map { a ->
            a to SuspicionRules.score(AppTraits(a.fromStore, a.sensitive.size, a.accessibility, a.overlay, a.install, a.daysSinceUpdate))
        }.filter { it.second.score >= SuspicionRules.THRESHOLD }.sortedByDescending { it.second.score }
    }
    SubScreen("Aplikasi Mencurigakan", "HEURISTIK, BUKAN ANTIVIRUS", onBack) {
        item(key = "note") {
            NeoCard(Modifier.fillMaxWidth(), color = c.yellow) {
                Text(
                    "Ini hanya tanda untuk dicek manual (sumber pemasangan, izin tidak lazim, lama tidak diperbarui). Tidak memindai malware, " +
                        "dan aplikasi tertandai belum tentu berbahaya. Banyak aplikasi sah dipasang dari luar toko atau memakai aksesibilitas.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (apps == null) item(key = "busy") { BusyCard("Memeriksa aplikasi") }
        else if (flagged.isEmpty()) item(key = "none") { Text("Tidak ada aplikasi yang melewati ambang heuristik.", style = MaterialTheme.typography.titleMedium) }
        items(flagged, key = { it.first.pkg }) { (a, s: Suspicion) ->
            NeoCard(Modifier.fillMaxWidth(), color = c.orange) {
                Text("${a.label} · skor ${s.score}", style = MaterialTheme.typography.titleSmall)
                s.reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(8.dp))
                NeoButton("Buka pengaturan aplikasi", { ctx.openSettings(Access.appSettingsIntent(a.pkg)) }, Modifier.fillMaxWidth(), color = c.surface)
            }
        }
    }
}

@HiltViewModel
class NoisyViewModel @Inject constructor(@ApplicationContext private val ctx: Context, private val dao: NotifDao) : ToolViewModel() {
    val rows = flow { emit(LocalDate.now().toEpochDay() - 6) }.flatMapLatest { dao.observeSince(it) }
        .map { list -> list.groupBy { it.pkg }.map { (pkg, v) -> Triple(pkg, ctx.labelOf(pkg), v.sumOf { it.count }) }.sortedByDescending { it.third } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun clear() = work("Menghapus") { dao.clear(); "Hitungan dihapus." }
}

@Composable
fun NoisyScreen(onBack: () -> Unit, vm: NoisyViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val c = LocalNeoColors.current
    val rows by vm.rows.collectAsStateWithLifecycle()
    var enabled by remember { mutableStateOf(false) }
    // Dicek ulang tiap kali layar dibuka kembali dari pengaturan.
    LifecycleResumeEffect(Unit) {
        enabled = androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        onPauseOrDispose { }
    }
    SubScreen("Notifikasi Berisik", "7 HARI TERAKHIR · HANYA JUMLAH", onBack) {
        if (!enabled) item(key = "perm") {
            PermissionCard(
                title = "Butuh akses notifikasi",
                body = "Android menamai ini \"Akses notifikasi\". CleanGuard hanya menghitung jumlah notifikasi per aplikasi. " +
                    "Judul dan isi pesan tidak dibaca atau disimpan, dan tidak ada yang dikirim keluar HP.",
                buttonLabel = "Buka pengaturan",
                onGrant = { ctx.openNotifListenerSettings() },
            )
        }
        if (enabled && rows.isEmpty()) item(key = "empty") { Text("Belum ada hitungan. Notifikasi yang masuk mulai sekarang akan dicatat.", style = MaterialTheme.typography.bodyMedium) }
        items(rows, key = { it.first }) { (pkg, label, n) ->
            NeoCard(Modifier.fillMaxWidth(), color = if (n >= 100) c.orange else c.surface) {
                Text("$label · $n notifikasi", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                NeoButton("Atur channel notifikasi", {
                    ctx.openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg))
                }, Modifier.fillMaxWidth(), color = c.surface)
            }
        }
        if (rows.isNotEmpty()) item(key = "clear") { NeoButton("Hapus hitungan", { vm.clear() }, Modifier.fillMaxWidth(), color = c.surface) }
    }
}
