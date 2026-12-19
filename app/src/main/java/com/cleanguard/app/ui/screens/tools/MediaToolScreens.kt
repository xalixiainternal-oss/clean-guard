package com.cleanguard.app.ui.screens.tools

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.data.CleanExecutor
import com.cleanguard.app.model.CleanItem
import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.tools.MediaQueries
import com.cleanguard.app.tools.PhotoCodec
import com.cleanguard.app.tools.VideoCodec
import com.cleanguard.app.tools.core.savings
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.ui.theme.RiskLevel
import com.cleanguard.app.util.formatBytes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class CompressResult(val source: FileEntry, val outputSize: Long, val uri: Uri?, val video: Boolean)

@HiltViewModel
class CompressViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val executor: CleanExecutor,
) : ToolViewModel() {
    private val _files = MutableStateFlow<List<FileEntry>>(emptyList())
    val files = _files.asStateFlow()
    private val _result = MutableStateFlow<CompressResult?>(null)
    val result = _result.asStateFlow()
    private val _progress = MutableStateFlow(0)
    val progress = _progress.asStateFlow()

    fun load(video: Boolean) = work("Membaca daftar file") {
        _result.value = null
        _files.value = withContext(Dispatchers.IO) {
            (if (video) MediaQueries.videos(ctx, 100, true) else MediaQueries.images(ctx, 100, true)).map { it.file }
        }
        null
    }

    fun compressPhoto(f: FileEntry, quality: Int, maxSide: Int) = work("Mengompres foto") {
        val out = withContext(Dispatchers.IO) { PhotoCodec.compress(f.path, quality, maxSide) }
        _result.value = CompressResult(f, out.length(), MediaQueries.publish(ctx, out), false)
        "Tersimpan: ${out.name}"
    }

    fun compressVideo(f: FileEntry, height: Int, bitrate: Int) = work("Mengompres video (jangan tutup layar ini)") {
        _progress.value = 0
        val out = VideoCodec.compress(ctx, f.path, height, bitrate) { _progress.value = it }
        _result.value = CompressResult(f, out.length(), MediaQueries.publish(ctx, out), true)
        "Tersimpan: ${out.name}"
    }

    fun quarantineOriginal(f: FileEntry) = work("Memindahkan asli") {
        val item = CleanItem("compress:${f.path}", f.name, f.size, RiskLevel.HATI_HATI, "Sudah dikompres", "File asli dipindah", target = f.path)
        val out = executor.clean(listOf(item), "manual")
        if (item.id in out.deletedIds) { _files.value = _files.value - f; _result.value = null }
        out.summary()
    }
}

