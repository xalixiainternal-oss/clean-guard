package com.cleanguard.app.ui.screens.tools

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.db.VaultEntry
import com.cleanguard.app.tools.VaultRepository
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.formatBytes
import com.cleanguard.app.util.formatDate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class VaultViewModel @Inject constructor(private val repo: VaultRepository) : ToolViewModel() {
    val entries = repo.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var unlocked by mutableStateOf(false)
    /** Waktu pemilih file dibuka; selama itu brankas tidak dikunci. */
    var pickingSince = 0L
    var exporting: VaultEntry? = null

    fun add(uris: List<Uri>) = work("Mengenkripsi") {
        var kept = 0
        uris.forEach { if (!repo.add(it)) kept++ }
        if (kept == 0) "${uris.size} file masuk brankas."
        else "${uris.size} file masuk brankas, tetapi $kept file asli tidak bisa dihapus. Hapus manual."
    }

    fun export(target: Uri) {
        val e = exporting ?: return
        work("Mendekripsi") { repo.export(e, target); "Salinan diekspor." }
    }

    fun restore(e: VaultEntry) = work("Memulihkan") { "Dipulihkan ke ${repo.restore(e)}" }
    fun delete(e: VaultEntry) = work("Menghapus") { repo.delete(e); "Dihapus permanen." }
}

private fun authenticate(ctx: Context, onOk: () -> Unit, onError: (String) -> Unit) {
    if (Build.VERSION.SDK_INT < 30) return
    BiometricPrompt.Builder(ctx)
        .setTitle("Buka brankas")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        .build()
        .authenticate(CancellationSignal(), ctx.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOk()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onError(errString.toString())
        })
}

@Composable
fun VaultScreen(onBack: () -> Unit, onMessage: (String) -> Unit, vm: VaultViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val c = LocalNeoColors.current
    val entries by vm.entries.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf<VaultEntry?>(null) }
    val keyguard = remember { ctx.getSystemService(KeyguardManager::class.java) }
    ForwardMessages(vm, onMessage)

    DisposableEffect(Unit) {
        val window = (ctx as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (vm.pickingSince == 0L) vm.unlocked = false }

    fun picked() {
        if (System.currentTimeMillis() - vm.pickingSince > 120_000) vm.unlocked = false
        vm.pickingSince = 0L
    }
    val add = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        picked()
        if (uris.isNotEmpty()) vm.add(uris)
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        picked()
        if (uri != null) vm.export(uri)
    }
    val credential = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) vm.unlocked = true
    }

    SubScreen("Brankas File", "AES-GCM · KUNCI ANDROID KEYSTORE", onBack) {
        item(key = "warn") {
            NeoCard(Modifier.fillMaxWidth(), color = c.yellow) {
                Text(
                    "Uninstall atau hapus data CleanGuard MENGHAPUS isi brankas. Tidak ada cadangan atau pemulihan sandi. " +
                        "Gerbang biometrik/PIN melindungi layar ini; kunci enkripsi disimpan di Keystore perangkat.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        busy?.let { item(key = "busy") { BusyCard(it, "Jangan tinggalkan layar ini.") } }
        if (!vm.unlocked) {
            item(key = "lock") {
                if (!keyguard.isDeviceSecure) {
                    Text("Pasang kunci layar (PIN/pola/sandi) di pengaturan HP untuk memakai brankas.", style = MaterialTheme.typography.titleMedium)
                } else {
                    NeoButton("Buka brankas", {
                        if (Build.VERSION.SDK_INT >= 30) authenticate(ctx, { vm.unlocked = true }, onMessage)
                        else {
                            @Suppress("DEPRECATION")
                            val intent = keyguard.createConfirmDeviceCredentialIntent("Buka brankas", null)
                            if (intent != null) credential.launch(intent)
                        }
                    }, Modifier.fillMaxWidth(), color = c.mint)
                }
            }
            return@SubScreen
        }
        item(key = "add") {
            NeoButton("Tambah file", { vm.pickingSince = System.currentTimeMillis(); add.launch(arrayOf("*/*")) },
                Modifier.fillMaxWidth(), color = c.lavender, enabled = busy == null)
        }
        items(entries, key = { it.id }) { e ->
            NeoCard(Modifier.fillMaxWidth()) {
                Text(e.name, style = MaterialTheme.typography.titleSmall)
                Text("${formatBytes(e.size)} · ${formatDate(e.addedAt)}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeoButton("Pulihkan", { vm.restore(e) }, Modifier.fillMaxWidth(), color = c.mint, enabled = busy == null)
                    NeoButton("Ekspor salinan", { vm.exporting = e; vm.pickingSince = System.currentTimeMillis(); export.launch(e.name) },
                        Modifier.fillMaxWidth(), color = c.surface, enabled = busy == null)
                    NeoButton("Hapus permanen", { confirmDelete = e }, Modifier.fillMaxWidth(), color = c.red, enabled = busy == null)
                }
            }
        }
    }
    confirmDelete?.let { e ->
        NeoDialog(
            onDismissRequest = { confirmDelete = null },
            title = "Hapus permanen?",
            confirmText = "Hapus",
            onConfirm = { confirmDelete = null; vm.delete(e) },
        ) { Text("${e.name} tidak bisa dikembalikan.", style = MaterialTheme.typography.bodyMedium) }
    }
}
