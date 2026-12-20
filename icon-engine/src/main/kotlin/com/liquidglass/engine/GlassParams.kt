package com.liquidglass.engine

import kotlin.math.roundToInt

data class GlassParams(
    val intensity: Float = 0.85f,
    val transparency: Float = 0.30f,
    val refraction: Float = 0.60f,
    val highlight: Float = 0.70f,
    val blur: Float = 0.40f,
    val lightAngleDegrees: Float = 315f,
    val cornerRadius: Float = 0.26f,
) {
    fun sanitized(): GlassParams = GlassParams(
        intensity = intensity.coerceIn(0f, 1f),
        transparency = transparency.coerceIn(0f, 1f),
        refraction = refraction.coerceIn(0f, 1f),
        highlight = highlight.coerceIn(0f, 1f),
        blur = blur.coerceIn(0f, 1f),
        lightAngleDegrees = ((lightAngleDegrees % 360f) + 360f) % 360f,
        cornerRadius = cornerRadius.coerceIn(0f, 0.5f),
    )

    fun fingerprint(): String = listOf(
        intensity,
        transparency,
        refraction,
        highlight,
        blur,
        lightAngleDegrees,
        cornerRadius,
    ).joinToString("-") { (it * 1000f).roundToInt().toString() }

    companion object {
        val Default = GlassParams()
    }
}
