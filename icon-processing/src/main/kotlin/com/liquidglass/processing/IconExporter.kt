package com.liquidglass.processing

import com.liquidglass.core.AppEntry
import com.liquidglass.core.ImageFormat
import com.liquidglass.engine.GlassParams
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class IconExporter(private val processor: GlassIconProcessor) {

    suspend fun exportImages(
        apps: List<AppEntry>,
        params: GlassParams,
        format: ImageFormat,
        out: OutputStream,
        size: Int = EXPORT_SIZE,
    ): Int {
        var written = 0
        ZipOutputStream(out).use { zip ->
            for (app in apps) {
                val bitmap = processor.glass(app, params, size, persist = true) ?: continue
                val bytes = processor.encode(bitmap, format)
                zip.putNextEntry(ZipEntry("${app.packageName}.${format.extension}"))
                zip.write(bytes)
                zip.closeEntry()
                written++
            }
        }
        return written
    }

    suspend fun exportIconPack(
        apps: List<AppEntry>,
        params: GlassParams,
        packageId: String,
        label: String,
        out: OutputStream,
        size: Int = EXPORT_SIZE,
    ): Int {
        val icons = ArrayList<PackIcon>(apps.size)
        for (app in apps) {
            val bitmap = processor.glass(app, params, size, persist = true) ?: continue
            icons += PackIcon(app.packageName, app.activityName, processor.encode(bitmap, ImageFormat.PNG))
        }
        IconPackProject.write(out, packageId, label, icons)
        return icons.size
    }

    companion object {
        const val EXPORT_SIZE = 256
    }
}
