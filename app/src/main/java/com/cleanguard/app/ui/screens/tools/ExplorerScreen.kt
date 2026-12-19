package com.cleanguard.app.ui.screens.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.data.CleanExecutor
import com.cleanguard.app.model.CleanItem
import com.cleanguard.app.model.ItemAction
import com.cleanguard.app.tools.SafEntry
import com.cleanguard.app.tools.SafFiles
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

data class Folder(val tree: Uri, val docId: String, val name: String)
data class ExplorerState(
    val roots: List<Folder> = emptyList(),
    val path: List<Folder> = emptyList(),
    val entries: List<SafEntry> = emptyList(),
    val selected: Set<String> = emptySet(),
    val clipboard: List<SafEntry> = emptyList(),
    val move: Boolean = false,
)

@HiltViewModel
class ExplorerViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val executor: CleanExecutor,
) : ToolViewModel() {
    private val saf = SafFiles(ctx)
    private val _state = MutableStateFlow(ExplorerState())
    val state = _state.asStateFlow()

    init { loadRoots() }

    private fun loadRoots() {
        val roots = ctx.contentResolver.persistedUriPermissions.filter { it.isWritePermission && DocumentsContract.isTreeUri(it.uri) }
            .map {
                val id = DocumentsContract.getTreeDocumentId(it.uri)
                Folder(it.uri, id, id.replace("primary:", "Internal/").trimEnd('/'))
            }
        _state.update { it.copy(roots = roots) }
    }

    fun addRoot(uri: Uri) {
        ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        loadRoots()
    }

    private suspend fun refresh() {
        val folder = _state.value.path.lastOrNull()
        val list = if (folder == null) emptyList() else withContext(Dispatchers.IO) { saf.list(folder.tree, folder.docId) }
        _state.update { it.copy(entries = list, selected = emptySet()) }
    }

    private fun navigate(path: List<Folder>) = work("Membuka folder") {
        _state.update { it.copy(path = path, entries = emptyList()) }
        refresh()
        null
    }

    fun open(f: Folder) = navigate(_state.value.path + f)
    fun up() = navigate(_state.value.path.dropLast(1))
    fun toggle(e: SafEntry) = _state.update { it.copy(selected = if (e.docId in it.selected) it.selected - e.docId else it.selected + e.docId) }
    private fun chosen() = _state.value.run { entries.filter { it.docId in selected } }

    fun toClipboard(move: Boolean) = _state.update { s -> s.copy(clipboard = chosen(), move = move, selected = emptySet()) }

    private fun change(label: String, block: suspend (Folder) -> String?) = work(label) {
        val folder = _state.value.path.lastOrNull() ?: return@work null
        try { block(folder) } finally { refresh() }
    }

    fun paste() = change("Menempel") { folder ->
        val s = _state.value
        withContext(Dispatchers.IO) {
            s.clipboard.forEach { if (s.move) saf.move(it, folder.tree, folder.docId) else saf.copy(it, folder.tree, folder.docId) }
        }
        _state.update { it.copy(clipboard = emptyList()) }
        "Selesai."
    }

    fun rename(name: String) = change("Mengganti nama") {
        val target = chosen().single()
        withContext(Dispatchers.IO) { saf.rename(target, name) }
        null
    }

    fun delete() = change("Menghapus") { folder ->
        val (dirs, files) = chosen().partition { it.isDir }
        val items = files.map {
            CleanItem(
                "saf:${it.uri}", it.name, it.size, RiskLevel.HATI_HATI, "Dipilih pengguna", "File dipindah ke karantina",
                action = ItemAction.DELETE_DOCUMENT, target = it.uri.toString(), meta = "${folder.tree}|${folder.docId}|${it.mime}",
            )
        }
        val message = if (items.isNotEmpty()) executor.clean(items, "manual").summary() else ""
        withContext(Dispatchers.IO) { dirs.forEach { saf.deleteEmptyDir(it) } }
        message.ifEmpty { "Folder kosong dihapus." }
    }

    fun zip(name: String) = change("Membuat ZIP") { folder ->
        val items = chosen()
        withContext(Dispatchers.IO) { saf.zip(items, folder.tree, folder.docId, if (name.endsWith(".zip")) name else "$name.zip") }
        "ZIP dibuat."
    }

    fun unzip() = change("Mengekstrak") { folder ->
        val archive = chosen().single()
        val skipped = withContext(Dispatchers.IO) { saf.unzip(archive, folder.docId) }
        if (skipped == 0) "Diekstrak." else "Diekstrak; $skipped entri berbahaya dilewati."
    }
}

