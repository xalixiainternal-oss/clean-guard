package com.cleanguard.app.ui.screens.home

import com.cleanguard.app.ui.navigation.Routes
import com.cleanguard.app.ui.screens.tools.HealthViewModel
import com.cleanguard.app.ui.screens.tools.route
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.R
import com.cleanguard.app.data.RiskLegend
import com.cleanguard.app.model.DeviceStats
import com.cleanguard.app.ui.components.DonutSegment
import com.cleanguard.app.ui.components.NeoBadge
import com.cleanguard.app.ui.components.NeoButton
import com.cleanguard.app.ui.components.NeoCard
import com.cleanguard.app.ui.components.NeoChip
import com.cleanguard.app.ui.components.NeoDonutChart
import com.cleanguard.app.ui.components.NeoGaugeChart
import com.cleanguard.app.ui.components.NeoIconButton
import com.cleanguard.app.ui.components.NeoProgressBar
import com.cleanguard.app.ui.components.NeoTopBar
import com.cleanguard.app.ui.components.SectionTitle
import com.cleanguard.app.ui.components.animatedIntFromZero
import com.cleanguard.app.ui.components.neoBox
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.formatBytes
import com.cleanguard.app.util.formatGb
import kotlin.math.roundToInt

private const val GB = 1_000_000_000f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onOpenCleaner: () -> Unit,
    onOpenTool: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onMessage: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
    health: HealthViewModel = hiltViewModel(),
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val scan by viewModel.scan.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current

    Column(Modifier.fillMaxSize()) {
        NeoTopBar(
            title = "CleanGuard",
            subtitle = stringResource(R.string.home_tag),
            icon = Icons.Outlined.Shield,
            actions = { NeoIconButton(Icons.Outlined.Settings, "Pengaturan", onOpenSettings) },
        )
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "storage") { StorageCard(stats) }

            item(key = "ram-battery") {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    NeoCard(Modifier.weight(1f).fillMaxHeight(), color = c.sky) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Memory, null, Modifier.size(20.dp))
                            Text("RAM", style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.height(6.dp))
                        val s = stats
                        Text(
                            if (s != null) "${formatGb(s.ramUsedBytes / GB)} / ${formatGb(s.ramTotalBytes / GB)} GB" else "—",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        NeoProgressBar(stats?.ramUsedFraction ?: 0f, color = c.surface, height = 16.dp)
                    }
                    NeoCard(Modifier.weight(1f).fillMaxHeight(), color = c.yellow) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.BatteryChargingFull, null, Modifier.size(20.dp))
                            Text("BATERAI", style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.height(6.dp))
                        val s = stats
                        Text(
                            if (s != null) "${s.batteryPercent}% · ${formatGb(s.batteryTempC)}°C" else "—",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (s != null && s.charging) {
                            Spacer(Modifier.height(6.dp))
                            NeoBadge("Mengisi", c.surface)
                        }
                    }
                }
            }

            item(key = "clean-safe") {
                NeoCard(
                    Modifier.fillMaxWidth(), color = c.mint,
                    onClick = { if (scan == null) onOpenCleaner() else viewModel.cleanSafe(onMessage) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(56.dp).neoBox(c.surface, radius = 12.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.CleaningServices, null, tint = c.ink, modifier = Modifier.size(32.dp))
                        }
                        Text("BERSIHKAN YANG AMAN SAJA!", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    NeoBadge(
                        scan?.let { "${formatBytes(it.deletableBytes)} sampah aman dapat dihapus" } ?: "Belum dipindai — ketuk untuk memindai",
                        c.surface,
                    )
                }
            }

            item(key = "risk-title") {
                SectionTitle("Sistem level risiko", subtitle = if (scan != null) "Dari scan terakhir (nyata)" else "Buka Pembersih untuk memindai")
            }
            RiskLegend.risks.forEach { r ->
                item(key = "risk-${r.level.name}") {
                    NeoCard(Modifier.fillMaxWidth(), color = c.risk(r.level)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.level.label, style = MaterialTheme.typography.titleLarge)
                                Text(r.description, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(scan?.let { formatBytes(it.bytesByRisk(r.level)) } ?: "—", style = MaterialTheme.typography.headlineSmall)
                        }
                        Spacer(Modifier.height(8.dp))
                        NeoBadge(r.badge, c.surface)
                    }
                }
            }

            item(key = "health") {
                NeoCard(Modifier.fillMaxWidth(), onClick = { onOpenTool(Routes.HEALTH) }) {
                    Text("SKOR KESEHATAN PERANGKAT", style = MaterialTheme.typography.titleMedium)
                    val h by health.health.collectAsStateWithLifecycle()
                    val score = h?.score ?: 0
                    Spacer(Modifier.height(8.dp))
                    NeoGaugeChart(
                        progress = score / 100f,
                        modifier = Modifier.fillMaxWidth(0.85f).align(Alignment.CenterHorizontally),
                        color = c.green,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 4.dp)) {
                            Text("${animatedIntFromZero(score)}", style = MaterialTheme.typography.displayMedium)
                            Text("DARI 100", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    // Saran satu tap: komponen dengan poin hilang terbanyak yang punya layar perbaikan.
                    h?.parts?.filter { it.advice != null && it.fix.route() != null }?.maxByOrNull { it.max - it.points }?.let { p ->
                        Spacer(Modifier.height(8.dp))
                        NeoButton(p.advice!!, onClick = { onOpenTool(p.fix.route()!!) }, Modifier.fillMaxWidth(), color = c.lime)
                    }
                }
            }

            item(key = "tools-title") { SectionTitle("Semua alat", subtitle = "Semua alat berjalan di perangkat") }
            toolCatalog.chunked(2).forEachIndexed { index, row ->
                item(key = "tools-$index") {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { t ->
                            NeoCard(Modifier.weight(1f).fillMaxHeight(), color = c.accent(t.accent), onClick = { onOpenTool(t.route) }) {
                                Icon(t.icon, null, Modifier.size(32.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(t.title.uppercase(), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageCard(stats: DeviceStats?) {
    val c = LocalNeoColors.current
    NeoCard(Modifier.fillMaxWidth()) {
        if (stats == null) {
            Text("MEMBACA PENYIMPANAN…", style = MaterialTheme.typography.titleMedium)
            return@NeoCard
        }
        val pct = (stats.storageUsedFraction * 100).roundToInt()
        val pctAnim = animatedIntFromZero(pct)
        val usedGb = stats.storageUsedBytes / GB
        val freeGb = stats.storageFreeBytes / GB
        val totalGb = stats.storageTotalBytes / GB
        val segments = remember(stats.storageUsedBytes, stats.storageFreeBytes, c) {
            listOf(
                DonutSegment(stats.storageUsedBytes.toFloat(), c.sky),
                DonutSegment(stats.storageFreeBytes.toFloat(), c.muted),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            NeoDonutChart(segments, Modifier.size(132.dp)) {
                Icon(Icons.Outlined.Storage, null, tint = c.ink, modifier = Modifier.size(32.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("$pctAnim%", style = MaterialTheme.typography.displayMedium)
                Text("TERPAKAI", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Text("${formatGb(usedGb)} GB / ${formatGb(totalGb, 0)} GB", style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NeoChip("Terpakai ${formatGb(usedGb)} GB", c.sky)
            NeoChip("Bebas ${formatGb(freeGb)} GB", c.green)
            NeoChip("REALTIME", c.mint)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Diperbarui otomatis tiap 2 detik dari penyimpanan HP. Rincian per kategori ada di Analisis Penyimpanan.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
