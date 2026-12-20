package com.liquidglass.engine

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal class Geometry(val size: Int, cornerFraction: Float) {
    val distance = FloatArray(size * size)
    val normalX = FloatArray(size * size)
    val normalY = FloatArray(size * size)
    val coverage = FloatArray(size * size)

    init {
        val n = size.toFloat()
        val half = n / 2f - 1f
        val r = cornerFraction * n
        val inner = half - r
        for (y in 0 until size) {
            for (x in 0 until size) {
                val px = x + 0.5f - n / 2f
                val py = y + 0.5f - n / 2f
                val qx = abs(px) - inner
                val qy = abs(py) - inner
                val ox = max(qx, 0f)
                val oy = max(qy, 0f)
                val outside = sqrt(ox * ox + oy * oy)
                val d = outside + min(max(qx, qy), 0f) - r
                val sx = if (px >= 0f) 1f else -1f
                val sy = if (py >= 0f) 1f else -1f
                val i = y * size + x
                distance[i] = d
                coverage[i] = (0.5f - d).coerceIn(0f, 1f)
                if (qx > 0f && qy > 0f) {
                    val safe = max(outside, 1e-6f)
                    normalX[i] = sx * qx / safe
                    normalY[i] = sy * qy / safe
                } else if (qx > qy) {
                    normalX[i] = sx
                    normalY[i] = 0f
                } else {
                    normalX[i] = 0f
                    normalY[i] = sy
                }
            }
        }
    }
}

internal object GeometryCache {
    private const val MAX_ENTRIES = 6
    private val entries = ConcurrentHashMap<Long, Geometry>()

    fun get(size: Int, cornerFraction: Float): Geometry {
        val key = (size.toLong() shl 20) or (cornerFraction * 10000f).roundToInt().toLong()
        entries[key]?.let { return it }
        if (entries.size >= MAX_ENTRIES) entries.clear()
        val created = Geometry(size, cornerFraction)
        entries[key] = created
        return created
    }
}
