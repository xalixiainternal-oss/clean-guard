package com.cleanguard.app.ui.screens.duplicates

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.formatBytes
import com.cleanguard.app.util.formatInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuplicatesScreen(onBack: () -> Unit, onMessage: (String) -> Unit, viewModel: DuplicatesViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    val hasAccess = rememberHasAllFiles()
    val request = rememberAllFilesRequest()
    LaunchedEffect(hasAccess) { if (hasAccess) viewModel.start() }
    LaunchedEffect(Unit) { viewModel.events.collect { onMessage(it) } }

    SubScreen("Duplikat & Foto", "SHA-256 · HASH PERSEPTUAL · DETEKSI BURAM", onBack) {
        if (!hasAccess) item(key = "perm") { AllFilesPermissionCard(request) }
        if (s.running) item(key = "busy") {
            BusyCard(s.stage, if (s.total > 0) "${formatInt(s.done)} / ${formatInt(s.total)}" else null)
        }
        item(key = "tabs") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeoChip("Persis (${s.exact.size})", if (s.tab == 0) c.lavender else c.surface, onClick = { viewModel.setTab(0) })
                NeoChip("Mirip (${s.similar.size})", if (s.tab == 1) c.lavender else c.surface, onClick = { viewModel.setTab(1) })
                NeoChip("Buram (${s.blurry.size})", if (s.tab == 2) c.lavender else c.surface, onClick = { viewModel.setTab(2) })
            }
        }
        item(key = "info") {
            val text = when (s.tab) {
                0 -> "Isi file sama persis. Yang tertua dianggap asli dan tidak dicentang."
                1 -> "Foto yang tampak sangat mirip (hash perseptual). Periksa sendiri; ini perkiraan, bukan kepastian."
                else -> "Foto dengan ketajaman rendah (varian Laplacian). Screenshot dilewati. Perkiraan; foto artistik bisa ikut terdeteksi."
            }
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
        when (s.tab) {
            0 -> items(s.exact.take(100), key = { "e-" + it.id }) { g ->
                NeoCard(Modifier.fillMaxWidth().animateItem(), color = c.surface) {
                    Text("${g.files.size} SALINAN · ${formatBytes(g.wastedBytes)} TERBUANG", style = MaterialTheme.typography.titleSmall)
                    g.files.forEach { f ->
                        Spacer(Modifier.height(6.dp))
                        FileRow(f, f.path in s.selected, { viewModel.toggle(f.path) })
                    }
                }
            }
            1 -> items(s.similar.take(100), key = { "s-" + it.id }) { g ->
                NeoCard(Modifier.fillMaxWidth().animateItem(), color = c.surface) {
                    Text("${g.files.size} FOTO MIRIP", style = MaterialTheme.typography.titleSmall)
                    g.files.forEach { f ->
                        Spacer(Modifier.height(6.dp))
                        FileRow(f, f.path in s.selected, { viewModel.toggle(f.path) })
                    }
                }
            }
            else -> items(s.blurry.take(200), key = { "b-" + it.file.path }) { b ->
                NeoCard(Modifier.fillMaxWidth().animateItem(), color = c.surface) {
                    FileRow(b.file, b.file.path in s.selected, { viewModel.toggle(b.file.path) }, extra = "ketajaman ${b.sharpness.toInt()}")
                }
            }
        }
        if (s.finished && s.exact.isEmpty() && s.similar.isEmpty() && s.blurry.isEmpty()) {
            item(key = "none") { NeoCard(Modifier.fillMaxWidth(), color = c.green) { Text("TIDAK ADA YANG DITEMUKAN.", style = MaterialTheme.typography.titleMedium) } }
        }
        item(key = "pending") { QuarantineActionCard(s.selected.size, s.selectedBytes, onClick = { viewModel.requestDelete() }) }
    }

    s.confirmRisky?.let { risky ->
        DeleteConfirmFlow(
            count = s.selected.size, bytes = s.selectedBytes, riskyCount = risky, permanentSafe = false,
            onDismiss = { viewModel.cancelDelete() }, onConfirm = { viewModel.confirmDelete() },
        )
    }
}
