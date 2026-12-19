package com.cleanguard.app.ui.screens.large

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.data.scan.FileKind
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.formatBytes

private enum class LargeFilter(val label: String) { SEMUA("Semua"), VIDEO("Video"), DOKUMEN("Dokumen"), UNDUHAN("Unduhan"), LAINNYA("Lainnya") }
private enum class LargeSort(val label: String) { UKURAN("Ukuran"), TANGGAL("Tanggal") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LargeFilesScreen(onBack: () -> Unit, onMessage: (String) -> Unit, viewModel: LargeFilesViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    val hasAccess = rememberHasAllFiles()
    val request = rememberAllFilesRequest()
    var filter by remember { mutableStateOf(LargeFilter.SEMUA) }
    var sort by remember { mutableStateOf(LargeSort.UKURAN) }
    LaunchedEffect(hasAccess) { if (hasAccess) viewModel.load() }
    LaunchedEffect(Unit) { viewModel.events.collect { onMessage(it) } }

    val shown = remember(s.files, filter, sort) {
        val f = s.files.filter {
            when (filter) {
                LargeFilter.SEMUA -> true
                LargeFilter.VIDEO -> FileKind.of(it.ext) == FileKind.VIDEO
                LargeFilter.DOKUMEN -> FileKind.of(it.ext) == FileKind.DOKUMEN
                LargeFilter.UNDUHAN -> it.path.contains("/Download/")
                LargeFilter.LAINNYA -> FileKind.of(it.ext).let { k -> k != FileKind.VIDEO && k != FileKind.DOKUMEN }
            }
        }
        if (sort == LargeSort.UKURAN) f.sortedByDescending { it.size } else f.sortedByDescending { it.modified }
    }
    val selectedBytes = s.files.filter { it.path in s.selected }.sumOf { it.size }

    SubScreen("File Besar", "≥ 20 MB · 300 TERBESAR", onBack) {
        if (!hasAccess) item(key = "perm") { AllFilesPermissionCard(request) }
        if (s.loading) item(key = "busy") { BusyCard("Membaca daftar file") }
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LargeFilter.entries.forEach { f -> NeoChip(f.label, if (f == filter) c.sky else c.surface, onClick = { filter = f }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("URUT:", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                    LargeSort.entries.forEach { o -> NeoChip(o.label, if (o == sort) c.lavender else c.surface, onClick = { sort = o }) }
                }
                Text("${shown.size} file · total ${formatBytes(shown.sumOf { it.size })}", style = MaterialTheme.typography.bodySmall)
            }
        }
        itemsIndexed(shown, key = { _, f -> f.path }) { i, f ->
            NeoCard(Modifier.fillMaxWidth().animateItem(), color = c.surface) {
                FileRow(f, f.path in s.selected, { viewModel.toggle(f.path) }, index = i)
                Spacer(Modifier.height(6.dp))
                val v = remember(f.path) { viewModel.verdict(f) }
                NeoBadge(v.risk.label, c.risk(v.risk))
                Text(v.reason, style = MaterialTheme.typography.bodySmall)
            }
        }
        item(key = "pending") { QuarantineActionCard(s.selected.size, selectedBytes, onClick = { viewModel.requestDelete() }) }
    }

    s.confirmRisky?.let { risky ->
        DeleteConfirmFlow(
            count = s.selected.size, bytes = selectedBytes, riskyCount = risky, permanentSafe = false,
            onDismiss = { viewModel.cancelDelete() }, onConfirm = { viewModel.confirmDelete() },
        )
    }
}