private enum class Prompt { RENAME, ZIP, DELETE }

@Composable
fun ExplorerScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: ExplorerViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val c = LocalNeoColors.current
    var prompt by remember { mutableStateOf<Prompt?>(null) }
    var input by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { if (it != null) vm.addRoot(it) }
    ForwardMessages(vm, onMessage)
    BackHandler(enabled = s.path.isNotEmpty()) { vm.up() }
    val chosen = s.entries.filter { it.docId in s.selected }
    val folder = s.path.lastOrNull()

    SubScreen("Penjelajah File", folder?.name ?: "PILIH FOLDER ATAU KARTU SD", { if (s.path.isEmpty()) onBack() else vm.up() }) {
        busy?.let { item(key = "busy") { BusyCard(it) } }
        if (folder == null) {
            item(key = "add") {
                NeoButton("Izinkan folder / kartu SD", { pick.launch(null) }, Modifier.fillMaxWidth(), color = c.mint)
                Spacer(Modifier.height(8.dp))
                Text("Kamu memilih sendiri folder yang boleh diakses lewat pemilih Android (SAF).", style = MaterialTheme.typography.bodySmall)
            }
            items(s.roots, key = { it.tree.toString() }) { r ->
                NeoCard(Modifier.fillMaxWidth(), color = c.sky, onClick = { vm.open(r) }) { Text(r.name, style = MaterialTheme.typography.titleMedium) }
            }
            return@SubScreen
        }
        if (s.clipboard.isNotEmpty()) item(key = "paste") {
            NeoButton("Tempel ${s.clipboard.size} item (${if (s.move) "pindah" else "salin"})", { vm.paste() },
                Modifier.fillMaxWidth(), color = c.mint, enabled = busy == null)
        }
        if (chosen.isNotEmpty()) item(key = "actions") {
            val buttons = buildList<Pair<String, () -> Unit>> {
                add("Salin" to { vm.toClipboard(false) })
                add("Pindah" to { vm.toClipboard(true) })
                if (chosen.size == 1) add("Ganti nama" to { input = chosen[0].name; prompt = Prompt.RENAME })
                add("Kompres ZIP" to { input = "arsip.zip"; prompt = Prompt.ZIP })
                if (chosen.size == 1 && chosen[0].name.endsWith(".zip", true)) add("Ekstrak" to { vm.unzip() })
                if (chosen.size == 1 && !chosen[0].isDir) add("Bagikan" to { ctx.shareUri(chosen[0].uri, chosen[0].mime) })
                add("Hapus" to { prompt = Prompt.DELETE })
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                buttons.forEach { (label, action) -> NeoButton(label, action, Modifier.fillMaxWidth(), color = c.surface, enabled = busy == null) }
            }
        }
        items(s.entries, key = { it.docId }) { e ->
            NeoCard(
                Modifier.fillMaxWidth(), color = if (e.isDir) c.yellow else c.surface,
                onClick = { if (e.isDir && s.selected.isEmpty()) vm.open(Folder(e.tree, e.docId, e.name)) else vm.toggle(e) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name, style = MaterialTheme.typography.titleSmall)
                        Text(if (e.isDir) "Folder" else formatBytes(e.size), style = MaterialTheme.typography.bodySmall)
                    }
                    NeoCheckbox(e.docId in s.selected, { vm.toggle(e) }, contentDescription = "Pilih ${e.name}")
                }
            }
        }
    }
    prompt?.let { p ->
        NeoDialog(
            onDismissRequest = { prompt = null },
            title = when (p) { Prompt.RENAME -> "Ganti nama"; Prompt.ZIP -> "Nama ZIP"; Prompt.DELETE -> "Hapus?" },
            confirmText = "Lanjut",
            onConfirm = {
                prompt = null
                when (p) { Prompt.RENAME -> vm.rename(input); Prompt.ZIP -> vm.zip(input); Prompt.DELETE -> vm.delete() }
            },
        ) {
            if (p == Prompt.DELETE) Text("File masuk Karantina 7 hari. Folder hanya bisa dihapus bila kosong, dan langsung permanen.", style = MaterialTheme.typography.bodyMedium)
            else NeoTextField(input, { input = it }, capitalization = KeyboardCapitalization.None)
        }
    }
}
