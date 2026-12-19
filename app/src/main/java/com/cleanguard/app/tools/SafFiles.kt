package com.cleanguard.app.tools

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.cleanguard.app.tools.core.ZipGuard
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class SafEntry(val tree: Uri, val docId: String, val name: String, val mime: String, val size: Long, val modified: Long) {
    val isDir get() = mime == Document.MIME_TYPE_DIR
    val uri: Uri get() = DocumentsContract.buildDocumentUriUsingTree(tree, docId)
}

/** Operasi SAF. Semua fungsi memblokir; panggil di Dispatchers.IO. */
class SafFiles(private val ctx: Context) {
    private val resolver get() = ctx.contentResolver

    fun list(tree: Uri, parentId: String): List<SafEntry> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val cols = arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED,
        )
        val out = ArrayList<SafEntry>()
        resolver.query(children, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                out += SafEntry(tree, c.getString(0), c.getString(1) ?: "?", c.getString(2) ?: "", c.getLong(3), c.getLong(4))
            }
        }
        return out.sortedWith(compareByDescending<SafEntry> { it.isDir }.thenBy { it.name.lowercase() })
    }

    private fun create(tree: Uri, parentId: String, mime: String, name: String): SafEntry {
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, parentId)
        val uri = DocumentsContract.createDocument(resolver, parent, mime, name) ?: error("Tidak bisa membuat $name")
        return SafEntry(tree, DocumentsContract.getDocumentId(uri), name, mime, 0, 0)
    }

    fun rename(e: SafEntry, name: String) {
        require(name.isNotBlank() && '/' !in name) { "Nama tidak valid." }
        check(DocumentsContract.renameDocument(resolver, e.uri, name) != null) { "Gagal mengganti nama." }
    }

    fun deleteEmptyDir(e: SafEntry) {
        check(list(e.tree, e.docId).isEmpty()) { "Folder tidak kosong." }
        check(DocumentsContract.deleteDocument(resolver, e.uri)) { "Gagal menghapus." }
    }

    fun copy(source: SafEntry, tree: Uri, parentId: String) {
        if (source.isDir) {
            require(!(source.tree == tree && (parentId == source.docId || parentId.startsWith(source.docId + "/")))) {
                "Tidak bisa menyalin folder ke dalam dirinya sendiri."
            }
            val children = list(source.tree, source.docId)
            val dir = create(tree, parentId, Document.MIME_TYPE_DIR, source.name)
            children.forEach { copy(it, tree, dir.docId) }
        } else {
            val file = create(tree, parentId, source.mime.ifEmpty { "application/octet-stream" }, source.name)
            try {
                resolver.openInputStream(source.uri)!!.use { input ->
                    resolver.openOutputStream(file.uri)!!.use { input.copyTo(it) }
                }
            } catch (e: Exception) {
                runCatching { DocumentsContract.deleteDocument(resolver, file.uri) }
                throw e
            }
        }
    }

    /** Asli dihapus hanya setelah seluruh salinan berhasil. */
    fun move(source: SafEntry, tree: Uri, parentId: String) {
        copy(source, tree, parentId)
        check(DocumentsContract.deleteDocument(resolver, source.uri)) { "Tersalin, tetapi asli tidak bisa dihapus." }
    }

    fun zip(items: List<SafEntry>, tree: Uri, parentId: String, name: String) {
        val target = create(tree, parentId, "application/zip", name)
        fun add(zip: ZipOutputStream, e: SafEntry, path: String) {
            if (e.docId == target.docId) return
            if (e.isDir) {
                zip.putNextEntry(ZipEntry("$path/")); zip.closeEntry()
                list(e.tree, e.docId).forEach { add(zip, it, "$path/${it.name}") }
            } else {
                zip.putNextEntry(ZipEntry(path))
                resolver.openInputStream(e.uri)!!.use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        try {
            ZipOutputStream(resolver.openOutputStream(target.uri)!!.buffered()).use { z -> items.forEach { add(z, it, it.name) } }
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, target.uri) }
            throw e
        }
    }

    /** Ekstrak ke subfolder baru. Entri berbahaya dilewati; dibatasi 10.000 entri dan 2 GB. Mengembalikan jumlah dilewati. */
    fun unzip(archive: SafEntry, parentId: String): Int {
        val root = create(archive.tree, parentId, Document.MIME_TYPE_DIR, archive.name.substringBeforeLast('.'))
        val dirs = HashMap<String, String>()
        var skipped = 0
        var count = 0
        var total = 0L
        val buf = ByteArray(32 * 1024)
        ZipInputStream(resolver.openInputStream(archive.uri)!!.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                check(++count <= 10_000) { "Terlalu banyak entri." }
                val parts = ZipGuard.safeSegments(entry.name)
                if (parts == null) { skipped++; continue }
                var parent = root.docId
                var path = ""
                val folders = if (entry.isDirectory) parts else parts.dropLast(1)
                for (p in folders) {
                    path += "/$p"
                    parent = dirs.getOrPut(path) { create(archive.tree, parent, Document.MIME_TYPE_DIR, p).docId }
                }
                if (entry.isDirectory) continue
                val file = create(archive.tree, parent, "application/octet-stream", parts.last())
                resolver.openOutputStream(file.uri)!!.use { out ->
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        total += n
                        check(total <= 2_000_000_000L) { "Isi arsip melebihi 2 GB." }
                        out.write(buf, 0, n)
                    }
                }
            }
        }
        check(count > 0) { "Arsip kosong atau bukan ZIP." }
        return skipped
    }
}
