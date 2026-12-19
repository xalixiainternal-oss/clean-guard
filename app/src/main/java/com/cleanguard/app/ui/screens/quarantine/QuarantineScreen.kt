package com.cleanguard.app.ui.screens.quarantine

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.ui.theme.RiskLevel
import com.cleanguard.app.util.formatBytes
import com.cleanguard.app.util.formatRemaining
import com.cleanguard.app.util.relPath
import kotlinx.coroutines.delay

@Composable
fun QuarantineScreen(onBack: () -> Unit, onMessage: (String) -> Unit, viewModel: QuarantineViewModel = hiltViewModel()) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val quarantineSafe by viewModel.quarantineSafe.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    val hasAccess = rememberHasAllFiles()
    val request = rememberAllFilesRequest()
    var confirmDelete by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    LaunchedEffect(Unit) { viewModel.events.collect { onMessage(it) } }

    SubScreen("Karantina", "DISIMPAN 7 HARI · BISA DIPULIHKAN", onBack) {
        if (!hasAccess) item(key = "perm") { AllFilesPermissionCard(request) }
        item(key = "summary") {
            NeoCard(Modifier.fillMaxWidth(), color = c.lavender) {
                Text("${entries.size} ITEM · ${formatBytes(entries.sumOf { it.sizeBytes })}", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ruang di HP baru benar-benar bebas setelah 7 hari atau saat kamu menghapus permanen dari sini. " +
                        "Menghapus data CleanGuard atau meng-uninstall-nya ikut menghapus isi karantina.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("KARANTINA JUGA UNTUK ITEM AMAN", style = MaterialTheme.typography.titleSmall)
                        Text("Mati = item AMAN dihapus permanen. HATI-HATI dan BERISIKO tetap selalu masuk karantina.", style = MaterialTheme.typography.bodySmall)
                    }
                    NeoToggle(quarantineSafe, viewModel::setQuarantineSafe, contentDescription = "Karantina untuk item aman")
                }
            }
        }
        if (entries.isEmpty()) {
            item(key = "empty") { NeoCard(Modifier.fillMaxWidth()) { Text("KARANTINA KOSONG.", style = MaterialTheme.typography.titleMedium) } }
        } else {
            item(key = "actions") {
                NeoCard(Modifier.fillMaxWidth()) {
                    Text("${selected.size} DIPILIH", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    NeoButton("Pilih semua / batal", { viewModel.selectAll() }, Modifier.fillMaxWidth(), color = c.surface)
                    Spacer(Modifier.height(8.dp))
                    NeoButton("Pulihkan terpilih", { viewModel.restoreSelected() }, Modifier.fillMaxWidth(), color = c.green, enabled = selected.isNotEmpty())
                    Spacer(Modifier.height(8.dp))
                    NeoButton("Hapus permanen terpilih", { confirmDelete = true }, Modifier.fillMaxWidth(), color = c.red, enabled = selected.isNotEmpty())
                }
            }
            items(entries, key = { it.id }) { e ->
                val remaining = e.expiresAt - now
                val urgent = remaining < 24L * 60 * 60 * 1000
                val risk = runCatching { RiskLevel.valueOf(e.risk) }.getOrDefault(RiskLevel.HATI_HATI)
                NeoCard(Modifier.fillMaxWidth().animateItem(), color = if (urgent) c.orange else c.surface) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NeoCheckbox(e.id in selected, { viewModel.toggle(e.id) }, color = c.surface, contentDescription = "Pilih ${e.name}")
                        Column(Modifier.weight(1f)) {
                            Text(e.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (e.kind == "FILE") relPath(e.originalPath) else "Dokumen dari folder yang kamu pilih",
                                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text("Dihapus permanen dalam ${formatRemaining(remaining)}", style = MaterialTheme.typography.labelMedium)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatBytes(e.sizeBytes), style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(4.dp))
                            NeoBadge(risk.label, c.risk(risk))
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        NeoDialog(
            onDismissRequest = { confirmDelete = false },
            title = "Hapus permanen ${selected.size} item?",
            confirmText = "Hapus",
            onConfirm = { confirmDelete = false; viewModel.deleteSelectedNow() },
        ) { Text("Item ini tidak bisa dipulihkan lagi.", style = MaterialTheme.typography.bodyMedium) }
    }
}
