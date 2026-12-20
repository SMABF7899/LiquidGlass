package com.liquidglass.engine

class Raster(
    val width: Int,
    val height: Int,
    val data: FloatArray = FloatArray(width * height * 4),
) {
    init {
        require(width > 0 && height > 0) { "Raster must not be empty" }
        require(data.size == width * height * 4) { "Raster data size mismatch" }
    }

    fun sample(x: Float, y: Float, channel: Int): Float {
        val cx = x.coerceIn(0f, (width - 1).toFloat())
        val cy = y.coerceIn(0f, (height - 1).toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = minOf(x0 + 1, width - 1)
        val y1 = minOf(y0 + 1, height - 1)
        val fx = cx - x0
        val fy = cy - y0
        val i00 = (y0 * width + x0) * 4 + channel
        val i10 = (y0 * width + x1) * 4 + channel
        val i01 = (y1 * width + x0) * 4 + channel
        val i11 = (y1 * width + x1) * 4 + channel
        val top = data[i00] + (data[i10] - data[i00]) * fx
        val bottom = data[i01] + (data[i11] - data[i01]) * fx
        return top + (bottom - top) * fy
    }

    fun meanAlpha(): Float {
        var sum = 0.0
        var i = 3
        while (i < data.size) {
            sum += data[i]
            i += 4
        }
        return (sum / (width * height)).toFloat()
    }

    fun copy(): Raster = Raster(width, height, data.copyOf())

    fun toStraightArgb(): IntArray {
        val out = IntArray(width * height)
        for (p in out.indices) {
            val o = p * 4
            val a = data[o + 3].coerceIn(0f, 1f)
            if (a <= 1e-6f) {
                out[p] = 0
                continue
            }
            val r = (data[o] / a).coerceIn(0f, 1f)
            val g = (data[o + 1] / a).coerceIn(0f, 1f)
            val b = (data[o + 2] / a).coerceIn(0f, 1f)
            out[p] = (toByte(a) shl 24) or (toByte(r) shl 16) or (toByte(g) shl 8) or toByte(b)
        }
        return out
    }

    private fun toByte(v: Float): Int = (v * 255f + 0.5f).toInt().coerceIn(0, 255)

    companion object {
        fun fromStraightArgb(pixels: IntArray, width: Int, height: Int): Raster {
            require(pixels.size == width * height) { "Pixel count mismatch" }
            val raster = Raster(width, height)
            val d = raster.data
            for (p in pixels.indices) {
                val c = pixels[p]
                val a = (c ushr 24) / 255f
                val o = p * 4
                d[o] = ((c shr 16) and 0xFF) / 255f * a
                d[o + 1] = ((c shr 8) and 0xFF) / 255f * a
                d[o + 2] = (c and 0xFF) / 255f * a
                d[o + 3] = a
            }
            return raster
        }
    }
}
