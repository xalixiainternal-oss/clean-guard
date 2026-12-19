package com.cleanguard.app.data.quarantine

import java.io.File

object Quarantine {
    const val DAYS = 7
    const val PERIOD_MS = DAYS * 24L * 60 * 60 * 1000
    fun expiresAt(now: Long): Long = now + PERIOD_MS
}

/** Operasi berkas murni (tanpa Android) agar bisa diuji unit. */
object FileMover {
    /** Pindah dengan rename (cepat, volume sama); bila gagal salin lalu hapus asli. */
    fun move(src: File, dest: File): Boolean {
        dest.parentFile?.mkdirs()
        if (src.renameTo(dest)) return true
        return try {
            if (src.isDirectory) src.copyRecursively(dest, overwrite = false) else src.copyTo(dest, overwrite = false)
            val removed = if (src.isDirectory) src.deleteRecursively() else src.delete()
            if (!removed) { dest.deleteRecursively(); false } else true
        } catch (_: Exception) {
            dest.deleteRecursively()
            false
        }
    }

    /** Bila tujuan sudah ada, beri akhiran " (dipulihkan N)" sebelum ekstensi. */
    fun uniqueDest(f: File): File {
        if (!f.exists()) return f
        val base = f.nameWithoutExtension
        val ext = f.extension
        var i = 1
        while (true) {
            val n = File(f.parentFile, if (ext.isEmpty()) "$base (dipulihkan $i)" else "$base (dipulihkan $i).$ext")
            if (!n.exists()) return n
            i++
        }
    }
}
