package com.cleanguard.app.ui.screens.adblock

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.adblock.AdVpnService
import com.cleanguard.app.adblock.core.Category
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.navigation.Routes
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.formatInt

const val LIMITS_TEXT =
    "Iklan di dalam YouTube dan TikTok disajikan dari domain yang sama dengan kontennya, jadi tidak bisa " +
        "dipisahkan lewat pemblokiran DNS. Iklan dari jaringan iklan pihak ketiga (game, aplikasi utilitas, banner) " +
        "bisa diblokir. CleanGuard tidak memblokir semua iklan di semua aplikasi dan tidak membaca isi HTTPS. " +
        "DoH/DoT bawaan aplikasi atau Private DNS sistem dapat melewati filter."

@Composable
fun LimitsCard() {
    NeoCard(Modifier.fillMaxWidth(), color = LocalNeoColors.current.yellow) {
        SectionTitle("Batasan jujur")
        Spacer(Modifier.height(6.dp))
        Text(LIMITS_TEXT, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdBlockScreen(onOpen: (String) -> Unit, viewModel: AdBlockViewModel = hiltViewModel()) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val start = rememberVpnStarter()
    val c = LocalNeoColors.current
    val cardColor by animateColorAsState(if (status.running) c.sky else c.muted, tween(350), label = "adCard")

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Blokir Iklan", subtitle = "FILTER DNS LOKAL · TANPA SERVER LUAR", icon = Icons.Outlined.Block)
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "toggle") {
                NeoCard(Modifier.fillMaxWidth(), color = cardColor) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (status.running) "PERLINDUNGAN AKTIF!" else "PERLINDUNGAN MATI",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        NeoToggle(status.running, { if (it) start() else viewModel.stop() }, contentDescription = "Perlindungan pemblokir iklan")
                    }
                    if (status.outsideSchedule) Text("Di luar jadwal aktif: semua domain diteruskan.", style = MaterialTheme.typography.bodySmall)
                }
            }
            val warnings = listOfNotNull(
                status.error,
                status.privateDns?.let { "Private DNS ($it) aktif dan melewati filter. Ubah ke Otomatis/Mati di pengaturan jaringan." },
                "Ada permintaan ke server DoH: sebagian aplikasi mungkin melewati filter.".takeIf { status.dohSeen },
            )
            if (warnings.isNotEmpty()) item(key = "warn") {
                NeoCard(Modifier.fillMaxWidth(), color = c.orange) {
                    warnings.forEach { Text(it, style = MaterialTheme.typography.titleSmall) }
                }
            }
            item(key = "stats") {
                NeoCard(Modifier.fillMaxWidth(), color = c.lavender) {
                    Text("DIBLOKIR HARI INI", style = MaterialTheme.typography.titleMedium)
                    Text(formatInt(stats.total), style = MaterialTheme.typography.displayLarge)
                    Text("PERMINTAAN IKLAN/PELACAK/LAINNYA · PER JAM 00-23", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(12.dp))
                    // 12 batang (2 jam per batang) agar tetap terbaca di layar sempit.
                    val bars = remember(stats.hourly) { stats.hourly.chunked(2).map { it.sum().toFloat() } }
                    NeoBarChart(bars, Modifier.fillMaxWidth().height(72.dp), color = c.surface)
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        stats.perCategory.forEach { (name, n) ->
                            NeoChip("${Category.valueOf(name).label} ${formatInt(n)}", c.surface)
                        }
                    }
                    if (stats.perApp.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        stats.perApp.forEach { (name, n) -> Text("$name: ${formatInt(n)}", style = MaterialTheme.typography.bodySmall) }
                        Text(
                            "Android mengirim sebagian besar DNS lewat resolver sistem, jadi banyak yang tercatat \"${AdVpnService.UNKNOWN}\".",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            item(key = "menu") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NeoListRow("Filter per Aplikasi", { onOpen(Routes.AD_APPS) }, icon = Icons.Outlined.Tune)
                    NeoListRow("Daftar Whitelist", { onOpen(Routes.AD_WHITELIST) }, icon = Icons.Outlined.VerifiedUser)
                    NeoListRow("Perbarui Aturan DNS", { onOpen(Routes.AD_UPDATE) }, icon = Icons.Outlined.Refresh)
                    NeoListRow("Log DNS Langsung", { onOpen(Routes.AD_LOG) }, icon = Icons.Outlined.Visibility)
                    NeoListRow("Daftar Blokir", { onOpen(Routes.AD_LISTS) }, icon = Icons.Outlined.FormatListBulleted)
                    NeoListRow("Boot & Jadwal Aktif", { onOpen(Routes.AD_SCHEDULE) }, icon = Icons.Outlined.Schedule)
                    NeoListRow("Tentang Pemblokir", { onOpen(Routes.AD_ABOUT) }, icon = Icons.Outlined.Info)
                }
            }
            item(key = "limits") { LimitsCard() }
        }
    }
}
