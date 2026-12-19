package com.cleanguard.app.ui.screens.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.formatBytes
import com.cleanguard.app.util.formatDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.File

/** Satu pekerjaan sekaligus, dengan status sibuk dan pesan hasil. */
abstract class ToolViewModel : ViewModel() {
    private val _busy = MutableStateFlow<String?>(null)
    val busy = _busy.asStateFlow()
    private val channel = Channel<String>(Channel.BUFFERED)
    val messages = channel.receiveAsFlow()

    protected fun work(label: String, block: suspend () -> String?) {
        if (_busy.value != null) return
        _busy.value = label
        viewModelScope.launch {
            try {
                block()?.let { channel.send(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                channel.send("Gagal: ${e.message ?: e.javaClass.simpleName}")
            } catch (_: OutOfMemoryError) {
                channel.send("Gagal: file terlalu besar untuk memori perangkat.")
            } finally {
                _busy.value = null
            }
        }
    }
}

@Composable
fun ForwardMessages(vm: ToolViewModel, onMessage: (String) -> Unit) {
    LaunchedEffect(vm) { vm.messages.collect { onMessage(it) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val c = LocalNeoColors.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { (value, label) ->
            NeoChip(label, if (value == selected) c.mint else c.surface, Modifier.heightIn(min = 48.dp), onClick = { onSelect(value) })
        }
    }
}

@Composable
fun FilesAccessCard(reason: String) {
    val request = rememberAllFilesRequest()
    PermissionCard(
        title = "Butuh akses file",
        body = "$reason Semua diproses di HP; tidak ada yang dikirim.",
        buttonLabel = "Beri akses",
        onGrant = request,
    )
}

@Composable
fun PhotoRow(file: FileEntry, onClick: () -> Unit, showImage: Boolean = true, trailing: @Composable () -> Unit = {}) {
    NeoCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (showImage) AsyncImage(File(file.path), file.name, Modifier.size(64.dp), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f)) {
                Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                Text("${formatBytes(file.size)} · ${formatDate(file.modified)}", style = MaterialTheme.typography.bodySmall)
            }
            trailing()
        }
    }
}

fun Context.shareUri(uri: Uri, mime: String) {
    val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(null, uri)
    runCatching { startActivity(Intent.createChooser(send, null)) }
}
