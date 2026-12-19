package com.cleanguard.app.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.os.Environment
import androidx.annotation.OptIn
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object PhotoCodec {
    /** Decode dengan orientasi EXIF diterapkan; [maxSide] membatasi sisi terpanjang. Hasil tanpa metadata. */
    fun load(path: String, maxSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        check(longest > 0) { "Gambar tidak bisa dibaca." }
        var sample = 1
        while (longest / (sample * 2) >= maxSide) sample *= 2
        var bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("Gambar tidak bisa didekode.")
        val exif = ExifInterface(path)
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
        val m = Matrix().apply {
            postScale(scale, scale)
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        if (!m.isIdentity) {
            val turned = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (turned !== bmp) bmp.recycle()
            bmp = turned
        }
        return bmp
    }

    fun saveJpeg(bmp: Bitmap, target: File, quality: Int) {
        target.outputStream().use { check(bmp.compress(Bitmap.CompressFormat.JPEG, quality, it)) { "Gagal menyimpan." } }
    }

    fun compress(path: String, quality: Int, maxSide: Int): File {
        val name = File(path).nameWithoutExtension + "_kompres.jpg"
        val out = MediaQueries.outputFile(Environment.DIRECTORY_PICTURES, name)
        val bmp = load(path, maxSide)
        try {
            saveJpeg(bmp, out, quality)
        } catch (e: Throwable) {
            out.delete()
            throw e
        } finally {
            bmp.recycle()
        }
        return out
    }
}

object VideoCodec {
    /** Harus dipanggil dari coroutine; Transformer dijalankan di main looper, encoding di thread Media3. */
    @OptIn(UnstableApi::class)
    suspend fun compress(ctx: Context, path: String, height: Int, bitrate: Int, onProgress: (Int) -> Unit): File {
        val temp = File(ctx.cacheDir, "video_${System.nanoTime()}.mp4")
        try {
            // Tinggi asli, agar video kecil tidak diperbesar.
            val sourceHeight = withContext(Dispatchers.IO) {
                val r = MediaMetadataRetriever()
                try {
                    r.setDataSource(path)
                    val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val turn = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    if (turn == 90 || turn == 270) w else h
                } finally {
                    r.release()
                }
            }
            withContext(Dispatchers.Main) {
                var active: Transformer? = null
                val progress = launch {
                    val holder = ProgressHolder()
                    while (isActive) {
                        delay(250)
                        if (active?.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
                    }
                }
                suspendCancellableCoroutine { cont ->
                    val transformer = Transformer.Builder(ctx)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setEncoderFactory(
                            DefaultEncoderFactory.Builder(ctx)
                                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build())
                                .build(),
                        )
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) = cont.resume(Unit)
                            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) =
                                cont.resumeWithException(exportException)
                        })
                        .build()
                    val builder = EditedMediaItem.Builder(MediaItem.fromUri(android.net.Uri.fromFile(File(path))))
                    if (sourceHeight > height) {
                        builder.setEffects(Effects(emptyList(), listOf(Presentation.createForHeight(height))))
                    }
                    active = transformer
                    cont.invokeOnCancellation {
                        android.os.Handler(android.os.Looper.getMainLooper()).post { transformer.cancel() }
                    }
                    transformer.start(builder.build(), temp.absolutePath)
                }
                progress.cancel()
            }
            return withContext(Dispatchers.IO) {
                val out = MediaQueries.outputFile(Environment.DIRECTORY_MOVIES, File(path).nameWithoutExtension + "_kompres.mp4")
                temp.copyTo(out)
                out
            }
        } finally {
            temp.delete()
        }
    }
}
