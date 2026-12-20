package com.liquidglass.engine

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal object Blur {
    fun gaussian(source: FloatArray, width: Int, height: Int, sigma: Float): FloatArray {
        var a = source.copyOf()
        var b = FloatArray(source.size)
        val radii = boxRadii(sigma)
        for (r in radii) {
            if (r <= 0) continue
            for (y in 0 until height) {
                for (c in 0 until 4) {
                    boxLine(a, b, (y * width) * 4 + c, 4, width, r)
                }
            }
            for (x in 0 until width) {
                for (c in 0 until 4) {
                    boxLine(b, a, x * 4 + c, width * 4, height, r)
                }
            }
        }
        return a
    }

    private fun boxRadii(sigma: Float): IntArray {
        val n = 3
        val s2 = sigma * sigma
        val ideal = sqrt(12f * s2 / n + 1f)
        var lower = floor(ideal).toInt()
        if (lower % 2 == 0) lower--
        if (lower < 1) lower = 1
        val upper = lower + 2
        val mIdeal = (12f * s2 - n * lower * lower - 4f * n * lower - 3f * n) / (-4f * lower - 4f)
        val m = mIdeal.roundToInt()
        return IntArray(n) { i ->
            val size = if (i < m) lower else upper
            (size - 1) / 2
        }
    }

    private fun boxLine(src: FloatArray, dst: FloatArray, start: Int, stride: Int, length: Int, r: Int) {
        val inv = 1f / (2 * r + 1)
        var acc = 0f
        for (i in -r..r) {
            acc += src[start + i.coerceIn(0, length - 1) * stride]
        }
        for (i in 0 until length) {
            dst[start + i * stride] = acc * inv
            val add = (i + r + 1).coerceAtMost(length - 1)
            val sub = (i - r).coerceAtLeast(0)
            acc += src[start + add * stride] - src[start + sub * stride]
        }
    }
}
