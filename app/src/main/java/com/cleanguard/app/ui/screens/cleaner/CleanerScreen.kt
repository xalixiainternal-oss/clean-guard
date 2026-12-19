package com.cleanguard.app.ui.screens.cleaner

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.navigation.Routes
import com.cleanguard.app.ui.motion.LocalMotion
import com.cleanguard.app.ui.motion.springSpec
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.Access
import com.cleanguard.app.util.formatAgo
import com.cleanguard.app.util.formatBytes
import com.cleanguard.app.util.formatInt

@Composable
fun CleanerScreen(
    onMessage: (String) -> Unit,
    onOpen: (String) -> Unit,
    viewModel: CleanerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val last by viewModel.lastClean.collectAsStateWithLifecycle()
    val quarantine by viewModel.quarantineInfo.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    val ctx = LocalContext.current
    val hasAccess = rememberHasAllFiles()
    val requestAccess = rememberAllFilesRequest()
    val expanded = remember { mutableStateListOf<String>() }
    var confirm by remember { mutableStateOf(false) }

    LaunchedEffect(hasAccess) { if (hasAccess && !state.hasResult && !state.scanning) viewModel.scan() }
    LaunchedEffect(Unit) { viewModel.events.collect { onMessage(it) } }

    val found by animateFloatAsState(state.foundBytes.toFloat(), tween(900), label = "found")

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Pembersih", subtitle = "SCAN NYATA · HAPUS = KARANTINA 7 HARI", icon = Icons.Outlined.CleaningServices)
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!hasAccess) item(key = "perm") { AllFilesPermissionCard(requestAccess) }

            item(key = "gauge") {
                NeoCard(Modifier.fillMaxWidth()) {
                    NeoGaugeChart(
                        progress = found / 5_000_000_000f,
                        modifier = Modifier.fillMaxWidth(0.9f).align(Alignment.CenterHorizontally),
                        color = c.sky,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 4.dp)) {
                            Text(formatBytes(found.toLong()), style = MaterialTheme.typography.displayMedium)
                            Text(
                                if (state.scanning) "MEMINDAI…" else "SAMPAH DITEMUKAN",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    NeoButton(
                        "Bersihkan sekarang (${formatBytes(state.selectedBytes)})",
                        onClick = { confirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        color = c.sky,
                        enabled = !state.scanning && state.selectedCount > 0,
                    )
                    Spacer(Modifier.height(8.dp))
                    NeoButton(
                        "Bersihkan yang aman saja", onClick = { viewModel.cleanSafeOnly() }, modifier = Modifier.fillMaxWidth(),
                        color = c.mint, icon = Icons.Outlined.CleaningServices, enabled = !state.scanning && state.hasResult,
                    )
                    Spacer(Modifier.height(8.dp))
                    NeoButton(
                        "Pindai ulang", onClick = { viewModel.scan() }, modifier = Modifier.fillMaxWidth(),
                        color = c.surface, icon = Icons.Outlined.Refresh, enabled = hasAccess && !state.scanning,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        last?.let { "Pembersihan terakhir: ${formatAgo(it.timestamp)} (${formatBytes(it.bytes)})" }
                            ?: "Pembersihan terakhir: belum pernah",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            item(key = "quarantine") {
                NeoCard(Modifier.fillMaxWidth(), color = c.lavender, onClick = { onOpen(Routes.QUARANTINE) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Inventory2, null, Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("KARANTINA", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${quarantine.first} item · ${formatBytes(quarantine.second)} · pulihkan dalam 7 hari",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }

            if (state.scanning) item(key = "busy") { BusyCard("Memindai penyimpanan", "${formatInt(state.scannedFiles)} file dibaca") }

            items(state.categories, key = { it.id }) { cat ->
                val isOpen = cat.id in expanded
                Box(Modifier.animateItem().animateContentSize(LocalMotion.current.springSpec(stiffness = Spring.StiffnessMediumLow)).padding(end = 4.dp, bottom = 4.dp)) {
                    CleanCategoryCard(
                        cat = cat,
                        selected = state.selected,
                        expanded = isOpen,
                        onToggleExpand = { if (isOpen) expanded.remove(cat.id) else expanded.add(cat.id) },
                        onToggleCategory = { viewModel.toggleCategory(cat.id) },
                        onToggleItem = viewModel::toggleItem,
                        onItemAction = { item ->
                            ctx.startActivity(Access.appSettingsIntent(item.target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                    )
                }
            }

            if (hasAccess && state.hasResult && !state.scanning && state.categories.isEmpty()) {
                item(key = "clean") {
                    NeoCard(Modifier.fillMaxWidth(), color = c.green) {
                        Text("BERSIH! TIDAK ADA SAMPAH DITEMUKAN.", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            item(key = "tools-title") { SectionTitle("Alat pembersih") }
            item(key = "tools") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NeoListRow("Duplikat, Foto Mirip & Buram", { onOpen(Routes.DUPLICATES) }, icon = Icons.Outlined.ContentCopy)
                    NeoListRow("File Besar", { onOpen(Routes.LARGE) }, icon = Icons.Outlined.Storage)
                    NeoListRow("Analisis Penyimpanan", { onOpen(Routes.ANALYSIS) }, icon = Icons.Outlined.PieChart)
                    NeoListRow("Manajer Aplikasi", { onOpen(Routes.APPS) }, icon = Icons.Outlined.Apps)
                    NeoListRow("Sampah WhatsApp & Telegram", { onOpen(Routes.SOCIAL) }, icon = Icons.Outlined.Forum)
                    NeoListRow("Pembersih Terjadwal", { onOpen(Routes.SCHEDULE) }, icon = Icons.Outlined.Schedule)
                    NeoListRow("Karantina (pulihkan file)", { onOpen(Routes.QUARANTINE) }, icon = Icons.Outlined.Inventory2)
                }
            }
        }
    }

    if (confirm) {
        DeleteConfirmFlow(
            count = state.selectedCount, bytes = state.selectedBytes, riskyCount = state.selectedRiskyCount,
            permanentSafe = state.selectedHasSafeOnlyPermanent,
            onDismiss = { confirm = false },
            onConfirm = { confirm = false; viewModel.cleanSelected() },
        )
    }
}
