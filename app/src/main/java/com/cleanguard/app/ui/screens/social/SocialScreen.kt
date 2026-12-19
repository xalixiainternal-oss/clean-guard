package com.cleanguard.app.ui.screens.social

import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.data.scan.SocialApp
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.motion.LocalMotion
import com.cleanguard.app.ui.motion.springSpec
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.formatBytes

@Composable
fun SocialScreen(onBack: () -> Unit, onMessage: (String) -> Unit, viewModel: SocialViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    val expanded = remember { mutableStateListOf<String>() }
    var pending by remember { mutableStateOf<SocialApp?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val quarantineSafe by viewModel.quarantineSafe.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val app = pending
        if (uri != null && app != null) viewModel.onPicked(app, uri)
    }
    LaunchedEffect(Unit) { viewModel.events.collect { onMessage(it) } }

    SubScreen("WhatsApp & Telegram", "HANYA FOLDER YANG KAMU PILIH (SAF)", onBack) {
        item(key = "info") {
            NeoCard(Modifier.fillMaxWidth(), color = c.yellow) {
                Text("CARA KERJA", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pilih folder media aplikasi, lalu tekan \"Gunakan folder ini\". CleanGuard hanya melihat folder itu. " +
                        "Status berlabel AMAN terpilih otomatis; media terkirim, voice note, dan media lama (HATI-HATI) kamu pilih sendiri. " +
                        "Semua yang dihapus masuk Karantina 7 hari. Database dan backup chat tidak pernah ditampilkan.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        SocialApp.entries.forEach { app ->
            item(key = "app-${app.key}") {
                NeoCard(Modifier.fillMaxWidth(), color = c.surface) {
                    Text(app.title.uppercase(), style = MaterialTheme.typography.titleLarge)
                    Text("Folder yang disarankan: ${app.hint}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NeoButton(
                            if (s.hasTree[app] == true) "Ganti folder" else "Pilih folder",
                            onClick = {
                                pending = app
                                picker.launch(DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:${app.hint}"))
                            },
                            Modifier.weight(1f), color = c.mint, icon = Icons.Outlined.FolderOpen,
                        )
                        if (s.hasTree[app] == true) {
                            NeoButton("Pindai", { viewModel.scan(app) }, Modifier.weight(1f), color = c.sky, icon = Icons.Outlined.Refresh, enabled = s.scanning == null)
                        }
                    }
                }
            }
            if (s.scanning == app) item(key = "busy-${app.key}") { BusyCard("Memindai ${app.title}") }
            s.cats[app].orEmpty().forEach { cat ->
                item(key = cat.id) {
                    val open = cat.id in expanded
                    Box(Modifier.animateItem().animateContentSize(LocalMotion.current.springSpec(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)).padding(end = 4.dp, bottom = 4.dp)) {
                        CleanCategoryCard(
                            cat, s.selected, open,
                            onToggleExpand = { if (open) expanded.remove(cat.id) else expanded.add(cat.id) },
                            onToggleCategory = { viewModel.toggleCategory(cat.id) },
                            onToggleItem = viewModel::toggleItem,
                            onItemAction = {},
                        )
                    }
                }
            }
        }
        item(key = "clean") {
            NeoCard(Modifier.fillMaxWidth(), color = c.lavender) {
                Text("${s.selectedCount} ITEM DIPILIH · ${formatBytes(s.selectedBytes)}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                NeoButton("Pindahkan terpilih ke karantina", { confirm = true }, Modifier.fillMaxWidth(), color = c.sky, enabled = s.selectedCount > 0)
            }
        }
    }

    if (confirm) {
        DeleteConfirmFlow(
            count = s.selectedCount, bytes = s.selectedBytes, riskyCount = s.selectedRiskyCount,
            permanentSafe = !quarantineSafe && s.selectedAmanCount > 0,
            onDismiss = { confirm = false }, onConfirm = { confirm = false; viewModel.cleanSelected() },
        )
    }
}
