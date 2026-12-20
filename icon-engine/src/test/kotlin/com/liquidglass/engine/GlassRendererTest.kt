package com.liquidglass.engine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassRendererTest {

    private val size = 192
    private val renderer = GlassRenderer()

    private fun gradientIcon(): Raster {
        val raster = Raster(size, size)
        val d = raster.data
        for (y in 0 until size) {
            for (x in 0 until size) {
                val t = (x + y).toFloat() / (2 * size)
                val q = (y * size + x) * 4
                d[q] = 0.9f - 0.4f * t
                d[q + 1] = 0.2f + 0.1f * t
                d[q + 2] = 0.3f + 0.3f * t
                d[q + 3] = 1f
            }
        }
        val lo = size / 2 - 20
        val hi = size / 2 + 20
        for (y in lo until hi) {
            for (x in lo until hi) {
                val q = (y * size + x) * 4
                d[q] = 1f
                d[q + 1] = 1f
                d[q + 2] = 1f
            }
        }
        return raster
    }

    private fun flatIcon(value: Float): Raster {
        val raster = Raster(size, size)
        for (i in 0 until size * size) {
            raster.data[i * 4] = value
            raster.data[i * 4 + 1] = value
            raster.data[i * 4 + 2] = value
            raster.data[i * 4 + 3] = 1f
        }
        return raster
    }

    private fun glyphIcon(): Raster {
        val raster = Raster(size, size)
        val radius = size * 0.2f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = x + 0.5f - size / 2f
                val dy = y + 0.5f - size / 2f
                if (dx * dx + dy * dy < radius * radius) {
                    val q = (y * size + x) * 4
                    raster.data[q] = 1f
                    raster.data[q + 1] = 1f
                    raster.data[q + 2] = 1f
                    raster.data[q + 3] = 1f
                }
            }
        }
        return raster
    }

    private fun straight(raster: Raster, x: Int, y: Int): FloatArray {
        val q = (y * raster.width + x) * 4
        val a = raster.data[q + 3]
        if (a <= 1e-6f) return floatArrayOf(0f, 0f, 0f, 0f)
        return floatArrayOf(raster.data[q] / a, raster.data[q + 1] / a, raster.data[q + 2] / a, a)
    }

    private fun luminance(c: FloatArray): Float = 0.299f * c[0] + 0.587f * c[1] + 0.114f * c[2]

    @Test
    fun outputHasSameDimensionsAndValidPremultipliedValues() {
        val out = renderer.render(gradientIcon())
        assertEquals(size, out.width)
        assertEquals(size, out.height)
        for (i in 0 until size * size) {
            val a = out.data[i * 4 + 3]
            assertTrue(a in 0f..1.0001f)
            for (c in 0 until 3) {
                val v = out.data[i * 4 + c]
                assertTrue(!v.isNaN() && v >= 0f && v <= a + 1e-4f)
            }
        }
    }

    @Test
    fun cornersAreTransparent() {
        val out = renderer.render(gradientIcon())
        assertTrue(out.data[3] < 0.01f)
        assertTrue(straight(out, 1, 1)[3] < 0.01f)
        assertTrue(straight(out, size - 1, size - 1)[3] < 0.01f)
    }

    @Test
    fun logoCenterStaysOpaqueAndRecognizable() {
        val out = renderer.render(gradientIcon())
        val center = straight(out, size / 2, size / 2)
        assertTrue(center[3] > 0.9f)
        assertTrue(luminance(center) > 0.97f)
    }

    @Test
    fun glassEffectIsVisibleNearTheEdge() {
        val source = gradientIcon()
        val out = renderer.render(source)
        var total = 0.0
        var count = 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = x + 0.5f - size / 2f
                val dy = y + 0.5f - size / 2f
                if (dx * dx + dy * dy < size * 0.40f * size * 0.40f) continue
                val c = straight(out, x, y)
                if (c[3] < 0.5f) continue
                val q = (y * size + x) * 4
                total += kotlin.math.abs(c[0] - source.data[q]) + kotlin.math.abs(c[1] - source.data[q + 1]) + kotlin.math.abs(c[2] - source.data[q + 2])
                count++
            }
        }
        assertTrue(count > 0)
        assertTrue(total / (count * 3) > 0.03)
    }

    @Test
    fun specularHighlightFollowsLightDirection() {
        val flat = flatIcon(0.3f)
        val fromTop = renderer.render(flat, GlassParams(lightAngleDegrees = 0f))
        val topLit = luminance(straight(fromTop, size / 2, 3))
        val bottomUnlit = luminance(straight(fromTop, size / 2, size - 4))
        assertTrue(topLit - bottomUnlit > 0.15f)

        val fromBottom = renderer.render(flat, GlassParams(lightAngleDegrees = 180f))
        val topUnlit = luminance(straight(fromBottom, size / 2, 3))
        val bottomLit = luminance(straight(fromBottom, size / 2, size - 4))
        assertTrue(bottomLit - topUnlit > 0.15f)
    }

    @Test
    fun highlightParameterControlsBrightness() {
        val flat = flatIcon(0.3f)
        fun peak(r: Raster): Float {
            var m = 0f
            for (i in 0 until size * size) {
                m = maxOf(m, r.data[i * 4], r.data[i * 4 + 1], r.data[i * 4 + 2])
            }
            return m
        }
        val off = peak(renderer.render(flat, GlassParams(highlight = 0f)))
        val on = peak(renderer.render(flat, GlassParams(highlight = 1f)))
        assertTrue(on > off + 0.2f)
    }

    @Test
    fun zeroIntensityReproducesTheSourceInsideTheShape() {
        val source = gradientIcon()
        val out = renderer.render(source, GlassParams(intensity = 0f))
        val points = listOf(size / 2 to size / 2, 30 to 40, size / 2 to 2, 10 to 100)
        for ((x, y) in points) {
            val c = straight(out, x, y)
            val q = (y * size + x) * 4
            assertTrue(c[3] > 0.99f)
            assertEquals(source.data[q], c[0], 0.002f)
            assertEquals(source.data[q + 1], c[1], 0.002f)
            assertEquals(source.data[q + 2], c[2], 0.002f)
        }
    }

    @Test
    fun transparentLegacyGlyphGetsAGlassPlateAndKeepsTheGlyph() {
        val out = renderer.render(glyphIcon())
        val center = straight(out, size / 2, size / 2)
        assertTrue(center[3] > 0.9f)
        assertTrue(luminance(center) > 0.9f)
        val plate = straight(out, 20, size / 2)
        assertTrue(plate[3] > 0.5f)
    }

    @Test
    fun renderingIsDeterministic() {
        val source = gradientIcon()
        val a = renderer.render(source, GlassParams.Default)
        val b = renderer.render(source, GlassParams.Default)
        assertArrayEquals(a.data, b.data, 0f)
    }

    @Test
    fun cornerRadiusChangesTheSilhouette() {
        val source = gradientIcon()
        val square = renderer.render(source, GlassParams(cornerRadius = 0.05f))
        val round = renderer.render(source, GlassParams(cornerRadius = 0.5f))
        assertTrue(straight(square, 6, 6)[3] > straight(round, 6, 6)[3])
    }

    @Test
    fun sanitizingClampsOutOfRangeValues() {
        val p = GlassParams(intensity = 4f, blur = -2f, lightAngleDegrees = -45f, cornerRadius = 3f).sanitized()
        assertEquals(1f, p.intensity, 0f)
        assertEquals(0f, p.blur, 0f)
        assertEquals(315f, p.lightAngleDegrees, 0.001f)
        assertEquals(0.5f, p.cornerRadius, 0f)
    }

    @Test
    fun fingerprintChangesWithAnyParameter() {
        val base = GlassParams.Default.fingerprint()
        assertNotEquals(base, GlassParams.Default.copy(blur = 0.5f).fingerprint())
        assertNotEquals(base, GlassParams.Default.copy(lightAngleDegrees = 10f).fingerprint())
        assertEquals(base, GlassParams.Default.copy().fingerprint())
    }

    @Test
    fun argbRoundTripPreservesStraightColor() {
        val pixels = intArrayOf(0xFF336699.toInt(), 0x80FF0000.toInt(), 0x00000000, 0xFFFFFFFF.toInt())
        val back = Raster.fromStraightArgb(pixels, 2, 2).toStraightArgb()
        for (i in pixels.indices) {
            val a0 = pixels[i] ushr 24
            val a1 = back[i] ushr 24
            assertEquals(a0, a1)
            if (a0 > 0) {
                for (shift in intArrayOf(16, 8, 0)) {
                    val c0 = (pixels[i] shr shift) and 0xFF
                    val c1 = (back[i] shr shift) and 0xFF
                    assertTrue(kotlin.math.abs(c0 - c1) <= 1)
                }
            }
        }
    }

    @Test
    fun largeBlurDoesNotCrashAndKeepsAlphaBounded() {
        val out = renderer.render(gradientIcon(), GlassParams(blur = 1f, refraction = 1f, transparency = 1f, intensity = 1f))
        for (i in 0 until size * size) {
            assertTrue(out.data[i * 4 + 3] <= 1.0001f)
        }
    }

    @Test
    fun smallSizesRender() {
        val tiny = Raster(24, 24)
        for (i in 0 until 24 * 24) {
            tiny.data[i * 4] = 0.5f
            tiny.data[i * 4 + 1] = 0.5f
            tiny.data[i * 4 + 2] = 0.5f
            tiny.data[i * 4 + 3] = 1f
        }
        val out = renderer.render(tiny)
        assertEquals(24, out.width)
    }
}
