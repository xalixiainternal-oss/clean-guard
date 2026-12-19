package com.cleanguard.app.data.scan

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.cleanguard.app.model.FileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class SimilarGroup(val id: String, val files: List<FileEntry>)
data class BlurPhoto(val file: FileEntry, val sharpness: Double)
data class PhotoReport(val similar: List<SimilarGroup>, val blurry: List<BlurPhoto>, val analyzed: Int)

/**
 * Foto mirip (perceptual hash dHash 64-bit, jarak Hamming) dan foto buram
 * (varian Laplacian). Keduanya heuristik; pengguna yang memutuskan.
 */
object PhotoAnalyzer {
    private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp")
    const val MAX_PHOTOS = 2500
    const val HAMMING_MAX = 6
    /** Makin kecil = makin buram. Dihitung pada gambar 160 px lebar; sesuaikan bila perlu. */
    const val BLUR_THRESHOLD = 40.0

    suspend fun analyze(index: StorageIndex, onProgress: (done: Int, total: Int) -> Unit): PhotoReport =
        withContext(Dispatchers.IO) {
            val photos = index.files
                .filter { it.ext in IMAGE_EXT && it.size >= 30_000 && !it.path.contains("/.thumbnails/") && !it.name.startsWith(".") }
                .sortedByDescending { it.modified }
                .take(MAX_PHOTOS)
            val hashes = LongArray(photos.size)
            val ok = BooleanArray(photos.size)
            val blur = ArrayList<BlurPhoto>()

            photos.forEachIndexed { i, f ->
                ensureActive()
                val bmp = decode(f.path, 256)
                if (bmp != null) {
                    hashes[i] = dHash(bmp)
                    ok[i] = true
                    if (!f.path.contains("screenshot", ignoreCase = true)) {
                        val s = sharpness(bmp)
                        if (s < BLUR_THRESHOLD) blur += BlurPhoto(f, s)
                    }
                    bmp.recycle()
                }
                if (i % 25 == 0) onProgress(i, photos.size)
            }
            onProgress(photos.size, photos.size)

            // union-find untuk mengelompokkan foto mirip
            val parent = IntArray(photos.size) { it }
            fun find(x: Int): Int { var r = x; while (parent[r] != r) { parent[r] = parent[parent[r]]; r = parent[r] }; return r }
            for (i in photos.indices) {
                if (!ok[i]) continue
                for (j in i + 1 until photos.size) {
                    if (ok[j] && java.lang.Long.bitCount(hashes[i] xor hashes[j]) <= HAMMING_MAX) {
                        parent[find(j)] = find(i)
                    }
                }
                if (i % 100 == 0) ensureActive()
            }
            val groups = photos.indices.filter { ok[it] }.groupBy { find(it) }.values
                .filter { it.size > 1 }
                .map { idxs -> idxs.map { photos[it] }.sortedBy { it.modified } }
                .map { SimilarGroup(it.first().path, it) }
                .sortedByDescending { g -> g.files.sumOf { it.size } }
            PhotoReport(groups, blur.sortedBy { it.sharpness }, photos.size)
        }

    private fun decode(path: String, target: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        var s = 1
        while (o.outWidth / (s * 2) >= target && o.outHeight / (s * 2) >= target) s *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
            inSampleSize = s
            inPreferredConfig = Bitmap.Config.RGB_565
        })
    }

    private fun lum(p: Int): Int = (((p shr 16) and 0xFF) * 299 + ((p shr 8) and 0xFF) * 587 + (p and 0xFF) * 114) / 1000

    private fun dHash(src: Bitmap): Long {
        val b = Bitmap.createScaledBitmap(src, 9, 8, true)
        val px = IntArray(72)
        b.getPixels(px, 0, 9, 0, 0, 9, 8)
        if (b !== src) b.recycle()
        var h = 0L
        for (y in 0 until 8) for (x in 0 until 8) {
            h = (h shl 1) or (if (lum(px[y * 9 + x]) > lum(px[y * 9 + x + 1])) 1L else 0L)
        }
        return h
    }

    /** Varian Laplacian (kernel 4-tetangga) pada versi abu-abu 160 px. */
    private fun sharpness(src: Bitmap): Double {
        val w = 160
        val h = (w * src.height / src.width.toDouble()).toInt().coerceAtLeast(16)
        val b = Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        if (b !== src) b.recycle()
        val g = IntArray(w * h) { lum(px[it]) }
        var sum = 0.0
        var sumSq = 0.0
        var n = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val v = -4 * g[y * w + x] + g[(y - 1) * w + x] + g[(y + 1) * w + x] + g[y * w + x - 1] + g[y * w + x + 1]
            sum += v; sumSq += v.toDouble() * v; n++
        }
        val mean = sum / n
        return sumSq / n - mean * mean
    }
}