@Composable
fun CompressScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: CompressViewModel = hiltViewModel()) {
    val files by vm.files.collectAsStateWithLifecycle()
    val result by vm.result.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val hasAccess = rememberHasAllFiles()
    val ctx = LocalContext.current
    val c = LocalNeoColors.current
    var video by remember { mutableStateOf(false) }
    var quality by remember { mutableIntStateOf(75) }
    var side by remember { mutableIntStateOf(1920) }
    var height by remember { mutableIntStateOf(720) }
    var bitrate by remember { mutableIntStateOf(3_000_000) }
    ForwardMessages(vm, onMessage)
    LaunchedEffect(hasAccess, video) { if (hasAccess) vm.load(video) }

    SubScreen("Kompres Foto & Video", "HASIL DISIMPAN SEBAGAI FILE BARU", onBack) {
        if (!hasAccess) {
            item(key = "perm") { FilesAccessCard("Untuk membaca foto/video dan menyimpan hasil kompres.") }
            return@SubScreen
        }
        item(key = "settings") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ChipRow(listOf(false to "Foto", true to "Video"), video) { if (busy == null) video = it }
                if (video) {
                    ChipRow(listOf(480 to "480p", 720 to "720p", 1080 to "1080p"), height) { height = it }
                    ChipRow(listOf(1_500_000 to "1,5 Mbps", 3_000_000 to "3 Mbps", 6_000_000 to "6 Mbps"), bitrate) { bitrate = it }
                } else {
                    ChipRow(listOf(60 to "Kualitas 60", 75 to "75", 85 to "85"), quality) { quality = it }
                    ChipRow(listOf(1280 to "Maks 1280 px", 1920 to "1920", 2560 to "2560"), side) { side = it }
                }
                Text("Ketuk file untuk mengompres. 100 file terbesar ditampilkan.", style = MaterialTheme.typography.bodySmall)
            }
        }
        busy?.let { item(key = "busy") { BusyCard(it, if (video && progress > 0) "$progress%" else null) } }
        result?.let { r ->
            item(key = "result") {
                val s = savings(r.source.size, r.outputSize)
                NeoCard(Modifier.fillMaxWidth(), color = if (s.bytes > 0) c.mint else c.orange) {
                    Text("${formatBytes(r.source.size)} -> ${formatBytes(r.outputSize)}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (s.bytes > 0) "Hemat ${formatBytes(s.bytes)} (${s.percent}%)" else "Hasil tidak lebih kecil. Coba setelan lebih rendah.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    r.uri?.let { uri ->
                        Spacer(Modifier.height(10.dp))
                        NeoButton("Bagikan hasil", { ctx.shareUri(uri, if (r.video) "video/mp4" else "image/jpeg") }, Modifier.fillMaxWidth(), color = c.surface)
                    }
                    if (s.bytes > 0) {
                        Spacer(Modifier.height(10.dp))
                        NeoButton("Asli ke karantina", { vm.quarantineOriginal(r.source) }, Modifier.fillMaxWidth(), color = c.yellow)
                        Text("Cek hasilnya dulu. Metadata (tanggal/lokasi) tidak ikut ke hasil foto.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        items(files, key = { it.path }) { f ->
            PhotoRow(f, {
                if (busy == null) {
                    if (video) vm.compressVideo(f, height, bitrate) else vm.compressPhoto(f, quality, side)
                }
            }, showImage = !video)
        }
    }
}

private val META_TAGS = listOf(
    "Waktu foto" to ExifInterface.TAG_DATETIME_ORIGINAL,
    "Merek" to ExifInterface.TAG_MAKE,
    "Model" to ExifInterface.TAG_MODEL,
    "Perangkat lunak" to ExifInterface.TAG_SOFTWARE,
    "Pembuat" to ExifInterface.TAG_ARTIST,
)

data class PhotoMeta(val file: FileEntry, val lines: List<String>, val hasLocation: Boolean)

@HiltViewModel
class MetadataViewModel @Inject constructor(@ApplicationContext private val ctx: Context) : ToolViewModel() {
    private val _files = MutableStateFlow<List<FileEntry>>(emptyList())
    val files = _files.asStateFlow()
    private val _meta = MutableStateFlow<PhotoMeta?>(null)
    val meta = _meta.asStateFlow()
    private val _clean = MutableStateFlow<Uri?>(null)
    val clean = _clean.asStateFlow()

    fun load() = work("Membaca daftar foto") {
        _files.value = withContext(Dispatchers.IO) { MediaQueries.images(ctx, 200).map { it.file } }
        null
    }

    fun inspect(f: FileEntry) = work("Membaca metadata") {
        _clean.value = null
        _meta.value = withContext(Dispatchers.IO) {
            val exif = ExifInterface(f.path)
            val location = exif.latLong
            val lines = META_TAGS.mapNotNull { (label, tag) -> exif.getAttribute(tag)?.let { "$label: $it" } }.toMutableList()
            location?.let { lines.add(0, "LOKASI GPS: ${it[0]}, ${it[1]}") }
            PhotoMeta(f, lines, location != null)
        }
        null
    }

    fun strip(f: FileEntry) = work("Membuat salinan bersih") {
        val out = withContext(Dispatchers.IO) {
            val name = File(f.path).nameWithoutExtension + "_tanpa_metadata.jpg"
            val target = MediaQueries.outputFile(android.os.Environment.DIRECTORY_PICTURES, name)
            val bmp = PhotoCodec.load(f.path, 4096)
            try { PhotoCodec.saveJpeg(bmp, target, 95) } finally { bmp.recycle() }
            target
        }
        _clean.value = MediaQueries.publish(ctx, out)
        "Tersimpan: ${out.name}"
    }
}

@Composable
fun MetadataScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: MetadataViewModel = hiltViewModel()) {
    val files by vm.files.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val clean by vm.clean.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val hasAccess = rememberHasAllFiles()
    val ctx = LocalContext.current
    val c = LocalNeoColors.current
    ForwardMessages(vm, onMessage)
    LaunchedEffect(hasAccess) { if (hasAccess) vm.load() }

    SubScreen("Hapus Metadata Foto", "LIHAT LALU BUAT SALINAN BERSIH", onBack) {
        if (!hasAccess) {
            item(key = "perm") { FilesAccessCard("Untuk membaca EXIF/lokasi foto dan menyimpan salinan.") }
            return@SubScreen
        }
        busy?.let { item(key = "busy") { BusyCard(it) } }
        meta?.let { m ->
            item(key = "meta") {
                NeoCard(Modifier.fillMaxWidth(), color = if (m.hasLocation) c.orange else c.sky) {
                    Text(m.file.name, style = MaterialTheme.typography.titleMedium)
                    if (m.lines.isEmpty()) Text("Tidak ada metadata umum yang terbaca.", style = MaterialTheme.typography.bodySmall)
                    m.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.height(10.dp))
                    NeoButton("Simpan salinan bersih", { vm.strip(m.file) }, Modifier.fillMaxWidth(), color = c.surface, enabled = busy == null)
                    clean?.let { uri ->
                        Spacer(Modifier.height(10.dp))
                        NeoButton("Bagikan salinan", { ctx.shareUri(uri, "image/jpeg") }, Modifier.fillMaxWidth(), color = c.mint)
                    }
                    Text("Salinan di-encode ulang (JPEG 95, sisi maks 4096 px) sehingga semua metadata hilang. Asli tidak diubah.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        items(files, key = { it.path }) { f -> PhotoRow(f, { vm.inspect(f) }) }
    }
}
