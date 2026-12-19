package com.cleanguard.app.tools

import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.cleanguard.app.model.FileEntry
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

data class MediaItem(val uri: Uri, val file: FileEntry)

/** Kueri MediaStore. Membutuhkan akses file yang sudah diberikan. Panggil di Dispatchers.IO. */
object MediaQueries {
    @Suppress("DEPRECATION") // DATA dipakai karena aplikasi punya akses semua file
    fun query(ctx: Context, collection: Uri, limit: Int = Int.MAX_VALUE, largestFirst: Boolean = false): List<MediaItem> {
        val cols = arrayOf(
            MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED,
        )
        val order = if (largestFirst) MediaStore.MediaColumns.SIZE + " DESC" else MediaStore.MediaColumns.DATE_MODIFIED + " DESC"
        val out = ArrayList<MediaItem>()
        ctx.contentResolver.query(collection, cols, null, null, order)?.use { c ->
            while (out.size < limit && c.moveToNext()) {
                val path = c.getString(1) ?: continue
                val size = c.getLong(2)
                if (size <= 0) continue
                out += MediaItem(ContentUris.withAppendedId(collection, c.getLong(0)), FileEntry(path, size, c.getLong(3) * 1000))
            }
        }
        return out
    }

    fun images(ctx: Context, limit: Int = Int.MAX_VALUE, largest: Boolean = false) =
        query(ctx, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, limit, largest)

    fun videos(ctx: Context, limit: Int = Int.MAX_VALUE, largest: Boolean = false) =
        query(ctx, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, limit, largest)

    /** File keluaran di Pictures/CleanGuard, Movies/CleanGuard, atau Download/CleanGuard; tidak menimpa. */
    fun outputFile(directory: String, name: String): File {
        val dir = File(Environment.getExternalStoragePublicDirectory(directory), "CleanGuard")
        check(dir.isDirectory || dir.mkdirs()) { "Folder keluaran tidak bisa dibuat (cek izin akses file)." }
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        var f = File(dir, name)
        var i = 1
        while (f.exists()) f = File(dir, "$base ($i).$ext").also { i++ }
        return f
    }

    /** Daftarkan ke MediaStore dan kembalikan URI yang bisa dibagikan. */
    suspend fun publish(ctx: Context, file: File): Uri? = suspendCancellableCoroutine { cont ->
        MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), null) { _, uri -> cont.resume(uri) }
    }
}
