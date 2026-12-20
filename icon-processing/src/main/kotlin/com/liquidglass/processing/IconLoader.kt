package com.liquidglass.processing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.liquidglass.engine.Raster
import kotlin.math.roundToInt

class IconLoader(context: Context) {

    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    fun loadBitmap(packageName: String, size: Int): Bitmap? = try {
        val drawable = packageManager.getApplicationIcon(packageName)
        render(drawable, size)
    } catch (e: Exception) {
        null
    }

    fun loadRaster(packageName: String, size: Int): Raster? {
        val bitmap = loadBitmap(packageName, size) ?: return null
        val raster = bitmap.toRaster()
        bitmap.recycle()
        return raster
    }

    private fun render(source: Drawable, size: Int): Bitmap {
        val drawable = source.constantState?.newDrawable(appContext.resources)?.mutate() ?: source
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (drawable is AdaptiveIconDrawable) {
            val full = (size * ADAPTIVE_CANVAS / ADAPTIVE_VISIBLE).roundToInt()
            val offset = (full - size) / 2f
            canvas.save()
            canvas.translate(-offset, -offset)
            drawable.background?.let {
                it.setBounds(0, 0, full, full)
                it.draw(canvas)
            }
            drawable.foreground?.let {
                it.setBounds(0, 0, full, full)
                it.draw(canvas)
            }
            canvas.restore()
        } else {
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
        }
        return bitmap
    }

    private companion object {
        const val ADAPTIVE_CANVAS = 108f
        const val ADAPTIVE_VISIBLE = 72f
    }
}
