package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageHelper {
    private const val MAX_DIM_PX = 1600
    private val cacheSizeKb = (Runtime.getRuntime().maxMemory() / 1024L / 10L).toInt().coerceAtLeast(4096)
    private val memoryCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int = bitmap.byteCount / 1024
    }

    fun mediaDir(context: Context): File = File(context.filesDir, "media").apply { mkdirs() }

    fun getMediaFile(context: Context, fileName: String): File {
        val safeName = File(fileName).name
        return File(mediaDir(context), safeName)
    }

    suspend fun importImageFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val sample = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_DIM_PX, MAX_DIM_PX)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val fileName = "img_${UUID.randomUUID().toString().take(10)}.jpg"
            val outFile = File(mediaDir(context), fileName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, fos)
            }
            memoryCache.put(fileName, bitmap)
            fileName
        }.getOrNull()
    }

    suspend fun saveBitmapAsPng(context: Context, bitmap: Bitmap, prefix: String = "draw"): String =
        withContext(Dispatchers.IO) {
            val fileName = "${prefix}_${UUID.randomUUID().toString().take(10)}.png"
            val outFile = File(mediaDir(context), fileName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, fos)
            }
            memoryCache.put(fileName, bitmap)
            fileName
        }

    suspend fun saveRawMediaBytes(context: Context, bytes: ByteArray, ext: String): String =
        withContext(Dispatchers.IO) {
            val cleanExt = ext.lowercase().takeIf { it in setOf("png", "jpg", "jpeg", "webp") } ?: "png"
            val fileName = "imp_${UUID.randomUUID().toString().take(10)}.$cleanExt"
            val outFile = File(mediaDir(context), fileName)
            outFile.writeBytes(bytes)
            fileName
        }

    fun saveMediaStream(context: Context, input: java.io.InputStream, ext: String): String {
        val cleanExt = ext.lowercase().takeIf { it in setOf("png", "jpg", "jpeg", "webp") } ?: "png"
        val fileName = "imp_${UUID.randomUUID().toString().take(10)}.$cleanExt"
        val outFile = File(mediaDir(context), fileName)
        val buf = ByteArray(64 * 1024)
        FileOutputStream(outFile).use { out ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
            }
        }
        return fileName
    }

    suspend fun loadBitmap(context: Context, fileName: String, reqMaxPx: Int = 1080): Bitmap? =
        withContext(Dispatchers.IO) {
            val cached = memoryCache.get(fileName)
            if (cached != null && !cached.isRecycled) return@withContext cached
            val file = getMediaFile(context, fileName)
            if (!file.exists()) return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqMaxPx, reqMaxPx)
                }
                BitmapFactory.decodeFile(file.absolutePath, opts)?.also {
                    memoryCache.put(fileName, it)
                }
            }.getOrNull()
        }

    fun loadBitmapSyncForPdf(context: Context, fileName: String, reqMaxPx: Int = 1200): Bitmap? {
        val file = getMediaFile(context, fileName)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqMaxPx, reqMaxPx)
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    private val aspectRatioCache = java.util.concurrent.ConcurrentHashMap<String, Float>()

    fun getImageAspectRatio(context: Context, fileName: String): Float? {
        aspectRatioCache[fileName]?.let { return it }
        val file = getMediaFile(context, fileName)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                (bounds.outWidth.toFloat() / bounds.outHeight.toFloat()).also {
                    aspectRatioCache[fileName] = it
                }
            } else null
        }.getOrNull()
    }

    suspend fun saveBitmapAsJpeg(context: Context, bitmap: Bitmap, prefix: String = "crop", quality: Int = 90): String =
        withContext(Dispatchers.IO) {
            val fileName = "${prefix}_${UUID.randomUUID().toString().take(10)}.jpg"
            val outFile = File(mediaDir(context), fileName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            memoryCache.put(fileName, bitmap)
            fileName
        }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
