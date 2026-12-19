package com.cleanguard.app.ui.screens.adblock

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanguard.app.adblock.core.BlockMode
import com.cleanguard.app.adblock.core.BlocklistParser
import com.cleanguard.app.adblock.core.Category
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.motion.swipeToAct
import com.cleanguard.app.ui.theme.LocalNeoColors

@Composable
private fun DomainInput(button: String, onMessage: (String) -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NeoTextField(text, { text = it }, placeholder = "contoh.com", capitalization = KeyboardCapitalization.None)
        NeoButton(button, {
            val domain = BlocklistParser.normalize(text)
            if (domain == null) onMessage("Domain tidak valid.") else { onAdd(domain); text = "" }
        }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DomainRow(domain: String, modifier: Modifier = Modifier, onRemove: () -> Unit) {
    NeoCard(modifier.fillMaxWidth().swipeToAct(onSwipeLeft = onRemove)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(domain, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            NeoIconButton(Icons.Outlined.Delete, "Hapus $domain", onRemove)
        }
    }
}

@Composable
fun WhitelistScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: AdBlockViewModel = hiltViewModel()) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    SubScreen("Daftar Whitelist", "SELALU DIIZINKAN, TERMASUK SUBDOMAIN", onBack) {
        item(key = "add") { DomainInput("Tambah ke whitelist", onMessage, vm::allow) }
        items(cfg.whitelist.sorted(), key = { it }) { d ->
            DomainRow(d, Modifier.animateItem()) { vm.change { it.copy(whitelist = it.whitelist - d) } }
        }
    }
}

@Composable
fun BlocklistScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: AdBlockViewModel = hiltViewModel()) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    val counts by vm.counts.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    SubScreen("Daftar Blokir", "${counts.values.sum()} ATURAN DARI PAKET AKTIF", onBack) {
        items(Category.entries.filter { it != Category.CUSTOM }, key = { it.name }) { cat ->
            NeoCard(Modifier.fillMaxWidth(), color = if (cat in cfg.packs) c.mint else c.surface) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(cat.label.uppercase(), style = MaterialTheme.typography.titleMedium)
                        Text("${counts[cat] ?: 0} aturan", style = MaterialTheme.typography.bodySmall)
                    }
                    NeoToggle(cat in cfg.packs, { vm.togglePack(cat) }, contentDescription = "Paket ${cat.label}")
                }
            }
        }
        item(key = "add") {
            SectionTitle("Aturan sendiri", subtitle = "Domain dan subdomainnya diblokir")
            Spacer(Modifier.height(10.dp))
            DomainInput("Blokir domain", onMessage, vm::block)
        }
        items(cfg.custom.sorted(), key = { "c:$it" }) { d ->
            DomainRow(d, Modifier.animateItem()) { vm.change { it.copy(custom = it.custom - d) } }
        }
    }
}

@Composable
fun RulesUpdateScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: AdBlockViewModel = hiltViewModel()) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    val updating by vm.updating.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    SubScreen("Perbarui Aturan DNS", "UNDUHAN HANYA ATAS AKSI ATAU JADWALMU", onBack) {
        item(key = "status") {
            NeoCard(Modifier.fillMaxWidth(), color = c.sky) {
                Text("STATUS TERAKHIR", style = MaterialTheme.typography.titleMedium)
                Text(cfg.lastUpdate, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                Text("Izin Internet dipakai untuk mengunduh daftar dari URL di bawah. Server URL akan melihat alamat IP-mu.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                NeoButton(
                    if (updating) "Mengunduh…" else "Perbarui sekarang",
                    { vm.update { onMessage("Pembaruan selesai.") } },
                    Modifier.fillMaxWidth(), color = c.surface, enabled = !updating,
                )
            }
        }
        item(key = "auto") {
            NeoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Perbarui otomatis mingguan (Wi-Fi/tak berkuota)", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    NeoToggle(cfg.autoUpdate, vm::setAutoUpdate, contentDescription = "Pembaruan otomatis")
                }
            }
        }
        items(cfg.packs.filter { it in cfg.urls }.sortedBy { it.ordinal }, key = { it.name }) { cat ->
            var url by remember(cfg.urls[cat]) { mutableStateOf(cfg.urls.getValue(cat)) }
            NeoCard(Modifier.fillMaxWidth()) {
                Text("URL ${cat.label.uppercase()}", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                NeoTextField(url, { url = it }, capitalization = KeyboardCapitalization.None)
                Spacer(Modifier.height(10.dp))
                NeoButton("Simpan URL", {
                    val u = url.trim()
                    if (!u.startsWith("https://")) onMessage("URL harus diawali https://")
                    else { vm.change { it.copy(urls = it.urls + (cat to u)) }; onMessage("URL disimpan.") }
                }, Modifier.fillMaxWidth(), color = c.lavender)
            }
        }
        item(key = "mode") {
            NeoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("BALAS NXDOMAIN", style = MaterialTheme.typography.titleSmall)
                        Text("Mati: balas 0.0.0.0 / ::", style = MaterialTheme.typography.bodySmall)
                    }
                    NeoToggle(cfg.blockMode == BlockMode.NXDOMAIN, { on ->
                        vm.change { it.copy(blockMode = if (on) BlockMode.NXDOMAIN else BlockMode.ZERO_IP) }
                    }, contentDescription = "Balas NXDOMAIN")
                }
            }
        }
    }
}
