package com.cleanguard.app.data.scan

import android.os.Environment
import com.cleanguard.app.model.FileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

class StorageIndex(val files: List<FileEntry>, val emptyDirs: List<String>, val createdAt: Long)

/** Satu kali penelusuran penyimpanan bersama; hasilnya dipakai ulang oleh semua fitur pembersih. */
object StorageIndexer {
    fun root(): File = Environment.getExternalStorageDirectory()

    suspend fun build(onProgress: (Int) -> Unit): StorageIndex = withContext(Dispatchers.IO) {
        val root = root()
        val rootPath = root.absolutePath
        val androidDir = File(root, "Android").absolutePath
        val files = ArrayList<FileEntry>(50_000)
        val empties = ArrayList<String>()
        val stack = kotlin.collections.ArrayDeque<File>()
        stack.add(root)
        var n = 0
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            // Folder kosong di kedalaman 1 (DCIM, Download, dst.) dibiarkan: itu folder standar.
            if (children.isEmpty() && dir.absolutePath != rootPath && dir.parentFile?.absolutePath != rootPath) {
                empties.add(dir.absolutePath)
            }
            for (f in children) {
                if (f.isDirectory) {
                    if (f.absolutePath != androidDir) stack.add(f)
                } else {
                    files.add(FileEntry(f.absolutePath, f.length(), f.lastModified()))
                    n++
                    if (n % 1000 == 0) {
                        ensureActive()
                        onProgress(n)
                    }
                }
            }
        }
        onProgress(n)
        StorageIndex(files, empties, System.currentTimeMillis())
    }
}
