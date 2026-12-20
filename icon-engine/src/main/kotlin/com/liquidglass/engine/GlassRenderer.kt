package com.liquidglass.engine

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class GlassRenderer {

    fun render(source: Raster, params: GlassParams = GlassParams.Default): Raster {
        require(source.width == source.height) { "Icon raster must be square" }
        val p = params.sanitized()
        val n = source.width
        val nf = n.toFloat()
        val k = p.intensity

        val prepared = prepare(source)
        val base = composeOnPlate(prepared, n)
        val geometry = GeometryCache.get(n, p.cornerRadius)
        val sigma = max(0.5f, p.blur * k * 0.045f * nf)
        val frosted = Blur.gaussian(base.data, n, n, sigma)

        val theta = Math.toRadians(p.lightAngleDegrees.toDouble())
        val lx = sin(theta).toFloat()
        val ly = (-cos(theta)).toFloat()
        val bevel = 0.11f * nf
        val hl = p.highlight * k
        val ta = p.transparency * k
        val dispScale = p.refraction * k * 0.09f * nf
        val glowWidth = 0.018f * nf
        val bodyWidth = 0.07f * nf
        val out = Raster(n, n)
        val o = out.data

        for (y in 0 until n) {
            for (x in 0 until n) {
                val i = y * n + x
                val d = geometry.distance[i]
                val nx = geometry.normalX[i]
                val ny = geometry.normalY[i]
                val mask = geometry.coverage[i]
                val xf = x.toFloat()
                val yf = y.toFloat()

                val depth = (-d / bevel).coerceIn(0f, 1f)
                val inv = 1f - depth
                val disp = dispScale * inv.pow(2.2f)

                val sr = base.sample(xf - nx * disp * 0.94f, yf - ny * disp * 0.94f, 0)
                val gx = xf - nx * disp
                val gy = yf - ny * disp
                val sg = base.sample(gx, gy, 1)
                val sa = base.sample(gx, gy, 3)
                val sb = base.sample(xf - nx * disp * 1.06f, yf - ny * disp * 1.06f, 2)

                val frost = (p.blur * k * 0.9f * inv.pow(1.4f)).coerceIn(0f, 1f)
                val q = i * 4
                var r = sr * (1f - frost) + frosted[q] * frost
                var g = sg * (1f - frost) + frosted[q + 1] * frost
                var b = sb * (1f - frost) + frosted[q + 2] * frost
                var a = sa * (1f - frost) + frosted[q + 3] * frost

                val plateAlpha = 1f - ta * 0.55f * (0.35f + 0.65f * inv)
                a *= plateAlpha
                r *= plateAlpha
                g *= plateAlpha
                b *= plateAlpha

                val ndl = nx * lx + ny * ly
                val inside = max(-d, 0f)
                val rimBand = exp(-inside / glowWidth)
                val bodyBand = exp(-inside / bodyWidth)
                val facing = ndl.coerceIn(0f, 1f)
                val away = (-ndl).coerceIn(0f, 1f)

                val shade = 1f - 0.30f * k * away * bodyBand
                r *= shade
                g *= shade
                b *= shade

                var add = 0f
                add += hl * 1.35f * facing.pow(3) * rimBand
                add += hl * 0.50f * away.pow(3) * rimBand
                add += hl * (0.10f + 0.22f * facing) * bodyBand

                val px = xf + 0.5f - nf / 2f
                val py = yf + 0.5f - nf / 2f
                val u = (px * -ly + py * lx) / nf
                val v = (px * lx + py * ly) / nf
                val gloss = 1f - sqrt((u / 0.46f) * (u / 0.46f) + ((v - 0.30f) / 0.20f) * ((v - 0.30f) / 0.20f))
                add += hl * 0.34f * smoothStep(0f, 1f, gloss)

                val stroke = smoothStep(1.6f, 0f, inside) * (0.30f + 0.70f * (ndl * 0.5f + 0.5f).coerceIn(0f, 1f))
                add += k * 0.30f * stroke

                add = min(max(add, 0f), 1f) * mask
                r = r * mask
                g = g * mask
                b = b * mask
                r += add * (1f - r)
                g += add * (1f - g)
                b += add * (1f - b)
                a = max(a * mask, add)

                o[q] = min(r, a)
                o[q + 1] = min(g, a)
                o[q + 2] = min(b, a)
                o[q + 3] = a
            }
        }
        return out
    }

    private class Prepared(val content: Raster, val plateColor: FloatArray?)

    private fun prepare(source: Raster): Prepared {
        if (source.meanAlpha() >= FULL_BLEED_THRESHOLD) return Prepared(source, null)
        val fitted = fitCentered(source, GLYPH_SCALE)
        var sr = 0.0
        var sg = 0.0
        var sb = 0.0
        var sa = 0.0
        val d = fitted.data
        var i = 0
        while (i < d.size) {
            sr += d[i]
            sg += d[i + 1]
            sb += d[i + 2]
            sa += d[i + 3]
            i += 4
        }
        val average = if (sa < 1e-6) {
            floatArrayOf(0.5f, 0.5f, 0.5f)
        } else {
            floatArrayOf((sr / sa).toFloat(), (sg / sa).toFloat(), (sb / sa).toFloat())
        }
        val plate = FloatArray(3) { c -> (average[c] * 0.55f + 0.12f).coerceIn(0f, 1f) }
        return Prepared(fitted, plate)
    }

    private fun fitCentered(source: Raster, scale: Float): Raster {
        val n = source.width
        val out = Raster(n, n)
        val offset = n * (1f - scale) / 2f
        val taps = floatArrayOf(-0.25f, 0.25f)
        val limit = n - 0.5f
        for (y in 0 until n) {
            for (x in 0 until n) {
                var r = 0f
                var g = 0f
                var b = 0f
                var a = 0f
                for (ty in taps) {
                    for (tx in taps) {
                        val sx = (x + tx - offset) / scale
                        val sy = (y + ty - offset) / scale
                        if (sx < -0.5f || sx > limit || sy < -0.5f || sy > limit) continue
                        r += source.sample(sx, sy, 0)
                        g += source.sample(sx, sy, 1)
                        b += source.sample(sx, sy, 2)
                        a += source.sample(sx, sy, 3)
                    }
                }
                val q = (y * n + x) * 4
                out.data[q] = r / 4f
                out.data[q + 1] = g / 4f
                out.data[q + 2] = b / 4f
                out.data[q + 3] = a / 4f
            }
        }
        return out
    }

    private fun composeOnPlate(prepared: Prepared, n: Int): Raster {
        val plate = prepared.plateColor ?: return prepared.content
        val out = Raster(n, n)
        val c = prepared.content.data
        val nf = n.toFloat()
        for (y in 0 until n) {
            for (x in 0 until n) {
                val px = x + 0.5f - nf / 2f
                val py = y + 0.5f - nf / 2f
                val shade = 0.85f + 0.30f * smoothStep(-1f, 1f, -(px + py) / nf)
                val q = (y * n + x) * 4
                val through = 1f - c[q + 3]
                out.data[q] = c[q] + plate[0] * shade * through
                out.data[q + 1] = c[q + 1] + plate[1] * shade * through
                out.data[q + 2] = c[q + 2] + plate[2] * shade * through
                out.data[q + 3] = c[q + 3] + through
            }
        }
        return out
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private companion object {
        const val FULL_BLEED_THRESHOLD = 0.97f
        const val GLYPH_SCALE = 0.70f
    }
}
