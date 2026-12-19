package com.cleanguard.app.tools

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.cleanguard.app.data.db.VaultDao
import com.cleanguard.app.data.db.VaultEntry
import com.cleanguard.app.tools.core.VaultCrypto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VaultRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val dao: VaultDao,
) {
    val entries: Flow<List<VaultEntry>> = dao.observe()

    private fun dir() = File(ctx.filesDir, "vault").apply { mkdirs() }

    /** Kunci tidak bisa diekspor. Gerbang biometrik/PIN ada di layar brankas. */
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        check(dir().list().isNullOrEmpty()) { "Kunci brankas hilang; file lama tidak bisa dibuka." }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run { init(spec); generateKey() }
    }

    /** true bila asli berhasil dihapus; false berarti salinan asli masih ada. */
    suspend fun add(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        var name = "berkas"
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        val target = File(dir(), "${System.nanoTime()}.cgv")
        val size: Long
        try {
            val key = key()
            size = ctx.contentResolver.openInputStream(uri)!!.use { input ->
                target.outputStream().buffered().use { VaultCrypto.encrypt(key, input, it) }
            }
            // Verifikasi penuh sebelum menyentuh file asli.
            val check = target.inputStream().buffered().use { VaultCrypto.decrypt(key, it, NullOutput) }
            check(check == size) { "Verifikasi gagal." }
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        dao.insert(VaultEntry(name = name, storedName = target.name, size = size, addedAt = System.currentTimeMillis()))
        runCatching { DocumentsContract.deleteDocument(ctx.contentResolver, uri) }.getOrDefault(false)
    }

    private fun decryptTo(e: VaultEntry, out: OutputStream) {
        File(dir(), e.storedName).inputStream().buffered().use { VaultCrypto.decrypt(key(), it, out) }
    }

    /** Salinan didekripsi ke lokasi pilihan pengguna; isi brankas tetap ada. */
    suspend fun export(e: VaultEntry, target: Uri) = withContext(Dispatchers.IO) {
        try {
            ctx.contentResolver.openOutputStream(target)!!.use { decryptTo(e, it) }
        } catch (ex: Exception) {
            runCatching { DocumentsContract.deleteDocument(ctx.contentResolver, target) }
            throw ex
        }
    }

    /** Pulihkan ke Download/CleanGuard lalu keluarkan dari brankas. */
    suspend fun restore(e: VaultEntry): String = withContext(Dispatchers.IO) {
        val out = MediaQueries.outputFile(Environment.DIRECTORY_DOWNLOADS, e.name.replace('/', '_'))
        try {
            out.outputStream().use { decryptTo(e, it) }
        } catch (ex: Exception) {
            out.delete()
            throw ex
        }
        MediaQueries.publish(ctx, out)
        delete(e)
        out.absolutePath
    }

    suspend fun delete(e: VaultEntry) = withContext(Dispatchers.IO) {
        File(dir(), e.storedName).delete()
        dao.delete(e.id)
    }

    private object NullOutput : OutputStream() {
        override fun write(b: Int) {}
        override fun write(b: ByteArray, off: Int, len: Int) {}
    }

    private companion object { const val ALIAS = "cleanguard_vault" }
}
