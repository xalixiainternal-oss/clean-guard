package com.cleanguard.app.ui.screens.tools

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.db.FileIndexDao
import com.cleanguard.app.data.db.IndexedFile
import com.cleanguard.app.data.scan.FileKind
import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.tools.MediaQueries
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.util.relPath
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class FinderQuery(val text: String = "", val kind: FileKind? = null, val minSize: Long = 0, val days: Int = 0, val version: Int = 0)

@OptIn(FlowPreview::class)
@HiltViewModel
class FinderViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val dao: FileIndexDao,
) : ToolViewModel() {
    private val _query = MutableStateFlow(FinderQuery())
    val query = _query.asStateFlow()

    val results = _query.debounce(250).map { q ->
        val escaped = q.text.replace("!", "!!").replace("%", "!%").replace("_", "!_")
        val since = if (q.days == 0) 0L else System.currentTimeMillis() - q.days * 86_400_000L
        dao.search("%$escaped%", q.kind == null, q.kind?.exts?.toList().orEmpty(), q.minSize, since)
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun set(f: (FinderQuery) -> FinderQuery) = _query.update(f)

    fun reindex() = work("Mengindeks file") {
        val count = withContext(Dispatchers.IO) {
            val files = MediaQueries.query(ctx, MediaStore.Files.getContentUri("external"))
                .map { it.file }
                .filter { File(it.path).isFile }
                .distinctBy { it.path }
                .map { IndexedFile(it.path, it.name, it.ext, it.size, it.modified) }
            dao.replaceAll(files)
            files.size
        }
        set { it.copy(version = it.version + 1) }
        "$count file terindeks."
    }

    fun open(f: IndexedFile, onFail: (String) -> Unit) {
        viewModelScope.launch {
            val uri = MediaQueries.publish(ctx, File(f.path))
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.ext) ?: "*/*"
            val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (uri == null || runCatching { ctx.startActivity(view) }.isFailure) onFail("Tidak ada aplikasi untuk membuka file ini.")
        }
    }
}

@Composable
fun FinderScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: FinderViewModel = hiltViewModel()) {
    val q by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val hasAccess = rememberHasAllFiles()
    ForwardMessages(vm, onMessage)
    LaunchedEffect(hasAccess) { if (hasAccess) vm.reindex() }

    SubScreen("Pencari File Cepat", "MAKS 200 HASIL, TERBARU DULU", onBack) {
        if (!hasAccess) {
            item(key = "perm") { FilesAccessCard("Untuk mengindeks nama, tipe, ukuran, dan tanggal file.") }
            return@SubScreen
        }
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NeoTextField(q.text, { t -> vm.set { it.copy(text = t) } }, placeholder = "Nama file", capitalization = KeyboardCapitalization.None)
                ChipRow(listOf<Pair<FileKind?, String>>(null to "Semua") + FileKind.entries.filter { it != FileKind.LAINNYA }.map { it to it.label }, q.kind) { k -> vm.set { it.copy(kind = k) } }
                ChipRow(listOf(0L to "Semua ukuran", 10_000_000L to "> 10 MB", 100_000_000L to "> 100 MB"), q.minSize) { v -> vm.set { it.copy(minSize = v) } }
                ChipRow(listOf(0 to "Kapan saja", 7 to "7 hari", 30 to "30 hari"), q.days) { v -> vm.set { it.copy(days = v) } }
            }
        }
        busy?.let { item(key = "busy") { BusyCard(it) } }
        items(results, key = { it.path }) { f ->
            PhotoRow(FileEntry(f.path, f.size, f.modified), { vm.open(f, onMessage) }, showImage = false)
            Text(relPath(f.path), style = MaterialTheme.typography.labelSmall)
        }
    }
}
