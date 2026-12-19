package com.cleanguard.app.ui.screens.analysis

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.Access
import com.cleanguard.app.util.formatBytes
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisScreen(onBack: () -> Unit, viewModel: AnalysisViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val dev by viewModel.device.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    val ctx = LocalContext.current
    val hasFiles = rememberHasAllFiles()
    val request = rememberAllFilesRequest()
    val hasUsage = rememberHasUsageAccess { viewModel.hasUsage() }
    LaunchedEffect(hasFiles, hasUsage) { if (hasFiles || hasUsage) viewModel.load(hasFiles, hasUsage) }

    SubScreen("Analisis Penyimpanan", "PER KATEGORI · PER APLIKASI", onBack) {
        dev?.let { d ->
            item(key = "device") {
                NeoCard(Modifier.fillMaxWidth(), color = c.sky) {
                    Text("PENYIMPANAN HP (REALTIME)", style = MaterialTheme.typography.titleMedium)
                    Text("${formatBytes(d.storageUsedBytes)} terpakai dari ${formatBytes(d.storageTotalBytes)}", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    NeoProgressBar(d.storageUsedFraction, color = c.surface)
                }
            }
        }
        if (!hasFiles) item(key = "perm") { AllFilesPermissionCard(request) }
        if (s.loading) item(key = "busy") { BusyCard("Menganalisis") }

        if (s.kinds.isNotEmpty()) {
            val total = s.kinds.sumOf { it.second }.coerceAtLeast(1L)
            item(key = "donut") {
                NeoCard(Modifier.fillMaxWidth()) {
                    Text("PER KATEGORI FILE (PENYIMPANAN BERSAMA)", style = MaterialTheme.typography.titleMedium)
                    Text("Folder data aplikasi (Android/) tidak dibaca; lihat per aplikasi di bawah.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    val segs = remember(s.kinds, c) { s.kinds.map { DonutSegment(it.second.toFloat(), c.accent(it.first.accent)) } }
                    NeoDonutChart(segs, Modifier.size(180.dp).align(Alignment.CenterHorizontally)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.PieChart, null, tint = c.ink, modifier = Modifier.size(28.dp))
                            Text(formatBytes(total), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        s.kinds.forEach { (k, bytes) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NeoChip(k.label, c.accent(k.accent), Modifier.weight(1f))
                                Text("${formatBytes(bytes)} · ${(bytes * 100f / total).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        if (!hasUsage) item(key = "usage") { UsageAccessCard { ctx.startActivity(Access.usageIntent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        if (s.apps.isNotEmpty()) {
            val max = s.apps.first().totalBytes.coerceAtLeast(1L)
            item(key = "apps-title") { SectionTitle("Aplikasi terbesar", subtitle = "Aplikasi + data (termasuk cache)") }
            items(s.apps, key = { "a-" + it.pkg }) { a ->
                NeoCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(formatBytes(a.totalBytes), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    NeoProgressBar(a.totalBytes.toFloat() / max, color = c.lavender, height = 14.dp)
                    Text("Cache ${formatBytes(a.cacheBytes.coerceAtLeast(0))}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
