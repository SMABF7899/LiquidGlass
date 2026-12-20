package com.liquidglass.processing

import android.graphics.Bitmap
import com.liquidglass.engine.Raster

internal fun Bitmap.toRaster(): Raster {
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    return Raster.fromStraightArgb(pixels, width, height)
}

internal fun Raster.toBitmap(): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(toStraightArgb(), 0, width, 0, 0, width, height)
    return bitmap
}
