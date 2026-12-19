package com.cleanguard.app.ui.screens.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cleanguard.app.ui.components.NeoBadge
import com.cleanguard.app.ui.components.NeoCard
import com.cleanguard.app.ui.components.NeoDialog
import com.cleanguard.app.ui.components.NeoListRow
import com.cleanguard.app.ui.components.NeoTopBar
import com.cleanguard.app.ui.components.SectionTitle
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.ui.navigation.Routes
import com.cleanguard.app.util.AppLinks
import com.cleanguard.app.util.openUrl
import com.cleanguard.app.util.shareText

private val LICENSE_TEXT = """
MIT License

Copyright (c) 2026 CleanGuard

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

Font Space Grotesk dilisensikan di bawah SIL Open Font License 1.1 (lihat licenses/SpaceGrotesk-OFL.txt di repositori).
""".trimIndent()

@Composable
fun AboutScreen(onOpen: (String) -> Unit) {
    val c = LocalNeoColors.current
    val context = LocalContext.current
    var showLicense by remember { mutableStateOf(false) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Tentang", subtitle = "CleanGuard", icon = Icons.Outlined.Info)
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                NeoCard(Modifier.fillMaxWidth(), color = c.sky) {
                    Text("CLEANGUARD", style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(4.dp))
                    NeoBadge("Versi $version", c.surface)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Pembersih file, pemblokir iklan, dan toolkit perangkat. Semua diproses di perangkat, tanpa pengumpulan data.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle("Informasi aplikasi")
                    NeoListRow("Lisensi", { showLicense = true }, subtitle = "MIT", icon = Icons.Outlined.Gavel)
                    NeoListRow("Kebijakan Privasi", { onOpen(Routes.PRIVACY) }, icon = Icons.Outlined.PrivacyTip)
                    NeoListRow("Cara Kerja & FAQ", { onOpen(Routes.FAQ) }, icon = Icons.Outlined.Info)
                    NeoListRow("Pengaturan", { onOpen(Routes.SETTINGS) }, icon = Icons.Outlined.Settings)
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle("Dukungan")
                    if (AppLinks.configured) {
                    NeoListRow(
                        "Cek Pembaruan", { context.openUrl(AppLinks.releases) },
                        subtitle = "Membuka halaman GitHub Releases di browser", icon = Icons.Outlined.SystemUpdate,
                    )
                    NeoListRow("Hubungi Pengembang", { context.openUrl(AppLinks.issues) }, subtitle = "Lewat GitHub Issues", icon = Icons.Outlined.Mail)
                    }
                    NeoListRow(
                        "Bagikan CleanGuard",
                        { context.shareText("Coba CleanGuard, pembersih & pemblokir iklan yang bekerja di perangkat." + if (AppLinks.configured) " ${AppLinks.releases}" else "") },
                        icon = Icons.Outlined.Share,
                    )
                }
            }
            item {
                NeoCard(Modifier.fillMaxWidth(), color = c.yellow) {
                    Text("DIBUAT UNTUK PRIVASI & KEAMANAN PENGGUNA", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showLicense) {
        NeoDialog(
            onDismissRequest = { showLicense = false },
            title = "Lisensi",
            confirmText = "Tutup",
            onConfirm = { showLicense = false },
            dismissText = null,
        ) {
            Box(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(LICENSE_TEXT, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
