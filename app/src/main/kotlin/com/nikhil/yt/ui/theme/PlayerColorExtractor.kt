/*
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.nikhil.yt.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Player color extraction system for generating gradients from album artwork
 */
object PlayerColorExtractor {

    private val LyraSlate = Color(0xFF1E252E)
    private val CoolSignatureBlue = Color(0xFF8AA9C1)

    suspend fun extractGradientColors(
        palette: Palette,
        fallbackColor: Int
    ): List<Color> = withContext(Dispatchers.Default) {
        
        val allSwatches = palette.swatches.filter { it.population > 0 }
        if (allSwatches.isEmpty()) return@withContext listOf(LyraSlate)

        val totalPopulation = allSwatches.sumOf { it.population }
        
        // 1. Scoring System
        val scoredColors = allSwatches.mapNotNull { swatch ->
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(swatch.rgb, hsv)
            
            val hue = hsv[0]
            val saturation = hsv[1]
            val value = hsv[2]
            val popRatio = swatch.population.toFloat() / totalPopulation

            // Anti-Logo/Skin Filter:
            // Discard very small, highly saturated red/magenta swatches (usually logos)
            if (popRatio < 0.08f && saturation > 0.5f && (hue < 30f || hue > 300f)) {
                return@mapNotNull null
            }

            // Score = Population * (Saturation + Value)
            var score = popRatio * (saturation + value)

            // Atmosphere Bonus: Huge boost for Cool/Atmospheric Hues (Blues/Cyans/Teals)
            if (hue in 160f..280f) {
                score *= 2.5f // Strongly prefer the blue background over anything else
            }

            // Neutral/Bright Bonus: If it's a very light blue/grey (Cloud color), boost it
            if (value > 0.7f && saturation > 0.05f && hue in 160f..280f) {
                score *= 1.5f
            }

            score to Color(swatch.rgb)
        }.sortedByDescending { it.first }

        val availableColors = mutableListOf<Color>()
        
        // Add top scored colors, ensuring they are distinct enough
        scoredColors.take(5).forEach { (_, color) ->
            if (!isSimilarToAny(color, availableColors)) {
                availableColors.add(enhanceColorVividness(color))
            }
        }

        // 2. Intelligent Fallback for Bright/Blue-less Art
        if (availableColors.isEmpty() || (availableColors.size < 2 && !availableColors.any { isCool(it) })) {
            val isLightImage = palette.lightVibrantSwatch != null || palette.lightMutedSwatch != null
            if (isLightImage) {
                availableColors.add(0, CoolSignatureBlue)
            }
        }

        // 3. Robust Mesh Generation
        val fallbackSeed = if (!isNearGray(Color(fallbackColor))) Color(fallbackColor) else LyraSlate
        val seed = availableColors.firstOrNull() ?: fallbackSeed
        
        val targets = listOf(25f, -25f, 55f, -55f, 120f, -120f)
        val valueTargets = floatArrayOf(0.75f, 0.65f, 0.55f, 0.45f, 0.80f, 0.60f)

        run {
            val baseCandidates = (availableColors.toList() + seed).distinct()
            var baseIndex = 0
            var targetIndex = 0
            while (availableColors.size < 6) {
                val baseColor = baseCandidates[baseIndex % baseCandidates.size]
                val hueShiftDegrees = targets[targetIndex % targets.size]
                val valueTarget = valueTargets[availableColors.size % valueTargets.size]
                val derived =
                    tuneColorForMesh(
                        hueShift(baseColor, hueShiftDegrees),
                        saturationMin = 0.25f, // Allow natural atmospheric colors
                        saturationBoost = 1.02f,
                        valueTarget = valueTarget,
                        valueMin = 0.30f,
                        valueMax = 0.80f,
                    )
                if (!isSimilarToAny(derived, availableColors)) {
                    availableColors.add(derived)
                }
                baseIndex++
                targetIndex++
                if (baseIndex > 20) break
            }
        }

        return@withContext availableColors.distinct()
    }

    private fun isCool(color: Color): Boolean {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return hsv[0] in 160f..280f
    }

    private fun enhanceColorVividness(color: Color): Color {
        val argb = color.toArgb()
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb, hsv)
        
        // Natural enhancement: Boost saturation only if it's very dull
        if (hsv[1] < 0.3f) {
            hsv[1] = (hsv[1] * 1.3f).coerceIn(0.20f, 0.50f)
        }
        
        // Keep in premium luminance range
        hsv[2] = (hsv[2] * 0.98f).coerceIn(0.25f, 0.75f)

        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun isSimilarColor(color1: Color?, color2: Color?): Boolean {
        if (color1 == null || color2 == null) return false
        val hsv1 = FloatArray(3)
        val hsv2 = FloatArray(3)
        android.graphics.Color.colorToHSV(color1.toArgb(), hsv1)
        android.graphics.Color.colorToHSV(color2.toArgb(), hsv2)

        val hueDiffRaw = kotlin.math.abs(hsv1[0] - hsv2[0])
        val hueDiff = kotlin.math.min(hueDiffRaw, 360f - hueDiffRaw)
        val satDiff = kotlin.math.abs(hsv1[1] - hsv2[1])
        return hueDiff < 20f && satDiff < 0.2f
    }
    
    private fun isSimilarToAny(color: Color, colors: List<Color>): Boolean {
        return colors.any { isSimilarColor(color, it) }
    }
    
    private fun hueShift(color: Color, degrees: Float): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[0] = ((hsv[0] + degrees) % 360f + 360f) % 360f
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun tuneColorForMesh(
        color: Color,
        saturationMin: Float,
        saturationBoost: Float,
        valueTarget: Float,
        valueMin: Float,
        valueMax: Float,
    ): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[1] = (kotlin.math.max(hsv[1], saturationMin) * saturationBoost).coerceIn(0f, 1f)
        hsv[2] = (hsv[2] * 0.7f + valueTarget * 0.3f).coerceIn(valueMin, valueMax)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun isNearGray(color: Color): Boolean {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        val saturationThreshold = if (hsv[0] in 160f..280f) 0.05f else 0.15f
        return hsv[1] < saturationThreshold || hsv[2] < 0.08f
    }

    object Config {
        const val MAX_COLOR_COUNT = 32
        const val BITMAP_AREA = 8000
        const val IMAGE_SIZE = 200
    }
}
