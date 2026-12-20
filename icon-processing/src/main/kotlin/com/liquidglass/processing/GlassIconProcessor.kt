package com.liquidglass.processing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import com.liquidglass.core.AppEntry
import com.liquidglass.core.ImageFormat
import com.liquidglass.engine.GlassParams
import com.liquidglass.engine.GlassRenderer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

class GlassIconProcessor(
    private val loader: IconLoader,
    private val diskCacheDir: File,
    private val renderer: GlassRenderer = GlassRenderer(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    private val gate = Semaphore(PARALLEL_RENDERS)

    private val memory = object : LruCache<String, Bitmap>(memoryBudgetBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun original(app: AppEntry, size: Int): Bitmap? {
        val key = "o|${app.packageName}|${app.lastUpdateTime}|$size"
        memory.get(key)?.let { return it }
        val bitmap = gate.withPermit {
            withContext(dispatcher) { loader.loadBitmap(app.packageName, size) }
        } ?: return null
        memory.put(key, bitmap)
        return bitmap
    }

    suspend fun glass(app: AppEntry, params: GlassParams, size: Int, persist: Boolean): Bitmap? {
        val clean = params.sanitized()
        val key = "g|${app.packageName}|${app.lastUpdateTime}|$size|${clean.fingerprint()}"
        memory.get(key)?.let { return it }
        if (persist) {
            readDisk(key)?.let {
                memory.put(key, it)
                return it
            }
        }
        val bitmap = gate.withPermit {
            withContext(dispatcher) {
                val raster = loader.loadRaster(app.packageName, size) ?: return@withContext null
                renderer.render(raster, clean).toBitmap()
            }
        } ?: return null
        memory.put(key, bitmap)
        if (persist) {
            withContext(Dispatchers.IO) { writeDisk(key, bitmap) }
        }
        return bitmap
    }

    suspend fun encode(bitmap: Bitmap, format: ImageFormat): ByteArray = withContext(dispatcher) {
        val out = ByteArrayOutputStream(bitmap.byteCount / 4)
        bitmap.compress(compressFormat(format), 100, out)
        out.toByteArray()
    }

    fun clearMemory() {
        memory.evictAll()
    }

    fun clearDisk() {
        diskCacheDir.listFiles()?.forEach { it.delete() }
    }

    private fun compressFormat(format: ImageFormat): Bitmap.CompressFormat = when (format) {
        ImageFormat.PNG -> Bitmap.CompressFormat.PNG
        ImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSLESS
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
    }

    private fun fileFor(key: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(key.toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }
        return File(diskCacheDir, "$name.png")
    }

    private fun readDisk(key: String): Bitmap? {
        val file = fileFor(key)
        if (!file.isFile) return null
        return try {
            BitmapFactory.decodeFile(file.path)
        } catch (e: Exception) {
            null
        }
    }

    private fun writeDisk(key: String, bitmap: Bitmap) {
        try {
            diskCacheDir.mkdirs()
            trimDisk()
            fileFor(key).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (e: Exception) {
        }
    }

    private fun trimDisk() {
        val files = diskCacheDir.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= DISK_BUDGET_BYTES) return
        for (file in files.sortedBy { it.lastModified() }) {
            total -= file.length()
            file.delete()
            if (total <= DISK_BUDGET_BYTES * 3 / 4) break
        }
    }

    private companion object {
        const val PARALLEL_RENDERS = 2
        const val DISK_BUDGET_BYTES = 64L * 1024 * 1024

        fun memoryBudgetBytes(): Int {
            val max = Runtime.getRuntime().maxMemory()
            return (max / 8).coerceIn(8L * 1024 * 1024, 64L * 1024 * 1024).toInt()
        }
    }
}
