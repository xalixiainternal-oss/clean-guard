package com.cleanguard.app.ui.screens.tools

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.data.CleanExecutor
import com.cleanguard.app.data.ScanRepository
import com.cleanguard.app.data.scan.PhotoAnalyzer
import com.cleanguard.app.model.CleanItem
import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.tools.MediaQueries
import com.cleanguard.app.tools.core.PhotoKind
import com.cleanguard.app.tools.core.classifyPhoto
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.ui.theme.RiskLevel
import com.cleanguard.app.util.formatBytes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class JunkTab { SCREENSHOT, FORWARD, BLUR }

data class JunkState(val screenshots: List<FileEntry>? = null, val forwarded: List<FileEntry> = emptyList(), val blurry: List<FileEntry>? = null)

@HiltViewModel
class JunkPhotoViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val executor: CleanExecutor,
    private val scanRepo: ScanRepository,
) : ToolViewModel() {
    private val _state = MutableStateFlow(JunkState())
    val state = _state.asStateFlow()

    fun load() = work("Membaca daftar foto") {
        val photos = withContext(Dispatchers.IO) { MediaQueries.images(ctx).map { it.file } }
        val byKind = photos.groupBy { classifyPhoto(it.path) }
        _state.update { it.copy(screenshots = byKind[PhotoKind.SCREENSHOT].orEmpty(), forwarded = byKind[PhotoKind.FORWARDED].orEmpty()) }
        null
    }

    fun findBlurry() = work("Menganalisis foto buram (bisa beberapa menit)") {
        val report = PhotoAnalyzer.analyze(scanRepo.index()) { _, _ -> }
        _state.update { it.copy(blurry = report.blurry.map { b -> b.file }) }
        "${report.analyzed} foto dianalisis."
    }

    fun quarantine(files: List<FileEntry>) = work("Memindahkan ke karantina") {
        val items = files.map {
            CleanItem("photo:${it.path}", it.name, it.size, RiskLevel.HATI_HATI, "Dipilih pengguna", "Foto hilang dari galeri", target = it.path, modified = it.modified)
        }
        val out = executor.clean(items, "manual")
        val gone = items.filter { it.id in out.deletedIds }.map { it.target }.toSet()
        _state.update { s ->
            s.copy(
                screenshots = s.screenshots?.filter { it.path !in gone },
                forwarded = s.forwarded.filter { it.path !in gone },
                blurry = s.blurry?.filter { it.path !in gone },
            )
        }
        out.summary()
    }
}

@Composable
fun JunkPhotoScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: JunkPhotoViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val hasAccess = rememberHasAllFiles()
    val c = LocalNeoColors.current
    var tab by remember { mutableStateOf(JunkTab.SCREENSHOT) }
    var minAge by remember { mutableIntStateOf(30) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(false) }
    ForwardMessages(vm, onMessage)
    LaunchedEffect(hasAccess) { if (hasAccess) vm.load() }

    val list = remember(state, tab, minAge) {
        when (tab) {
            JunkTab.SCREENSHOT -> {
                val before = System.currentTimeMillis() - minAge * 86_400_000L
                state.screenshots.orEmpty().filter { it.modified <= before }
            }
            JunkTab.FORWARD -> state.forwarded
            JunkTab.BLUR -> state.blurry.orEmpty()
        }
    }
    // Hanya yang terlihat di tab ini yang bisa ikut terhapus.
    val chosen = list.filter { it.path in selected }

    SubScreen("Screenshot & Foto Sampah", "TIDAK ADA YANG DIPILIH OTOMATIS", onBack) {
        if (!hasAccess) {
            item(key = "perm") { FilesAccessCard("Untuk menemukan screenshot, foto terusan, dan foto buram.") }
            return@SubScreen
        }
        item(key = "tabs") {
            ChipRow(listOf(JunkTab.SCREENSHOT to "Screenshot", JunkTab.FORWARD to "Terusan", JunkTab.BLUR to "Buram"), tab) {
                tab = it; selected = emptySet()
            }
        }
        if (tab == JunkTab.SCREENSHOT) item(key = "age") {
            ChipRow(listOf(0 to "Semua", 30 to "> 30 hari", 90 to "> 90 hari"), minAge) { minAge = it; selected = emptySet() }
        }
        if (tab == JunkTab.FORWARD) item(key = "note") {
            Text("Ditebak dari nama/folder WhatsApp dan Telegram; bisa keliru.", style = MaterialTheme.typography.bodySmall)
        }
        if (tab == JunkTab.BLUR && state.blurry == null) item(key = "analyze") {
            NeoButton("Cari foto buram", { vm.findBlurry() }, Modifier.fillMaxWidth(), color = c.lavender, enabled = busy == null)
        }
        busy?.let { item(key = "busy") { BusyCard(it) } }
        item(key = "actions") { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NeoButton("Pilih semua (${list.size})", { selected = list.map { it.path }.toSet() }, Modifier.fillMaxWidth(), color = c.surface, enabled = list.isNotEmpty())
            QuarantineActionCard(chosen.size, chosen.sumOf { it.size }, { confirm = true })
        } }
        items(list, key = { it.path }) { f ->
            val toggle = { selected = if (f.path in selected) selected - f.path else selected + f.path }
            PhotoRow(f, toggle) { NeoCheckbox(f.path in selected, { toggle() }, contentDescription = "Pilih ${f.name}") }
        }
    }
    if (confirm) {
        NeoDialog(
            onDismissRequest = { confirm = false },
            title = "Pindah ke karantina?",
            confirmText = "Pindahkan",
            onConfirm = { confirm = false; vm.quarantine(chosen); selected = emptySet() },
        ) {
            Text("${chosen.size} foto (${formatBytes(chosen.sumOf { it.size })}) bisa dipulihkan selama 7 hari.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
